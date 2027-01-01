import { SessionScope } from '../../core/admin/admin.model';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { CalendarSession } from '../../core/api/session.model';
import { Availability, MyBooking } from '../../core/booking/booking.model';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { SALA_TIME_ZONE } from '../../core/time/sala-time';

/** One session in the calendar, with what the visitor can do about it. */
@Component({
  selector: 'app-session-card',
  imports: [RouterLink],
  templateUrl: './session-card.html',
  styleUrl: './session-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SessionCard {
  protected readonly i18n = inject(I18nService);

  readonly session = input.required<CalendarSession>();
  /** Undefined while the counts are loading or could not be loaded. */
  readonly availability = input<Availability>();
  readonly booking = input<MyBooking>();
  readonly authenticated = input(false);
  readonly isAdmin = input(false);
  /** Administrators, and the instructor who leads this session. */
  readonly canManage = input(false);
  /** The signed-in person leads this session: they do not book a place in it. */
  readonly leads = input(false);
  readonly busy = input(false);
  readonly error = input<TranslationKey | null>(null);

  readonly reserve = output<void>();
  readonly cancelBooking = output<void>();
  readonly cancelSession = output<SessionScope>();

  protected readonly confirmingCancel = signal(false);
  protected readonly confirmingSessionCancel = signal(false);

  protected readonly spotsLeft = computed(() => {
    const availability = this.availability();
    return availability ? Math.max(this.session().capacity - availability.confirmed, 0) : null;
  });
  protected readonly full = computed(() => this.spotsLeft() === 0);
  /** Sessions that have started or were cancelled cannot be booked or changed. */
  protected readonly open = computed(
    () => !this.session().cancelled && this.session().startsAt.getTime() > Date.now(),
  );

  protected time(instant: Date): string {
    return new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      hour: '2-digit',
      minute: '2-digit',
    }).format(instant);
  }

  protected confirmSessionCancel(scope: SessionScope = 'THIS'): void {
    this.confirmingSessionCancel.set(false);
    this.cancelSession.emit(scope);
  }

  protected confirmCancel(): void {
    this.confirmingCancel.set(false);
    this.cancelBooking.emit();
  }
}
