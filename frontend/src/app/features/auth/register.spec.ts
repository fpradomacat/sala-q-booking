import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Register } from './register';

describe('Register', () => {
  let http: HttpTestingController;

  function setup() {
    localStorage.clear();
    TestBed.configureTestingModule({
      imports: [Register],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(Register);
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement, navigate };
  }

  function fill(
    root: HTMLElement,
    values: {
      first?: string;
      last?: string;
      email?: string;
      phone?: string;
      password?: string;
      consent?: boolean;
    },
  ): void {
    const type = (selector: string, value: string) => {
      const input = root.querySelector<HTMLInputElement>(selector)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    type('#reg-first', values.first ?? 'Ana');
    type('#reg-last', values.last ?? 'García');
    type('#reg-email', values.email ?? 'ana@example.com');
    type('#reg-phone', values.phone ?? '600123123');
    type('#reg-password', values.password ?? 'a-long-enough-pw');
    const consent = root.querySelector<HTMLInputElement>('#reg-consent')!;
    consent.checked = values.consent ?? true;
    consent.dispatchEvent(new Event('change'));
  }

  const submit = (root: HTMLElement) =>
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

  afterEach(() => http.verify());

  it('requires the privacy policy to be accepted', () => {
    const { fixture, root } = setup();
    fill(root, { consent: false });

    submit(root);
    fixture.detectChanges();

    expect(root.textContent).toContain('Has d’acceptar la política de privacitat');
    http.expectNone('/api/auth/register');
  });

  it('asks for a password of at least ten characters before sending', () => {
    const { fixture, root } = setup();
    fill(root, { password: 'short' });

    submit(root);
    fixture.detectChanges();

    expect(root.textContent).toContain('almenys 10 caràcters');
    http.expectNone('/api/auth/register');
  });

  it('does not send the form without a last name', () => {
    const { root } = setup();
    fill(root, { last: '' });
    submit(root);
    http.expectNone('/api/auth/register');
  });

  it('registers, signs in and goes home', () => {
    const { root, navigate } = setup();
    fill(root, {});

    submit(root);
    const request = http.expectOne('/api/auth/register');
    expect(request.request.body).toEqual({
      language: 'ca',
      email: 'ana@example.com',
      firstName: 'Ana',
      lastName: 'García',
      phone: '600123123',
      password: 'a-long-enough-pw',
      acceptsPrivacyPolicy: true,
    });
    request.flush({ id: 'u1' }, { status: 201, statusText: 'Created' });
    http
      .expectOne('/api/auth/login')
      .flush({ accessToken: 't', tokenType: 'Bearer', expiresInSeconds: 1800 });
    http.expectOne('/api/me').flush({
      id: 'u1',
      email: 'ana@example.com',
      firstName: 'Ana',
      lastName: 'García',
      displayName: 'Ana García',
      phone: '600123123',
      emailVerified: true,
      role: 'CLIENT',
    });

    expect(navigate).toHaveBeenCalledWith('/');
  });

  it('does not send the form without a phone', () => {
    const { root } = setup();
    fill(root, { phone: '   ' });
    submit(root);
    http.expectNone('/api/auth/register');
  });

  it('sends the phone trimmed', () => {
    const { root } = setup();
    fill(root, { phone: ' 600123123 ' });

    submit(root);

    expect(http.expectOne('/api/auth/register').request.body.phone).toBe('600123123');
  });

  it('tells the user when the e-mail is already registered', () => {
    const { fixture, root, navigate } = setup();
    fill(root, {});

    submit(root);
    http.expectOne('/api/auth/register').flush({}, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();

    expect(root.querySelector('[role="alert"]')!.textContent).toContain(
      'Aquest correu ja està registrat.',
    );
    expect(navigate).not.toHaveBeenCalled();
  });
});
