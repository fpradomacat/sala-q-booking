import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { SessionDto } from '../../core/api/session.model';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { WeekCalendar } from './week-calendar';

const yoga: SessionDto = {
  id: 's1',
  activityId: 'a1',
  activityName: 'Vinyasa Yoga',
  instructorId: 'i1',
  startsAt: '2027-01-11T18:00:00Z', // Monday 19:00 in Madrid
  endsAt: '2027-01-11T19:15:00Z',
  capacity: 6,
  status: 'SCHEDULED',
  activityDescription: 'Slow flow.',
  instructorName: 'Clara Vidal',
  hasInstructions: false,
};

const breathwork: SessionDto = {
  ...yoga,
  id: 's2',
  activityName: 'Breathwork',
  startsAt: '2027-01-13T09:00:00Z', // Wednesday 10:00 in Madrid
  endsAt: '2027-01-13T10:00:00Z',
  status: 'CANCELLED',
};

describe('WeekCalendar', () => {
  let fixture: ComponentFixture<WeekCalendar>;
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    // "Today" is Wednesday 13 January 2027, so the visible week starts on Monday the 11th.
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2027-01-13T12:00:00Z'));

    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(WeekCalendar);
  });

  afterEach(() => {
    // Every render of a week also asks how full the sessions are; these tests are about the rest.
    http
      .match((r) => r.url === '/api/sessions/availability')
      .forEach((request) => request.flush([]));
    http.verify();
    vi.useRealTimers();
  });

  /** Renders and returns the pending request for the visible week. */
  function pendingRequest(): TestRequest {
    fixture.detectChanges();
    TestBed.tick();
    return http.expectOne((r) => r.url === '/api/sessions');
  }

  /** Answers the "how full" request that every render of a week makes, with no bookings yet. */
  function answerAvailability(): void {
    http.match((r) => r.url === '/api/sessions/availability').forEach((r) => r.flush([]));
  }

  async function respondWith(sessions: SessionDto[]): Promise<void> {
    pendingRequest().flush(sessions);
    answerAvailability();
    await fixture.whenStable();
    fixture.detectChanges();
  }

  const text = (): string => (fixture.nativeElement as HTMLElement).textContent ?? '';
  const dayColumns = (): HTMLElement[] =>
    Array.from((fixture.nativeElement as HTMLElement).querySelectorAll<HTMLElement>('.day'));

  it('requests the week that contains today, Monday to the next Monday', () => {
    const request = pendingRequest();

    expect(request.request.params.get('from')).toBe('2027-01-10T23:00:00.000Z');
    expect(request.request.params.get('to')).toBe('2027-01-17T23:00:00.000Z');
    request.flush([]);
  });

  it('shows each session in the column of its day, in the room time zone', async () => {
    await respondWith([yoga, breathwork]);

    const columns = dayColumns();
    expect(columns).toHaveLength(7);
    expect(columns[0].textContent).toContain('Vinyasa Yoga');
    expect(columns[0].textContent).toContain('19:00');
    expect(columns[2].textContent).toContain('Breathwork');
    expect(columns[1].textContent).not.toContain('Vinyasa Yoga');
  });

  it('marks cancelled sessions', async () => {
    await respondWith([breathwork]);

    expect(dayColumns()[2].textContent).toContain('Cancel·lada');
  });

  it('highlights today', async () => {
    await respondWith([]);

    expect(dayColumns()[2].classList).toContain('day--today');
  });

  it('shows an empty state when the week has no sessions', async () => {
    await respondWith([]);

    expect(text()).toContain('Cap sessió programada');
  });

  it('shows an error with a retry that asks again', async () => {
    pendingRequest().flush('boom', { status: 500, statusText: 'Server Error' });
    answerAvailability();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(text()).toContain("No s'han pogut carregar les sessions.");

    const retry = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      '.calendar__message button',
    );
    retry?.click();
    fixture.detectChanges();
    TestBed.tick();

    http.expectOne((r) => r.url === '/api/sessions').flush([]);
  });

  it('loads the following week when going forward', async () => {
    await respondWith([]);

    const next = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      '[aria-label="Setmana següent"]',
    );
    next?.click();
    fixture.detectChanges();
    TestBed.tick();

    const request = http.expectOne((r) => r.url === '/api/sessions');
    expect(request.request.params.get('from')).toBe('2027-01-17T23:00:00.000Z');
    request.flush([]);
  });

  it('switches the text to Spanish', async () => {
    await respondWith([]);

    TestBed.inject(I18nService).setLocale('es');
    fixture.detectChanges();

    expect(text()).toContain('Calendario de sesiones');
  });

  describe('automatic refresh', () => {
    const refresh = () =>
      (fixture.componentInstance as unknown as { refreshQuietly(): void }).refreshQuietly();

    async function load(): Promise<void> {
      fixture.detectChanges();
      TestBed.tick();
      http.expectOne((r) => r.url === '/api/sessions').flush([]);
      http.expectOne((r) => r.url === '/api/sessions/availability').flush([]);
      await fixture.whenStable();
    }

    it('reloads the free spots, without touching the sessions', async () => {
      await load();

      refresh();
      TestBed.tick();

      http.expectOne((r) => r.url === '/api/sessions/availability').flush([]);
      http.expectNone((r) => r.url === '/api/sessions');
    });

    it('does nothing while the tab is in the background', async () => {
      await load();
      const hidden = vi.spyOn(document, 'hidden', 'get').mockReturnValue(true);

      refresh();
      TestBed.tick();

      http.expectNone((r) => r.url === '/api/sessions/availability');
      hidden.mockRestore();
    });
  });

  describe('booking', () => {
    // Friday 15 January, still ahead of "today" (Wednesday the 13th).
    const open: SessionDto = {
      ...yoga,
      id: 's9',
      capacity: 2,
      startsAt: '2027-01-15T18:00:00Z',
      endsAt: '2027-01-15T19:00:00Z',
    };

    function signIn(): void {
      TestBed.inject(AuthService).user.set({
        id: 'u1',
        email: 'ana@example.com',
        firstName: 'Ana',
        lastName: 'Test',
        displayName: 'Ana',
        phone: null,
        emailVerified: true,
        role: 'CLIENT',
      });
    }

    /** Renders the week for a signed-in user whose own bookings are `mine`. */
    async function openCalendar(mine: unknown[] = [], counts: unknown[] = []): Promise<void> {
      signIn();
      fixture.detectChanges();
      TestBed.tick();
      http.expectOne('/api/me/bookings').flush(mine);
      http.expectOne((r) => r.url === '/api/sessions').flush([open]);
      http.expectOne((r) => r.url === '/api/sessions/availability').flush(counts);
      await fixture.whenStable();
      fixture.detectChanges();
    }

    /**
     * After an action the calendar reloads the counts and the bookings. Lets the reload
     * start, answers it with the given data, and waits for the screen to catch up.
     */
    async function settle(mine: unknown[], counts: unknown[] = []): Promise<void> {
      // Answering one request can start the next (book, then reload the list, then reload again).
      for (let round = 0; round < 3; round++) {
        fixture.detectChanges();
        TestBed.tick();
        http.match((r) => r.url === '/api/me/bookings').forEach((r) => r.flush(mine));
        http.match((r) => r.url === '/api/sessions/availability').forEach((r) => r.flush(counts));
      }
      await fixture.whenStable();
      fixture.detectChanges();
    }

    const button = (label: string): HTMLButtonElement | undefined =>
      Array.from(
        (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLButtonElement>('button'),
      ).find((b) => b.textContent?.includes(label));

    it('asks how full the week is, with the same range as the sessions', () => {
      fixture.detectChanges();
      TestBed.tick();
      http.expectOne((r) => r.url === '/api/sessions').flush([]);

      const request = http.expectOne((r) => r.url === '/api/sessions/availability');

      expect(request.request.params.get('from')).toBe('2027-01-10T23:00:00.000Z');
      expect(request.request.params.get('to')).toBe('2027-01-17T23:00:00.000Z');
      request.flush([]);
    });

    it('shows the free spots next to each session', async () => {
      await openCalendar([], [{ sessionId: 's9', confirmed: 1, waiting: 0 }]);

      expect(text()).toContain('Places lliures: 1');
    });

    const booked = {
      id: 'b1',
      sessionId: 's9',
      startsAt: '2027-01-15T18:00:00Z',
      status: 'CONFIRMED',
    };

    it('books a session and then shows it as booked', async () => {
      await openCalendar();

      button('Reserva')!.click();
      http
        .expectOne('/api/sessions/s9/bookings')
        .flush({ id: 'b1', status: 'CONFIRMED' }, { status: 201, statusText: 'Created' });
      await settle([booked], [{ sessionId: 's9', confirmed: 1, waiting: 0 }]);

      expect(text()).toContain('Reserva confirmada');
      expect(text()).toContain('Places lliures: 1');
    });

    it('explains a rejected booking and refreshes what the server says', async () => {
      await openCalendar();

      button('Reserva')!.click();
      http
        .expectOne('/api/sessions/s9/bookings')
        .flush({}, { status: 409, statusText: 'Conflict' });
      await settle([]);

      expect(text()).toContain('Ja tens una reserva en aquesta sessió.');
    });

    it('says it is too late when cancelling after the deadline', async () => {
      await openCalendar([booked]);

      button('Cancel·la la reserva')!.click();
      fixture.detectChanges();
      button('Sí, cancel·la')!.click();
      http.expectOne('/api/bookings/b1').flush({}, { status: 422, statusText: 'Unprocessable' });
      await settle([booked]);

      expect(text()).toContain('massa tard per cancel·lar');
      expect(text()).toContain('Reserva confirmada'); // still booked
    });

    it.each([
      ['the instructor who leads the session', 'INSTRUCTOR', 'i1', true],
      ['another instructor', 'INSTRUCTOR', 'someone-else', false],
      ['a client', 'CLIENT', 'i1', false],
    ] as const)('shows the manage link for %s: %s', async (_who, role, userId, shown) => {
      TestBed.inject(AuthService).user.set({
        id: userId,
        email: 'x@example.com',
        firstName: 'X',
        lastName: 'Test',
        displayName: 'X',
        phone: null,
        emailVerified: true,
        role,
      });
      fixture.detectChanges();
      TestBed.tick();
      http.expectOne((r) => r.url === '/api/me/bookings').flush([]);
      http.expectOne((r) => r.url === '/api/sessions').flush([open]);
      http.expectOne((r) => r.url === '/api/sessions/availability').flush([]);
      await fixture.whenStable();
      fixture.detectChanges();

      const link = (fixture.nativeElement as HTMLElement).querySelector('a[href="/sessions/s9"]');
      expect(link !== null).toBe(shown);
    });

    it('lets an administrator cancel a session and reloads the week afterwards', async () => {
      TestBed.inject(AuthService).user.set({
        id: 'u0',
        email: 'boss@example.com',
        firstName: 'Boss',
        lastName: 'Test',
        displayName: 'Boss',
        phone: null,
        emailVerified: true,
        role: 'ADMIN',
      });
      fixture.detectChanges();
      TestBed.tick();
      http.expectOne((r) => r.url === '/api/me/bookings').flush([]);
      http.expectOne((r) => r.url === '/api/sessions').flush([open]);
      http.expectOne((r) => r.url === '/api/sessions/availability').flush([]);
      await fixture.whenStable();
      fixture.detectChanges();

      button('Cancel·la la sessió')!.click();
      fixture.detectChanges();
      button('Sí, cancel·la la sessió')!.click();
      http
        .expectOne('/api/admin/sessions/s9/cancel')
        .flush(null, { status: 204, statusText: 'No Content' });
      fixture.detectChanges();
      TestBed.tick();

      http.expectOne((r) => r.url === '/api/sessions').flush([{ ...open, status: 'CANCELLED' }]);
      await settle([]);
      expect(text()).toContain('Cancel·lada');
    });

    it('does not offer booking to visitors who are not signed in', async () => {
      await respondWith([open]);

      expect(button('Reserva')).toBeUndefined();
      expect(text()).toContain('Inicia la sessió per reservar');
    });
  });
});
