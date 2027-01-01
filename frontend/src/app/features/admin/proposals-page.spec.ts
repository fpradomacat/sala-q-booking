import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { I18nService } from '../../core/i18n/i18n.service';
import { ProposalsPage } from './proposals-page';

const pending = (id: string, seriesId: string | null, startsAt: string) => ({
  id,
  seriesId,
  activityName: 'Breathwork',
  instructorId: 'i1',
  instructorName: 'Clara Vidal',
  startsAt,
  endsAt: startsAt,
  capacity: 3,
  status: 'PENDING_APPROVAL',
  instructions: 'Fill in the health form',
  rejectionReason: null,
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

  it('shows a series once, and says the instructor decided the capacity', async () => {
    const { root } = await render([
      pending('a', 's1', '2027-03-01T18:00:00Z'),
      pending('b', 's1', '2027-03-08T18:00:00Z'),
    ]);

    expect(root.querySelectorAll('.proposal')).toHaveLength(1);
    expect(root.querySelectorAll('.proposal__dates li')).toHaveLength(2);
    expect(root.querySelector('.proposal__capacity')!.textContent).toContain(
      'decidit per Clara Vidal',
    );
    expect(root.textContent).toContain('Fill in the health form');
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
    expect(root.querySelector('[role="status"]')).not.toBeNull();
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
});
