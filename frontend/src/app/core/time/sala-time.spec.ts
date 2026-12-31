import { addDays, dayKey, instantAt, mondayOf, startOfDay, weekStartingOn } from './sala-time';

describe('sala-time', () => {
  it('finds the Monday of a week from any day', () => {
    expect(mondayOf('2027-01-11')).toBe('2027-01-11'); // Monday
    expect(mondayOf('2027-01-13')).toBe('2027-01-11'); // Wednesday
    expect(mondayOf('2027-01-17')).toBe('2027-01-11'); // Sunday
  });

  it('adds days across month and year boundaries', () => {
    expect(addDays('2027-01-31', 1)).toBe('2027-02-01');
    expect(addDays('2026-12-31', 1)).toBe('2027-01-01');
    expect(addDays('2027-01-01', -1)).toBe('2026-12-31');
  });

  it('starts a winter day at 00:00 local time (UTC+1)', () => {
    expect(startOfDay('2027-01-11').toISOString()).toBe('2027-01-10T23:00:00.000Z');
  });

  it('starts a summer day at 00:00 local time (UTC+2)', () => {
    expect(startOfDay('2027-07-12').toISOString()).toBe('2027-07-11T22:00:00.000Z');
  });

  it('knows which local day an instant belongs to', () => {
    // 23:30 UTC is already the next day in Madrid in winter.
    expect(dayKey(new Date('2027-01-10T23:30:00Z'))).toBe('2027-01-11');
    expect(dayKey(new Date('2027-01-10T22:30:00Z'))).toBe('2027-01-10');
  });

  it('builds a Monday to Sunday week with a half-open range', () => {
    const week = weekStartingOn('2027-01-11');

    expect(week.days).toEqual([
      '2027-01-11',
      '2027-01-12',
      '2027-01-13',
      '2027-01-14',
      '2027-01-15',
      '2027-01-16',
      '2027-01-17',
    ]);
    expect(week.from.toISOString()).toBe('2027-01-10T23:00:00.000Z');
    expect(week.to.toISOString()).toBe('2027-01-17T23:00:00.000Z');
  });

  it('handles the week where daylight saving starts (167 hours long)', () => {
    // Spain moves the clocks forward on Sunday 28 March 2027.
    const week = weekStartingOn('2027-03-22');
    const hours = (week.to.getTime() - week.from.getTime()) / 3_600_000;

    expect(hours).toBe(167);
    expect(week.to.toISOString()).toBe('2027-03-28T22:00:00.000Z');
  });

  it('handles the week where daylight saving ends (169 hours long)', () => {
    // Spain moves the clocks back on Sunday 31 October 2027.
    const week = weekStartingOn('2027-10-25');
    const hours = (week.to.getTime() - week.from.getTime()) / 3_600_000;

    expect(hours).toBe(169);
  });
});

describe('instantAt', () => {
  it('turns a wall-clock time of the room into the right instant in winter (UTC+1)', () => {
    expect(instantAt('2027-01-15', 18 * 60 + 30).toISOString()).toBe('2027-01-15T17:30:00.000Z');
  });

  it('and in summer (UTC+2)', () => {
    expect(instantAt('2027-07-15', 10 * 60).toISOString()).toBe('2027-07-15T08:00:00.000Z');
  });

  it('handles the day the clocks change', () => {
    // 2027-03-28: 02:00 jumps to 03:00. 10:00 that day is already summer time.
    expect(instantAt('2027-03-28', 10 * 60).toISOString()).toBe('2027-03-28T08:00:00.000Z');
    expect(instantAt('2027-03-27', 10 * 60).toISOString()).toBe('2027-03-27T09:00:00.000Z');
  });

  it('agrees with startOfDay at midnight', () => {
    expect(instantAt('2027-01-15', 0).getTime()).toBe(startOfDay('2027-01-15').getTime());
  });
});
