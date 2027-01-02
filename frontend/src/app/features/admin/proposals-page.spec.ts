import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ToastService } from '../../core/toast/toast.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { ProposalsPage } from './proposals-page';

const pending = (id: string, seriesId: string | null, startsAt: string) => ({
  id,
  seriesId,
  activityName: 'Breathwork',
  instructorId: 'i1',
  instructorName: 'Clara Vidal',
  startsAt,
  endsAt: new Date(new Date(startsAt).getTime() + 3_600_000).toISOString(),
  capacity: 3,
  status: 'PENDING_APPROVAL',
  instructions: 'Fill in the health form\nInfo: https://example.com/form.',
  rejectionReason: null,
  repeats: 'WEEKLY',
  openEnded: true,
});

describe('ProposalsPage', () => {
  async function render(items: object[]) {
    TestBed.configureTestingModule({
      imports: [ProposalsPage],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ProposalsPage);
    const settle = async () => {
      fixture.detectChanges();
      TestBed.tick();
      await new Promise((resolve) => setTimeout(resolve, 0));
      fixture.detectChanges();
    };
    await settle();
    http.expectOne('/api/admin/proposals').flush(items);
    await settle();
    return { http, fixture, root: fixture.nativeElement as HTMLElement, settle };
  }

  const button = (root: HTMLElement, text: string) =>
    [...root.querySelectorAll('button')].find((b) => b.textContent!.includes(text))!;

  it('shows a series once, as labelled facts: who, when, how it repeats, how many', async () => {
    const { root } = await render([
      pending('a', 's1', '2027-03-01T18:00:00Z'),
      pending('b', 's1', '2027-03-08T18:00:00Z'),
    ]);

    expect(root.querySelectorAll('.proposal')).toHaveLength(1);
    const facts = new Map(
      [...root.querySelectorAll('.facts > div')].map((row) => [
        row.querySelector('dt')!.textContent!.trim(),
        row.querySelector('dd')!.textContent!.trim(),
      ]),
    );
    expect(facts.get('Activitat')).toBe('Breathwork');
    expect(facts.get('Instructor')).toBe('Clara Vidal');
    expect(facts.get('Dia i hora')).toContain('Dilluns · 19:00 – 20:00 (1 h)');
    expect(facts.get('Dia i hora')).toContain(
      'Cada setmana · des del 1 de març · sense data de fi',
    );
    expect(facts.get('Aforament')).toBe('3 persones');
    expect(root.textContent).not.toContain('decidit per');
  });

  it('puts the indications below and turns web addresses into links', async () => {
    const { root } = await render([pending('a', null, '2027-03-01T18:00:00Z')]);

    const link = root.querySelector<HTMLAnchorElement>('.facts__wide a')!;
    expect(link.getAttribute('href')).toBe('https://example.com/form');
    expect(link.getAttribute('rel')).toContain('noopener');
    expect(root.querySelector('.facts__wide')!.textContent).toContain('Fill in the health form');
  });

  it('gives the confirm button the accent colour', async () => {
    const { root } = await render([pending('a', null, '2027-03-01T18:00:00Z')]);

    expect(button(root, 'Confirma').classList.contains('accent')).toBe(true);
  });

  it('confirms the whole proposal and reloads the list', async () => {
    const { http, root, settle } = await render([pending('a', 's1', '2027-03-01T18:00:00Z')]);

    button(root, 'Confirma').click();
    http
      .expectOne('/api/admin/proposals/a/confirm')
      .flush(null, { status: 204, statusText: 'No Content' });
    await settle();

    http.expectOne('/api/admin/proposals').flush([]);
    await settle();
    expect(
      TestBed.inject(ToastService)
        .toasts()
        .map((t) => t.text),
    ).toEqual(['Proposta confirmada.']);
    expect(root.querySelectorAll('.proposal')).toHaveLength(0);
  });

  it('does not reject without a reason, and sends the reason when given', async () => {
    const { http, fixture, root, settle } = await render([
      pending('a', null, '2027-03-01T18:00:00Z'),
    ]);

    button(root, 'Rebutja').click();
    await settle();
    button(root, 'Rebutja').click();
    http.expectNone('/api/admin/proposals/a/reject');
    await settle();

    const box = root.querySelector('textarea')!;
    box.value = 'Sala en obres';
    box.dispatchEvent(new Event('input'));
    await settle();
    button(root, 'Rebutja').click();

    const request = http.expectOne('/api/admin/proposals/a/reject');
    expect(request.request.body).toEqual({ reason: 'Sala en obres' });
    request.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();
  });

  it('shows the days proposed together as one proposal, and confirms them all at once', async () => {
    const { http, root, settle } = await render([
      pending('wed', 'series-wed', '2027-03-03T09:00:00Z'),
      pending('mon', 'series-mon', '2027-03-01T17:30:00Z'),
      { ...pending('other', null, '2027-03-02T10:00:00Z'), activityName: 'Yoga' },
    ]);

    const cards = root.querySelectorAll('.proposal');
    expect(cards).toHaveLength(2);
    const days = [...cards[0].querySelectorAll('.schedules li strong')].map((e) =>
      e.textContent!.trim(),
    );
    expect(days).toEqual(['Dilluns · 18:30 – 19:30 (1 h)', 'Dimecres · 10:00 – 11:00 (1 h)']);

    button(cards[0] as HTMLElement, 'Confirma').click();
    http.expectOne('/api/admin/proposals/wed/confirm').flush(null);
    await settle();
    http.expectOne('/api/admin/proposals/mon/confirm').flush(null);
  });
});
