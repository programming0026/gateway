import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { ApiName, AuthService } from './auth';
import { API_BASE, SECURITY_API_BASE } from './constants';

/** The API a URL belongs to, or null if it is not one of ours. */
export function apiOf(url: string): ApiName | null {
  if (url.startsWith(API_BASE)) {
    return 'admin';
  }
  return url.startsWith(SECURITY_API_BASE) ? 'security' : null;
}

/**
 * Adds the credentials of each API to its calls. When an API rejects the stored credentials
 * (401): the administration API ends the session; the security API only forgets its own
 * credentials, so the page asks for them again without signing the user out.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const api = apiOf(request.url);
  const header = api ? auth.authorizationHeader(api) : null;

  const outgoing =
    header && !request.headers.has('Authorization')
      ? request.clone({ setHeaders: { Authorization: header } })
      : request;

  return next(outgoing).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && header) {
        if (api === 'admin') {
          auth.logout();
        } else {
          auth.disconnectSecurity();
        }
      }
      return throwError(() => error);
    }),
  );
};
