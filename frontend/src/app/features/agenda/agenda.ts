import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { map, of, switchMap } from 'rxjs';
import { SessionApi } from '../../core/api/session.api';
import { CalendarSession } from '../../core/api/session.model';
import { BookingApi } from '../../core/booking/booking.api';
import { Availability } from '../../core/booking/booking.model';
import { Pager } from '../../shared/pager/pager';
import { I18nService } from '../../core/i18n/i18n.service';
import { SALA_TIME_ZONE, dayKey } from '../../core/time/sala-time';

/** Sessions per page of the agenda. */
const PAGE_SIZE = 20;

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
 * What is coming up, a page at a time, and how full each session is: every session for an
 * administrator, only their own for an instructor. A way in to the management page.
 */
@Component({
  selector: 'app-agenda',
  imports: [RouterLink, Pager],
  templateUrl: './agenda.html',
  styleUrl: './agenda.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Agenda {
  protected readonly i18n = inject(I18nService);
  private readonly sessionApi = inject(SessionApi);
  private readonly bookingApi = inject(BookingApi);

  protected readonly page = signal(0);

  /** One page of upcoming sessions (the server already leaves out the ones that are not theirs). */
  protected readonly data = rxResource({
    params: () => this.page(),
    stream: ({ params: page }) =>
      this.sessionApi.upcoming(page, PAGE_SIZE).pipe(
        switchMap((result) => {
          if (result.items.length === 0) {
            return of({ result, availability: [] as Availability[] });
          }
          const from = result.items[0].startsAt;
          const last = result.items[result.items.length - 1].startsAt;
          return this.bookingApi
            .availability(from, new Date(last.getTime() + 1))
            .pipe(map((availability) => ({ result, availability })));
        }),
      ),
  });

  protected readonly days = computed<readonly AgendaDay[]>(() => {
    if (!this.data.hasValue()) {
      return [];
    }
    const { result, availability } = this.data.value();
    const sessions = result.items;
    const counts = new Map(availability.map((a) => [a.sessionId, a]));
    const byDay = new Map<string, AgendaItem[]>();
    for (const session of sessions) {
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

  /** How full, as a percentage for the little bar. */
  protected fill(item: AgendaItem): number {
    return Math.min(100, Math.round((item.confirmed / Math.max(item.session.capacity, 1)) * 100));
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
