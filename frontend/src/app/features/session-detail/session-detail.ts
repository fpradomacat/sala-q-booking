import { Avatar } from '../../shared/avatar/avatar';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { of } from 'rxjs';
import { activityPhotoUrl } from '../../core/activity-photos/activity-photo.api';
import { SessionApi } from '../../core/api/session.api';
import { AuthService } from '../../core/auth/auth.service';
import { BookingApi } from '../../core/booking/booking.api';
import { BookingService } from '../../core/booking/booking.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { SALA_TIME_ZONE } from '../../core/time/sala-time';

/** One class in full: when, who leads it, what it is, how many places are left, and booking. */
@Component({
  selector: 'app-session-detail',
  imports: [Avatar, RouterLink],
  templateUrl: './session-detail.html',
  styleUrl: './session-detail.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SessionDetail {
  protected readonly i18n = inject(I18nService);
  protected readonly auth = inject(AuthService);
  protected readonly bookings = inject(BookingService);
  private readonly sessionApi = inject(SessionApi);
  private readonly bookingApi = inject(BookingApi);
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id') ?? '';

  protected readonly session = rxResource({
    stream: () => this.sessionApi.get(this.id),
  });
  protected readonly availability = rxResource({
    params: () => (this.session.hasValue() ? this.session.value() : undefined),
    stream: ({ params: session }) =>
      session
        ? this.bookingApi.availability(session.startsAt, new Date(session.startsAt.getTime() + 1))
        : of([]),
  });

  protected readonly busy = signal(false);
  protected readonly error = signal<TranslationKey | null>(null);
  protected readonly confirmingCancel = signal(false);

  protected readonly notFound = computed(
    () =>
      this.session.error() instanceof HttpErrorResponse &&
      (this.session.error() as HttpErrorResponse).status === 404,
  );
  /** The picture of the activity if it has one. */
  protected readonly photoUrl = computed(() => {
    const s = this.session.hasValue() ? this.session.value() : null;
    return s?.activityId && s.activityPhotoVersion
      ? activityPhotoUrl(s.activityId, s.activityPhotoVersion)
      : null;
  });
  protected readonly mine = computed(() => this.bookings.mine().get(this.id));
  protected readonly confirmed = computed(() => {
    const found = this.availability.hasValue()
      ? this.availability.value().find((a) => a.sessionId === this.id)
      : undefined;
    return found ? found.confirmed : null;
  });
  protected readonly spotsLeft = computed(() => {
    const session = this.session.hasValue() ? this.session.value() : undefined;
    const confirmed = this.confirmed();
    return session && confirmed !== null ? Math.max(session.capacity - confirmed, 0) : null;
  });
  /** Whoever leads the class does not book it. */
  protected readonly leads = computed(() => {
    const session = this.session.hasValue() ? this.session.value() : undefined;
    return !!session && this.auth.user()?.id === session.instructorId;
  });
  protected readonly open = computed(() => {
    const session = this.session.hasValue() ? this.session.value() : undefined;
    return !!session && !session.cancelled && session.startsAt.getTime() > Date.now();
  });
  protected readonly minutes = computed(() => {
    const session = this.session.hasValue() ? this.session.value() : undefined;
    return session
      ? Math.round((session.endsAt.getTime() - session.startsAt.getTime()) / 60000)
      : 0;
  });

  protected when(instant: Date): string {
    return new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      hour: '2-digit',
      minute: '2-digit',
    }).format(instant);
  }

  protected reserve(): void {
    this.run(this.bookings.book(this.id), (status) =>
      status === 409
        ? 'errorAlreadyBooked'
        : status === 422
          ? 'errorSessionClosed'
          : status === 403
            ? 'errorEmailNotVerified'
            : 'errorGeneric',
    );
  }

  protected cancelBooking(): void {
    const booking = this.mine();
    if (!booking) {
      return;
    }
    this.confirmingCancel.set(false);
    this.run(this.bookings.cancel(booking.id), (status) =>
      status === 422 ? 'errorTooLate' : 'errorGeneric',
    );
  }

  private run(
    action: ReturnType<BookingService['book']>,
    explain: (status: number) => TranslationKey,
  ): void {
    this.busy.set(true);
    this.error.set(null);
    const finish = () => {
      this.busy.set(false);
      this.availability.reload();
    };
    action.subscribe({
      next: finish,
      error: (failure: unknown) => {
        this.error.set(explain(failure instanceof HttpErrorResponse ? failure.status : 0));
        finish();
      },
    });
  }
}
