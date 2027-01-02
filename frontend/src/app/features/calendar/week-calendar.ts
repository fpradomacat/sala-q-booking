import { SessionScope } from '../../core/admin/admin.model';
import { HttpErrorResponse } from '@angular/common/http';
import { rxResource } from '@angular/core/rxjs-interop';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { Observable, tap } from 'rxjs';
import { ToastService } from '../../core/toast/toast.service';
import { SessionApi } from '../../core/api/session.api';
import { CalendarSession } from '../../core/api/session.model';
import { AuthService } from '../../core/auth/auth.service';
import { AdminApi } from '../../core/admin/admin.api';
import { BookingApi } from '../../core/booking/booking.api';
import { BookingService } from '../../core/booking/booking.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import {
  SALA_TIME_ZONE,
  addDays,
  dayKey,
  mondayOf,
  startOfDay,
  weekStartingOn,
} from '../../core/time/sala-time';
import { SessionCard } from './session-card';

interface DayColumn {
  readonly key: string;
  readonly heading: string;
  readonly isToday: boolean;
  readonly sessions: readonly CalendarSession[];
}

/** Weekly calendar of sessions, Monday to Sunday, in the room's time zone. */
@Component({
  selector: 'app-week-calendar',
  imports: [SessionCard],
  templateUrl: './week-calendar.html',
  styleUrl: './week-calendar.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WeekCalendar {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(SessionApi);
  private readonly bookingApi = inject(BookingApi);
  private readonly adminApi = inject(AdminApi);
  private readonly toasts = inject(ToastService);
  protected readonly auth = inject(AuthService);
  protected readonly bookings = inject(BookingService);

  /** How often the counts and the person's own bookings are refreshed while the page is open. */
  static readonly REFRESH_MS = 60_000;

  constructor() {
    const timer = setInterval(() => this.refreshQuietly(), WeekCalendar.REFRESH_MS);
    inject(DestroyRef).onDestroy(() => clearInterval(timer));
  }

  /** Keeps the free spots current without a spinner; skipped in a background tab or mid-action. */
  protected refreshQuietly(): void {
    if (document.hidden || this.busyId() !== null) {
      return;
    }
    this.availability.reload();
    if (this.auth.isAuthenticated()) {
      this.bookings.refresh().subscribe({ error: () => undefined });
    }
  }

  private readonly monday = signal(mondayOf(dayKey(new Date())));
  private readonly week = computed(() => weekStartingOn(this.monday()));

  protected readonly sessions = rxResource({
    params: () => this.week(),
    stream: ({ params: week }) => this.api.list(week.from, week.to),
  });

  /** How full each session of the week is; failing to load it only hides the counts. */
  protected readonly availability = rxResource({
    params: () => this.week(),
    stream: ({ params: week }) => this.bookingApi.availability(week.from, week.to),
  });
  private readonly availabilityBySession = computed(
    () =>
      new Map(
        (this.availability.hasValue() ? this.availability.value() : []).map((a) => [
          a.sessionId,
          a,
        ]),
      ),
  );

  /** The session being booked or cancelled, and the last error of each session. */
  protected readonly busyId = signal<string | null>(null);
  protected readonly errors = signal<Readonly<Record<string, TranslationKey>>>({});

  protected readonly rangeLabel = computed(() => {
    const week = this.week();
    const format = this.formatter({ day: 'numeric', month: 'long' });
    return this.i18n.t('weekRange', {
      from: format.format(startOfDay(week.days[0])),
      to: format.format(startOfDay(week.days[6])),
    });
  });

  protected readonly days = computed<DayColumn[]>(() => {
    const today = dayKey(new Date());
    const headingFormat = this.formatter({ weekday: 'long', day: 'numeric' });
    const sessions = this.sessions.hasValue() ? this.sessions.value() : [];
    return this.week().days.map((key) => ({
      key,
      heading: headingFormat.format(startOfDay(key)),
      isToday: key === today,
      sessions: sessions.filter((session) => dayKey(session.startsAt) === key),
    }));
  });

  protected readonly isEmpty = computed(
    () => this.sessions.hasValue() && this.sessions.value().length === 0,
  );

  protected availabilityOf(sessionId: string) {
    return this.availabilityBySession().get(sessionId);
  }

  protected reserve(session: CalendarSession): void {
    this.run(session, this.bookings.book(session.id), (error) =>
      error.status === 409
        ? 'errorAlreadyBooked'
        : error.status === 422
          ? 'errorSessionClosed'
          : error.status === 403
            ? 'errorEmailNotVerified'
            : 'errorGeneric',
    );
  }

  protected cancel(session: CalendarSession): void {
    const booking = this.bookings.mine().get(session.id);
    if (!booking) {
      return;
    }
    this.run(session, this.bookings.cancel(booking.id), (error) =>
      error.status === 422 ? 'errorTooLate' : 'errorGeneric',
    );
  }

  /** Runs a booking action, then refreshes what the server now says, whatever happened. */
  private run(
    session: CalendarSession,
    action: Observable<void>,
    explain: (error: HttpErrorResponse) => TranslationKey,
    sessionsChanged = false,
  ): void {
    this.busyId.set(session.id);
    this.errors.update((errors) =>
      Object.fromEntries(Object.entries(errors).filter(([id]) => id !== session.id)),
    );
    const finish = () => {
      this.busyId.set(null);
      if (sessionsChanged) {
        this.sessions.reload();
      }
      this.availability.reload();
      this.bookings.refresh().subscribe({ error: () => undefined });
    };
    action.subscribe({
      next: finish,
      error: (error: unknown) => {
        const key = error instanceof HttpErrorResponse ? explain(error) : 'errorGeneric';
        this.errors.update((errors) => ({ ...errors, [session.id]: key }));
        finish();
      },
    });
  }

  /** Whoever leads a session does not book it (the server enforces it too). */
  protected leads(session: CalendarSession): boolean {
    return this.auth.user()?.id === session.instructorId;
  }

  /** Administrators only (the server checks): cancels the session and all its bookings. */
  /** Administrators manage any session; an instructor only the ones they lead. */
  protected canManage(session: CalendarSession): boolean {
    const user = this.auth.user();
    return this.auth.isAdmin() || (user?.role === 'INSTRUCTOR' && user.id === session.instructorId);
  }

  protected cancelSession(session: CalendarSession, scope: SessionScope = 'THIS'): void {
    this.run(
      session,
      this.adminApi
        .cancelSession(session.id, scope)
        .pipe(tap(() => this.toasts.success('toastSessionCancelled'))),
      (error) =>
        error.status === 403
          ? 'errorNoPermission'
          : error.status === 422
            ? 'errorSessionClosed'
            : 'errorGeneric',
      true, // the session itself changed, not just the counts
    );
  }

  protected previousWeek(): void {
    this.monday.update((monday) => addDays(monday, -7));
  }

  protected nextWeek(): void {
    this.monday.update((monday) => addDays(monday, 7));
  }

  protected goToToday(): void {
    this.monday.set(mondayOf(dayKey(new Date())));
  }

  private formatter(options: Intl.DateTimeFormatOptions): Intl.DateTimeFormat {
    return new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      ...options,
    });
  }
}
