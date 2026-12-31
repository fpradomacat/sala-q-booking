import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/**
 * Administrators and instructors get in; anonymous visitors go to the login page and clients
 * back to the calendar. A convenience only: the server decides who may see what.
 */
export const staffGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.isAuthenticated()) {
    return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
  }
  return auth.isStaff() ? true : router.createUrlTree(['/']);
};
