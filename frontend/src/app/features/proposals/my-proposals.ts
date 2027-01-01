import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { ActivityPhotoApi } from '../../core/activity-photos/activity-photo.api';
import { ActivityPhotoEditor } from '../../shared/activity-photo-editor/activity-photo-editor';
import { ScheduleForm } from '../admin/schedule-form';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { ProposalApi } from '../../core/proposals/proposal.api';
import { groupProposals } from '../../core/proposals/proposal.model';
import { SALA_TIME_ZONE } from '../../core/time/sala-time';

/** An instructor's proposals: send new ones, follow what is pending, read why one was rejected. */
@Component({
  selector: 'app-my-proposals',
  imports: [ScheduleForm, ActivityPhotoEditor],
  templateUrl: './my-proposals.html',
  styleUrl: '../admin/admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyProposals {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(ProposalApi);

  protected readonly proposals = rxResource({ stream: () => this.api.mine() });
  protected readonly activities = rxResource({ stream: () => this.api.activities() });
  protected readonly rooms = rxResource({ stream: () => this.api.rooms() });
  private readonly photoApi = inject(ActivityPhotoApi);
  protected readonly photos = rxResource({ stream: () => this.photoApi.mine() });

  /** Version of the picture this instructor set for each activity. */
  protected readonly myVersions = computed(
    () =>
      new Map(
        (this.photos.hasValue() ? this.photos.value() : [])
          .filter((photo) => photo.scope === 'ME')
          .map((photo) => [photo.activityId, photo.version]),
      ),
  );
  protected readonly groups = computed(() =>
    this.proposals.hasValue() ? groupProposals(this.proposals.value()) : [],
  );

  protected readonly showForm = signal(false);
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

  protected onProposed(): void {
    this.showForm.set(false);
    this.error.set(null);
    this.message.set('proposalSent');
    this.proposals.reload();
  }

  protected withdraw(id: string): void {
    this.message.set(null);
    this.error.set(null);
    this.api.withdraw(id).subscribe({
      next: () => {
        this.message.set('proposalWithdrawn');
        this.proposals.reload();
      },
      error: () => this.error.set('errorGeneric'),
    });
  }
}
