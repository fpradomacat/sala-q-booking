import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

/**
 * Instructors only: anonymous visitors go to the login page, everybody else back to the
 * calendar. A convenience only: the server decides who may do what.
 */
export const instructorGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  if (!auth.isAuthenticated()) {
    return router.createUrlTree(['/login'], { queryParams: { returnUrl: state.url } });
  }
  return auth.isInstructor() ? true : router.createUrlTree(['/']);
};
