import { Injectable, computed, inject, signal } from '@angular/core';
import {
  Observable,
  catchError,
  finalize,
  map,
  of,
  shareReplay,
  switchMap,
  tap,
  throwError,
} from 'rxjs';
import { I18nService } from '../i18n/i18n.service';
import { Locale } from '../i18n/translations';
import { AuthApi } from './auth.api';
import { RegisterRequest, UserProfile } from './auth.model';

/**
 * A hint that this browser has a session worth restoring, so a visitor who never signed in does
 * not trigger a failing request. It holds no secret: the real credential is an HttpOnly cookie.
 */
const SESSION_HINT = 'sala-q.session';

/**
 * Who is signed in. The access token lives only in memory, where other scripts cannot read it
 * from storage. To survive a page reload, the server also hands out a refresh token in an
 * HttpOnly cookie, which {@link restore} and {@link renew} exchange for a new access token
 * (ADR-0014).
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(AuthApi);
  private readonly i18n = inject(I18nService);
  private readonly token = signal<string | null>(null);
  private renewing: Observable<string> | null = null;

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
      tap((user) => {
        localStorage.setItem(SESSION_HINT, '1');
        this.user.set(user);
        // Signing in on another device brings the language the person chose.
        if (user.language) {
          this.i18n.setLocale(user.language);
        }
      }),
      catchError((error: unknown) => {
        this.logout();
        return throwError(() => error);
      }),
    );
  }

  /** Creates the account and signs the new client in. */
  register(request: RegisterRequest): Observable<UserProfile> {
    return this.api
      .register({ language: this.i18n.locale(), ...request })
      .pipe(switchMap(() => this.login(request.email, request.password)));
  }

  /** Switches the app's language and, when signed in, remembers it for next time and for e-mails. */
  chooseLanguage(locale: Locale): void {
    this.i18n.setLocale(locale);
    if (this.user()) {
      this.api.changeLanguage(locale).subscribe({ error: () => undefined });
    }
  }

  /** At start-up: picks the session up again after a reload or a new tab. Never fails. */
  restore(): Observable<void> {
    if (localStorage.getItem(SESSION_HINT) === null) {
      return of(undefined);
    }
    return this.renew().pipe(
      switchMap(() => this.api.me()),
      tap((user) => {
        this.user.set(user);
        if (user.language) {
          this.i18n.setLocale(user.language);
        }
      }),
      map(() => undefined),
      catchError(() => {
        this.forget();
        return of(undefined);
      }),
    );
  }

  /**
   * A new access token from the refresh cookie. Requests that find the token expired at the same
   * moment share one call, because a refresh token works only once.
   */
  renew(): Observable<string> {
    this.renewing ??= this.api.refresh().pipe(
      tap((response) => this.token.set(response.accessToken)),
      map((response) => response.accessToken),
      finalize(() => (this.renewing = null)),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    return this.renewing;
  }

  /** Signs out here and ends the session on the server, so the cookie stops working. */
  logout(): void {
    if (localStorage.getItem(SESSION_HINT) !== null) {
      this.api.logout().subscribe({ error: () => undefined });
    }
    this.forget();
  }

  private forget(): void {
    localStorage.removeItem(SESSION_HINT);
    this.token.set(null);
    this.user.set(null);
  }
}
