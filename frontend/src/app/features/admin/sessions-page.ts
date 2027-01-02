import { SessionScope } from '../../core/admin/admin.model';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { AdminApi } from '../../core/admin/admin.api';
import { SessionApi } from '../../core/api/session.api';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { SALA_TIME_ZONE } from '../../core/time/sala-time';
import { Pager } from '../../shared/pager/pager';
import { ScheduleForm } from './schedule-form';

/** How far ahead the table looks: the booking horizon. */
const PAGE_SIZE = 20;
const SEARCH_DELAY_MS = 300;

/** Upcoming sessions, with scheduling and cancelling. */
@Component({
  selector: 'app-sessions-page',
  imports: [RouterLink, ScheduleForm, Pager],
  templateUrl: './sessions-page.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SessionsPage {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(AdminApi);
  private readonly sessionApi = inject(SessionApi);

  protected readonly page = signal(0);
  /** What is being looked for (the activity's name); the list follows a moment after typing stops. */
  protected readonly search = signal('');
  private typing: ReturnType<typeof setTimeout> | undefined;
  protected readonly sessions = rxResource({
    params: () => ({ page: this.page(), search: this.search() }),
    stream: ({ params }) => this.sessionApi.upcoming(params.page, PAGE_SIZE, params.search),
  });

  protected onSearch(event: Event): void {
    const text = (event.target as HTMLInputElement).value;
    clearTimeout(this.typing);
    this.typing = setTimeout(() => {
      this.page.set(0);
      this.search.set(text);
    }, SEARCH_DELAY_MS);
  }

  protected readonly activities = rxResource({ stream: () => this.api.activities() });
  protected readonly rooms = rxResource({ stream: () => this.api.rooms() });

  protected readonly showForm = signal(false);
  protected readonly confirmingCancel = signal<string | null>(null);
  protected readonly message = signal<TranslationKey | null>(null);
  protected readonly error = signal<TranslationKey | null>(null);

  /** "Dimarts 5 de gener": the day in words, without commas or dots. */
  protected day(instant: Date): string {
    const locale = this.i18n.intlLocale();
    const weekday = new Intl.DateTimeFormat(locale, { timeZone: SALA_TIME_ZONE, weekday: 'long' })
      .format(instant)
      .replace(/^./, (first) => first.toUpperCase());
    const date = new Intl.DateTimeFormat(locale, {
      timeZone: SALA_TIME_ZONE,
      day: 'numeric',
      month: 'long',
    }).format(instant);
    return `${weekday} ${date}`;
  }

  /** "19:00 h" */
  protected time(instant: Date): string {
    return `${new Intl.DateTimeFormat(this.i18n.intlLocale(), {
      timeZone: SALA_TIME_ZONE,
      hour: '2-digit',
      minute: '2-digit',
    }).format(instant)} h`;
  }

  protected onScheduled(): void {
    this.showForm.set(false);
    this.error.set(null);
    this.message.set('sessionScheduled');
    this.sessions.reload();
  }

  protected cancel(id: string, scope: SessionScope = 'THIS'): void {
    this.message.set(null);
    this.error.set(null);
    this.api.cancelSession(id, scope).subscribe({
      next: () => {
        this.confirmingCancel.set(null);
        this.message.set('sessionCancelledDone');
        this.sessions.reload();
      },
      error: (failure: unknown) => {
        this.confirmingCancel.set(null);
        this.error.set(
          failure instanceof HttpErrorResponse && failure.status === 403
            ? 'errorNoPermission'
            : 'errorGeneric',
        );
      },
    });
  }
}
