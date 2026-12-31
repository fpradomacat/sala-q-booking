import { BookingStatus } from '../booking/booking.model';

/** One person on a session's roster (GET /api/sessions/{id}/roster). */
export interface RosterEntry {
  readonly bookingId: string;
  readonly clientId: string;
  readonly displayName: string;
  /** Only administrators receive it. */
  readonly email: string | null;
  readonly status: Extract<BookingStatus, 'CONFIRMED' | 'WAITLISTED'>;
  readonly position: number;
}

export interface Roster {
  readonly sessionId: string;
  readonly startsAt: string;
  readonly capacity: number;
  /** The most people the room holds: the limit even administrators cannot pass. */
  readonly roomMaxCapacity: number;
  readonly cancelled: boolean;
  readonly entries: readonly RosterEntry[];
}
