import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ManagementApi } from './management.api';

describe('ManagementApi', () => {
  let api: ManagementApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(ManagementApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('reads a session and its roster', () => {
    api.session('s1').subscribe();
    api.roster('s1').subscribe();

    expect(http.expectOne('/api/sessions/s1').request.method).toBe('GET');
    expect(http.expectOne('/api/sessions/s1/roster').request.method).toBe('GET');
  });

  it('changes the capacity of a session', () => {
    api.changeCapacity('s1', 5).subscribe();

    const request = http.expectOne('/api/sessions/s1/capacity');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ capacity: 5 });
  });

  it('removes a booking', () => {
    api.removeBooking('b1').subscribe();

    expect(http.expectOne('/api/bookings/b1').request.method).toBe('DELETE');
  });

  it('enrols a person, whoever runs the session', () => {
    api.enrol('s1', 'p1').subscribe();

    const request = http.expectOne('/api/sessions/s1/roster');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ clientId: 'p1' });
  });

  it('looks people up by name for an instructor', () => {
    api.people(' ana ').subscribe();

    expect(http.expectOne((r) => r.url === '/api/instructor/people').request.params.get('q')).toBe(
      'ana',
    );
  });
});
