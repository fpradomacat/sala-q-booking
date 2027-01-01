import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree } from '@angular/router';
import { provideRouter } from '@angular/router';
import { authGuard } from './auth.guard';
import { AuthService } from './auth.service';

describe('authGuard', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  const run = () =>
    TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, { url: '/account' } as RouterStateSnapshot),
    );

  it('sends anonymous visitors to the login page and remembers where they were going', () => {
    const result = run() as UrlTree;

    expect(TestBed.inject(Router).serializeUrl(result)).toBe('/login?returnUrl=%2Faccount');
  });

  it('lets signed-in users through', () => {
    TestBed.inject(AuthService).user.set({
      id: 'u',
      email: 'a@b.cc',
      firstName: 'A',
      lastName: 'Test',
      displayName: 'A',
      phone: null,
      emailVerified: true,
      role: 'CLIENT',
    });

    expect(run()).toBe(true);
  });
});
