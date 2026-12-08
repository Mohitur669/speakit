/**
 * HTTP interceptor injecting JWT Bearer token into
 * outgoing API requests for authenticated endpoints.
 */
import { HttpInterceptorFn, HttpErrorResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { LoggerService } from '../services/logger.service';
import { catchError, throwError } from 'rxjs';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const logger = inject(LoggerService);
  const token = authService.token();

  let authReq = req;
  if (token) {
    authReq = req.clone({
      setHeaders: { Authorization: `Bearer ${token}` }
    });
  }

  return next(authReq).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        const reason = error.headers.get('X-Logout-Reason');
        const message = reason === 'MULTI_LOGIN' 
          ? 'Another login detected' 
          : 'Session expired';
        
        logger.warn(`Auth failure (401): ${message}`, { url: req.url });
        authService.clearLocalSession(message);
      } else if (error.status === 403) {
        // Log 403 but don't logout - usually a plan restriction or permissions issue
        logger.warn(`Access forbidden (403): ${req.url}`);
      } else {
        logger.error(`API Error: ${req.method} ${req.url}`, error);
      }
      return throwError(() => error);
    })
  );
};