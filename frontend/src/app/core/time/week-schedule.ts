import { addDays, mondayOf } from './sala-time';

/** Minutes since midnight of an "HH:MM" value. */
export function minutesOf(value: string): number {
  const [hours, minutes] = value.split(':').map(Number);
  return hours * 60 + minutes;
}

/** How long a stretch is, for people: "1h", "1h 15min", "45min"; empty when it is not positive. */
export function formatDuration(totalMinutes: number): string {
  if (!Number.isFinite(totalMinutes) || totalMinutes <= 0) {
    return '';
  }
  const hours = Math.floor(totalMinutes / 60);
  const minutes = totalMinutes % 60;
  return [hours > 0 ? `${hours}h` : '', minutes > 0 ? `${minutes}min` : '']
    .filter(Boolean)
    .join(' ');
}

/** The length between two "HH:MM" times, or 0 when either is missing. */
export function minutesBetween(start: string, end: string): number {
  return start && end ? minutesOf(end) - minutesOf(start) : 0;
}

/**
 * The first day, on or after `fromKey` (`YYYY-MM-DD`), that falls on the given weekday, where
 * 0 is Monday and 6 is Sunday.
 */
export function firstDayOnOrAfter(fromKey: string, weekday: number): string {
  const candidate = addDays(mondayOf(fromKey), weekday);
  return candidate < fromKey ? addDays(candidate, 7) : candidate;
}

/** A time ("HH:MM") moved forward by some minutes, never past the end of the day. */
export function addMinutesTo(time: string, minutes: number): string {
  if (!/^\d{2}:\d{2}$/.test(time)) {
    return '';
  }
  const total = Math.min(minutesOf(time) + minutes, 23 * 60 + 59);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(Math.floor(total / 60))}:${pad(total % 60)}`;
}
