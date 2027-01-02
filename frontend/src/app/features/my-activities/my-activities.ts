import { clientPage } from '../../core/paging/client-page';
import { Pager } from '../../shared/pager/pager';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { ActivityPhotoEditor } from '../../shared/activity-photo-editor/activity-photo-editor';
import { MyActivitiesApi } from '../../core/activities/my-activities.api';
import { AdminApi } from '../../core/admin/admin.api';
import { Activity } from '../../core/admin/admin.model';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';

/** An instructor's own activities: list, create, edit, delete and set their picture. */
@Component({
  selector: 'app-my-activities',
  imports: [Pager, ReactiveFormsModule, ActivityPhotoEditor],
  templateUrl: './my-activities.html',
  styleUrl: '../admin/admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyActivities {
  protected readonly i18n = inject(I18nService);
  private readonly admin = inject(AdminApi);
  private readonly api = inject(MyActivitiesApi);

  protected readonly activities = rxResource({ stream: () => this.api.list() });
  protected readonly paged = clientPage(
    () => (this.activities.hasValue() ? this.activities.value() : []),
    10,
  );
  private readonly rooms = rxResource({ stream: () => this.admin.rooms() });

  /** `'new'` while creating, the activity while editing, `null` when the form is closed. */
  protected readonly editing = signal<Activity | 'new' | null>(null);
  protected readonly confirmingDelete = signal<string | null>(null);
  protected readonly submitting = signal(false);
  protected readonly message = signal<TranslationKey | null>(null);
  protected readonly error = signal<TranslationKey | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, Validators.maxLength(120)]],
    description: ['', [Validators.maxLength(2000)]],
    defaultCapacity: [4, [Validators.required, Validators.min(1)]],
    durationMinutes: [60, [Validators.required, Validators.min(1), Validators.max(480)]],
  });

  /** The largest room: no activity can have a bigger default capacity. */
  protected readonly maxCapacity = computed(() =>
    this.rooms.hasValue() ? Math.max(0, ...this.rooms.value().map((room) => room.maxCapacity)) : 0,
  );

  protected overCapacity(): boolean {
    const max = this.maxCapacity();
    return max > 0 && this.form.controls.defaultCapacity.value > max;
  }

  protected startNew(): void {
    this.clearMessages();
    this.form.reset({ name: '', description: '', defaultCapacity: 4, durationMinutes: 60 });
    this.editing.set('new');
  }

  protected startEdit(activity: Activity): void {
    this.clearMessages();
    this.form.reset({
      name: activity.name,
      description: activity.description,
      defaultCapacity: activity.defaultCapacity,
      durationMinutes: activity.durationMinutes,
    });
    this.editing.set(activity);
  }

  protected closeForm(): void {
    this.editing.set(null);
    this.error.set(null);
  }

  protected save(): void {
    const target = this.editing();
    if (target === null || this.submitting()) {
      return;
    }
    if (this.form.invalid || this.overCapacity()) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.clearMessages();
    const values = this.form.getRawValue();
    const request: Observable<unknown> =
      target === 'new' ? this.api.create(values) : this.api.update(target.id, values);
    request.subscribe({
      next: () => {
        this.submitting.set(false);
        this.editing.set(null);
        this.message.set('activitySaved');
        this.activities.reload();
      },
      error: (failure: unknown) => {
        this.submitting.set(false);
        this.error.set(this.explain(failure));
      },
    });
  }

  protected remove(activity: Activity): void {
    this.clearMessages();
    this.api.delete(activity.id).subscribe({
      next: () => {
        this.confirmingDelete.set(null);
        this.message.set('activityDeleted');
        this.activities.reload();
      },
      error: (failure: unknown) => {
        this.confirmingDelete.set(null);
        this.error.set(
          failure instanceof HttpErrorResponse && failure.status === 422
            ? 'errorActivityInUse'
            : this.explain(failure),
        );
      },
    });
  }

  private clearMessages(): void {
    this.message.set(null);
    this.error.set(null);
    this.confirmingDelete.set(null);
  }

  private explain(failure: unknown): TranslationKey {
    if (!(failure instanceof HttpErrorResponse)) {
      return 'errorGeneric';
    }
    return failure.status === 403
      ? 'errorNoPermission'
      : failure.status === 400 || failure.status === 422
        ? 'errorOutOfRange'
        : 'errorGeneric';
  }
}
