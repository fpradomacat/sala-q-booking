import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AdminApi } from './admin.api';

describe('AdminApi', () => {
  let api: AdminApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(AdminApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('creates an activity', () => {
    const activity = { name: 'Yoga', description: '', defaultCapacity: 6, durationMinutes: 75 };
    api.createActivity(activity).subscribe();

    const request = http.expectOne('/api/admin/activities');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(activity);
    request.flush({ id: 'a1' });
  });

  it('filters users by role', () => {
    api.users('INSTRUCTOR').subscribe();

    const request = http.expectOne((r) => r.url === '/api/admin/users');
    expect(request.request.params.get('role')).toBe('INSTRUCTOR');
    request.flush([]);
  });

  it('changes a role', () => {
    api.changeRole('u1', 'INSTRUCTOR').subscribe();

    const request = http.expectOne('/api/admin/users/u1/role');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ role: 'INSTRUCTOR' });
    request.flush(null);
  });

  it('schedules and cancels sessions', () => {
    api
      .scheduleSession({
        activityId: 'a',
        roomId: 'r',
        instructorId: 'i',
        startsAt: '2027-01-15T17:30:00.000Z',
      })
      .subscribe();
    const schedule = http.expectOne('/api/admin/sessions');
    expect(schedule.request.body.capacity).toBeUndefined();
    schedule.flush({ id: 's1' });

    api.cancelSession('s1').subscribe();
    const cancel = http.expectOne('/api/admin/sessions/s1/cancel');
    expect(cancel.request.method).toBe('POST');
    cancel.flush(null);
  });
});
