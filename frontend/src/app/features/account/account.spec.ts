import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { Account } from './account';

describe('Account', () => {
  function render(role: 'CLIENT' | 'INSTRUCTOR' | 'ADMIN') {
    TestBed.configureTestingModule({
      imports: [Account],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    TestBed.inject(AuthService).user.set({
      id: 'u1',
      email: 'ana@example.com',
      displayName: 'Ana Vidal',
      phone: '600 000 000',
      emailVerified: true,
      role,
    });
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
});
