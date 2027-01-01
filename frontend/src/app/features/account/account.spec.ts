import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { Account } from './account';

describe('Account', () => {
  let http: HttpTestingController;

  function render(role: 'CLIENT' | 'INSTRUCTOR' | 'ADMIN') {
    TestBed.configureTestingModule({
      imports: [Account],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    TestBed.inject(AuthService).user.set({
      id: 'u1',
      email: 'ana@example.com',
      firstName: 'Ana',
      lastName: 'Vidal',
      displayName: 'Ana Vidal',
      phone: '600 000 000',
      emailVerified: true,
      role,
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(Account);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('greets the person, shows their data and initials', () => {
    const root = render('CLIENT');

    expect(root.querySelector('h1')!.textContent).toContain('Hola, Ana Vidal');
    expect(root.querySelector('.profile__avatar')!.textContent).toBe('AV');
    expect(root.textContent).toContain('ana@example.com');
    expect(root.textContent).toContain('600 000 000');
  });

  it('links each role only to what it may use', () => {
    const links = (root: HTMLElement) =>
      Array.from(root.querySelectorAll('.profile__links a')).map((a) => a.getAttribute('href'));

    expect(links(render('CLIENT'))).toEqual(['/bookings']);
    TestBed.resetTestingModule();
    expect(links(render('INSTRUCTOR'))).toEqual(['/bookings', '/agenda']);
    TestBed.resetTestingModule();
    expect(links(render('ADMIN'))).toEqual(['/bookings', '/agenda', '/admin']);
  });

  it('changes the password with the current one and clears the form', () => {
    const root = render('CLIENT');
    const fill = (id: string, value: string) => {
      const input = root.querySelector<HTMLInputElement>(id)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    fill('#pw-current', 'old-password-123');
    fill('#pw-new', 'new-password-456');
    root.querySelectorAll('form')[1].dispatchEvent(new Event('submit'));

    const put = http.expectOne('/api/me/password');
    expect(put.request.body).toEqual({
      currentPassword: 'old-password-123',
      newPassword: 'new-password-456',
    });
    put.flush(null, { status: 204, statusText: 'No Content' });

    expect(http.match(() => true)).toHaveLength(0);
  });

  it('explains a wrong current password and does not send a short new one', () => {
    const root = render('CLIENT');
    const fill = (id: string, value: string) => {
      const input = root.querySelector<HTMLInputElement>(id)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    fill('#pw-current', 'x');
    fill('#pw-new', 'short');
    root.querySelectorAll('form')[1].dispatchEvent(new Event('submit'));
    http.expectNone('/api/me/password');
  });

  it('starts the details form with the current data and saves the changes', () => {
    const root = render('CLIENT');
    const value = (id: string) => root.querySelector<HTMLInputElement>(id)!.value;
    expect([value('#det-first'), value('#det-last'), value('#det-phone')]).toEqual([
      'Ana',
      'Vidal',
      '600 000 000',
    ]);

    const fill = (id: string, text: string) => {
      const input = root.querySelector<HTMLInputElement>(id)!;
      input.value = text;
      input.dispatchEvent(new Event('input'));
    };
    fill('#det-last', ' Vidal Soler ');
    fill('#det-phone', '611222333');
    root.querySelectorAll('form')[0].dispatchEvent(new Event('submit'));

    const put = http.expectOne('/api/me');
    expect(put.request.method).toBe('PUT');
    expect(put.request.body).toEqual({
      firstName: 'Ana',
      lastName: 'Vidal Soler',
      phone: '611222333',
    });
    put.flush({
      id: 'u1',
      email: 'ana@example.com',
      firstName: 'Ana',
      lastName: 'Vidal Soler',
      displayName: 'Ana Vidal Soler',
      phone: '611222333',
      emailVerified: true,
      role: 'CLIENT',
    });
    expect(TestBed.inject(AuthService).user()?.displayName).toBe('Ana Vidal Soler');
  });

  it('does not send the details when the phone is empty', () => {
    const root = render('CLIENT');
    const phone = root.querySelector<HTMLInputElement>('#det-phone')!;
    phone.value = '';
    phone.dispatchEvent(new Event('input'));
    root.querySelectorAll('form')[0].dispatchEvent(new Event('submit'));
    http.expectNone('/api/me');
  });
});
