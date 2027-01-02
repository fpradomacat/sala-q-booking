import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { I18nService } from '../i18n/i18n.service';
import { ToastService } from '../toast/toast.service';
import { AuthService } from '../auth/auth.service';
import { BookingService } from './booking.service';
import { MyBooking } from './booking.model';

const confirmed: MyBooking = {
  id: 'b1',
  sessionId: 's1',
  startsAt: '2027-01-11T18:00:00Z',
  activityName: 'Yoga',
  waitlistPosition: null,
  status: 'CONFIRMED',
};
const cancelled: MyBooking = {
  id: 'b0',
  sessionId: 's2',
  startsAt: '2027-01-12T18:00:00Z',
  activityName: 'Yoga',
  waitlistPosition: null,
  status: 'CANCELLED',
};

describe('BookingService', () => {
  let service: BookingService;
  let http: HttpTestingController;
  let auth: AuthService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
    service = TestBed.inject(BookingService);
  });

  afterEach(() => http.verify());

  function signIn(): void {
    auth.user.set({
      id: 'u',
      email: 'a@b.cc',
      firstName: 'A',
      lastName: 'Test',
      displayName: 'A',
      phone: null,
      role: 'CLIENT',
      emailVerified: true,
    });
    TestBed.tick();
  }

  it('asks for nothing while signed out', () => {
    TestBed.tick();

    http.expectNone('/api/me/bookings');
    expect(service.mine().size).toBe(0);
  });

  it('loads the bookings when someone signs in, keeping only the active ones by session', () => {
    signIn();

    http.expectOne('/api/me/bookings').flush([confirmed, cancelled]);

    expect([...service.mine().keys()]).toEqual(['s1']);
    expect(service.mine().get('s1')?.id).toBe('b1');
  });

  it('forgets everything when the user signs out', () => {
    signIn();
    http.expectOne('/api/me/bookings').flush([confirmed]);

    auth.logout();
    TestBed.tick();

    expect(service.mine().size).toBe(0);
  });

  it('books and then reloads the list', () => {
    signIn();
    http.expectOne('/api/me/bookings').flush([]);
    let done = false;

    service.book('s1').subscribe(() => (done = true));
    http
      .expectOne('/api/sessions/s1/bookings')
      .flush({ id: 'b1', status: 'CONFIRMED' }, { status: 201, statusText: 'Created' });
    http.expectOne('/api/me/bookings').flush([confirmed]);

    expect(done).toBe(true);
    expect(service.mine().get('s1')?.status).toBe('CONFIRMED');
  });

  it('cancels and then reloads the list', () => {
    signIn();
    http.expectOne('/api/me/bookings').flush([confirmed]);

    service.cancel('b1').subscribe();
    http.expectOne('/api/bookings/b1').flush(null, { status: 204, statusText: 'No Content' });
    http.expectOne('/api/me/bookings').flush([{ ...confirmed, status: 'CANCELLED' }]);

    expect(service.mine().size).toBe(0);
  });

  it('keeps the old list when booking fails', () => {
    signIn();
    http.expectOne('/api/me/bookings').flush([]);
    let status = 0;

    service.book('s1').subscribe({ error: (e: { status: number }) => (status = e.status) });
    http.expectOne('/api/sessions/s1/bookings').flush({}, { status: 409, statusText: 'Conflict' });

    expect(status).toBe(409);
    http.expectNone('/api/me/bookings');
  });

  describe('says what happened', () => {
    const texts = () =>
      TestBed.inject(ToastService)
        .toasts()
        .map((t) => t.text);

    beforeEach(() => TestBed.inject(I18nService).setLocale('ca'));

    it('when a place is booked, and when the person joins the waiting list instead', () => {
      signIn();
      http.expectOne('/api/me/bookings').flush([]);

      service.book('s1').subscribe();
      http.expectOne('/api/sessions/s1/bookings').flush({ id: 'b1', status: 'CONFIRMED' });
      http.expectOne('/api/me/bookings').flush([]);
      service.book('s2').subscribe();
      http.expectOne('/api/sessions/s2/bookings').flush({ id: 'b2', status: 'WAITLISTED' });
      http.expectOne('/api/me/bookings').flush([]);

      expect(texts()).toEqual(['Reserva feta.', 'Estàs a la llista d’espera.']);
    });

    it('when a booking is cancelled, and says nothing when booking fails', () => {
      signIn();
      http.expectOne('/api/me/bookings').flush([confirmed]);

      service.book('s9').subscribe({ error: () => undefined });
      http.expectOne('/api/sessions/s9/bookings').flush({}, { status: 409, statusText: 'x' });
      expect(texts()).toEqual([]);

      service.cancel('b1').subscribe();
      http.expectOne('/api/bookings/b1').flush(null, { status: 204, statusText: 'x' });
      http.expectOne('/api/me/bookings').flush([]);
      expect(texts()).toEqual(['Reserva cancel·lada.']);
    });
  });
});
