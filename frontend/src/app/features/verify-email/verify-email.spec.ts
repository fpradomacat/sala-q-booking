import { provideI18n } from '../../core/i18n/transloco.provider';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { VerifyEmail } from './verify-email';

const ANA = {
  id: 'u1',
  email: 'ana@example.com',
  firstName: 'Ana',
  lastName: 'Test',
  displayName: 'Ana',
  phone: null,
  role: 'CLIENT' as const,
  emailVerified: false,
};

describe('VerifyEmail', () => {
  let http: HttpTestingController;

  function setup(token: string | null, signedIn = false) {
    TestBed.configureTestingModule({
      imports: [VerifyEmail],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { queryParamMap: convertToParamMap(token ? { token } : {}) } },
        },
      ],
    });
    TestBed.inject(I18nService).setLocale('ca');
    if (signedIn) {
      TestBed.inject(AuthService).user.set(ANA);
    }
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(VerifyEmail);
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  afterEach(() => http.verify());

  it('sends the token from the link and confirms', () => {
    const { fixture, root } = setup('abc');
    expect(root.textContent).toContain('Confirmant');

    const request = http.expectOne('/api/auth/verify-email');
    expect(request.request.body).toEqual({ token: 'abc' });
    request.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(root.textContent).toContain('Correu confirmat');
  });

  it('refreshes the profile of a signed-in person so the banner disappears', () => {
    const { fixture } = setup('abc', true);
    http.expectOne('/api/auth/verify-email').flush(null, { status: 204, statusText: 'No Content' });
    http.expectOne('/api/me').flush({ ...ANA, emailVerified: true });
    fixture.detectChanges();

    expect(TestBed.inject(AuthService).user()?.emailVerified).toBe(true);
  });

  it('says the link is no good when the server refuses it or there is none', () => {
    const { fixture, root } = setup('old');
    http.expectOne('/api/auth/verify-email').flush({}, { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();
    expect(root.textContent).toContain('no és vàlid');

    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideI18n()] });
    const missing = setup(null);
    http.expectNone('/api/auth/verify-email');
    expect(missing.root.textContent).toContain('no és vàlid');
  });
});
