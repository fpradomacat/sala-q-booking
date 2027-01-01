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
  readonly activityDescription: string;
  readonly instructorName: string | null;
  /** The instructor wrote special indications; they are e-mailed when a place is confirmed. */
  readonly hasInstructions: boolean;
  /** Set when the instructor has a public photo. */
  readonly instructorPhotoVersion?: number | null;
  /** Set when there is a picture for this activity (the instructor's or the default). */
  readonly activityPhotoVersion?: number | null;
  /** Sessions created together by a recurrence share this id; null for a single session. */
  readonly seriesId?: string | null;
}

/** A session ready for the UI, with real dates instead of strings. */
export interface CalendarSession {
  readonly id: string;
  readonly activityId?: string;
  readonly activityName: string;
  readonly instructorId: string;
  readonly startsAt: Date;
  readonly endsAt: Date;
  readonly capacity: number;
  readonly cancelled: boolean;
  readonly activityDescription: string;
  readonly instructorName: string | null;
  readonly hasInstructions: boolean;
  readonly instructorPhotoVersion?: number | null;
  readonly activityPhotoVersion?: number | null;
  /** Sessions created together by a recurrence share this id; null for a single session. */
  readonly seriesId?: string | null;
}

export function toCalendarSession(dto: SessionDto): CalendarSession {
  return {
    id: dto.id,
    activityId: dto.activityId,
    activityName: dto.activityName,
    instructorId: dto.instructorId,
    startsAt: new Date(dto.startsAt),
    endsAt: new Date(dto.endsAt),
    capacity: dto.capacity,
    cancelled: dto.status === 'CANCELLED',
    activityDescription: dto.activityDescription,
    instructorName: dto.instructorName,
    hasInstructions: dto.hasInstructions,
    instructorPhotoVersion: dto.instructorPhotoVersion ?? null,
    activityPhotoVersion: dto.activityPhotoVersion ?? null,
    seriesId: dto.seriesId ?? null,
  };
}
