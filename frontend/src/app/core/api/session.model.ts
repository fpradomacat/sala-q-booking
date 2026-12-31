/** A session as the backend sends it (GET /api/sessions). */
export interface SessionDto {
  readonly id: string;
  readonly activityId: string;
  readonly activityName: string;
  readonly instructorId: string;
  readonly startsAt: string;
  readonly endsAt: string;
  readonly capacity: number;
  readonly status: 'SCHEDULED' | 'CANCELLED';
}

/** A session ready for the UI, with real dates instead of strings. */
export interface CalendarSession {
  readonly id: string;
  readonly activityName: string;
  readonly instructorId: string;
  readonly startsAt: Date;
  readonly endsAt: Date;
  readonly capacity: number;
  readonly cancelled: boolean;
}

export function toCalendarSession(dto: SessionDto): CalendarSession {
  return {
    id: dto.id,
    activityName: dto.activityName,
    instructorId: dto.instructorId,
    startsAt: new Date(dto.startsAt),
    endsAt: new Date(dto.endsAt),
    capacity: dto.capacity,
    cancelled: dto.status === 'CANCELLED',
  };
}
