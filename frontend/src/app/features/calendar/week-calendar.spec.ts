import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { SessionDto } from '../../core/api/session.model';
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
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(WeekCalendar);
  });

  afterEach(() => {
    http.verify();
    vi.useRealTimers();
  });

  /** Renders and returns the pending request for the visible week. */
  function pendingRequest(): TestRequest {
    fixture.detectChanges();
    TestBed.tick();
    return http.expectOne((r) => r.url === '/api/sessions');
  }

  async function respondWith(sessions: SessionDto[]): Promise<void> {
    pendingRequest().flush(sessions);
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
});
