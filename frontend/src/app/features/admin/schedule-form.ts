import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminApi } from '../../core/admin/admin.api';
import { Activity, Recurrence, Room, SchedulingConflict } from '../../core/admin/admin.model';
import { ProposalApi } from '../../core/proposals/proposal.api';
import { Role, UserProfile } from '../../core/auth/auth.model';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { instantAt, SALA_TIME_ZONE } from '../../core/time/sala-time';
import { PersonPicker } from '../../shared/person-picker/person-picker';

/** Minutes since midnight of an "HH:MM" value. */
const minutesOf = (value: string): number => {
  const [hours, minutes] = value.split(':').map(Number);
  return hours * 60 + minutes;
};

/** The form that puts a session on the calendar. */
@Component({
  selector: 'app-schedule-form',
  imports: [ReactiveFormsModule, PersonPicker],
  templateUrl: './schedule-form.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ScheduleForm {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(AdminApi);
  private readonly proposals = inject(ProposalApi);

  /** Every activity on offer; when an administrator schedules, only the chosen instructor's show. */
  readonly activities = input<readonly Activity[]>([]);
  readonly rooms = input<readonly Room[]>([]);
  /** An instructor proposing: no instructor to pick, and it goes to an administrator for approval. */
  readonly proposal = input(false);
  readonly scheduled = output<void>();
  readonly closed = output<void>();

  /** Those who may lead sessions (the server accepts instructors and admins). */
  protected readonly leaders: readonly Role[] = ['INSTRUCTOR', 'ADMIN'];

  protected readonly form = inject(NonNullableFormBuilder).group({
    activityName: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)]],
    instructorId: ['', Validators.required],
    date: ['', Validators.required],
    time: ['', Validators.required],
    endTime: ['', Validators.required],
    capacity: [null as number | null, [Validators.min(1)]],
    instructions: ['', [Validators.maxLength(2000)]],
    repeat: ['ONCE' as Recurrence['type']],
    endsBy: ['never' as 'never' | 'until' | 'count'],
    count: [4, [Validators.min(1), Validators.max(52)]],
    until: [''],
  });
  /** The dates that clash, when the server refuses because the room or instructor is taken. */
  protected readonly chosenInstructor = toSignal(this.form.controls.instructorId.valueChanges, {
    initialValue: '',
  });
  /** What can be picked: all of mine when proposing, the chosen instructor's otherwise. */
  protected readonly choices = computed(() =>
    this.proposal()
      ? this.activities()
      : this.activities().filter((activity) => activity.ownerId === this.chosenInstructor()),
  );
  protected readonly conflicts = signal<readonly SchedulingConflict[]>([]);
  protected readonly submitting = signal(false);
  protected readonly error = signal<TranslationKey | null>(null);

  protected conflictLine(conflict: SchedulingConflict): string {
    const when = new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      weekday: 'short',
      day: 'numeric',
      month: 'short',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(conflict.startsAt));
    return `${when} · ${this.i18n.t(conflict.cause === 'ROOM' ? 'conflictRoom' : 'conflictInstructor')}`;
  }

  constructor() {
    effect(() => {
      const control = this.form.controls.instructorId;
      if (this.proposal()) {
        control.clearValidators();
        control.setValue('');
      } else {
        control.setValidators(Validators.required);
      }
      control.updateValueAndValidity();
    });
  }

  protected pickInstructor(person: UserProfile | null): void {
    this.form.controls.activityName.setValue(''); // the suggestions depend on who leads
    this.form.controls.instructorId.setValue(person?.id ?? '');
    this.form.controls.instructorId.markAsTouched();
  }

  /** The most people the room holds (the centre has a single room). */
  protected maxCapacity(): number | null {
    const rooms = this.rooms();
    return rooms.length === 0 ? null : Math.max(...rooms.map((room) => room.maxCapacity));
  }

  protected endBeforeStart(): boolean {
    const { time, endTime } = this.form.getRawValue();
    return !!time && !!endTime && minutesOf(endTime) <= minutesOf(time);
  }

  protected overCapacity(): boolean {
    const capacity = this.form.controls.capacity.value;
    const max = this.maxCapacity();
    return capacity !== null && max !== null && capacity > max;
  }

  protected submit(): void {
    if (this.form.invalid || this.overCapacity() || this.endBeforeStart()) {
      this.form.markAllAsTouched();
      return;
    }
    const { activityName, instructorId, date, time, endTime, capacity, instructions } =
      this.form.getRawValue();
    const { repeat, endsBy, count, until } = this.form.getRawValue();
    if (
      repeat !== 'ONCE' &&
      ((endsBy === 'count' && (!count || count < 1)) || (endsBy === 'until' && !until))
    ) {
      this.form.markAllAsTouched();
      return;
    }
    this.conflicts.set([]);
    this.submitting.set(true);
    this.error.set(null);
    const body = {
      activityName: activityName.trim(),
      durationMinutes: minutesOf(endTime) - minutesOf(time),
      // What is typed is the wall clock of the room, whatever the browser's time zone is.
      startsAt: instantAt(date, minutesOf(time)).toISOString(),
      ...(capacity === null ? {} : { capacity }),
      ...(instructions.trim() ? { instructions: instructions.trim() } : {}),
      ...(repeat === 'ONCE'
        ? {}
        : {
            recurrence: {
              type: repeat,
              ...(endsBy === 'count' ? { count } : endsBy === 'until' ? { until } : {}),
            },
          }),
    };
    (this.proposal()
      ? this.proposals.propose(body)
      : this.api.scheduleSession({ ...body, instructorId })
    ).subscribe({
      next: () => {
        this.submitting.set(false);
        this.scheduled.emit();
      },
      error: (failure: unknown) => {
        this.submitting.set(false);
        if (failure instanceof HttpErrorResponse && failure.status === 409) {
          this.conflicts.set(failure.error?.conflicts ?? []);
          this.error.set('errorSchedulingConflict');
          return;
        }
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
