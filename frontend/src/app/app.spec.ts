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
});
