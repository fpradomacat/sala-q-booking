import { clientPage } from '../../core/paging/client-page';
import { Pager } from '../../shared/pager/pager';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { BookingApi } from '../../core/booking/booking.api';
import { BookingService } from '../../core/booking/booking.service';
import { MyBooking, isActive } from '../../core/booking/booking.model';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { SALA_TIME_ZONE } from '../../core/time/sala-time';

/** Everything the signed-in person has booked: what is coming up (with a way out) and the history. */
@Component({
  selector: 'app-my-bookings',
  imports: [Pager, RouterLink],
  templateUrl: './my-bookings.html',
  styleUrl: './my-bookings.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyBookings {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(BookingApi);
  private readonly bookings = inject(BookingService);

  protected readonly all = rxResource({ stream: () => this.api.mine() });
  protected readonly confirming = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<TranslationKey | null>(null);

  /** Still holding a place and not started yet, soonest first. */
  protected readonly upcoming = computed(() =>
    this.list()
      .filter((b) => isActive(b) && new Date(b.startsAt).getTime() > Date.now())
      .sort((a, b) => a.startsAt.localeCompare(b.startsAt)),
  );
  /** Everything else, most recent first. */
  protected readonly past = computed(() => {
    const upcoming = new Set(this.upcoming().map((b) => b.id));
    return this.list()
      .filter((b) => !upcoming.has(b.id))
      .sort((a, b) => b.startsAt.localeCompare(a.startsAt));
  });
  protected readonly upcomingPaged = clientPage(this.upcoming, 10);
  protected readonly pastPaged = clientPage(this.past, 10);

  private list(): MyBooking[] {
    return this.all.hasValue() ? [...this.all.value()] : [];
  }

  protected name(booking: MyBooking): string {
    return booking.activityName ?? this.i18n.t('unknownActivity');
  }

  protected when(booking: MyBooking): string {
    return new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(booking.startsAt));
  }

  protected statusKey(booking: MyBooking): TranslationKey {
    switch (booking.status) {
      case 'CANCELLED':
        return 'statusCancelled';
      case 'CANCELLED_BY_STUDIO':
        return 'statusCancelledByStudio';
      default:
        return 'statusDone';
    }
  }

  protected cancel(booking: MyBooking): void {
    this.busy.set(true);
    this.error.set(null);
    this.bookings.cancel(booking.id).subscribe({
      next: () => this.finish(),
      error: (failure: { status?: number }) => {
        this.error.set(failure.status === 422 ? 'errorTooLate' : 'errorGeneric');
        this.finish();
      },
    });
  }

  private finish(): void {
    this.busy.set(false);
    this.confirming.set(null);
    this.all.reload();
  }
}
