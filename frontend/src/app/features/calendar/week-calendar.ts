import { rxResource } from '@angular/core/rxjs-interop';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { SessionApi } from '../../core/api/session.api';
import { CalendarSession } from '../../core/api/session.model';
import { I18nService } from '../../core/i18n/i18n.service';
import {
  SALA_TIME_ZONE,
  addDays,
  dayKey,
  mondayOf,
  startOfDay,
  weekStartingOn,
} from '../../core/time/sala-time';

interface DayColumn {
  readonly key: string;
  readonly heading: string;
  readonly isToday: boolean;
  readonly sessions: readonly CalendarSession[];
}

/** Weekly calendar of sessions, Monday to Sunday, in the room's time zone. */
@Component({
  selector: 'app-week-calendar',
  templateUrl: './week-calendar.html',
  styleUrl: './week-calendar.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WeekCalendar {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(SessionApi);

  private readonly monday = signal(mondayOf(dayKey(new Date())));
  private readonly week = computed(() => weekStartingOn(this.monday()));

  protected readonly sessions = rxResource({
    params: () => this.week(),
    stream: ({ params: week }) => this.api.list(week.from, week.to),
  });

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

  protected previousWeek(): void {
    this.monday.update((monday) => addDays(monday, -7));
  }

  protected nextWeek(): void {
    this.monday.update((monday) => addDays(monday, 7));
  }

  protected goToToday(): void {
    this.monday.set(mondayOf(dayKey(new Date())));
  }

  protected time(instant: Date): string {
    return this.formatter({ hour: '2-digit', minute: '2-digit' }).format(instant);
  }

  private formatter(options: Intl.DateTimeFormatOptions): Intl.DateTimeFormat {
    return new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      ...options,
    });
  }
}
