import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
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
});
