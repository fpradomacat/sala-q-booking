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
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { Observable } from 'rxjs';
import { AdminApi } from '../../core/admin/admin.api';
import {
  Activity,
  NewSession,
  Recurrence,
  Room,
  SchedulingConflict,
} from '../../core/admin/admin.model';
import { ProposalApi } from '../../core/proposals/proposal.api';
import { Role, UserProfile } from '../../core/auth/auth.model';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { dayKey, instantAt, SALA_TIME_ZONE, addDays } from '../../core/time/sala-time';
import {
  addMinutesTo,
  firstDayOnOrAfter,
  formatDuration,
  minutesBetween,
  minutesOf,
} from '../../core/time/week-schedule';
import { ToastService } from '../../core/toast/toast.service';
import { TimeSelect } from '../../shared/time-select/time-select';
import { PersonPicker } from '../../shared/person-picker/person-picker';

/** A weekday row: when it is switched on it needs a start and an end, the end after the start. */
const endAfterStart = (row: AbstractControl): ValidationErrors | null => {
  const { enabled, start, end } = row.getRawValue() as {
    enabled: boolean;
    start: string;
    end: string;
  };
  return enabled && start && end && minutesOf(end) <= minutesOf(start)
    ? { endBeforeStart: true }
    : null;
};

/** The form that puts a session on the calendar. */
@Component({
  selector: 'app-schedule-form',
  imports: [ReactiveFormsModule, PersonPicker, TimeSelect],
  templateUrl: './schedule-form.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ScheduleForm {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(AdminApi);
  private readonly proposals = inject(ProposalApi);
  private readonly toasts = inject(ToastService);

  /** Every activity on offer; when an administrator schedules, only the chosen instructor's show. */
  readonly activities = input<readonly Activity[]>([]);
  readonly rooms = input<readonly Room[]>([]);
  /** An instructor proposing: no instructor to pick, and it goes to an administrator for approval. */
  readonly proposal = input(false);
  readonly scheduled = output<void>();
  readonly closed = output<void>();

  /** Those who may lead sessions (the server accepts instructors and admins). */
  protected readonly leaders: readonly Role[] = ['INSTRUCTOR', 'ADMIN'];

  private readonly fb = inject(NonNullableFormBuilder);

  /** Monday to Sunday: each can be switched on with its own start and end. */
  protected readonly days = this.fb.array(
    Array.from({ length: 7 }, () => {
      const row = this.fb.group(
        {
          enabled: [false],
          start: [{ value: '', disabled: true }, Validators.required],
          end: [{ value: '', disabled: true }, Validators.required],
        },
        { validators: endAfterStart },
      );
      // The class lasts an hour unless somebody says otherwise: the end follows the start.
      row.controls.start.valueChanges.subscribe((start) => {
        if (!row.controls.end.dirty) {
          row.controls.end.setValue(addMinutesTo(start, 60));
        }
      });
      row.controls.enabled.valueChanges.subscribe((on) => {
        for (const control of [row.controls.start, row.controls.end]) {
          if (on) {
            control.enable();
          } else {
            // Switching a day off forgets what was typed for it.
            control.reset('');
            control.disable();
          }
        }
      });
      return row;
    }),
  );

  protected readonly form = this.fb.group({
    activityId: ['', Validators.required],
    instructorId: ['', Validators.required],
    // Weekly is what nearly every class is, so it is where the form starts.
    repeat: ['WEEKLY' as Recurrence['type']],
    // One day and one time: for a single session and for the monthly ones.
    date: [''],
    time: [''],
    endTime: [''],
    // Weekly: the series starts on the first of the chosen weekdays on or after this day.
    from: [addDays(dayKey(new Date()), 1), Validators.required],
    capacity: [null as number | null, [Validators.min(1)]],
    instructions: ['', [Validators.maxLength(2000)]],
    endsBy: ['never' as 'never' | 'until' | 'count'],
    count: [4, [Validators.min(1), Validators.max(52)]],
    until: [''],
  });

  protected readonly repeat = toSignal(this.form.controls.repeat.valueChanges, {
    initialValue: this.form.controls.repeat.value,
  });
  protected readonly weekly = computed(() => this.repeat() === 'WEEKLY');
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
    this.form.controls.time.valueChanges.subscribe((time) => {
      if (!this.form.controls.endTime.dirty) {
        this.form.controls.endTime.setValue(addMinutesTo(time, 60));
      }
    });
    effect(() => {
      // Which fields are needed depends on how the session repeats.
      const weekly = this.weekly();
      for (const control of [
        this.form.controls.date,
        this.form.controls.time,
        this.form.controls.endTime,
      ]) {
        weekly ? control.clearValidators() : control.setValidators(Validators.required);
        control.updateValueAndValidity({ emitEvent: false });
      }
      const from = this.form.controls.from;
      weekly ? from.setValidators(Validators.required) : from.clearValidators();
      from.updateValueAndValidity({ emitEvent: false });
    });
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
    this.form.controls.activityId.setValue(''); // the list depends on who leads
    this.form.controls.instructorId.setValue(person?.id ?? '');
    this.form.controls.instructorId.markAsTouched();
  }

  /** The most people the room holds (the centre has a single room). */
  protected maxCapacity(): number | null {
    const rooms = this.rooms();
    return rooms.length === 0 ? null : Math.max(...rooms.map((room) => room.maxCapacity));
  }

  protected overCapacity(): boolean {
    const capacity = this.form.controls.capacity.value;
    const max = this.maxCapacity();
    return capacity !== null && max !== null && capacity > max;
  }

  /** The name of a weekday (0 is Monday), in the language of the page. */
  protected dayName(weekday: number): string {
    const monday = new Date(Date.UTC(2027, 0, 4 + weekday, 12));
    const name = new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      weekday: 'long',
      timeZone: 'UTC',
    }).format(monday);
    return name.charAt(0).toUpperCase() + name.slice(1);
  }

  /** "1h 15min" for a row, or for the single date. */
  protected lengthOf(start: string, end: string): string {
    return formatDuration(minutesBetween(start, end));
  }

  protected singleEndsBeforeStart(): boolean {
    const { time, endTime } = this.form.getRawValue();
    return !!time && !!endTime && minutesOf(endTime) <= minutesOf(time);
  }

  /** Weekly needs at least one day switched on. */
  protected noDayChosen(): boolean {
    return this.weekly() && !this.days.controls.some((row) => row.controls.enabled.value);
  }

  private hasProblem(): boolean {
    if (this.form.invalid || this.overCapacity()) {
      return true;
    }
    if (this.weekly()) {
      return this.noDayChosen() || this.days.invalid;
    }
    return this.singleEndsBeforeStart();
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    this.days.markAllAsTouched();
    if (this.hasProblem()) {
      return;
    }
    const { activityId, instructorId, date, time, endTime, from, capacity, instructions } =
      this.form.getRawValue();
    const { repeat, endsBy, count, until } = this.form.getRawValue();
    if (
      repeat !== 'ONCE' &&
      ((endsBy === 'count' && (!count || count < 1)) || (endsBy === 'until' && !until))
    ) {
      return;
    }
    this.conflicts.set([]);
    this.submitting.set(true);
    this.error.set(null);
    const common = {
      activityId,
      ...(capacity === null ? {} : { capacity }),
      ...(instructions.trim() ? { instructions: instructions.trim() } : {}),
    };
    const ends = endsBy === 'count' ? { count } : endsBy === 'until' ? { until } : {};
    // What is typed is the wall clock of the room, whatever the browser's time zone is.
    const at = (day: string, time: string) => instantAt(day, minutesOf(time)).toISOString();
    const queue: { day: number | null; body: Omit<NewSession, 'instructorId'> }[] = this.weekly()
      ? this.days.controls.flatMap((row, weekday) => {
          const { enabled, start, end } = row.getRawValue();
          return enabled
            ? [
                {
                  day: weekday,
                  body: {
                    ...common,
                    startsAt: at(firstDayOnOrAfter(from, weekday), start),
                    durationMinutes: minutesBetween(start, end),
                    recurrence: { type: 'WEEKLY' as const, ...ends },
                  },
                },
              ]
            : [];
        })
      : [
          {
            day: null,
            body: {
              ...common,
              startsAt: at(date, time),
              durationMinutes: minutesBetween(time, endTime),
              ...(repeat === 'ONCE' ? {} : { recurrence: { type: repeat, ...ends } }),
            },
          },
        ];
    this.sendNext(queue, instructorId);
  }

  /**
   * One request per chosen weekday, one after the other. If one is refused, the days already
   * created are switched off, so sending again only repeats the ones that are missing.
   */
  private sendNext(
    queue: { day: number | null; body: Omit<NewSession, 'instructorId'> }[],
    instructorId: string,
  ): void {
    const [next, ...rest] = queue;
    if (!next) {
      this.submitting.set(false);
      this.toasts.success(this.proposal() ? 'toastProposalSent' : 'toastSessionScheduled');
      this.scheduled.emit();
      return;
    }
    const request: Observable<unknown> = this.proposal()
      ? this.proposals.propose(next.body)
      : this.api.scheduleSession({ ...next.body, instructorId });
    request.subscribe({
      next: () => {
        if (next.day !== null && rest.length > 0) {
          this.days.at(next.day).controls.enabled.setValue(false);
        }
        this.sendNext(rest, instructorId);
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
