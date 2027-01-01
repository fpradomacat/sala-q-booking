import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { I18nService } from '../../core/i18n/i18n.service';
import { ResetPassword } from './reset-password';

describe('ResetPassword', () => {
  function setup(token: string | null) {
    TestBed.configureTestingModule({
      imports: [ResetPassword],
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
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ResetPassword);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const submitWith = (password: string) => {
      const input = root.querySelector<HTMLInputElement>('#reset-password')!;
      input.value = password;
      input.dispatchEvent(new Event('input'));
      root.querySelector('form')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    };
    return { http, root, submitWith, fixture };
  }

  it('sends the token with the new password and confirms', () => {
    const { http, root, submitWith, fixture } = setup('abc');
    submitWith('a-brand-new-password');

    const request = http.expectOne('/api/auth/reset-password');
    expect(request.request.body).toEqual({ token: 'abc', newPassword: 'a-brand-new-password' });
    request.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(root.querySelector('form')).toBeNull();
    expect(root.querySelector('[role="status"]')).not.toBeNull();
  });

  it('does not send a short password', () => {
    const { http, submitWith } = setup('abc');
    submitWith('short');
    http.expectNone('/api/auth/reset-password');
  });

  it('offers a new link when the link is no longer valid', () => {
    const { http, root, submitWith, fixture } = setup('abc');
    submitWith('a-brand-new-password');
    http
      .expectOne('/api/auth/reset-password')
      .flush(null, { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();

    expect(root.querySelector('[role="alert"] a')?.getAttribute('href')).toBe('/forgot-password');
  });

  it('shows the failure straight away when the link has no token', () => {
    const { root } = setup(null);
    expect(root.querySelector('[role="alert"]')).not.toBeNull();
    expect(root.querySelector('form')).toBeNull();
  });
});
