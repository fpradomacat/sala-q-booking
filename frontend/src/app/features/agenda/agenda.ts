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
import { AdminApi } from '../../core/admin/admin.api';
import { SessionScope } from '../../core/admin/admin.model';
import { AuthService } from '../../core/auth/auth.service';
import { ToastService } from '../../core/toast/toast.service';
import { TranslationKey } from '../../core/i18n/translations';
import { ScheduleForm } from '../admin/schedule-form';

/** Sessions per page of the agenda. */
const PAGE_SIZE = 20;
const SEARCH_DELAY_MS = 300;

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
  imports: [RouterLink, Pager, ScheduleForm],
  templateUrl: './agenda.html',
  styleUrl: './agenda.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Agenda {
  protected readonly i18n = inject(I18nService);
  private readonly sessionApi = inject(SessionApi);
  private readonly bookingApi = inject(BookingApi);
  private readonly adminApi = inject(AdminApi);
  private readonly toasts = inject(ToastService);
  protected readonly auth = inject(AuthService);

  protected readonly page = signal(0);
  /** What is being looked for (the activity's name); the list follows a moment after typing stops. */
  protected readonly search = signal('');
  private typing: ReturnType<typeof setTimeout> | undefined;

  protected onSearch(event: Event): void {
    const text = (event.target as HTMLInputElement).value;
    clearTimeout(this.typing);
    this.typing = setTimeout(() => {
      this.page.set(0);
      this.search.set(text);
    }, SEARCH_DELAY_MS);
  }

  /** Administrators put sessions on the calendar and cancel them from here. */
  protected readonly activities = rxResource({
    params: () => this.auth.isAdmin() || undefined,
    stream: () => this.adminApi.activities(),
  });
  protected readonly rooms = rxResource({
    params: () => this.auth.isAdmin() || undefined,
    stream: () => this.adminApi.rooms(),
  });
  protected readonly showForm = signal(false);
  protected readonly confirmingCancel = signal<string | null>(null);
  protected readonly error = signal<TranslationKey | null>(null);

  protected onScheduled(): void {
    this.showForm.set(false);
    this.data.reload();
  }

  protected cancel(id: string, scope: SessionScope = 'THIS'): void {
    this.error.set(null);
    this.adminApi.cancelSession(id, scope).subscribe({
      next: () => {
        this.confirmingCancel.set(null);
        this.toasts.success('toastSessionCancelled');
        this.data.reload();
      },
      error: () => {
        this.confirmingCancel.set(null);
        this.error.set('errorGeneric');
      },
    });
  }

  /** One page of upcoming sessions (the server already leaves out the ones that are not theirs). */
  protected readonly data = rxResource({
    params: () => ({ page: this.page(), search: this.search() }),
    stream: ({ params }) =>
      this.sessionApi.upcoming(params.page, PAGE_SIZE, params.search).pipe(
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
