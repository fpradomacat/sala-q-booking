import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { MyBookings } from './my-bookings';

const booking = (id: string, over: Record<string, unknown> = {}) => ({
  id,
  sessionId: `s-${id}`,
  startsAt: '2099-01-15T17:30:00Z',
  status: 'CONFIRMED',
  activityName: 'Vinyasa Yoga',
  waitlistPosition: null,
  ...over,
});

describe('MyBookings', () => {
  let http: HttpTestingController;

  async function setup(bookings: unknown[]) {
    TestBed.configureTestingModule({
      imports: [MyBookings],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(I18nService).setLocale('ca'); // the texts asserted below are Catalan, whatever the browser says
    TestBed.inject(AuthService).user.set({
      id: 'u1',
      email: 'a@b.cc',
      firstName: 'A',
      lastName: 'Test',
      displayName: 'A',
      phone: null,
      emailVerified: true,
      role: 'CLIENT',
    });
    const fixture = TestBed.createComponent(MyBookings);
    fixture.detectChanges();
    TestBed.tick();
    // BookingService (shared state) and this page both load the list.
    http.match('/api/me/bookings').forEach((r) => r.flush(bookings));
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  afterEach(() => http.verify());

  it('lists upcoming bookings with the place in the queue, and history apart', async () => {
    const { root } = await setup([
      booking('b2', {
        startsAt: '2099-02-01T10:00:00Z',
        status: 'WAITLISTED',
        waitlistPosition: 2,
      }),
      booking('b1'),
      booking('b3', { startsAt: '2020-01-01T10:00:00Z' }),
      booking('b4', { status: 'CANCELLED_BY_STUDIO', startsAt: '2099-03-01T10:00:00Z' }),
    ]);

    const upcoming = root.querySelector('[aria-labelledby="upcoming-title"]')!;
    expect(upcoming.querySelectorAll('li.card')).toHaveLength(2);
    expect(upcoming.textContent).toContain('Llista d’espera: ets el número 2'.replace('’', "'"));
    const history = root.querySelector('[aria-labelledby="past-title"]')!;
    expect(history.textContent).toContain('Cancel·lada pel centre');
    expect(history.querySelectorAll('li.card')).toHaveLength(2);
  });

  it('shows an invitation to the calendar when nothing is coming up', async () => {
    const { root } = await setup([]);

    expect(root.textContent).toContain('No tens cap reserva pròxima.');
    expect(root.querySelector('a[href="/"]')).not.toBeNull();
  });

  it('cancels after confirming and reloads the list', async () => {
    const { fixture, root } = await setup([booking('b1')]);
    const named = (label: string) =>
      Array.from(root.querySelectorAll('button')).find((b) => b.textContent?.includes(label))!;

    named('Cancel·la la reserva').click();
    fixture.detectChanges();
    http.expectNone('/api/bookings/b1');
    named('Sí, cancel·la').click();
    http.expectOne('/api/bookings/b1').flush(null, { status: 204, statusText: 'No Content' });
    // Cancelling reloads the shared list and then this page's: answer whatever is asked.
    for (let round = 0; round < 3; round++) {
      TestBed.tick();
      http
        .match('/api/me/bookings')
        .forEach((r) => r.flush([booking('b1', { status: 'CANCELLED' })]));
      await Promise.resolve();
    }
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.querySelector('[aria-labelledby="upcoming-title"] li.card')).toBeNull();
    expect(root.querySelector('[aria-labelledby="past-title"]')!.textContent).toContain(
      'Cancel·lada',
    );
  });

  it('explains when it is too late to cancel', async () => {
    const { fixture, root } = await setup([booking('b1')]);
    const named = (label: string) =>
      Array.from(root.querySelectorAll('button')).find((b) => b.textContent?.includes(label))!;

    named('Cancel·la la reserva').click();
    fixture.detectChanges();
    named('Sí, cancel·la').click();
    http.expectOne('/api/bookings/b1').flush({}, { status: 422, statusText: 'Unprocessable' });
    TestBed.tick();
    http.match('/api/me/bookings').forEach((r) => r.flush([booking('b1')])); // reloads what the server has
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.querySelector('[role="alert"]')!.textContent).toContain('massa tard');
  });
});
