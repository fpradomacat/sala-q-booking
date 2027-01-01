import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let client: HttpClient;
  let http: HttpTestingController;
  let auth: AuthService;
  let router: Router;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'account', children: [] },
          { path: 'login', children: [] },
        ]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
    router = TestBed.inject(Router);
  });

  afterEach(() => http.verify());

  function signInWithToken(): void {
    auth.login('a@b.cc', 'pw').subscribe();
    http
      .expectOne('/api/auth/login')
      .flush({ accessToken: 'secret-token', tokenType: 'Bearer', expiresInSeconds: 1800 });
    http.expectOne('/api/me').flush({
      id: 'u',
      email: 'a@b.cc',
      firstName: 'A',
      lastName: 'Test',
      displayName: 'A',
      phone: null,
      role: 'CLIENT',
      emailVerified: true,
    });
  }

  it('sends no credentials when signed out', () => {
    client.get('/api/sessions').subscribe();

    expect(http.expectOne('/api/sessions').request.headers.has('Authorization')).toBe(false);
  });

  it('sends the token to our own API', () => {
    signInWithToken();

    client.get('/api/me/bookings').subscribe();

    expect(http.expectOne('/api/me/bookings').request.headers.get('Authorization')).toBe(
      'Bearer secret-token',
    );
  });

  it('never sends the token to another host', () => {
    signInWithToken();

    client.get('https://other.example/api/x').subscribe();

    expect(http.expectOne('https://other.example/api/x').request.headers.has('Authorization')).toBe(
      false,
    );
  });

  it('signs out and goes to the login page when the token has expired', async () => {
    signInWithToken();
    await router.navigateByUrl('/account');
    let status = 0;

    client
      .get('/api/me/bookings')
      .subscribe({ error: (e: { status: number }) => (status = e.status) });
    http.expectOne('/api/me/bookings').flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(status).toBe(401);
    expect(auth.isAuthenticated()).toBe(false);
    await vi.waitFor(() => expect(router.url).toBe('/login?returnUrl=%2Faccount'));
  });

  it('does not treat a failed login as an expired session', () => {
    client.post('/api/auth/login', {}).subscribe({ error: () => undefined });
    http.expectOne('/api/auth/login').flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(router.url).toBe('/');
  });
});
