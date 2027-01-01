export interface Activity {
  readonly id: string;
  /** The instructor who owns it. */
  readonly ownerId: string;
  readonly name: string;
  readonly description: string;
  readonly defaultCapacity: number;
  readonly durationMinutes: number;
  /** Version of its picture; null without one. */
  readonly photoVersion: number | null;
}

export interface Room {
  readonly id: string;
  readonly name: string;
  readonly maxCapacity: number;
}

export interface NewActivity {
  readonly name: string;
  readonly description: string;
  readonly defaultCapacity: number;
  readonly durationMinutes: number;
}

export interface NewSession {
  /** An existing activity; or give `activityName` to type it. */
  readonly activityId?: string;
  /** The activity as its instructor types it: theirs with that name, or a new one. */
  readonly activityName?: string;
  /** How long the session lasts. */
  readonly durationMinutes?: number;
  /** Leave out while the centre has a single room. */
  readonly roomId?: string;
  readonly instructorId: string;
  /** ISO instant. */
  readonly startsAt: string;
  /** Leave out to use the activity's default. */
  readonly capacity?: number;
  /** Special indications, e-mailed to each person whose place is confirmed. */
  readonly instructions?: string;
  /** Leave out for a single session. */
  readonly recurrence?: Recurrence;
}

/** A series ends after `count` sessions or on `until` (a date), never both; with neither it never ends. */
export interface Recurrence {
  readonly type: 'ONCE' | 'WEEKLY' | 'MONTHLY';
  readonly count?: number;
  readonly until?: string;
}

/** What a change to a session of a series applies to. */
export type SessionScope = 'THIS' | 'THIS_AND_FOLLOWING';

/** One requested date that clashes with a session that already exists. */
export interface SchedulingConflict {
  readonly startsAt: string;
  readonly cause: 'ROOM' | 'INSTRUCTOR';
}

/** An account an administrator creates: verified from the start. */
export interface NewUser {
  readonly email: string;
  readonly firstName: string;
  readonly lastName: string;
  readonly phone: string;
  /** The initial password; the administrator hands it to the person. */
  readonly password: string;
  readonly role: 'CLIENT' | 'INSTRUCTOR' | 'ADMIN';
}
