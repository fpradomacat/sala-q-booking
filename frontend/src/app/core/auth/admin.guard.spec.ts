import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { adminGuard } from './admin.guard';
import { Role } from './auth.model';
import { AuthService } from './auth.service';

describe('adminGuard', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  const run = () =>
    TestBed.runInInjectionContext(() =>
      adminGuard({} as ActivatedRouteSnapshot, { url: '/admin' } as RouterStateSnapshot),
    );
  const signInAs = (role: Role) =>
    TestBed.inject(AuthService).user.set({
      id: 'u',
      email: 'a@b.cc',
      firstName: 'A',
      lastName: 'Test',
      displayName: 'A',
      phone: null,
      emailVerified: true,
      role,
    });
  const where = (tree: unknown) => TestBed.inject(Router).serializeUrl(tree as UrlTree);

  it('sends anonymous visitors to the login page, remembering the admin page', () => {
    expect(where(run())).toBe('/login?returnUrl=%2Fadmin');
  });

  it.each<Role>(['CLIENT', 'INSTRUCTOR'])('sends a %s back to the calendar', (role) => {
    signInAs(role);

    expect(where(run())).toBe('/');
  });

  it('lets administrators in', () => {
    signInAs('ADMIN');

    expect(run()).toBe(true);
  });
});
