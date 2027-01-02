import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Role } from '../../core/auth/auth.model';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { Agenda } from './agenda';

const session = (id: string, instructorId: string, startsAt: string, over = {}) => ({
  id,
  activityId: 'a',
  activityName: `Activity ${id}`,
  instructorId,
  startsAt,
  endsAt: startsAt,
  capacity: 2,
  status: 'SCHEDULED',
  ...over,
});

describe('Agenda', () => {
  let http: HttpTestingController;

  async function setup(role: Role, pages = 1) {
    TestBed.configureTestingModule({
      imports: [Agenda],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    TestBed.inject(I18nService).setLocale('ca'); // the texts asserted below are Catalan, whatever the browser says
    TestBed.inject(AuthService).user.set({
      id: 'me',
      email: 'a@b.cc',
      firstName: 'Me',
      lastName: 'Test',
      displayName: 'Me',
      phone: null,
      emailVerified: true,
      role,
    });
    const fixture = TestBed.createComponent(Agenda);
    fixture.detectChanges();
    TestBed.tick();
    http
      .expectOne((r) => r.url === '/api/sessions/upcoming')
      .flush({
        items: [
          session('s1', 'me', '2099-01-15T17:30:00Z'),
          session('s2', 'other', '2099-01-15T19:00:00Z'),
          session('s4', 'me', '2099-01-17T10:00:00Z'),
        ],
        page: 0,
        size: 20,
        total: pages > 1 ? 45 : 3,
        pages,
      });
    http
      .expectOne((r) => r.url === '/api/sessions/availability')
      .flush([
        { sessionId: 's1', confirmed: 2, waiting: 3 },
        { sessionId: 's4', confirmed: 1, waiting: 0 },
      ]);
    await fixture.whenStable();
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  afterEach(() => http.verify());

  it('shows the sessions of the page grouped by day, with the counts', async () => {
    const root = await setup('ADMIN');

    expect(root.querySelectorAll('li.row')).toHaveLength(3);
    expect(root.querySelectorAll('section')).toHaveLength(2);
    expect(root.textContent).toContain('2 de 2');
    expect(root.textContent).toContain('Llista d’espera: 3'.replace('’', "'"));
    expect(root.querySelector('.count--full')).not.toBeNull();
  });

  it('asks the server for the first page and shows no pager when one page is enough', async () => {
    const root = await setup('INSTRUCTOR');

    expect(root.querySelector('app-pager nav')).toBeNull();
  });

  it('moves to the next page when asked', async () => {
    const root = await setup('ADMIN', 3);

    expect(root.textContent).toContain('1 de 3');
    root.querySelectorAll<HTMLButtonElement>('app-pager button')[1].click();
    TestBed.tick();

    const next = http.expectOne((r) => r.url === '/api/sessions/upcoming');
    expect(next.request.params.get('page')).toBe('1');
    next.flush({ items: [], page: 1, size: 20, total: 45, pages: 3 });
  });

  it('links each session to its management page', async () => {
    const root = await setup('ADMIN');

    expect(root.querySelector('a[href="/sessions/s1"]')).not.toBeNull();
  });
});
