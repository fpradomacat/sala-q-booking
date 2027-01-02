import { provideI18n } from '../../core/i18n/transloco.provider';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ToastService } from '../../core/toast/toast.service';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { Role } from '../../core/auth/auth.model';
import { AuthService } from '../../core/auth/auth.service';
import { Roster } from '../../core/management/management.model';
import { SessionManagement } from './session-management';

const SESSION = {
  id: 's1',
  activityId: 'a1',
  activityName: 'Vinyasa Yoga',
  instructorId: 'i1',
  startsAt: '2027-01-15T17:30:00Z',
  endsAt: '2027-01-15T18:45:00Z',
  capacity: 2,
  status: 'SCHEDULED',
};

const entry = (n: number, status: 'CONFIRMED' | 'WAITLISTED', email: string | null = null) => ({
  bookingId: `b${n}`,
  clientId: `c${n}`,
  displayName: `Person ${n}`,
  email,
  status,
  position: n,
});

const ROSTER: Roster = {
  sessionId: 's1',
  startsAt: '2027-01-15T17:30:00Z',
  capacity: 2,
  roomMaxCapacity: 8,
  cancelled: false,
  entries: [entry(1, 'CONFIRMED'), entry(2, 'CONFIRMED'), entry(3, 'WAITLISTED')],
};

const PEOPLE = [1, 2, 3, 4].map((n) => ({
  id: `c${n}`,
  email: `p${n}@example.com`,
  displayName: `Person ${n}`,
  phone: null,
  emailVerified: true,
  role: 'CLIENT' as const,
}));

describe('SessionManagement', () => {
  let http: HttpTestingController;

  async function setup(role: Role, roster: Roster = ROSTER) {
    TestBed.configureTestingModule({
      imports: [SessionManagement],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ id: 's1' }) } },
        },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).user.set({
      id: 'i1',
      email: 'me@example.com',
      firstName: 'Me',
      lastName: 'Test',
      displayName: 'Me',
      phone: null,
      emailVerified: true,
      role,
    });
    const fixture = TestBed.createComponent(SessionManagement);
    fixture.detectChanges();
    TestBed.tick();
    http.expectOne('/api/sessions/s1').flush(SESSION);
    http.expectOne('/api/sessions/s1/roster').flush(roster);
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  afterEach(() => http.verify());

  /** Types in the person picker and picks a suggestion (the search is debounced). */
  async function choose(
    fixture: { detectChanges(): void; whenStable(): Promise<unknown> },
    root: HTMLElement,
    name: string,
  ) {
    root.querySelector('#person')!.dispatchEvent(new Event('focus'));
    fixture.detectChanges();
    TestBed.tick();
    await new Promise((resolve) => setTimeout(resolve, 320));
    http.expectOne((r) => r.url === '/api/admin/users').flush(PEOPLE);
    await fixture.whenStable();
    fixture.detectChanges();
    const option = Array.from(root.querySelectorAll('#person-list [role="option"]')).find((o) =>
      o.textContent?.includes(name),
    )!;
    option.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true }));
    fixture.detectChanges();
  }

  const names = (root: HTMLElement, list: string) =>
    Array.from(root.querySelectorAll(`[data-testid="${list}"] li span:first-child`)).map((e) =>
      e.textContent?.trim(),
    );

  async function reloadWith(
    fixture: { detectChanges(): void; whenStable(): Promise<unknown> },
    roster: Roster,
  ) {
    TestBed.tick();
    http.expectOne('/api/sessions/s1/roster').flush(roster);
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('shows the confirmed people and the waiting list in order, with the session', async () => {
    const { root } = await setup('ADMIN');

    expect(root.querySelector('h1')!.textContent).toContain('Vinyasa Yoga');
    expect(root.textContent).toContain('18:30–19:45'); // 17:30Z is 18:30 in Madrid in January
    expect(names(root, 'confirmed')).toEqual(['Person 1', 'Person 2']);
    expect(names(root, 'waiting')).toEqual(['Person 3']);
  });

  it('has a breadcrumb back to the agenda and the calendar', async () => {
    const { root } = await setup('INSTRUCTOR');

    const crumbs = root.querySelector('nav.crumbs')!;
    expect(Array.from(crumbs.querySelectorAll('a')).map((a) => a.getAttribute('href'))).toEqual([
      '/',
      '/agenda',
    ]);
    expect(crumbs.querySelector('[aria-current="page"]')!.textContent).toContain('Vinyasa Yoga');
  });

  it('shows e-mail addresses to administrators and not to instructors', async () => {
    const withEmail = { ...ROSTER, entries: [entry(1, 'CONFIRMED', 'p1@example.com')] };
    const admin = await setup('ADMIN', withEmail);
    expect(admin.root.textContent).toContain('p1@example.com');
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({ providers: [provideI18n()] });

    const instructor = await setup('INSTRUCTOR', { ...ROSTER, entries: [entry(1, 'CONFIRMED')] });
    expect(instructor.root.textContent).not.toContain('@example.com');
  });

  it('offers an instructor adding people in the same list, searching names only', async () => {
    const { fixture, root } = await setup('INSTRUCTOR');

    expect(
      root.querySelector('#roster-title')!.closest('section')!.querySelector('#person'),
    ).not.toBeNull();
    root.querySelector('#person')!.dispatchEvent(new Event('focus'));
    fixture.detectChanges();
    TestBed.tick();
    await new Promise((resolve) => setTimeout(resolve, 320));
    http.expectOne((r) => r.url === '/api/instructor/people').flush([]);
    http.expectNone((r) => r.url === '/api/admin/users');
  });

  it('offers only the people who are not in the session yet', async () => {
    const { fixture, root } = await setup('ADMIN');
    root.querySelector('#person')!.dispatchEvent(new Event('focus'));
    fixture.detectChanges();
    TestBed.tick();
    await new Promise((resolve) => setTimeout(resolve, 320));
    http.expectOne((r) => r.url === '/api/admin/users').flush(PEOPLE);
    await fixture.whenStable();
    fixture.detectChanges();

    const options = Array.from(root.querySelectorAll('#person-list [role="option"]')).map(
      (o) => o.textContent,
    );
    expect(options.some((o) => o?.includes('Person 4'))).toBe(true);
    expect(options.some((o) => o?.includes('Person 1'))).toBe(false);
  });

  it('enrols a person and shows the new roster', async () => {
    const { fixture, root } = await setup('ADMIN');
    await choose(fixture, root, 'Person 4');

    root.querySelector('#person')!.closest('form')!.dispatchEvent(new Event('submit'));
    const request = http.expectOne('/api/sessions/s1/roster');
    expect(request.request.body).toEqual({ clientId: 'c4' });
    request.flush({ id: 'b4' }, { status: 201, statusText: 'Created' });
    await reloadWith(fixture, { ...ROSTER, entries: [...ROSTER.entries, entry(4, 'CONFIRMED')] });

    expect(
      TestBed.inject(ToastService)
        .toasts()
        .map((t) => t.text),
    ).toContain('Persona apuntada.');
    expect(names(root, 'confirmed')).toContain('Person 4');
  });

  it('says so when the room is full', async () => {
    const { fixture, root } = await setup('ADMIN');
    await choose(fixture, root, 'Person 4');

    root.querySelector('#person')!.closest('form')!.dispatchEvent(new Event('submit'));
    http
      .expectOne('/api/sessions/s1/roster')
      .flush({}, { status: 422, statusText: 'Unprocessable' });
    await reloadWith(fixture, ROSTER);

    expect(root.querySelector('[role="alert"]')!.textContent).toContain('La sala és plena');
  });

  it('lets an administrator remove somebody after confirming, and the queue moves up', async () => {
    const { fixture, root } = await setup('ADMIN');
    const remove = root.querySelector<HTMLButtonElement>('button[aria-label="Treu: Person 1"]')!;

    remove.click();
    fixture.detectChanges();
    http.expectNone('/api/bookings/b1');
    Array.from(root.querySelectorAll('button'))
      .find((b) => b.textContent?.includes('Sí, treu-la'))!
      .click();
    http.expectOne('/api/bookings/b1').flush(null, { status: 204, statusText: 'No Content' });
    await reloadWith(fixture, {
      ...ROSTER,
      entries: [entry(2, 'CONFIRMED'), { ...entry(3, 'CONFIRMED') }],
    });

    expect(names(root, 'confirmed')).toEqual(['Person 2', 'Person 3']);
    expect(names(root, 'waiting')).toEqual([]);
  });

  it('offers an instructor removing people, as it does an administrator', async () => {
    const { root } = await setup('INSTRUCTOR');

    expect(root.querySelector('button[aria-label^="Treu"]')).not.toBeNull();
  });

  it('does not send an enrolment without choosing somebody', async () => {
    const { root } = await setup('ADMIN');

    root.querySelector('#person')!.closest('form')!.dispatchEvent(new Event('submit'));

    http.expectNone('/api/sessions/s1/roster');
  });

  it('starts the form with the current capacity and saves a new one', async () => {
    const { fixture, root } = await setup('INSTRUCTOR');
    const input = root.querySelector<HTMLInputElement>('#capacity')!;
    expect(input.value).toBe('2');

    input.value = '4';
    input.dispatchEvent(new Event('input'));
    input.closest('form')!.dispatchEvent(new Event('submit'));
    const request = http.expectOne('/api/sessions/s1/capacity');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ capacity: 4 });
    request.flush(null, { status: 204, statusText: 'No Content' });
    TestBed.tick();
    http.expectOne('/api/sessions/s1').flush({ ...SESSION, capacity: 4 });
    await reloadWith(fixture, { ...ROSTER, capacity: 4 });

    expect(
      TestBed.inject(ToastService)
        .toasts()
        .map((t) => t.text),
    ).toContain('Aforament actualitzat.');
    expect(root.querySelector<HTMLInputElement>('#capacity')!.value).toBe('4');
  });

  it('explains a refused capacity and keeps what the server has', async () => {
    const { fixture, root } = await setup('ADMIN');
    const input = root.querySelector<HTMLInputElement>('#capacity')!;
    input.value = '1';
    input.dispatchEvent(new Event('input'));

    input.closest('form')!.dispatchEvent(new Event('submit'));
    http
      .expectOne('/api/sessions/s1/capacity')
      .flush({}, { status: 422, statusText: 'Unprocessable' });
    fixture.detectChanges();

    expect(root.textContent).toContain('no pot ser inferior a les persones confirmades');
  });

  it('does not allow changes to a cancelled session', async () => {
    const { root } = await setup('ADMIN', { ...ROSTER, cancelled: true });

    expect(root.textContent).toContain('ja no es pot modificar');
    const buttons = Array.from(root.querySelectorAll<HTMLButtonElement>('button[type="submit"]'));
    expect(buttons.length).toBeGreaterThan(0);
    expect(buttons.every((b) => b.disabled)).toBe(true);
  });

  it('tells a person who is not allowed that they cannot see it', async () => {
    TestBed.configureTestingModule({
      imports: [SessionManagement],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ id: 's1' }) } },
        },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).user.set({
      id: 'x',
      email: 'x@x.cc',
      firstName: 'X',
      lastName: 'Test',
      displayName: 'X',
      phone: null,
      emailVerified: true,
      role: 'INSTRUCTOR',
    });
    const fixture = TestBed.createComponent(SessionManagement);
    fixture.detectChanges();
    TestBed.tick();
    http.expectOne('/api/sessions/s1').flush(SESSION);
    http.expectOne('/api/sessions/s1/roster').flush({}, { status: 403, statusText: 'Forbidden' });
    await fixture.whenStable();
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('[role="alert"]')).not.toBeNull();
  });
});
