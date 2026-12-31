import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Availability, BookingStatus, MyBooking } from './booking.model';

/** Thin client of the booking endpoints. */
@Injectable({ providedIn: 'root' })
export class BookingApi {
  private readonly http = inject(HttpClient);

  availability(from: Date, to: Date): Observable<Availability[]> {
    const params = new HttpParams().set('from', from.toISOString()).set('to', to.toISOString());
    return this.http.get<Availability[]>('/api/sessions/availability', { params });
  }

  mine(): Observable<MyBooking[]> {
    return this.http.get<MyBooking[]>('/api/me/bookings');
  }

  book(sessionId: string): Observable<{ id: string; status: BookingStatus }> {
    return this.http.post<{ id: string; status: BookingStatus }>(
      `/api/sessions/${sessionId}/bookings`,
      null,
    );
  }

  cancel(bookingId: string): Observable<void> {
    return this.http.delete<void>(`/api/bookings/${bookingId}`);
  }
}
