import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { SessionApi } from '../../core/api/session.api';
import { CalendarSession } from '../../core/api/session.model';
import { AuthService } from '../../core/auth/auth.service';
import { BookingApi } from '../../core/booking/booking.api';
import { I18nService } from '../../core/i18n/i18n.service';
import { SALA_TIME_ZONE, dayKey } from '../../core/time/sala-time';

/** How far ahead the agenda looks. */
const DAYS_AHEAD = 14;

interface AgendaItem {
  readonly session: CalendarSession;
  readonly confirmed: number;
  readonly waiting: number;
}

interface AgendaDay {
  readonly key: string;
  readonly heading: string;
  readonly items: readonly AgendaItem[];
}

/**
 * What is coming up in the next two weeks and how full each session is: every session for an
 * administrator, only their own for an instructor. A way in to the management page.
 */
@Component({
  selector: 'app-agenda',
  imports: [RouterLink],
  templateUrl: './agenda.html',
  styleUrl: './agenda.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Agenda {
  protected readonly i18n = inject(I18nService);
  private readonly auth = inject(AuthService);
  private readonly sessionApi = inject(SessionApi);
  private readonly bookingApi = inject(BookingApi);

  protected readonly data = rxResource({
    stream: () => {
      const from = new Date();
      const to = new Date(from.getTime() + DAYS_AHEAD * 24 * 60 * 60 * 1000);
      return forkJoin({
        sessions: this.sessionApi.list(from, to),
        availability: this.bookingApi.availability(from, to),
      });
    },
  });

  protected readonly days = computed<readonly AgendaDay[]>(() => {
    if (!this.data.hasValue()) {
      return [];
    }
    const { sessions, availability } = this.data.value();
    const counts = new Map(availability.map((a) => [a.sessionId, a]));
    const user = this.auth.user();
    const mine = (session: CalendarSession) =>
      this.auth.isAdmin() || session.instructorId === user?.id;
    const byDay = new Map<string, AgendaItem[]>();
    for (const session of sessions.filter((s) => !s.cancelled && mine(s))) {
      const key = dayKey(session.startsAt);
      const count = counts.get(session.id);
      const list = byDay.get(key) ?? [];
      list.push({ session, confirmed: count?.confirmed ?? 0, waiting: count?.waiting ?? 0 });
      byDay.set(key, list);
    }
    return [...byDay.entries()]
      .sort(([a], [b]) => a.localeCompare(b))
      .map(([key, items]) => ({
        key,
        heading: this.heading(items[0].session.startsAt),
        items,
      }));
  });

  protected time(instant: Date): string {
    return new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      hour: '2-digit',
      minute: '2-digit',
    }).format(instant);
  }

  /** Full, and more people wanting in than there is room for. */
  protected isFull(item: AgendaItem): boolean {
    return item.confirmed >= item.session.capacity;
  }

  private heading(instant: Date): string {
    return new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      weekday: 'long',
      day: 'numeric',
      month: 'long',
    }).format(instant);
  }
}
