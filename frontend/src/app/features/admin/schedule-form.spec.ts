import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { I18nService } from '../../core/i18n/i18n.service';
import { ScheduleForm } from './schedule-form';

describe('ScheduleForm', () => {
  function setup() {
    TestBed.configureTestingModule({
      imports: [ScheduleForm],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ScheduleForm);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    // The instructor comes from a search box; here it is enough that the value is set.
    const form = (
      fixture.componentInstance as unknown as { form: import('@angular/forms').FormGroup }
    ).form;
    form.patchValue({
      activityName: 'Ioga Vinyasa',
      instructorId: 'i1',
      date: '2027-03-01',
      time: '19:00',
      endTime: '20:15',
    });
    return { http, fixture, root, form };
  }

  const submit = (root: HTMLElement) =>
    root.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();

  it('sends a single session without any recurrence', () => {
    const { http, root } = setup();

    submit(root);

    const request = http.expectOne('/api/admin/sessions');
    expect(request.request.body.recurrence).toBeUndefined();
    http.verify();
  });

  it('sends the activity as typed, its length from the two times, and no room', () => {
    const { http, root, form } = setup();
    form.patchValue({ activityName: '  Ioga Vinyasa ' });

    submit(root);

    const body = http.expectOne('/api/admin/sessions').request.body;
    expect(body.activityName).toBe('Ioga Vinyasa');
    expect(body.durationMinutes).toBe(75);
    expect(body.activityId).toBeUndefined();
    expect(body.roomId).toBeUndefined();
  });

  it('has a text field for the activity, not a list to pick from, and no room field', () => {
    const { root } = setup();

    expect(root.querySelector('input#sch-activity[type="text"]')).not.toBeNull();
    expect(root.querySelector('select#sch-activity')).toBeNull();
    expect(root.querySelector('#sch-room')).toBeNull();
  });

  it('does not send a session that ends before it starts', () => {
    const { http, root, form } = setup();
    form.patchValue({ endTime: '18:00' });

    submit(root);

    http.expectNone('/api/admin/sessions');
  });

  it('a series with no end is the default and sends no count or date', () => {
    const { http, root, form } = setup();
    form.patchValue({ repeat: 'WEEKLY' });

    submit(root);

    expect(http.expectOne('/api/admin/sessions').request.body.recurrence).toEqual({
      type: 'WEEKLY',
    });
  });

  it('a series has three ways to end, never first', () => {
    const { fixture, root, form } = setup();
    form.patchValue({ repeat: 'WEEKLY' });
    fixture.detectChanges();

    const options = [...root.querySelectorAll('#sch-ends-by option')].map(
      (o) => (o as HTMLOptionElement).value,
    );
    expect(options).toEqual(['never', 'until', 'count']);
  });

  it('sends a weekly series that ends after a number of sessions', () => {
    const { http, root, form } = setup();
    form.patchValue({ repeat: 'WEEKLY', endsBy: 'count', count: 6 });

    submit(root);

    expect(http.expectOne('/api/admin/sessions').request.body.recurrence).toEqual({
      type: 'WEEKLY',
      count: 6,
    });
  });

  it('sends a monthly series that ends on a date', () => {
    const { http, root, form } = setup();
    form.patchValue({ repeat: 'MONTHLY', endsBy: 'until', until: '2027-09-01' });

    submit(root);

    expect(http.expectOne('/api/admin/sessions').request.body.recurrence).toEqual({
      type: 'MONTHLY',
      until: '2027-09-01',
    });
  });

  it('does not send a series that has no end date', () => {
    const { http, root, form } = setup();
    form.patchValue({ repeat: 'WEEKLY', endsBy: 'until', until: '' });

    submit(root);

    http.expectNone('/api/admin/sessions');
  });

  it('lists the clashing dates when the room or the instructor is taken', () => {
    const { http, fixture, root } = setup();

    submit(root);
    http
      .expectOne('/api/admin/sessions')
      .flush(
        { conflicts: [{ startsAt: '2027-03-08T18:00:00Z', cause: 'ROOM' }] },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(root.querySelector('[role="alert"]')).not.toBeNull();
    expect(root.querySelectorAll('.conflicts li')).toHaveLength(1);
    expect(root.querySelector('.conflicts li')!.textContent).toContain('sala ocupada');
  });

  it('an instructor proposing sends it to the proposals endpoint, without an instructor', () => {
    const { http, fixture, root, form } = setup();
    fixture.componentRef.setInput('proposal', true);
    fixture.detectChanges();
    TestBed.tick();
    form.patchValue({ instructorId: '' });

    submit(root);

    const request = http.expectOne('/api/instructor/proposals');
    expect(request.request.body.instructorId).toBeUndefined();
    expect(root.querySelector('app-person-picker')).toBeNull();
  });

  it("suggests an administrator only the chosen instructor's activities", async () => {
    const { fixture, root, form } = setup();
    const activity = (id: string, ownerId: string, name: string) => ({
      id,
      ownerId,
      name,
      description: '',
      defaultCapacity: 6,
      durationMinutes: 60,
      photoVersion: null,
    });
    fixture.componentRef.setInput('activities', [
      activity('a1', 'i1', 'Yoga de la Clara'),
      activity('a2', 'i2', 'Yoga del Pau'),
    ]);
    form.controls['instructorId'].setValue('i2');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const options = Array.from(root.querySelectorAll('#sch-activity-options option')).map(
      (o) => (o as HTMLOptionElement).value,
    );
    expect(options).toContain('Yoga del Pau');
    expect(options).not.toContain('Yoga de la Clara');
  });
});
