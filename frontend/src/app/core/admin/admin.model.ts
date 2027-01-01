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
  /** Special indications, e-mailed to each person whose place is confirmed. */
  readonly instructions?: string;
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
