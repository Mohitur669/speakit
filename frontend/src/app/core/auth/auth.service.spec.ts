import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from './auth.service';
import { authInterceptor } from '../interceptors/auth.interceptor';
import { environment } from '../../../environments/environment';

describe('AuthService HttpOnly cookie session', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([])
      ]
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('stores only display metadata on login and never writes JWT token to localStorage', () => {
    service.login({ username: 'alice', password: 'Password1!' }).subscribe();

    const loginReq = httpMock.expectOne(`${environment.apiUrl}/api/auth/login`);
    expect(loginReq.request.withCredentials).toBe(true);
    loginReq.flush({
      token: 'jwt-should-never-touch-localstorage',
      username: 'alice',
      email: 'alice@example.com',
      planType: 'PRO',
      subscriptionStatus: 'ACTIVE',
      sessionVersion: 1,
      sessionDurationMs: 7200000,
      idleTimeoutMs: 60000
    });

    const ticketReq = httpMock.expectOne(`${environment.apiUrl}/api/auth/ws-ticket`);
    expect(ticketReq.request.withCredentials).toBe(true);
    ticketReq.flush({ ticket: 'ws-ticket-1' });

    expect(service.isLoggedIn()).toBe(true);
    expect(localStorage.getItem('username')).toBe('alice');
    expect(localStorage.getItem('token')).toBeNull();
    expect(document.cookie).not.toContain('jwt-should-never-touch-localstorage');

    // Authenticated requests must flow via withCredentials without any Authorization Bearer header
    service.refreshStatus().subscribe();
    const meReq = httpMock.expectOne(`${environment.apiUrl}/api/auth/me`);
    expect(meReq.request.withCredentials).toBe(true);
    expect(meReq.request.headers.has('Authorization')).toBe(false);
    meReq.flush({
      token: '',
      username: 'alice',
      email: 'alice@example.com',
      planType: 'PRO_PLUS',
      subscriptionStatus: 'ACTIVE',
      planExpiry: '2027-01-01T00:00:00',
      sessionVersion: 1,
      sessionDurationMs: 7200000,
      idleTimeoutMs: 60000
    });

    expect(service.currentPlanType()).toBe('PRO_PLUS');
    expect(localStorage.getItem('planType')).toBe('PRO_PLUS');
    expect(localStorage.getItem('planExpiry')).toBe('2027-01-01T00:00:00');
  });

  it('uploads and deletes avatar and issues ws-ticket and account deletion', () => {
    const file = new File(['abc'], 'avatar.png', { type: 'image/png' });
    service.uploadAvatar(file).subscribe();
    const upReq = httpMock.expectOne(`${environment.apiUrl}/api/v1/users/avatar`);
    expect(upReq.request.method).toBe('POST');
    expect(upReq.request.withCredentials).toBe(true);
    upReq.flush({
      avatarStorageKey: 'https://cdn.example.com/a.png',
      dailyLimit: 3,
      remainingChangesToday: 2,
    });
    expect(service.currentUserAvatarUrl()).toBe('https://cdn.example.com/a.png');

    service.deleteAvatar().subscribe();
    const delAvReq = httpMock.expectOne(`${environment.apiUrl}/api/v1/users/avatar`);
    expect(delAvReq.request.method).toBe('DELETE');
    delAvReq.flush({ avatarStorageKey: null, dailyLimit: 3, remainingChangesToday: 1 });
    expect(service.currentUserAvatarUrl()).toBeNull();

    service.fetchWsTicket().subscribe();
    const tkReq = httpMock.expectOne(`${environment.apiUrl}/api/auth/ws-ticket`);
    expect(tkReq.request.method).toBe('POST');
    tkReq.flush({ ticket: 't-1' });

    service.deleteAccount('Secret123!').subscribe();
    const delAccReq = httpMock.expectOne(`${environment.apiUrl}/api/v1/users/me`);
    expect(delAccReq.request.method).toBe('DELETE');
    expect(delAccReq.request.body).toEqual({
      password: 'Secret123!',
      reason: 'User requested account deletion via settings',
    });
    delAccReq.flush(null);
  });
});
