import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, switchMap, tap, throwError } from 'rxjs';
import { AuthApi } from './auth.api';
import { RegisterRequest, UserProfile } from './auth.model';

/**
 * Who is signed in. The access token lives only in memory: it cannot be read by other
 * scripts from storage, at the price of signing in again after a page reload (ADR-0005
 * leaves refresh tokens for later).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(AuthApi);
  private readonly token = signal<string | null>(null);

  readonly user = signal<UserProfile | null>(null);
  readonly isAuthenticated = computed(() => this.user() !== null);
  readonly isAdmin = computed(() => this.user()?.role === 'ADMIN');
  /** Administrators and instructors run sessions. */
  readonly isInstructor = computed(() => this.user()?.role === 'INSTRUCTOR');
  readonly isStaff = computed(() => this.isAdmin() || this.user()?.role === 'INSTRUCTOR');

  /** Whoever is signed in has confirmed their e-mail (or never needed to). */
  readonly isVerified = computed(() => this.user()?.emailVerified ?? true);

  /** Reads the profile again, e.g. after following the e-mail link in another tab. */
  refreshUser(): Observable<UserProfile> {
    return this.api.me().pipe(tap((user) => this.user.set(user)));
  }

  /** For the HTTP interceptor. */
  accessToken(): string | null {
    return this.token();
  }

  login(email: string, password: string): Observable<UserProfile> {
    return this.api.login(email, password).pipe(
      tap((response) => this.token.set(response.accessToken)),
      switchMap(() => this.api.me()),
      tap((user) => this.user.set(user)),
      catchError((error: unknown) => {
        this.logout();
        return throwError(() => error);
      }),
    );
  }

  /** Creates the account and signs the new client in. */
  register(request: RegisterRequest): Observable<UserProfile> {
    return this.api
      .register(request)
      .pipe(switchMap(() => this.login(request.email, request.password)));
  }

  logout(): void {
    this.token.set(null);
    this.user.set(null);
  }
}
