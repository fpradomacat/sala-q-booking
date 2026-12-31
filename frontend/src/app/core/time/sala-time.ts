/**
 * Calendar maths in the room's own time zone.
 *
 * Sessions are stored as instants, but people reason in the local wall-clock of
 * the venue, so "Monday" and "today" must not depend on the visitor's time zone.
 * Days are identified by a `YYYY-MM-DD` key.
 */
export const SALA_TIME_ZONE = 'Europe/Madrid';

const dayKeyFormat = new Intl.DateTimeFormat('en-CA', {
  timeZone: SALA_TIME_ZONE,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
});

const wallClockFormat = new Intl.DateTimeFormat('en-US', {
  timeZone: SALA_TIME_ZONE,
  hourCycle: 'h23',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  second: '2-digit',
});

export interface Week {
  /** Monday at 00:00 (inclusive), as an instant. */
  readonly from: Date;
  /** The next Monday at 00:00 (exclusive), as an instant. */
  readonly to: Date;
  /** The seven day keys, Monday to Sunday. */
  readonly days: readonly string[];
}

/** The `YYYY-MM-DD` day an instant falls on in the room's time zone. */
export function dayKey(instant: Date): string {
  return dayKeyFormat.format(instant);
}

export function addDays(key: string, amount: number): string {
  const [year, month, day] = parseKey(key);
  return new Date(Date.UTC(year, month - 1, day + amount)).toISOString().slice(0, 10);
}

/** The Monday of the week that contains the given day. */
export function mondayOf(key: string): string {
  const [year, month, day] = parseKey(key);
  const weekday = new Date(Date.UTC(year, month - 1, day)).getUTCDay(); // 0 = Sunday
  return addDays(key, -((weekday + 6) % 7));
}

/** The instant at which the given day starts in the room's time zone. */
export function startOfDay(key: string): Date {
  return instantAt(key, 0);
}

/**
 * The instant at which the wall clock of the room shows the given day and minute of the
 * day (for example 18:30 is 1110). This is how a time typed by an admin becomes an instant,
 * whatever time zone their browser is in.
 */
export function instantAt(key: string, minuteOfDay: number): Date {
  const [year, month, day] = parseKey(key);
  const asUtc = Date.UTC(year, month - 1, day, 0, minuteOfDay);
  // The offset depends on the very instant we are looking for, so refine twice.
  let instant = asUtc - offsetMinutes(new Date(asUtc)) * 60_000;
  instant = asUtc - offsetMinutes(new Date(instant)) * 60_000;
  return new Date(instant);
}

export function weekStartingOn(monday: string): Week {
  return {
    from: startOfDay(monday),
    to: startOfDay(addDays(monday, 7)),
    days: Array.from({ length: 7 }, (_, index) => addDays(monday, index)),
  };
}

function parseKey(key: string): [number, number, number] {
  const [year, month, day] = key.split('-').map(Number);
  return [year, month, day];
}

/** Offset of the room's time zone from UTC at a given instant, in minutes. */
function offsetMinutes(at: Date): number {
  const parts = Object.fromEntries(
    wallClockFormat.formatToParts(at).map((part) => [part.type, part.value]),
  );
  const wallClockAsUtc = Date.UTC(
    Number(parts['year']),
    Number(parts['month']) - 1,
    Number(parts['day']),
    Number(parts['hour']),
    Number(parts['minute']),
    Number(parts['second']),
  );
  const instantWithoutMillis = Math.floor(at.getTime() / 1000) * 1000;
  return (wallClockAsUtc - instantWithoutMillis) / 60_000;
}
