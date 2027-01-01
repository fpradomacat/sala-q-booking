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
      activityId: 'a1',
      roomId: 'r1',
      instructorId: 'i1',
      date: '2027-03-01',
      time: '19:00',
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
});
