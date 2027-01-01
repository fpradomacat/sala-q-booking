import { provideI18n } from '../../core/i18n/transloco.provider';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { VerifyBanner } from './verify-banner';

describe('VerifyBanner', () => {
  let http: HttpTestingController;

  function setup(emailVerified: boolean | null) {
    TestBed.configureTestingModule({
      imports: [VerifyBanner],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    if (emailVerified !== null) {
      TestBed.inject(AuthService).user.set({
        id: 'u1',
        email: 'ana@example.com',
        firstName: 'Ana',
        lastName: 'Test',
        displayName: 'Ana',
        phone: null,
        role: 'CLIENT',
        emailVerified,
      });
    }
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(VerifyBanner);
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  afterEach(() => http.verify());

  it('shows nothing to a visitor or to a verified person', () => {
    expect(setup(null).root.textContent?.trim()).toBe('');
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideI18n()] });
    expect(setup(true).root.textContent?.trim()).toBe('');
  });

  it('reminds an unverified person and resends the link', () => {
    const { fixture, root } = setup(false);
    expect(root.textContent).toContain('Confirma el teu correu');

    root.querySelector('button')!.click();
    http
      .expectOne('/api/auth/resend-verification')
      .flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(root.textContent).toContain('Enllaç enviat');
  });

  it('asks to wait when the server says it was just sent', () => {
    const { fixture, root } = setup(false);

    root.querySelector('button')!.click();
    http
      .expectOne('/api/auth/resend-verification')
      .flush({}, { status: 429, statusText: 'Too Many' });
    fixture.detectChanges();

    expect(root.textContent).toContain('Espera un minut');
  });
});
