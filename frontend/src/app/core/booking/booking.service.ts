import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { Observable, map, switchMap, tap } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { BookingApi } from './booking.api';
import { ToastService } from '../toast/toast.service';
import { MyBooking, isActive } from './booking.model';

/** The signed-in person's active bookings, by session, kept in step with the server. */
@Injectable({ providedIn: 'root' })
export class BookingService {
  private readonly api = inject(BookingApi);
  private readonly auth = inject(AuthService);
  private readonly toasts = inject(ToastService);
  private readonly bySession = signal<ReadonlyMap<string, MyBooking>>(new Map());

  /** At most one active booking per session (the server enforces it). */
  readonly mine = computed(() => this.bySession());

  constructor() {
    effect(() => {
      if (this.auth.isAuthenticated()) {
        untracked(() => this.refresh().subscribe({ error: () => undefined }));
      } else {
        this.bySession.set(new Map());
      }
    });
  }

  refresh(): Observable<void> {
    return this.api.mine().pipe(
      tap((bookings) =>
        this.bySession.set(new Map(bookings.filter(isActive).map((b) => [b.sessionId, b]))),
      ),
      map(() => undefined),
    );
  }

  /** Books (or joins the waiting list) and then reloads the list. */
  book(sessionId: string): Observable<void> {
    return this.api.book(sessionId).pipe(
      tap((booking) =>
        this.toasts.success(booking.status === 'WAITLISTED' ? 'toastWaitlisted' : 'toastBooked'),
      ),
      switchMap(() => this.refresh()),
    );
  }

  cancel(bookingId: string): Observable<void> {
    return this.api.cancel(bookingId).pipe(
      tap(() => this.toasts.success('toastBookingCancelled')),
      switchMap(() => this.refresh()),
    );
  }
}
