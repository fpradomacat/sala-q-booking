import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';
import { UserProfile } from './auth.model';
import { I18nService } from '../i18n/i18n.service';

const ANA: UserProfile = {
  id: 'u1',
  email: 'ana@example.com',
  firstName: 'Ana',
  lastName: 'Test',
  displayName: 'Ana',
  phone: null,
  emailVerified: true,
  role: 'CLIENT',
};

describe('AuthService', () => {
  let auth: AuthService;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.removeItem('sala-q.session');
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
  });

  function answerLogin(): void {
    http
      .expectOne('/api/auth/login')
      .flush({ accessToken: 'tok', tokenType: 'Bearer', expiresInSeconds: 1800 });
    http.expectOne('/api/me').flush(ANA);
  }

  it('starts signed out', () => {
    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.accessToken()).toBeNull();
  });

  it('signs in: keeps the token in memory and loads the profile', () => {
    auth.login('ana@example.com', 'pw').subscribe();

    const login = http.expectOne('/api/auth/login');
    expect(login.request.body).toEqual({ email: 'ana@example.com', password: 'pw' });
    login.flush({ accessToken: 'tok', tokenType: 'Bearer', expiresInSeconds: 1800 });
    http.expectOne('/api/me').flush(ANA);

    expect(auth.accessToken()).toBe('tok');
    expect(auth.user()).toEqual(ANA);
    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.isAdmin()).toBe(false);
  });

  it('does not store the token anywhere the page could read it later', () => {
    auth.login('ana@example.com', 'pw').subscribe();
    answerLogin();

    expect(JSON.stringify({ ...localStorage })).not.toContain('tok');
    expect(JSON.stringify({ ...sessionStorage })).not.toContain('tok');
  });

  it('knows administrators', () => {
    auth.login('a@b.cc', 'pw').subscribe();
    http
      .expectOne('/api/auth/login')
      .flush({ accessToken: 't', tokenType: 'Bearer', expiresInSeconds: 1 });
    http.expectOne('/api/me').flush({ ...ANA, role: 'ADMIN' });

    expect(auth.isAdmin()).toBe(true);
  });

  it('stays signed out and passes the error on when the credentials are wrong', () => {
    let status = 0;
    auth
      .login('ana@example.com', 'bad')
      .subscribe({ error: (e: { status: number }) => (status = e.status) });

    http.expectOne('/api/auth/login').flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(status).toBe(401);
    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.accessToken()).toBeNull();
  });

  it('forgets the token if the profile cannot be loaded', () => {
    auth.login('ana@example.com', 'pw').subscribe({ error: () => undefined });
    http
      .expectOne('/api/auth/login')
      .flush({ accessToken: 'tok', tokenType: 'Bearer', expiresInSeconds: 1 });
    http.expectOne('/api/me').flush({}, { status: 500, statusText: 'Server Error' });

    expect(auth.accessToken()).toBeNull();
  });

  it('registers and then signs the new client in', () => {
    auth
      .register({
        email: 'ana@example.com',
        firstName: 'Ana',
        lastName: 'Test',
        phone: '600123123',
        password: 'a-long-enough-pw',
        acceptsPrivacyPolicy: true,
      })
      .subscribe();

    http
      .expectOne('/api/auth/register')
      .flush({ id: 'u1' }, { status: 201, statusText: 'Created' });
    answerLogin();

    expect(auth.user()).toEqual(ANA);
  });

  it('signs out', () => {
    auth.login('ana@example.com', 'pw').subscribe();
    answerLogin();

    auth.logout();
    http.expectOne('/api/auth/logout').flush(null, { status: 204, statusText: 'No Content' });

    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.accessToken()).toBeNull();
  });

  describe('language', () => {
    it('adopts the language saved in the profile when signing in', () => {
      const i18n = TestBed.inject(I18nService);
      i18n.setLocale('ca');
      auth.login('ana@example.com', 'pw').subscribe();
      http
        .expectOne('/api/auth/login')
        .flush({ accessToken: 'tok', tokenType: 'Bearer', expiresInSeconds: 1800 });
      http.expectOne('/api/me').flush({ ...ANA, language: 'es' });

      expect(i18n.locale()).toBe('es');
    });

    it('sends the language in use when registering', () => {
      TestBed.inject(I18nService).setLocale('es');
      auth
        .register({
          email: 'ana@example.com',
          firstName: 'Ana',
          lastName: 'Test',
          phone: '600123123',
          password: 'a-long-enough-pw',
          acceptsPrivacyPolicy: true,
        })
        .subscribe();

      const request = http.expectOne('/api/auth/register');
      expect(request.request.body.language).toBe('es');
      request.flush({ id: 'u1' }, { status: 201, statusText: 'Created' });
      answerLogin();
    });

    it('remembers a change on the server only when someone is signed in', () => {
      auth.chooseLanguage('es');
      http.expectNone('/api/me/language');
      expect(TestBed.inject(I18nService).locale()).toBe('es');

      auth.login('ana@example.com', 'pw').subscribe();
      answerLogin();
      auth.chooseLanguage('ca');

      const request = http.expectOne('/api/me/language');
      expect(request.request.body).toEqual({ language: 'ca' });
      request.flush(ANA);
    });
  });

  describe('staying signed in', () => {
    it('does not ask the server when this browser never had a session', () => {
      auth.restore().subscribe();

      http.expectNone('/api/auth/refresh');
      expect(auth.isAuthenticated()).toBe(false);
    });

    it('picks the session up again after a reload', () => {
      auth.login('ana@example.com', 'pw').subscribe();
      answerLogin();
      const reloaded = TestBed.inject(AuthService);
      reloaded.user.set(null); // what a reload does: memory is gone, the hint and the cookie remain

      reloaded.restore().subscribe();
      http
        .expectOne('/api/auth/refresh')
        .flush({ accessToken: 'again', tokenType: 'Bearer', expiresInSeconds: 1800 });
      http.expectOne('/api/me').flush(ANA);

      expect(reloaded.user()).toEqual(ANA);
      expect(reloaded.accessToken()).toBe('again');
    });

    it('starts signed out, quietly, when the cookie no longer works', () => {
      localStorage.setItem('sala-q.session', '1');
      let finished = false;

      auth.restore().subscribe(() => (finished = true));
      http.expectOne('/api/auth/refresh').flush({}, { status: 401, statusText: 'Unauthorized' });

      expect(finished).toBe(true);
      expect(auth.isAuthenticated()).toBe(false);
      expect(localStorage.getItem('sala-q.session')).toBeNull();
    });

    it('tells the server when signing out, so the cookie stops working', () => {
      auth.login('ana@example.com', 'pw').subscribe();
      answerLogin();

      auth.logout();

      http.expectOne('/api/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
      expect(localStorage.getItem('sala-q.session')).toBeNull();
    });
  });
});
