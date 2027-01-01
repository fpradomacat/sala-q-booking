import { SessionScope } from '../../core/admin/admin.model';
import { UserProfile } from '../../core/auth/auth.model';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { PersonPicker } from '../../shared/person-picker/person-picker';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { ManagementApi } from '../../core/management/management.api';
import { SALA_TIME_ZONE } from '../../core/time/sala-time';

/**
 * A session seen by the people who run it: who is in it and who is waiting, its capacity, and
 * (administrators only) putting somebody in even when it is full. Reached from the calendar.
 */
@Component({
  selector: 'app-session-management',
  imports: [PersonPicker, ReactiveFormsModule, RouterLink],
  templateUrl: './session-management.html',
  styleUrl: './session-management.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SessionManagement {
  protected readonly i18n = inject(I18nService);
  protected readonly auth = inject(AuthService);
  private readonly api = inject(ManagementApi);
  private readonly sessionId = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  protected readonly session = rxResource({ stream: () => this.api.session(this.sessionId) });
  protected readonly roster = rxResource({ stream: () => this.api.roster(this.sessionId) });

  protected readonly capacityControl = inject(NonNullableFormBuilder).control(1, [
    Validators.required,
    Validators.min(1),
  ]);
  private readonly picker = viewChild(PersonPicker);
  protected readonly personControl = inject(NonNullableFormBuilder).control('', [
    Validators.required,
  ]);

  protected readonly followingControl = inject(NonNullableFormBuilder).control(false);
  protected readonly instructionsControl = inject(NonNullableFormBuilder).control('', [
    Validators.maxLength(2000),
  ]);
  protected readonly savingInstructions = signal(false);
  protected readonly instructionsSaved = signal(false);
  protected readonly instructionsError = signal<TranslationKey | null>(null);
  protected readonly inSeries = computed(
    () => this.session.hasValue() && !!this.session.value().seriesId,
  );

  /** What a change applies to: only this session, or also the later ones of its series. */
  private scope(): SessionScope {
    return this.inSeries() && this.followingControl.value ? 'THIS_AND_FOLLOWING' : 'THIS';
  }

  protected saveInstructions(): void {
    if (this.instructionsControl.invalid || this.savingInstructions()) {
      return;
    }
    this.savingInstructions.set(true);
    this.instructionsSaved.set(false);
    this.instructionsError.set(null);
    this.api
      .changeInstructions(this.sessionId, this.instructionsControl.value.trim(), this.scope())
      .subscribe({
        next: () => {
          this.savingInstructions.set(false);
          this.instructionsSaved.set(true);
          this.session.reload();
        },
        error: (failure: unknown) => {
          this.savingInstructions.set(false);
          this.instructionsError.set(this.explain(failure, 'errorGeneric'));
        },
      });
  }

  protected readonly savingCapacity = signal(false);
  protected readonly capacitySaved = signal(false);
  protected readonly capacityError = signal<TranslationKey | null>(null);
  protected readonly enrolling = signal(false);
  protected readonly enrolled = signal(false);
  protected readonly enrolError = signal<TranslationKey | null>(null);
  /** The booking an administrator is about to remove, waiting for them to confirm. */
  protected readonly removing = signal<string | null>(null);
  protected readonly removeError = signal<TranslationKey | null>(null);

  protected readonly confirmed = computed(() =>
    this.roster.hasValue()
      ? this.roster.value().entries.filter((entry) => entry.status === 'CONFIRMED')
      : [],
  );
  protected readonly waiting = computed(() =>
    this.roster.hasValue()
      ? this.roster.value().entries.filter((entry) => entry.status === 'WAITLISTED')
      : [],
  );
  /** People already in the session: they are not offered again. */
  protected readonly insideIds = computed(() =>
    this.roster.hasValue() ? this.roster.value().entries.map((e) => e.clientId) : [],
  );
  /** Cancelled or already started sessions can no longer be changed. */
  protected readonly editable = computed(() => {
    if (!this.roster.hasValue()) {
      return false;
    }
    const roster = this.roster.value();
    return !roster.cancelled && new Date(roster.startsAt).getTime() > Date.now();
  });
  protected readonly failed = computed(() => this.roster.error() !== undefined);

  constructor() {
    // Offer the current capacity in the form as soon as it is known, and again after a reload.
    effect(() => {
      if (this.roster.hasValue()) {
        this.capacityControl.setValue(this.roster.value().capacity);
      }
    });
  }

  protected when(): string {
    if (!this.session.hasValue()) {
      return '';
    }
    const dto = this.session.value();
    const day = new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      weekday: 'long',
      day: 'numeric',
      month: 'long',
    }).format(new Date(dto.startsAt));
    const time = (instant: string) =>
      new Intl.DateTimeFormat(this.i18n.intlLocale(), {
        timeZone: SALA_TIME_ZONE,
        hour: '2-digit',
        minute: '2-digit',
      }).format(new Date(instant));
    return `${day}, ${time(dto.startsAt)}–${time(dto.endsAt)}`;
  }

  protected saveCapacity(): void {
    if (this.capacityControl.invalid || this.savingCapacity()) {
      this.capacityControl.markAsTouched();
      return;
    }
    this.savingCapacity.set(true);
    this.capacitySaved.set(false);
    this.capacityError.set(null);
    this.api.changeCapacity(this.sessionId, this.capacityControl.value, this.scope()).subscribe({
      next: () => {
        this.savingCapacity.set(false);
        this.capacitySaved.set(true);
        this.roster.reload();
        this.session.reload();
      },
      error: (failure: unknown) => {
        this.savingCapacity.set(false);
        this.capacityError.set(this.explain(failure, 'errorCapacityRefused'));
      },
    });
  }

  protected pickPerson(person: UserProfile | null): void {
    this.personControl.setValue(person?.id ?? '');
  }

  protected enrol(): void {
    if (this.personControl.invalid || this.enrolling()) {
      this.personControl.markAsTouched();
      return;
    }
    this.enrolling.set(true);
    this.enrolled.set(false);
    this.enrolError.set(null);
    this.api.enrol(this.sessionId, this.personControl.value).subscribe({
      next: () => {
        this.enrolling.set(false);
        this.enrolled.set(true);
        this.personControl.reset();
        this.picker()?.reset();
        this.roster.reload();
      },
      error: (failure: unknown) => {
        this.enrolling.set(false);
        this.enrolError.set(this.explain(failure, 'errorRoomFull'));
        this.roster.reload(); // somebody else may have just filled the room
      },
    });
  }

  protected remove(bookingId: string): void {
    this.removeError.set(null);
    this.api.removeBooking(bookingId).subscribe({
      next: () => {
        this.removing.set(null);
        this.roster.reload(); // the first person waiting may have moved up
      },
      error: (failure: unknown) => {
        this.removing.set(null);
        this.removeError.set(this.explain(failure, 'errorGeneric'));
        this.roster.reload();
      },
    });
  }

  private explain(failure: unknown, unprocessable: TranslationKey): TranslationKey {
    if (!(failure instanceof HttpErrorResponse)) {
      return 'errorGeneric';
    }
    switch (failure.status) {
      case 403:
        return 'errorNoPermission';
      case 409:
        return 'errorAlreadyBooked';
      case 422:
        return unprocessable;
      default:
        return 'errorGeneric';
    }
  }
}
