import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AuthService } from './core/auth/auth.service';
import { I18nService } from './core/i18n/i18n.service';

describe('App', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
  });

  it('shows the brand name', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();

    expect(
      (fixture.nativeElement as HTMLElement).querySelector('.app-header__brand')?.textContent,
    ).toContain('Sala Q');
  });

  it('defaults to Catalan and lets the user switch to Spanish', () => {
    const fixture = TestBed.createComponent(App);
    const i18n = TestBed.inject(I18nService);
    fixture.detectChanges();
    expect(i18n.locale()).toBe('ca');

    const buttons = (fixture.nativeElement as HTMLElement).querySelectorAll('button');
    (buttons[1] as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(i18n.locale()).toBe('es');
    expect(buttons[1].getAttribute('aria-pressed')).toBe('true');
    expect(document.documentElement.lang).toBe('es');
  });

  it('remembers the chosen language', () => {
    TestBed.inject(I18nService).setLocale('es');
    TestBed.tick();

    expect(localStorage.getItem('sala-q.locale')).toBe('es');
  });

  it('goes home through the router when the brand is clicked, so a signed-in person stays signed in', () => {
    const auth = TestBed.inject(AuthService);
    auth.user.set({
      id: 'u1',
      email: 'ana@example.com',
      firstName: 'Ana',
      lastName: 'Test',
      displayName: 'Ana',
      phone: null,
      emailVerified: true,
      role: 'CLIENT',
    });
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const brand = (fixture.nativeElement as HTMLElement).querySelector<HTMLAnchorElement>(
      '.app-header__brand',
    )!;

    const click = new MouseEvent('click', { bubbles: true, cancelable: true, button: 0 });
    brand.dispatchEvent(click);

    // A plain link would reload the page and drop the in-memory token; the router cancels that.
    expect(click.defaultPrevented).toBe(true);
    expect(auth.user()).not.toBeNull();
  });

  describe('signed in', () => {
    const signIn = (role: 'CLIENT' | 'INSTRUCTOR' | 'ADMIN') => {
      TestBed.inject(AuthService).user.set({
        id: 'u1',
        email: 'clara@example.com',
        firstName: 'Clara',
        lastName: 'Puig',
        displayName: 'Clara Puig',
        phone: null,
        emailVerified: true,
        role,
      });
      const fixture = TestBed.createComponent(App);
      fixture.detectChanges();
      const root = fixture.nativeElement as HTMLElement;
      const links = () =>
        [...root.querySelectorAll('.app-header__nav a')].map((a) => a.textContent!.trim());
      return { fixture, root, links };
    };

    it('shows a client the calendar and their bookings, nothing more', () => {
      const { links } = signIn('CLIENT');

      expect(links()).toEqual(['Calendari', 'Reserves']);
    });

    it('shows an instructor short names for their work, not "my this, my that"', () => {
      const { links } = signIn('INSTRUCTOR');

      expect(links()).toEqual(['Calendari', 'Agenda', 'Activitats', 'Propostes']);
    });

    it("keeps the person's own things behind their name: profile, language and sign out", () => {
      const { fixture, root } = signIn('INSTRUCTOR');
      expect(root.querySelector('.usermenu__panel')).toBeNull();

      root.querySelector<HTMLButtonElement>('.usermenu__button')!.click();
      fixture.detectChanges();

      const panel = root.querySelector('.usermenu__panel')!;
      expect(panel.textContent).toContain('clara@example.com');
      expect([...panel.querySelectorAll('a')].map((a) => a.getAttribute('href'))).toEqual([
        '/account',
        '/bookings',
      ]);
      expect(panel.textContent).toContain('Tanca la sessió');
    });

    it('closes the menu with Escape and with a click elsewhere', () => {
      const { fixture, root } = signIn('CLIENT');
      const open = () => {
        root.querySelector<HTMLButtonElement>('.usermenu__button')!.click();
        fixture.detectChanges();
      };

      open();
      document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
      fixture.detectChanges();
      expect(root.querySelector('.usermenu__panel')).toBeNull();

      open();
      document.body.click();
      fixture.detectChanges();
      expect(root.querySelector('.usermenu__panel')).toBeNull();
    });
  });
});
