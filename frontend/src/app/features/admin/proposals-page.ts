import { clientPage } from '../../core/paging/client-page';
import { Pager } from '../../shared/pager/pager';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable, concatMap, from, toArray } from 'rxjs';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { ProposalApi } from '../../core/proposals/proposal.api';
import { bundleProposals, groupProposals } from '../../core/proposals/proposal.model';
import { summariseSchedule } from '../../core/proposals/schedule-summary';
import { ProposalGroup } from '../../core/proposals/proposal.model';
import { ToastService } from '../../core/toast/toast.service';
import { LinkedText } from '../../shared/linked-text/linked-text';

/** What instructors proposed and is waiting for a decision: confirm, or reject with a reason. */
@Component({
  selector: 'app-proposals-page',
  imports: [Pager, FormsModule, LinkedText],
  templateUrl: './proposals-page.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProposalsPage {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(ProposalApi);
  private readonly toasts = inject(ToastService);

  protected readonly proposals = rxResource({ stream: () => this.api.pending() });
  protected readonly groups = computed(() =>
    this.proposals.hasValue() ? bundleProposals(groupProposals(this.proposals.value())) : [],
  );
  protected readonly paged = clientPage(this.groups, 10);

  /** The proposal being rejected, and what has been written so far. */
  protected readonly rejecting = signal<string | null>(null);
  protected readonly reason = signal('');
  protected readonly reasonMissing = signal(false);
  protected readonly error = signal<TranslationKey | null>(null);

  protected summary(group: ProposalGroup) {
    return summariseSchedule(
      group,
      (key, params) => this.i18n.t(key, params),
      this.i18n.intlLocale(),
    );
  }

  protected startRejecting(id: string): void {
    this.rejecting.set(id);
    this.reason.set('');
    this.reasonMissing.set(false);
  }

  protected confirm(ids: readonly string[]): void {
    this.resolve(
      from(ids).pipe(
        concatMap((id) => this.api.confirm(id)),
        toArray(),
      ),
      'toastProposalConfirmed',
    );
  }

  protected reject(ids: readonly string[]): void {
    if (!this.reason().trim()) {
      this.reasonMissing.set(true);
      return;
    }
    const reason = this.reason().trim();
    this.resolve(
      from(ids).pipe(
        concatMap((id) => this.api.reject(id, reason)),
        toArray(),
      ),
      'toastProposalRejected',
    );
  }

  private resolve(call: Observable<unknown>, done: TranslationKey): void {
    this.error.set(null);
    call.subscribe({
      next: () => {
        this.rejecting.set(null);
        this.toasts.success(done);
        this.proposals.reload();
      },
      error: (failure: unknown) => {
        this.rejecting.set(null);
        this.error.set(
          failure instanceof HttpErrorResponse && failure.status === 422
            ? 'errorProposalClosed'
            : 'errorGeneric',
        );
        this.proposals.reload();
      },
    });
  }
}
