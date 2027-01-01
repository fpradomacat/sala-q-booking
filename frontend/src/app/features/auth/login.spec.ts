import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { I18nService } from '../../core/i18n/i18n.service';
import { Login } from './login';

describe('Login', () => {
  let http: HttpTestingController;
  let router: Router;

  function setup(url = '/login') {
    localStorage.clear();
    TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement, navigate, url };
  }

  function fill(root: HTMLElement, email: string, password: string): void {
    const set = (selector: string, value: string) => {
      const input = root.querySelector<HTMLInputElement>(selector)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    set('#login-email', email);
    set('#login-password', password);
  }

  afterEach(() => http.verify());

  it('does not call the server while the form is incomplete, and says what is missing', () => {
    const { fixture, root } = setup();

    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(root.textContent).toContain('Aquest camp és obligatori.');
    expect(root.querySelector('#login-email')!.getAttribute('aria-invalid')).toBe('true');
    http.expectNone('/api/auth/login');
  });

  it('rejects a malformed e-mail before sending', () => {
    const { fixture, root } = setup();
    fill(root, 'not-an-email', 'whatever');

    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(root.textContent).toContain('Introdueix un correu electrònic vàlid.');
    http.expectNone('/api/auth/login');
  });

  it('signs in and goes to the home page', () => {
    const { fixture, root, navigate } = setup();
    fill(root, 'ana@example.com', 'a-long-enough-pw');

    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    http
      .expectOne('/api/auth/login')
      .flush({ accessToken: 't', tokenType: 'Bearer', expiresInSeconds: 1800 });
    http.expectOne('/api/me').flush({
      id: 'u',
      email: 'ana@example.com',
      firstName: 'Ana',
      lastName: 'Test',
      displayName: 'Ana',
      phone: null,
      emailVerified: true,
      role: 'CLIENT',
    });
    fixture.detectChanges();

    expect(navigate).toHaveBeenCalledWith('/');
  });

  it('shows a clear message for wrong credentials and lets the user try again', () => {
    const { fixture, root, navigate } = setup();
    fill(root, 'ana@example.com', 'wrong-password');

    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/auth/login').flush({}, { status: 401, statusText: 'Unauthorized' });
    fixture.detectChanges();

    expect(root.querySelector('[role="alert"]')!.textContent).toContain(
      'Correu o contrasenya incorrectes.',
    );
    expect(root.querySelector<HTMLButtonElement>('button[type="submit"]')!.disabled).toBe(false);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('shows a generic message when the server fails', () => {
    const { fixture, root } = setup();
    fill(root, 'ana@example.com', 'a-long-enough-pw');

    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    http.expectOne('/api/auth/login').flush({}, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(root.querySelector('[role="alert"]')!.textContent).toContain('Alguna cosa ha fallat');
  });

  it('speaks Spanish when the language is Spanish', () => {
    const { fixture, root } = setup();
    TestBed.inject(I18nService).setLocale('es');
    fixture.detectChanges();

    expect(root.querySelector('h1')!.textContent).toContain('Inicia sesión');
  });
});
