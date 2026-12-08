import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from '../auth/auth.service';
import { environment } from '../../../environments/environment';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let authService: AuthService;

  beforeEach(() => {
    localStorage.clear();

    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([])
      ]
    });

    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    authService = TestBed.inject(AuthService);

    localStorage.setItem('username', 'alice');
    authService.currentUser.set('alice');
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('sends HttpOnly cookies via withCredentials and clears local session on 401 without firing a redundant POST /api/auth/logout call', () => {
    let errorStatus: number | undefined;

    http.get(`${environment.apiUrl}/api/tts/voices`).subscribe({
      error: (err) => { errorStatus = err.status; }
    });

    const req = httpMock.expectOne(`${environment.apiUrl}/api/tts/voices`);
    expect(req.request.withCredentials).toBe(true);
    expect(req.request.headers.has('Authorization')).toBe(false);

    req.flush({ message: 'Unauthorized' }, {
      status: 401,
      statusText: 'Unauthorized',
      headers: { 'X-Logout-Reason': 'MULTI_LOGIN' }
    });

    // Critical invariant: no second HTTP POST /api/auth/logout should fire with the rejected token
    httpMock.expectNone(`${environment.apiUrl}/api/auth/logout`);

    expect(errorStatus).toBe(401);
    expect(authService.isLoggedIn()).toBe(false);
    expect(localStorage.getItem('username')).toBeNull();
    expect(localStorage.getItem('token')).toBeNull();
  });
});
