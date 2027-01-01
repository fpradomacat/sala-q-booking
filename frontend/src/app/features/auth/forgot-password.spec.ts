import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { I18nService } from '../../core/i18n/i18n.service';
import { ForgotPassword } from './forgot-password';

describe('ForgotPassword', () => {
  function setup() {
    TestBed.configureTestingModule({
      imports: [ForgotPassword],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ForgotPassword);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const submit = () => {
      root.querySelector('form')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    };
    const type = (value: string) => {
      const input = root.querySelector<HTMLInputElement>('#forgot-email')!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    return { http, root, submit, type, fixture };
  }

  it('does not send an invalid e-mail', () => {
    const { http, submit, type } = setup();
    type('not-an-email');
    submit();
    http.expectNone('/api/auth/forgot-password');
  });

  it('asks for the link and shows the same neutral message', () => {
    const { http, root, submit, type, fixture } = setup();
    type('ana@example.com');
    submit();

    const request = http.expectOne('/api/auth/forgot-password');
    expect(request.request.body).toEqual({ email: 'ana@example.com' });
    request.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(root.querySelector('form')).toBeNull();
    expect(root.querySelector('[role="status"]')).not.toBeNull();
  });

  it('explains when too many requests were made', () => {
    const { http, root, submit, type, fixture } = setup();
    type('ana@example.com');
    submit();
    http
      .expectOne('/api/auth/forgot-password')
      .flush(null, { status: 429, statusText: 'Too Many Requests' });
    fixture.detectChanges();
    expect(root.querySelector('[role="alert"]')).not.toBeNull();
  });
});
