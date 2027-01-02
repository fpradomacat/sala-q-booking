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
