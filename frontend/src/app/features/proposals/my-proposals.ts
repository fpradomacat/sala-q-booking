import { clientPage } from '../../core/paging/client-page';
import { Pager } from '../../shared/pager/pager';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { concatMap, from, toArray } from 'rxjs';
import { rxResource } from '@angular/core/rxjs-interop';
import { MyActivitiesApi } from '../../core/activities/my-activities.api';
import { ScheduleForm } from '../admin/schedule-form';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { ProposalApi } from '../../core/proposals/proposal.api';
import {
  ProposalGroup,
  bundleProposals,
  groupProposals,
} from '../../core/proposals/proposal.model';
import { summariseSchedule } from '../../core/proposals/schedule-summary';
import { LinkedText } from '../../shared/linked-text/linked-text';

/** An instructor's proposals: send new ones, follow what is pending, read why one was rejected. */
@Component({
  selector: 'app-my-proposals',
  imports: [Pager, ScheduleForm, LinkedText],
  templateUrl: './my-proposals.html',
  styleUrl: '../admin/admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyProposals {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(ProposalApi);
  private readonly myActivities = inject(MyActivitiesApi);

  protected readonly proposals = rxResource({ stream: () => this.api.mine() });
  protected readonly activities = rxResource({ stream: () => this.myActivities.list() });
  protected readonly rooms = rxResource({ stream: () => this.api.rooms() });
  protected readonly groups = computed(() =>
    this.proposals.hasValue() ? bundleProposals(groupProposals(this.proposals.value())) : [],
  );
  protected readonly paged = clientPage(this.groups, 10);

  protected readonly showForm = signal(false);
  protected readonly message = signal<TranslationKey | null>(null);
  protected readonly error = signal<TranslationKey | null>(null);

  protected summary(group: ProposalGroup) {
    return summariseSchedule(
      group,
      (key, params) => this.i18n.t(key, params),
      this.i18n.intlLocale(),
    );
  }

  protected onProposed(): void {
    this.showForm.set(false);
    this.error.set(null);
    this.message.set('proposalSent');
    this.proposals.reload();
  }

  protected withdraw(ids: readonly string[]): void {
    this.message.set(null);
    this.error.set(null);
    from(ids)
      .pipe(
        concatMap((id) => this.api.withdraw(id)),
        toArray(),
      )
      .subscribe({
        next: () => {
          this.message.set('proposalWithdrawn');
          this.proposals.reload();
        },
        error: () => this.error.set('errorGeneric'),
      });
  }
}
