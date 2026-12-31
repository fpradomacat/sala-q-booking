export interface Activity {
  readonly id: string;
  readonly name: string;
  readonly description: string;
  readonly defaultCapacity: number;
  readonly durationMinutes: number;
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
  readonly activityId: string;
  readonly roomId: string;
  readonly instructorId: string;
  /** ISO instant. */
  readonly startsAt: string;
  /** Leave out to use the activity's default. */
  readonly capacity?: number;
}
