import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { ProposalApi } from '../../core/proposals/proposal.api';
import { groupProposals } from '../../core/proposals/proposal.model';
import { SALA_TIME_ZONE } from '../../core/time/sala-time';

/** What instructors proposed and is waiting for a decision: confirm, or reject with a reason. */
@Component({
  selector: 'app-proposals-page',
  imports: [FormsModule],
  templateUrl: './proposals-page.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProposalsPage {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(ProposalApi);

  protected readonly proposals = rxResource({ stream: () => this.api.pending() });
  protected readonly groups = computed(() =>
    this.proposals.hasValue() ? groupProposals(this.proposals.value()) : [],
  );

  /** The proposal being rejected, and what has been written so far. */
  protected readonly rejecting = signal<string | null>(null);
  protected readonly reason = signal('');
  protected readonly reasonMissing = signal(false);
  protected readonly message = signal<TranslationKey | null>(null);
  protected readonly error = signal<TranslationKey | null>(null);

  protected when(instant: Date): string {
    return new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      weekday: 'short',
      day: 'numeric',
      month: 'short',
      hour: '2-digit',
      minute: '2-digit',
    }).format(instant);
  }

  protected startRejecting(id: string): void {
    this.rejecting.set(id);
    this.reason.set('');
    this.reasonMissing.set(false);
  }

  protected confirm(id: string): void {
    this.resolve(this.api.confirm(id), 'proposalConfirmedDone');
  }

  protected reject(id: string): void {
    if (!this.reason().trim()) {
      this.reasonMissing.set(true);
      return;
    }
    this.resolve(this.api.reject(id, this.reason().trim()), 'proposalRejectedDone');
  }

  private resolve(call: ReturnType<ProposalApi['confirm']>, done: TranslationKey): void {
    this.message.set(null);
    this.error.set(null);
    call.subscribe({
      next: () => {
        this.rejecting.set(null);
        this.message.set(done);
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
