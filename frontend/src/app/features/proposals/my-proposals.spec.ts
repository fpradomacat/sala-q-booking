import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { I18nService } from '../../core/i18n/i18n.service';
import { MyProposals } from './my-proposals';

const item = (id: string, status: string, reason: string | null) => ({
  id,
  seriesId: null,
  activityName: 'Breathwork',
  instructorId: 'i1',
  instructorName: 'Clara',
  startsAt: '2027-03-01T18:00:00Z',
  endsAt: '2027-03-01T19:00:00Z',
  capacity: 3,
  status,
  instructions: null,
  rejectionReason: reason,
  repeats: 'WEEKLY',
  openEnded: true,
});

describe('MyProposals', () => {
  async function render(items: object[]) {
    TestBed.configureTestingModule({
      imports: [MyProposals],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(MyProposals);
    const settle = async () => {
      fixture.detectChanges();
      TestBed.tick();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    };
    await settle();
    http.expectOne('/api/instructor/proposals').flush(items);
    http.expectOne('/api/instructor/activities').flush([]);
    http.expectOne('/api/instructor/proposals/rooms').flush([]);
    await settle();
    return { http, root: fixture.nativeElement as HTMLElement, settle };
  }

  it('shows a proposal as labelled facts, not as sentences', async () => {
    const { root } = await render([item('a', 'PENDING_APPROVAL', null)]);

    const labels = [...root.querySelectorAll('.facts dt')].map((dt) => dt.textContent!.trim());
    expect(labels).toEqual(['Activitat', 'Dia i hora', 'Repetició', 'Aforament']);
    expect(root.querySelector('.facts')!.textContent).toContain('sense data de fi');
  });

  it('says a proposal is pending and lets the instructor withdraw it', async () => {
    const { http, root, settle } = await render([item('a', 'PENDING_APPROVAL', null)]);

    expect(root.textContent).toContain('Pendent de confirmació');
    [...root.querySelectorAll('button')].find((b) => b.textContent!.includes('Retira'))!.click();
    http
      .expectOne('/api/instructor/proposals/a/withdraw')
      .flush(null, { status: 204, statusText: 'No Content' });
    await settle();
    http.expectOne('/api/instructor/proposals').flush([]);
  });

  it('shows why a proposal was rejected', async () => {
    const { root } = await render([item('a', 'REJECTED', 'Sala en obres')]);

    expect(root.textContent).toContain('Sala en obres');
    expect(
      [...root.querySelectorAll('button')].some((b) => b.textContent!.includes('Retira')),
    ).toBe(false);
  });

  it('opens the form without an instructor to pick', async () => {
    const { root, settle } = await render([]);

    root.querySelector<HTMLButtonElement>('.toolbar button')!.click();
    await settle();

    expect(root.querySelector('app-schedule-form')).not.toBeNull();
    expect(root.querySelector('app-person-picker')).toBeNull();
  });
});
