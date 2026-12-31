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

  changeCapacity(sessionId: string, capacity: number): Observable<void> {
    return this.http.put<void>(`/api/sessions/${sessionId}/capacity`, { capacity });
  }

  /** Administrators can remove anybody, at any time (R9); the queue then moves up. */
  removeBooking(bookingId: string): Observable<void> {
    return this.http.delete<void>(`/api/bookings/${bookingId}`);
  }

  /** Administrators only: puts the person in, even above the session's capacity. */
  enrol(sessionId: string, clientId: string): Observable<{ id: string }> {
    return this.http.post<{ id: string }>(`/api/admin/sessions/${sessionId}/bookings`, {
      clientId,
    });
  }
}
