import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminApi } from '../../core/admin/admin.api';
import { Activity, Room } from '../../core/admin/admin.model';
import { UserProfile } from '../../core/auth/auth.model';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { instantAt } from '../../core/time/sala-time';

@Component({
  selector: 'app-schedule-panel',
  imports: [ReactiveFormsModule],
  templateUrl: './schedule-panel.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SchedulePanel {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(AdminApi);

  readonly activities = input<readonly Activity[]>([]);
  readonly rooms = input<readonly Room[]>([]);
  readonly users = input<readonly UserProfile[]>([]);

  /** Those who may lead sessions (the server accepts instructors and admins). */
  protected readonly instructors = computed(() =>
    this.users().filter((user) => user.role === 'INSTRUCTOR' || user.role === 'ADMIN'),
  );

  protected readonly form = inject(NonNullableFormBuilder).group({
    activityId: ['', Validators.required],
    roomId: ['', Validators.required],
    instructorId: ['', Validators.required],
    date: ['', Validators.required],
    time: ['', Validators.required],
    capacity: [null as number | null, [Validators.min(1)]],
  });
  protected readonly submitting = signal(false);
  protected readonly done = signal(false);
  protected readonly error = signal<TranslationKey | null>(null);

  protected maxCapacity(): number | null {
    const room = this.rooms().find((candidate) => candidate.id === this.form.controls.roomId.value);
    return room?.maxCapacity ?? null;
  }

  protected overCapacity(): boolean {
    const capacity = this.form.controls.capacity.value;
    const max = this.maxCapacity();
    return capacity !== null && max !== null && capacity > max;
  }

  protected submit(): void {
    if (this.form.invalid || this.overCapacity()) {
      this.form.markAllAsTouched();
      return;
    }
    const { activityId, roomId, instructorId, date, time, capacity } = this.form.getRawValue();
    const [hours, minutes] = time.split(':').map(Number);
    this.submitting.set(true);
    this.done.set(false);
    this.error.set(null);
    this.api
      .scheduleSession({
        activityId,
        roomId,
        instructorId,
        // What is typed is the wall clock of the room, whatever the browser's time zone is.
        startsAt: instantAt(date, hours * 60 + minutes).toISOString(),
        ...(capacity === null ? {} : { capacity }),
      })
      .subscribe({
        next: () => {
          this.submitting.set(false);
          this.done.set(true);
          this.form.controls.time.reset();
          this.form.controls.capacity.reset();
        },
        error: (failure: unknown) => {
          this.submitting.set(false);
          this.error.set(
            !(failure instanceof HttpErrorResponse)
              ? 'errorGeneric'
              : failure.status === 403
                ? 'errorNoPermission'
                : failure.status === 422
                  ? 'errorPastSession'
                  : failure.status === 400
                    ? 'errorOutOfRange'
                    : 'errorGeneric',
          );
        },
      });
  }
}
