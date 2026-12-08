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
});
