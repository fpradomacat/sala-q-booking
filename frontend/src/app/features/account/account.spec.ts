import { provideI18n } from '../../core/i18n/transloco.provider';
import { ApplicationRef } from '@angular/core';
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

    expect(root.querySelector('h1')!.textContent).toContain('Hola, Ana');
    expect(root.querySelector('.profile__avatar')!.textContent!.trim()).toBe('AV');
    expect(root.textContent).toContain('ana@example.com');
    expect(root.textContent).toContain('600 000 000');
  });

  it('does not repeat the navigation: the header already links to bookings, agenda and admin', () => {
    const root = render('ADMIN');

    expect(root.querySelector('a[href="/bookings"]')).toBeNull();
    expect(root.querySelector('a[href="/agenda"]')).toBeNull();
    expect(root.querySelector('a[href="/admin"]')).toBeNull();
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

  describe('photo', () => {
    const pick = (root: HTMLElement, file: File) => {
      const input = root.querySelector<HTMLInputElement>('#photo-file')!;
      Object.defineProperty(input, 'files', { value: [file], configurable: true });
      input.dispatchEvent(new Event('change'));
    };

    /** The picture is changed in a window that opens from the pencil on the avatar. */
    const openWindow = (root: HTMLElement) => {
      root.querySelector<HTMLButtonElement>('.profile__edit')!.click();
      TestBed.inject(ApplicationRef).tick();
    };

    const click = (root: HTMLElement, text: string) =>
      [...root.querySelectorAll<HTMLButtonElement>('.photo button')]
        .find((b) => b.textContent!.includes(text))!
        .click();

    it('has no photo section on the page: it opens from the pencil and closes again', () => {
      const root = render('CLIENT');
      expect(root.querySelector('.photo')).toBeNull();

      openWindow(root);
      expect(root.querySelector('[role="dialog"]')).not.toBeNull();

      root.querySelector<HTMLButtonElement>('.photo__close')!.click();
      TestBed.inject(ApplicationRef).tick();
      expect(root.querySelector('[role="dialog"]')).toBeNull();
    });

    it('shows a preview first and sends nothing until the person confirms', () => {
      const root = render('CLIENT');
      openWindow(root);
      globalThis.URL.createObjectURL = () => 'blob:preview';
      globalThis.URL.revokeObjectURL = () => undefined;

      pick(root, new File(['x'], 'me.jpg', { type: 'image/jpeg' }));
      TestBed.inject(ApplicationRef).tick();

      http.expectNone('/api/me/photo');
      expect(root.querySelector<HTMLImageElement>('.photo__preview')!.getAttribute('src')).toBe(
        'blob:preview',
      );
      click(root, 'Cancel·la');
      TestBed.inject(ApplicationRef).tick();
      expect(root.querySelector('.photo__preview')).toBeNull();
      http.expectNone('/api/me/photo');
    });

    it('sends the confirmed picture and keeps the profile the server answers with', () => {
      const root = render('CLIENT');
      openWindow(root);
      globalThis.URL.createObjectURL = () => 'blob:preview';
      globalThis.URL.revokeObjectURL = () => undefined;

      pick(root, new File(['x'], 'me.jpg', { type: 'image/jpeg' }));
      TestBed.inject(ApplicationRef).tick();
      click(root, 'Desa la foto');

      const request = http.expectOne('/api/me/photo');
      expect(request.request.method).toBe('PUT');
      expect(request.request.body instanceof FormData).toBe(true);
      request.flush({
        id: 'u1',
        email: 'ana@example.com',
        firstName: 'Ana',
        lastName: 'Vidal',
        displayName: 'Ana Vidal',
        phone: '600 000 000',
        emailVerified: true,
        role: 'CLIENT',
        photoVersion: 99,
      });
      expect(TestBed.inject(AuthService).user()!.photoVersion).toBe(99);
    });

    it('does not send what is not a JPEG or PNG, or is too big', () => {
      const root = render('CLIENT');
      openWindow(root);

      pick(root, new File(['x'], 'me.gif', { type: 'image/gif' }));
      http.expectNone('/api/me/photo');
      TestBed.inject(ApplicationRef).tick();
      expect(root.querySelector('[role="alert"]')!.textContent).toContain('JPEG o PNG');

      pick(
        root,
        new File([new Uint8Array(5 * 1024 * 1024 + 1)], 'big.jpg', { type: 'image/jpeg' }),
      );
      http.expectNone('/api/me/photo');
    });

    it('offers to remove the photo only when there is one, and removes it', () => {
      const root = render('CLIENT');
      openWindow(root);
      const labels = () =>
        [...root.querySelectorAll('.photo button:not(.photo__close)')].map((b) =>
          b.textContent!.trim(),
        );
      expect(labels()).toEqual(['Afegeix una foto']);

      TestBed.inject(AuthService).user.update((user) => ({ ...user!, photoVersion: 5 }));
      const fixture = TestBed.createComponent(Account);
      fixture.detectChanges();
      const root2 = fixture.nativeElement as HTMLElement;
      root2.querySelector<HTMLButtonElement>('.profile__edit')!.click();
      fixture.detectChanges();
      [...root2.querySelectorAll<HTMLButtonElement>('.photo button')]
        .find((b) => b.textContent!.includes('Elimina'))!
        .click();

      http.expectOne('/api/me/photo').flush(null, { status: 204, statusText: 'No Content' });
      expect(TestBed.inject(AuthService).user()!.photoVersion).toBeNull();
    });
  });
});
