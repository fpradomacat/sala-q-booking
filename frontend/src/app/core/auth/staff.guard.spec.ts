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
import { Role } from './auth.model';
import { AuthService } from './auth.service';
import { staffGuard } from './staff.guard';

describe('staffGuard', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  const run = () =>
    TestBed.runInInjectionContext(() =>
      staffGuard({} as ActivatedRouteSnapshot, { url: '/sessions/s1' } as RouterStateSnapshot),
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

  it('sends anonymous visitors to the login page, remembering where they wanted to go', () => {
    expect(where(run())).toBe('/login?returnUrl=%2Fsessions%2Fs1');
  });

  it('sends clients back to the calendar', () => {
    signInAs('CLIENT');

    expect(where(run())).toBe('/');
  });

  it.each<Role>(['INSTRUCTOR', 'ADMIN'])('lets a %s in', (role) => {
    signInAs(role);

    expect(run()).toBe(true);
  });
});
