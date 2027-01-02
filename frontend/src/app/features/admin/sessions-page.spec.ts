import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { I18nService } from '../../core/i18n/i18n.service';
import { SessionsPage } from './sessions-page';

const session = (id: string, name: string) => ({
  id,
  activityId: 'a',
  activityName: name,
  instructorId: 'i',
  startsAt: '2099-01-05T18:30:00Z', // a Monday, 19:30 in Madrid
  endsAt: '2099-01-05T19:30:00Z',
  capacity: 6,
  status: 'SCHEDULED',
});

describe('SessionsPage', () => {
  let http: HttpTestingController;

  async function setup() {
    TestBed.configureTestingModule({
      imports: [SessionsPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(SessionsPage);
    fixture.detectChanges();
    TestBed.tick();
    http.expectOne('/api/admin/activities').flush([]);
    http.expectOne('/api/admin/rooms').flush([]);
    http
      .expectOne((r) => r.url === '/api/sessions/upcoming')
      .flush({
        items: [session('s1', 'Vinyasa Yoga')],
        page: 0,
        size: 20,
        total: 1,
        pages: 1,
      });
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  afterEach(() => {
    vi.useRealTimers();
    http.verify();
  });

  it('writes the day in words and the time under it, without commas or dots', async () => {
    const { root } = await setup();

    const when = root.querySelector('td.when')!;
    expect(when.querySelector('.when__day')!.textContent!.trim()).toBe('Dilluns 5 de gener');
    expect(when.querySelector('.when__time')!.textContent!.trim()).toBe('19:30 h');
  });

  it('searches by activity name a moment after typing stops, from the first page', async () => {
    const { fixture, root } = await setup();
    vi.useFakeTimers();
    const box = root.querySelector<HTMLInputElement>('#sessions-search')!;

    box.value = 'yog';
    box.dispatchEvent(new Event('input'));
    box.value = 'yoga';
    box.dispatchEvent(new Event('input'));
    vi.advanceTimersByTime(400);
    fixture.detectChanges();
    TestBed.tick();

    const request = http.expectOne((r) => r.url === '/api/sessions/upcoming');
    expect(request.request.params.get('q')).toBe('yoga');
    expect(request.request.params.get('page')).toBe('0');
    request.flush({ items: [], page: 0, size: 20, total: 0, pages: 0 });
    await Promise.resolve();
    fixture.detectChanges();
    expect(root.textContent).toContain('Cap sessió coincideix');
  });
});
