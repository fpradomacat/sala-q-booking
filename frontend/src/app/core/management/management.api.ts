import { SessionScope } from '../admin/admin.model';
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { SessionDto } from '../api/session.model';
import { Roster } from './management.model';

/** What administrators and instructors do to a session they run. */
@Injectable({ providedIn: 'root' })
export class ManagementApi {
  private readonly http = inject(HttpClient);

  session(sessionId: string): Observable<SessionDto> {
    return this.http.get<SessionDto>(`/api/sessions/${sessionId}`);
  }

  roster(sessionId: string): Observable<Roster> {
    return this.http.get<Roster>(`/api/sessions/${sessionId}/roster`);
  }

  changeCapacity(
    sessionId: string,
    capacity: number,
    scope: SessionScope = 'THIS',
  ): Observable<void> {
    return this.http.put<void>(
      `/api/sessions/${sessionId}/capacity`,
      { capacity },
      { params: scope === 'THIS' ? {} : { scope } },
    );
  }

  /** An empty text removes the indications. */
  changeInstructions(
    sessionId: string,
    instructions: string,
    scope: SessionScope = 'THIS',
  ): Observable<void> {
    return this.http.put<void>(
      `/api/sessions/${sessionId}/instructions`,
      { instructions },
      { params: scope === 'THIS' ? {} : { scope } },
    );
  }

  /** Administrators and the session's instructor can remove anybody (R9); the queue then moves up. */
  removeBooking(bookingId: string): Observable<void> {
    return this.http.delete<void>(`/api/bookings/${bookingId}`);
  }

  /** Administrators and the session's instructor: puts the person in, even above the capacity. */
  enrol(sessionId: string, clientId: string): Observable<{ id: string }> {
    return this.http.post<{ id: string }>(`/api/sessions/${sessionId}/roster`, { clientId });
  }

  /** Names only (instructors do not see e-mails); needs a couple of letters typed. */
  people(text: string): Observable<{ id: string; displayName: string }[]> {
    return this.http.get<{ id: string; displayName: string }[]>('/api/instructor/people', {
      params: { q: text.trim() },
    });
  }
}
