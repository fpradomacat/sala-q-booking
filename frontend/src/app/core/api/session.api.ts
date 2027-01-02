import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { Page } from './page.model';
import { CalendarSession, SessionDto, toCalendarSession } from './session.model';

@Injectable({ providedIn: 'root' })
export class SessionApi {
  private readonly http = inject(HttpClient);

  /** One session, public like the calendar. */
  get(id: string): Observable<CalendarSession> {
    return this.http.get<SessionDto>(`/api/sessions/${id}`).pipe(map(toCalendarSession));
  }

  /** The agenda: what is coming up, a page at a time (staff only: admins all, instructors their own). */
  upcoming(page: number, size: number, search = ''): Observable<Page<CalendarSession>> {
    let params = new HttpParams().set('page', page).set('size', size);
    if (search.trim()) {
      params = params.set('q', search.trim());
    }
    return this.http
      .get<Page<SessionDto>>('/api/sessions/upcoming', { params })
      .pipe(map((result) => ({ ...result, items: result.items.map(toCalendarSession) })));
  }

  /** Sessions starting in `[from, to)`, ordered by start time. */
  list(from: Date, to: Date): Observable<CalendarSession[]> {
    const params = new HttpParams().set('from', from.toISOString()).set('to', to.toISOString());
    return this.http
      .get<SessionDto[]>('/api/sessions', { params })
      .pipe(map((sessions) => sessions.map(toCalendarSession)));
  }
}
