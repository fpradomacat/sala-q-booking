export type BookingStatus = 'CONFIRMED' | 'WAITLISTED' | 'CANCELLED' | 'CANCELLED_BY_STUDIO';

/** A booking of the signed-in person (GET /api/me/bookings). */
export interface MyBooking {
  readonly id: string;
  readonly sessionId: string;
  readonly startsAt: string;
  readonly status: BookingStatus;
  /** Null only if the activity is no longer known. */
  readonly activityName: string | null;
  /** 1 = next to be promoted; null unless on the waiting list. */
  readonly waitlistPosition: number | null;
}

/** How full a session is (GET /api/sessions/availability): counts only, nobody's name. */
export interface Availability {
  readonly sessionId: string;
  readonly confirmed: number;
  readonly waiting: number;
}

/** A booking that still holds a spot or a place in the queue. */
export function isActive(booking: MyBooking): boolean {
  return booking.status === 'CONFIRMED' || booking.status === 'WAITLISTED';
}
