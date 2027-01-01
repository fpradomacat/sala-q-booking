import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SessionApi } from './session.api';
import { SessionDto } from './session.model';

describe('SessionApi', () => {
  let api: SessionApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(SessionApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('asks the backend for the range as ISO instants', () => {
    api.list(new Date('2027-01-10T23:00:00Z'), new Date('2027-01-17T23:00:00Z')).subscribe();

    const request = http.expectOne((r) => r.url === '/api/sessions');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('from')).toBe('2027-01-10T23:00:00.000Z');
    expect(request.request.params.get('to')).toBe('2027-01-17T23:00:00.000Z');
    request.flush([]);
  });

  it('maps the response to sessions with real dates', () => {
    const dto: SessionDto = {
      id: 's1',
      activityId: 'a1',
      activityName: 'Vinyasa Yoga',
      instructorId: 'i1',
      startsAt: '2027-01-11T18:00:00Z',
      endsAt: '2027-01-11T19:15:00Z',
      capacity: 6,
      status: 'CANCELLED',
      activityDescription: 'Slow flow.',
      instructorName: 'Clara Vidal',
      hasInstructions: true,
    };
    let result: unknown;
    api.list(new Date(), new Date()).subscribe((sessions) => (result = sessions));

    http.expectOne((r) => r.url === '/api/sessions').flush([dto]);

    expect(result).toEqual([
      {
        id: 's1',
        activityId: 'a1',
        activityName: 'Vinyasa Yoga',
        instructorId: 'i1',
        startsAt: new Date('2027-01-11T18:00:00Z'),
        endsAt: new Date('2027-01-11T19:15:00Z'),
        capacity: 6,
        cancelled: true,
        activityDescription: 'Slow flow.',
        instructorName: 'Clara Vidal',
        hasInstructions: true,
        instructorPhotoVersion: null,
        activityPhotoVersion: null,
        seriesId: null,
      },
    ]);
  });

  it('reads one session by id', () => {
    let result: { id: string; cancelled: boolean } | undefined;
    api.get('s9').subscribe((session) => (result = session));

    http.expectOne('/api/sessions/s9').flush({
      id: 's9',
      activityId: 'a1',
      activityName: 'Breathwork',
      instructorId: 'i1',
      startsAt: '2027-01-11T18:00:00Z',
      endsAt: '2027-01-11T19:00:00Z',
      capacity: 6,
      status: 'SCHEDULED',
      activityDescription: '',
      instructorName: null,
      hasInstructions: false,
    });

    expect(result?.id).toBe('s9');
    expect(result?.cancelled).toBe(false);
  });
});
