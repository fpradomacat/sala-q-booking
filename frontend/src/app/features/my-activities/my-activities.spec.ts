import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { MyActivities } from './my-activities';

const ACTIVITY = {
  id: 'a1',
  name: 'Vinyasa Yoga',
  description: 'Flow',
  defaultCapacity: 6,
  durationMinutes: 75,
  ownerId: 'u0',
  photoVersion: null,
};
const ROOM = { id: 'r1', name: 'Sala Q', maxCapacity: 8 };

describe('MyActivities', () => {
  let http: HttpTestingController;

  async function setup() {
    TestBed.configureTestingModule({
      imports: [MyActivities],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    TestBed.inject(AuthService).user.set({
      id: 'u0',
      email: 'boss@example.com',
      firstName: 'Boss',
      lastName: 'Test',
      displayName: 'Boss',
      phone: null,
      emailVerified: true,
      role: 'INSTRUCTOR',
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(MyActivities);
    fixture.detectChanges();
    TestBed.tick();
    http.expectOne('/api/instructor/activities').flush([ACTIVITY]);
    http.expectOne('/api/admin/rooms').flush([ROOM]);
    await fixture.whenStable();
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const click = (text: string) => {
      Array.from(root.querySelectorAll('button'))
        .find((b) => b.textContent?.trim() === text)!
        .click();
      fixture.detectChanges();
    };
    const type = (id: string, value: string) => {
      const input = root.querySelector<HTMLInputElement>(id)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    const reload = async (activities = [ACTIVITY]) => {
      TestBed.tick();
      http.expectOne('/api/instructor/activities').flush(activities);
      await fixture.whenStable();
      fixture.detectChanges();
    };
    return { fixture, root, click, type, reload };
  }

  afterEach(() => http.verify());

  it('lists the activities in a table', async () => {
    const { root } = await setup();

    const cells = Array.from(root.querySelectorAll('tbody tr td')).map((c) => c.textContent);
    expect(cells[0]).toContain('Vinyasa Yoga');
    expect(cells[1]).toContain('75');
    expect(cells[2]).toContain('6');
  });

  it('creates an activity from the form and refreshes the table', async () => {
    const { fixture, root, click, type, reload } = await setup();
    click('Nova activitat');
    type('#act-name', 'Breathwork');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    const post = http.expectOne('/api/instructor/activities');
    expect(post.request.method).toBe('POST');
    expect(post.request.body).toMatchObject({ name: 'Breathwork', defaultCapacity: 4 });
    post.flush({ id: 'a2' }, { status: 201, statusText: 'Created' });
    await reload([ACTIVITY, { ...ACTIVITY, id: 'a2', name: 'Breathwork' }]);

    expect(root.textContent).toContain('Activitat desada');
    expect(root.querySelector('form')).toBeNull();
    expect(fixture.nativeElement.querySelectorAll('tbody tr')).toHaveLength(2);
  });

  it('edits an activity: the form starts with its values and saves with PUT', async () => {
    const { root, click, type, reload } = await setup();
    click('Edita');
    expect(root.querySelector<HTMLInputElement>('#act-name')!.value).toBe('Vinyasa Yoga');
    type('#act-name', 'Vinyasa Flow');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    const put = http.expectOne('/api/instructor/activities/a1');
    expect(put.request.method).toBe('PUT');
    expect(put.request.body.name).toBe('Vinyasa Flow');
    put.flush(null, { status: 204, statusText: 'No Content' });
    await reload([{ ...ACTIVITY, name: 'Vinyasa Flow' }]);

    expect(root.querySelector('tbody')!.textContent).toContain('Vinyasa Flow');
  });

  it('does not accept a capacity above the largest room', async () => {
    const { root, click, type } = await setup();
    click('Nova activitat');
    type('#act-name', 'Big');
    type('#act-capacity', '9');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    http.expectNone('/api/instructor/activities');
  });

  it('deletes only after confirming', async () => {
    const { click, reload } = await setup();
    click('Elimina');
    http.expectNone('/api/instructor/activities/a1');
    click('Sí, elimina');

    http
      .expectOne('/api/instructor/activities/a1')
      .flush(null, { status: 204, statusText: 'No Content' });
    await reload([]);
  });

  it('explains that an activity with sessions cannot be deleted', async () => {
    const { fixture, root, click } = await setup();
    click('Elimina');
    click('Sí, elimina');

    http
      .expectOne('/api/instructor/activities/a1')
      .flush({}, { status: 422, statusText: 'Unprocessable' });
    fixture.detectChanges();

    expect(root.querySelector('[role="alert"]')!.textContent).toContain('ja té sessions');
    expect(root.querySelectorAll('tbody tr')).toHaveLength(1);
  });
});
