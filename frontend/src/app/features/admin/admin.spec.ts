import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { Admin } from './admin';

const ROOM = { id: 'r1', name: 'Sala Q', maxCapacity: 8 };
const ACTIVITY = {
  id: 'a1',
  name: 'Vinyasa Yoga',
  description: '',
  defaultCapacity: 6,
  durationMinutes: 75,
};
const ADMIN_USER = {
  id: 'u0',
  email: 'boss@example.com',
  displayName: 'Boss',
  phone: null,
  role: 'ADMIN' as const,
};
const INSTRUCTOR = {
  id: 'u1',
  email: 'ins@example.com',
  displayName: 'Iris',
  phone: null,
  role: 'INSTRUCTOR' as const,
};
const CLIENT = {
  id: 'u2',
  email: 'cli@example.com',
  displayName: 'Carla',
  phone: null,
  role: 'CLIENT' as const,
};

describe('Admin page', () => {
  let http: HttpTestingController;

  async function setup() {
    localStorage.clear();
    TestBed.configureTestingModule({
      imports: [Admin],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(AuthService).user.set(ADMIN_USER);
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(Admin);
    fixture.detectChanges();
    TestBed.tick();
    http.expectOne('/api/admin/activities').flush([ACTIVITY]);
    http.expectOne('/api/admin/rooms').flush([ROOM]);
    http.expectOne((r) => r.url === '/api/admin/users').flush([ADMIN_USER, INSTRUCTOR, CLIENT]);
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  afterEach(() => http.verify());

  const field = (root: HTMLElement, id: string) =>
    root.querySelector<HTMLInputElement | HTMLSelectElement | HTMLTextAreaElement>(id)!;

  function type(root: HTMLElement, id: string, value: string): void {
    const element = field(root, id);
    element.value = value;
    element.dispatchEvent(new Event(element instanceof HTMLSelectElement ? 'change' : 'input'));
  }

  const submit = (root: HTMLElement, panel: string) =>
    root.querySelector(`${panel} form`)!.dispatchEvent(new Event('submit'));

  it('lists the activities, and the people with their roles', async () => {
    const { root } = await setup();

    expect(root.textContent).toContain('Vinyasa Yoga');
    expect(root.textContent).toContain('75 min');
    expect(root.textContent).toContain('Carla');
    expect(root.textContent).toContain('cli@example.com');
  });

  // --- activities ---------------------------------------------------------------

  it('creates an activity and shows it', async () => {
    const { fixture, root } = await setup();
    type(root, '#act-name', 'Breathwork');
    type(root, '#act-description', 'Guided');
    type(root, '#act-capacity', '8');
    type(root, '#act-duration', '90');

    submit(root, 'app-activities-panel');
    const request = http.expectOne('/api/admin/activities');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      name: 'Breathwork',
      description: 'Guided',
      defaultCapacity: 8,
      durationMinutes: 90,
    });
    request.flush({ id: 'a2' }, { status: 201, statusText: 'Created' });
    TestBed.tick();
    http
      .expectOne('/api/admin/activities')
      .flush([ACTIVITY, { ...ACTIVITY, id: 'a2', name: 'Breathwork' }]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.textContent).toContain('Activitat creada.');
    expect(root.textContent).toContain('Breathwork');
  });

  it('does not send an activity without a name or bigger than the largest room', async () => {
    const { fixture, root } = await setup();

    submit(root, 'app-activities-panel');
    type(root, '#act-name', 'Huge');
    type(root, '#act-capacity', '9');
    submit(root, 'app-activities-panel');
    fixture.detectChanges();

    expect(root.textContent).toContain('L’aforament supera el màxim de la sala.');
    http.expectNone('/api/admin/activities');
  });

  // --- scheduling -----------------------------------------------------------------

  function fillSchedule(root: HTMLElement): void {
    type(root, '#sch-activity', 'a1');
    type(root, '#sch-room', 'r1');
    type(root, '#sch-instructor', 'u1');
    type(root, '#sch-date', '2027-01-15');
    type(root, '#sch-time', '18:30');
  }

  it('offers only instructors and admins as leaders', async () => {
    const { root } = await setup();

    const options = Array.from(root.querySelectorAll('#sch-instructor option')).map((o) =>
      o.textContent?.trim(),
    );
    expect(options).toContain('Iris');
    expect(options).toContain('Boss');
    expect(options).not.toContain('Carla');
  });

  it('schedules a session turning the typed time into the room time zone', async () => {
    const { fixture, root } = await setup();
    fillSchedule(root);

    submit(root, 'app-schedule-panel');
    const request = http.expectOne('/api/admin/sessions');
    // 18:30 in Madrid in January is 17:30 UTC, whatever the browser's time zone is.
    expect(request.request.body).toEqual({
      activityId: 'a1',
      roomId: 'r1',
      instructorId: 'u1',
      startsAt: '2027-01-15T17:30:00.000Z',
    });
    request.flush({ id: 's1' }, { status: 201, statusText: 'Created' });
    fixture.detectChanges();

    expect(root.textContent).toContain('Sessió programada.');
  });

  it('sends the capacity only when one is typed, and not above the room', async () => {
    const { fixture, root } = await setup();
    fillSchedule(root);
    type(root, '#sch-capacity', '9');

    submit(root, 'app-schedule-panel');
    fixture.detectChanges();
    http.expectNone('/api/admin/sessions');
    expect(root.textContent).toContain('L’aforament supera el màxim de la sala.');

    type(root, '#sch-capacity', '4');
    submit(root, 'app-schedule-panel');
    const request = http.expectOne('/api/admin/sessions');
    expect(request.request.body.capacity).toBe(4);
    request.flush({ id: 's1' }, { status: 201, statusText: 'Created' });
  });

  it('explains when the server rejects the date', async () => {
    const { fixture, root } = await setup();
    fillSchedule(root);

    submit(root, 'app-schedule-panel');
    http.expectOne('/api/admin/sessions').flush({}, { status: 422, statusText: 'Unprocessable' });
    fixture.detectChanges();

    expect(root.querySelector('app-schedule-panel [role="alert"]')!.textContent).toContain(
      'ha de ser en el futur',
    );
  });

  it('asks for the missing fields before sending', async () => {
    const { fixture, root } = await setup();

    submit(root, 'app-schedule-panel');
    fixture.detectChanges();

    http.expectNone('/api/admin/sessions');
    expect(root.querySelectorAll('app-schedule-panel .error').length).toBeGreaterThanOrEqual(5);
  });

  // --- people -----------------------------------------------------------------------

  it('changes somebody else’s role and says when it takes effect', async () => {
    const { fixture, root } = await setup();
    const select = root.querySelector<HTMLSelectElement>('select[aria-label$="Carla"]')!;

    select.value = 'INSTRUCTOR';
    select.dispatchEvent(new Event('change'));
    const request = http.expectOne('/api/admin/users/u2/role');
    expect(request.request.body).toEqual({ role: 'INSTRUCTOR' });
    request.flush(null, { status: 204, statusText: 'No Content' });
    TestBed.tick();
    http
      .expectOne((r) => r.url === '/api/admin/users')
      .flush([ADMIN_USER, INSTRUCTOR, { ...CLIENT, role: 'INSTRUCTOR' }]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.querySelector('app-users-panel [role="status"]')!.textContent).toContain(
      'propera vegada',
    );
  });

  it('does not let an admin change their own role', async () => {
    const { root } = await setup();

    expect(root.querySelector<HTMLSelectElement>('select[aria-label$="Boss"]')!.disabled).toBe(
      true,
    );
  });
});
