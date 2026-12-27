/**
 * Central authentication service managing user login, registration,
 * session state, and JWT token lifecycle with automatic expiration.
 */
import { Injectable, signal, inject, OnDestroy, computed } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { TtsService } from '../services/tts.service';
import { ToastService } from '../services/toast.service';
import { LoggerService } from '../services/logger.service';
import { AuthResponse, AvatarResponse, LoginCredentials, RegisterCredentials, ResetPasswordCredentials, resolveEffectivePlanType } from './models';
import { environment } from '../../../environments/environment';

const DEFAULT_SESSION_DURATION = 2 * 60 * 60 * 1000; // 2 hours
const DEFAULT_IDLE_TIMEOUT = 60000; // 1 minute

@Injectable({ providedIn: 'root' })
export class AuthService implements OnDestroy {
  private apiUrl = `${environment.apiUrl}/api/auth`;
  private timeoutId?: ReturnType<typeof setTimeout>;
  private idleTimeoutId?: any;
  private visibilityCallback?: () => void;
  private activityListeners: Array<{event: string, handler: any}> = [];
  private isLoggingOut = false;
  private logoutChannel = new BroadcastChannel('auth_logout');
  private ws?: WebSocket;

  // Signal-based reactive state for consumption by UI components
  currentUser = signal<string | null>(localStorage.getItem('username'));
  currentUserEmail = signal<string | null>(localStorage.getItem('email'));
  // Sensitive PII (phone number) is held strictly in-memory to prevent clear-text storage risks
  currentUserPhone = signal<string | null>(null);
  currentUserPendingEmail = signal<string | null>(localStorage.getItem('pendingEmail'));
  currentUserAvatarUrl = signal<string | null>(localStorage.getItem('avatarUrl'));
  currentUserFullName = signal<string | null>(localStorage.getItem('fullName'));
  avatarDailyLimit = signal<number | null>(null);
  avatarRemainingChanges = signal<number | null>(null);

  // Robust plan type tracking using internal signals + computed expiry-aware fallback
  private planTypeSignal = signal<string | null>(localStorage.getItem('planType'));
  private subscriptionStatusSignal = signal<string | null>(localStorage.getItem('subscriptionStatus'));
  private planExpirySignal = signal<string | null>(localStorage.getItem('planExpiry'));
  currentPlanType = computed(() => {
    return resolveEffectivePlanType(
      this.planTypeSignal(),
      this.subscriptionStatusSignal(),
      this.planExpirySignal()
    );
  });
  isPlanExpired = computed(() => {
    const raw = (this.planTypeSignal() || 'FREE').trim().toUpperCase();
    return raw !== 'FREE' && this.currentPlanType() === 'FREE';
  });

  currentSessionVersion = signal<number>(Number.parseInt(localStorage.getItem('sessionVersion') || '0', 10));

  private sessionDuration = Number.parseInt(localStorage.getItem('sessionDurationMs') || String(DEFAULT_SESSION_DURATION), 10);
  private idleTimeout = Number.parseInt(localStorage.getItem('idleTimeoutMs') || String(DEFAULT_IDLE_TIMEOUT), 10);

  private ttsService = inject(TtsService);
  private toastService = inject(ToastService);
  private logger = inject(LoggerService);
  private router = inject(Router);

  constructor(private http: HttpClient) {
    // Purge legacy clear-text and JWT storage keys from localStorage
    localStorage.removeItem('token');
    localStorage.removeItem('phoneNumber');
    localStorage.removeItem('user_phone_enc');

    this.checkSessionValidity();
    this.initializeActivityValidation();
    this.setupIdleTimer();
    this.setupBroadcastListener();
    this.setupWebSocket();

    // Populate in-memory user details in the background if session is active
    if (this.isLoggedIn()) {
      this.refreshStatus().subscribe({ error: () => {} });
    }
  }

  ngOnDestroy(): void {
    this.logoutChannel.close();
    this.ws?.close();
  }

  private setupWebSocket(): void {
    if (this.ws) {
      this.ws.close();
      this.ws = undefined;
    }
    if (!this.isLoggedIn()) return;

    this.http.post<{ ticket: string }>(`${this.apiUrl}/ws-ticket`, {}).subscribe({
      next: (res) => {
        if (!res?.ticket || !this.isLoggedIn()) return;
        let wsUrl = environment.apiUrl.startsWith('http')
          ? environment.apiUrl.replace(/^http/, 'ws')
          : `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}${environment.apiUrl}`;
        wsUrl += '/ws/logout?ticket=' + encodeURIComponent(res.ticket);
        this.ws = new WebSocket(wsUrl);
        this.ws.onmessage = (event) => {
          if (event.data === 'LOGOUT') this.logout('Another login detected');
        };
        this.ws.onclose = () => {
          if (this.isLoggedIn() && !this.isLoggingOut) {
            setTimeout(() => this.setupWebSocket(), 5000);
          }
        };
      },
      error: (err) => {
        this.logger.warn('Failed to obtain WebSocket ticket:', err);
      }
    });
  }

  private setupBroadcastListener(): void {
    this.logoutChannel.onmessage = (event) => { if (event.data.type === 'LOGOUT') this.clearSessionAfterLogout(event.data.reason, true); };
  }

  register(credentials: RegisterCredentials): Observable<AuthResponse> {
    this.clearSession(); // Ensure clean slate for new user
    return this.http.post<AuthResponse>(`${this.apiUrl}/register`, credentials);
  }

  login(credentials: LoginCredentials): Observable<AuthResponse> {
    this.clearSession(); // Ensure clean slate for new session
    return this.http.post<AuthResponse>(`${this.apiUrl}/login`, credentials).pipe(tap(res => this.setSession(res)));
  }

  verifyEmail(email: string, otp: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${this.apiUrl}/verify-email`, { email, otp }).pipe(
      tap(res => this.setSession(res))
    );
  }

  resendOtp(email: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/resend-otp`, { email });
  }

  forgotPassword(email: string): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/forgot-password`, { email });
  }

  resetPassword(credentials: ResetPasswordCredentials): Observable<void> {
    return this.http.post<void>(`${this.apiUrl}/reset-password`, credentials);
  }

  verifyEmailChange(otp: string): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${environment.apiUrl}/api/v1/users/me/verify-email-change`, { otp }).pipe(
      tap(res => this.setSession(res))
    );
  }

  cancelProfileChanges(): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${environment.apiUrl}/api/v1/users/me/cancel-profile-changes`, {}).pipe(
      tap(res => this.setSession(res))
    );
  }

  resendProfileOtp(): Observable<void> {
    return this.http.post<void>(`${environment.apiUrl}/api/v1/users/me/resend-profile-otp`, {});
  }

  checkUsername(username: string): Observable<boolean> {
    return this.http.get<boolean>(`${this.apiUrl}/check-username`, { params: { username } });
  }

  checkEmail(email: string): Observable<boolean> {
    return this.http.get<boolean>(`${this.apiUrl}/check-email`, { params: { email } });
  }

  checkPhone(phone: string): Observable<boolean> {
    return this.http.get<boolean>(`${this.apiUrl}/check-phone`, { params: { phone } });
  }

  deleteAccount(password: string, reason = 'User requested account deletion via settings'): Observable<void> {
    return this.http.request<void>('DELETE', `${environment.apiUrl}/api/v1/users/me`, {
      body: { password, reason },
    });
  }

  uploadAvatar(file: File): Observable<AvatarResponse> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<AvatarResponse>(`${environment.apiUrl}/api/v1/users/avatar`, formData).pipe(
      tap((res) => {
        this.applyAvatarUrl(res.avatarStorageKey ?? null);
        this.avatarDailyLimit.set(res.dailyLimit);
        this.avatarRemainingChanges.set(res.remainingChangesToday);
      })
    );
  }

  deleteAvatar(): Observable<AvatarResponse> {
    return this.http.delete<AvatarResponse>(`${environment.apiUrl}/api/v1/users/avatar`).pipe(
      tap((res) => {
        this.applyAvatarUrl(res.avatarStorageKey ?? null);
        this.avatarDailyLimit.set(res.dailyLimit);
        this.avatarRemainingChanges.set(res.remainingChangesToday);
      })
    );
  }

  fetchWsTicket(): Observable<{ ticket: string }> {
    return this.http.post<{ ticket: string }>(`${this.apiUrl}/ws-ticket`, {});
  }

  private applyAvatarUrl(url: string | null): void {
    const trimmed = typeof url === 'string' ? url.trim() : '';
    const resolved = trimmed
      ? (trimmed.startsWith('/') ? `${environment.apiUrl.replace(/\/$/, '')}${trimmed}` : trimmed)
      : null;
    this.currentUserAvatarUrl.set(resolved);
    if (resolved) {
      localStorage.setItem('avatarUrl', resolved);
    } else {
      localStorage.removeItem('avatarUrl');
    }
  }

  logout(reason?: string): void {
    if (this.isLoggingOut) return;
    this.isLoggingOut = true;
    this.http.post(`${this.apiUrl}/logout`, {}).subscribe({
      next: () => this.clearSessionAfterLogout(reason),
      error: () => this.clearSessionAfterLogout(reason)
    });
  }

  /** Clears local auth state immediately without hitting /api/auth/logout (e.g. after 401). */
  clearLocalSession(reason?: string): void {
    if (this.isLoggingOut) return;
    this.isLoggingOut = true;
    this.clearSessionAfterLogout(reason);
  }

  private clearSessionAfterLogout(reason?: string, isExternal = false): void {
    this.clearSession();
    this.isLoggingOut = false;
    if (!isExternal) this.logoutChannel.postMessage({ type: 'LOGOUT', reason });
    if (reason || isExternal) {
      this.toastService.info(reason || 'Session expired. Please log in again', 2000);
      setTimeout(() => { void this.router.navigate(['/login']); }, 1500);
    } else {
      this.toastService.success('Successfully logged out');
      setTimeout(() => { void this.router.navigate(['/login']); }, 500);
    }
  }

  private clearSession(): void {
    if (this.timeoutId) clearTimeout(this.timeoutId);
    if (this.idleTimeoutId) clearTimeout(this.idleTimeoutId);
    if (this.ws) {
      this.ws.close();
      this.ws = undefined;
    }
    this.removeActivityListeners();
    if (this.visibilityCallback) document.removeEventListener('visibilitychange', this.visibilityCallback);
    
    // 1. Comprehensive LocalStorage Purge
    localStorage.clear(); // Nuclear option for complete safety

    // 2. Clear Application State
    this.ttsService.clearCache();
    this.currentUser.set(null);
    this.currentUserEmail.set(null);
    this.currentUserPhone.set(null);
    this.currentUserAvatarUrl.set(null);
    
    this.planTypeSignal.set(null);
    this.subscriptionStatusSignal.set(null);
    this.planExpirySignal.set(null);
    this.currentSessionVersion.set(0);

    // 3. Clear Browser Cache (Best effort via Service Worker if present, or simply reload)
    if ('caches' in window) {
      void caches.keys().then(names => {
        for (const name of names) {
          void caches.delete(name);
        }
      }).catch(err => {
        this.logger.warn('Failed to clear cache keys:', err);
      });
    }
  }

  private setSession(res: AuthResponse): void {
    /* 
    console.log('[Auth] Setting session with:', { 
      username: res.username, 
      email: res.email, 
      phone: res.phoneNumber 
    });
    */

    this.ttsService.clearCache();
    // Auth JWT is delivered strictly via HttpOnly cookie; store only non-secret display metadata.
    localStorage.removeItem('token');
    localStorage.setItem('username', res.username);
    localStorage.setItem('email', res.email || '');
    if (res.fullName) {
      localStorage.setItem('fullName', res.fullName);
      this.currentUserFullName.set(res.fullName);
    } else {
      localStorage.removeItem('fullName');
      this.currentUserFullName.set(null);
    }
    this.applyPlanState(res);
    this.applyAvatarUrl(res.avatarStorageKey ?? null);
    this.applyAvatarQuota(res);
    localStorage.setItem('loginTimestamp', Date.now().toString());
    localStorage.setItem('sessionVersion', String(res.sessionVersion));
    localStorage.setItem('sessionDurationMs', String(res.sessionDurationMs));
    localStorage.setItem('idleTimeoutMs', String(res.idleTimeoutMs));

    this.currentUser.set(res.username);
    this.currentUserEmail.set(res.email || '');
    this.currentUserPhone.set(res.phoneNumber || '');
    this.currentSessionVersion.set(res.sessionVersion);
    this.sessionDuration = res.sessionDurationMs;
    this.idleTimeout = res.idleTimeoutMs;

    this.startSessionTimer(this.sessionDuration);
    this.initializeActivityValidation();
    this.setupIdleTimer();
    this.setupWebSocket();
  }

  private setupIdleTimer(): void {
    if (!this.isLoggedIn()) return;
    this.resetIdleTimer();
    const events = ['mousedown', 'mousemove', 'keypress', 'touchstart', 'scroll'];
    this.removeActivityListeners();
    const handler = () => this.resetIdleTimer();
    events.forEach(event => window.addEventListener(event, handler));
    events.forEach(event => this.activityListeners.push({ event, handler }));
  }

  private resetIdleTimer(): void {
    if (this.idleTimeoutId) clearTimeout(this.idleTimeoutId);
    if (this.isLoggedIn()) this.idleTimeoutId = setTimeout(() => this.logout(`Logged out due to inactivity`), this.idleTimeout);
  }

  private removeActivityListeners(): void {
    this.activityListeners.forEach(l => window.removeEventListener(l.event, l.handler));
    this.activityListeners = [];
  }

  private initializeActivityValidation(): void {
    if (!this.isLoggedIn()) return;
    if (this.visibilityCallback) document.removeEventListener('visibilitychange', this.visibilityCallback);
    this.visibilityCallback = () => { if (document.visibilityState === 'visible') this.resetIdleTimer(); };
    document.addEventListener('visibilitychange', this.visibilityCallback);
  }

  private checkSessionValidity(): void {
    const loginTimestamp = localStorage.getItem('loginTimestamp');
    if (loginTimestamp) {
      const elapsed = Date.now() - Number.parseInt(loginTimestamp, 10);
      if (elapsed >= this.sessionDuration) this.clearSession();
      else this.startSessionTimer(this.sessionDuration - elapsed);
    }
  }

  private startSessionTimer(duration: number): void {
    if (this.timeoutId) clearTimeout(this.timeoutId);
    this.timeoutId = setTimeout(() => this.logout('Session timeout'), duration);
  }

  isLoggedIn(): boolean { return !!this.currentUser(); }

  updateProfile(data: any): Observable<AuthResponse> {
    return this.http.put<AuthResponse>(`${environment.apiUrl}/api/v1/users/profile`, data).pipe(
      tap(res => {
        this.setSession(res);
        this.toastService.success('Profile updated successfully');
      })
    );
  }

  requestProfileUpdate(): Observable<void> {
    return this.http.post<void>(`${environment.apiUrl}/api/v1/users/profile/request-update`, {});
  }

  changePassword(data: any): Observable<void> {
    return this.http.post<void>(`${environment.apiUrl}/api/v1/users/password`, data).pipe(
      tap(() => this.toastService.success('Password changed successfully'))
    );
  }

  refreshStatus(): Observable<AuthResponse> {
    return this.http.get<AuthResponse>(`${this.apiUrl}/me`).pipe(
      tap((res) => {
        const oldEffectivePlan = this.currentPlanType();
        this.currentUserEmail.set(res.email || '');
        if (res.fullName !== undefined) {
          if (res.fullName) {
            localStorage.setItem('fullName', res.fullName);
            this.currentUserFullName.set(res.fullName);
          } else {
            localStorage.removeItem('fullName');
            this.currentUserFullName.set(null);
          }
        }
        this.currentUserPhone.set(res.phoneNumber || '');
        localStorage.setItem('email', this.currentUserEmail() || '');
        this.applyPlanState(res);
        this.applyAvatarUrl(res.avatarStorageKey ?? null);
        this.applyAvatarQuota(res);

        const newEffectivePlan = this.currentPlanType();
        // CRITICAL: If effective plan has changed (upgrade, downgrade, or expiry), clear the voice cache
        // so the next fetch retrieves only the authorized voices.
        if (oldEffectivePlan !== newEffectivePlan) {
          this.logger.info(`Effective plan changed from ${oldEffectivePlan} to ${newEffectivePlan}. Clearing voice cache.`);
          this.ttsService.clearCache();
        }
      })
    );
  }

  private applyAvatarQuota(res: AuthResponse): void {
    if (typeof res.avatarDailyLimit === 'number') {
      this.avatarDailyLimit.set(res.avatarDailyLimit);
      const used = typeof res.avatarChangeCount === 'number' ? res.avatarChangeCount : 0;
      this.avatarRemainingChanges.set(Math.max(0, res.avatarDailyLimit - used));
    }
  }

  private applyPlanState(res: AuthResponse): void {
    const planType = res.planType || 'FREE';
    const subscriptionStatus = res.subscriptionStatus || 'ACTIVE';
    const serializedExpiry = this.serializePlanExpiry(res.planExpiry);

    this.planTypeSignal.set(planType);
    this.subscriptionStatusSignal.set(subscriptionStatus);
    this.planExpirySignal.set(serializedExpiry);

    localStorage.setItem('planType', planType);
    localStorage.setItem('subscriptionStatus', subscriptionStatus);
    if (serializedExpiry) {
      localStorage.setItem('planExpiry', serializedExpiry);
    } else {
      localStorage.removeItem('planExpiry');
    }
  }

  private serializePlanExpiry(planExpiry: AuthResponse['planExpiry']): string | null {
    if (planExpiry == null) return null;
    if (Array.isArray(planExpiry) && planExpiry.length >= 3) {
      const [y, m, d, hh = 0, mm = 0, ss = 0] = planExpiry;
      return new Date(y, m - 1, d, hh, mm, ss).toISOString();
    }
    if (typeof planExpiry === 'string' && planExpiry.trim() !== '') {
      return planExpiry.trim();
    }
    return null;
  }


}