import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthService } from './auth.service';

const withToken = (request: HttpRequest<unknown>, token: string | null): HttpRequest<unknown> =>
  token && request.url.startsWith('/api/')
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

/**
 * Sends the token to our own API only, never to other hosts. When the API says the token has
 * expired (after 30 minutes), a new one is requested with the refresh cookie and the request is
 * repeated once; only when that fails too is the person signed out and sent to the login page,
 * which brings them back to where they were.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const token = auth.accessToken();

  return next(withToken(request, token)).pipe(
    catchError((error: unknown) => {
      const expired =
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        token !== null &&
        !request.url.startsWith('/api/auth/');
      if (!expired) {
        return throwError(() => error);
      }
      return auth.renew().pipe(
        catchError(() => {
          auth.logout();
          void router.navigate(['/login'], { queryParams: { returnUrl: router.url } });
          return throwError(() => error);
        }),
        switchMap((fresh) => next(withToken(request, fresh))),
      );
    }),
  );
};
