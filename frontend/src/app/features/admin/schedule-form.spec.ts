import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FormArray, FormGroup } from '@angular/forms';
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
    const internals = fixture.componentInstance as unknown as { form: FormGroup; days: FormArray };
    // The instructor comes from a search box; here it is enough that the value is set.
    internals.form.patchValue({ activityId: 'a1', instructorId: 'i1', from: '2027-03-01' });
    /** Switches a weekday on (0 is Monday) with its times. */
    const day = (weekday: number, start: string, end: string) =>
      internals.days.at(weekday).patchValue({ enabled: true, start, end });
    /** Turns it into a single (or monthly) session on one day. */
    const single = (repeat: 'ONCE' | 'MONTHLY' = 'ONCE') => {
      internals.form.patchValue({ repeat, date: '2027-03-01' });
      // As a person does: the start first (the end follows it), then the end they want.
      internals.form.controls['time'].setValue('19:00');
      internals.form.controls['endTime'].setValue('20:15');
      fixture.detectChanges();
    };
    return { http, fixture, root, form: internals.form, days: internals.days, day, single };
  }

  const submit = (root: HTMLElement) =>
    root.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();

  it('starts as a weekly schedule: one row per weekday, nothing chosen yet', () => {
    const { root, form } = setup();

    expect(form.controls['repeat'].value).toBe('WEEKLY');
    expect(root.querySelectorAll('.week__row')).toHaveLength(7);
    expect(root.querySelector('.week__day')!.textContent).toContain('Dilluns');
    expect(root.querySelector('#sch-date')).toBeNull();
    expect(
      Array.from(root.querySelectorAll<HTMLInputElement>('.week__row input[type="time"]')).every(
        (input) => input.disabled,
      ),
    ).toBe(true);
  });

  it('enables the times of a day when it is switched on, and says how long it is', () => {
    const { fixture, root, day } = setup();

    day(1, '18:30', '19:45');
    fixture.detectChanges();

    const row = root.querySelectorAll('.week__row')[1];
    expect(row.querySelector<HTMLInputElement>('input[type="time"]')!.disabled).toBe(false);
    expect(row.querySelector('.week__length')!.textContent!.trim()).toBe('1h 15min');
  });

  it('forgets the times of a day when it is switched off', () => {
    const { days, day } = setup();
    day(1, '18:30', '19:45');

    days.at(1).patchValue({ enabled: false });
    days.at(1).patchValue({ enabled: true });

    expect(days.at(1).getRawValue()).toEqual({ enabled: true, start: '', end: '' });
  });

  it('fills in the end an hour after the start, until somebody changes the end', () => {
    const { form, days, day } = setup();
    form.patchValue({ repeat: 'ONCE' });
    form.controls['time'].setValue('18:30');
    expect(form.controls['endTime'].value).toBe('19:30');

    form.controls['endTime'].setValue('20:15');
    form.controls['endTime'].markAsDirty();
    form.controls['time'].setValue('17:00');
    expect(form.controls['endTime'].value).toBe('20:15');

    days.at(2).patchValue({ enabled: true });
    (days.at(2) as FormGroup).controls['start'].setValue('09:00');
    expect(days.at(2).getRawValue().end).toBe('10:00');
    day(3, '10:00', '10:45'); // typing both keeps what was typed
    expect(days.at(3).getRawValue().end).toBe('10:45');
  });

  it('sends one weekly series per chosen day, each with its own times', () => {
    const { http, root, day } = setup();
    day(0, '18:30', '19:45'); // Monday
    day(2, '10:00', '11:00'); // Wednesday

    submit(root);

    const first = http.expectOne('/api/admin/sessions');
    expect(first.request.body).toMatchObject({
      activityId: 'a1',
      instructorId: 'i1',
      startsAt: '2027-03-01T17:30:00.000Z', // 18:30 in Madrid
      durationMinutes: 75,
      recurrence: { type: 'WEEKLY' },
    });
    expect(first.request.body.recurrence.count).toBeUndefined();
    first.flush({ id: 'x', ids: ['x'] });
    const second = http.expectOne('/api/admin/sessions');
    expect(second.request.body).toMatchObject({
      startsAt: '2027-03-03T09:00:00.000Z', // the first Wednesday from the 1st
      durationMinutes: 60,
    });
    second.flush({ id: 'y', ids: ['y'] });
    http.verify();
  });

  it('sends nothing when no day is chosen, and says so', () => {
    const { http, fixture, root } = setup();

    submit(root);
    fixture.detectChanges();

    http.expectNone('/api/admin/sessions');
    expect(root.textContent).toContain('Tria almenys un dia');
  });

  it('sends nothing when a day ends before it starts, and says so', () => {
    const { http, fixture, root, day } = setup();
    day(3, '19:00', '18:00');

    submit(root);
    fixture.detectChanges();

    http.expectNone('/api/admin/sessions');
    expect(root.textContent).toContain("L'hora de fi ha de ser posterior");
  });

  it('sends nothing while a chosen day has no times', () => {
    const { http, root, days } = setup();
    days.at(4).patchValue({ enabled: true });

    submit(root);

    http.expectNone('/api/admin/sessions');
  });

  it('shows the date and both times (not the weekdays) for a single session or a monthly one', () => {
    const { fixture, root, single } = setup();

    single('ONCE');

    expect(root.querySelector('.week')).toBeNull();
    expect(root.querySelector('#sch-date')).not.toBeNull();
    expect(root.querySelector('#sch-time')).not.toBeNull();
    expect(root.querySelector('#sch-end-time')).not.toBeNull();
    expect(root.textContent).toContain('1h 15min');
    single('MONTHLY');
    fixture.detectChanges();
    expect(root.querySelector('#sch-date')).not.toBeNull();
  });

  it('sends a single session with its length and no recurrence', () => {
    const { http, root, single } = setup();
    single('ONCE');

    submit(root);

    const body = http.expectOne('/api/admin/sessions').request.body;
    expect(body.recurrence).toBeUndefined();
    expect(body.durationMinutes).toBe(75);
    expect(body.activityId).toBe('a1');
    expect(body.roomId).toBeUndefined();
  });

  it('does not send a single session that ends before it starts', () => {
    const { http, root, form, single } = setup();
    single('ONCE');
    form.patchValue({ endTime: '18:00' });

    submit(root);

    http.expectNone('/api/admin/sessions');
  });

  it('sends a monthly series that ends on a date', () => {
    const { http, root, form, single } = setup();
    single('MONTHLY');
    form.patchValue({ endsBy: 'until', until: '2027-09-01' });

    submit(root);

    expect(http.expectOne('/api/admin/sessions').request.body.recurrence).toEqual({
      type: 'MONTHLY',
      until: '2027-09-01',
    });
  });

  it('sends a weekly series that ends after a number of sessions', () => {
    const { http, root, form, day } = setup();
    day(0, '18:00', '19:00');
    form.patchValue({ endsBy: 'count', count: 6 });

    submit(root);

    expect(http.expectOne('/api/admin/sessions').request.body.recurrence).toEqual({
      type: 'WEEKLY',
      count: 6,
    });
  });

  it('does not send a series that has no end date when it says it ends on one', () => {
    const { http, root, form, day } = setup();
    day(0, '18:00', '19:00');
    form.patchValue({ endsBy: 'until', until: '' });

    submit(root);

    http.expectNone('/api/admin/sessions');
  });

  it('has a select for the activity, no free text, no room', () => {
    const { root } = setup();

    expect(root.querySelector('select#sch-activity')).not.toBeNull();
    expect(root.querySelector('input#sch-activity')).toBeNull();
    expect(root.querySelector('#sch-room')).toBeNull();
  });

  it('a series has three ways to end, never first', () => {
    const { root } = setup();

    const options = Array.from(root.querySelectorAll('#sch-ends-by option')).map(
      (o) => (o as HTMLOptionElement).value,
    );
    expect(options).toEqual(['never', 'until', 'count']);
  });

  it('when one weekday is refused, the ones already created are switched off', () => {
    const { http, fixture, root, day, days } = setup();
    day(0, '18:00', '19:00');
    day(1, '18:00', '19:00');

    submit(root);
    http.expectOne('/api/admin/sessions').flush({ id: 'x', ids: ['x'] });
    http
      .expectOne('/api/admin/sessions')
      .flush(
        { conflicts: [{ startsAt: '2027-03-02T17:00:00Z', cause: 'ROOM' }] },
        { status: 409, statusText: 'Conflict' },
      );
    fixture.detectChanges();

    expect(days.at(0).value.enabled).toBe(false); // created: not sent again
    expect(days.at(1).value.enabled).toBe(true);
    expect(root.querySelector('[role="alert"]')).not.toBeNull();
  });

  it('lists the clashing dates when the room or the instructor is taken', () => {
    const { http, fixture, root, day } = setup();
    day(0, '18:00', '19:00');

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
    const { http, fixture, root, form, day } = setup();
    fixture.componentRef.setInput('proposal', true);
    fixture.detectChanges();
    TestBed.tick();
    form.patchValue({ instructorId: '' });
    day(0, '18:00', '19:00');

    submit(root);

    const request = http.expectOne('/api/instructor/proposals');
    expect(request.request.body.instructorId).toBeUndefined();
    expect(root.querySelector('app-person-picker')).toBeNull();
  });

  it("offers an administrator only the chosen instructor's activities", async () => {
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

    const options = Array.from(root.querySelectorAll('#sch-activity option')).map((o) =>
      o.textContent?.trim(),
    );
    expect(options).toContain('Yoga del Pau');
    expect(options).not.toContain('Yoga de la Clara');
  });
});
