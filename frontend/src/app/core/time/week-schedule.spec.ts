import { addMinutesTo, firstDayOnOrAfter, formatDuration, minutesBetween } from './week-schedule';

describe('formatDuration', () => {
  it('writes hours and minutes the short way', () => {
    expect(formatDuration(60)).toBe('1h');
    expect(formatDuration(75)).toBe('1h 15min');
    expect(formatDuration(45)).toBe('45min');
    expect(formatDuration(150)).toBe('2h 30min');
  });

  it('writes nothing for a length that makes no sense', () => {
    expect(formatDuration(0)).toBe('');
    expect(formatDuration(-15)).toBe('');
    expect(formatDuration(NaN)).toBe('');
  });
});

describe('minutesBetween', () => {
  it('is the length between two times, and 0 while one is missing', () => {
    expect(minutesBetween('18:30', '19:45')).toBe(75);
    expect(minutesBetween('', '19:45')).toBe(0);
    expect(minutesBetween('18:30', '')).toBe(0);
    expect(minutesBetween('19:00', '18:00')).toBe(-60);
  });
});

describe('firstDayOnOrAfter', () => {
  // 2027-01-06 is a Wednesday.
  it('keeps the day itself when it already falls on the weekday', () => {
    expect(firstDayOnOrAfter('2027-01-06', 2)).toBe('2027-01-06');
  });

  it('finds the next day with that weekday, within the same week or the next', () => {
    expect(firstDayOnOrAfter('2027-01-06', 4)).toBe('2027-01-08'); // Friday
    expect(firstDayOnOrAfter('2027-01-06', 0)).toBe('2027-01-11'); // Monday
    expect(firstDayOnOrAfter('2027-01-06', 6)).toBe('2027-01-10'); // Sunday
  });

  it('crosses the end of the month and of the year', () => {
    expect(firstDayOnOrAfter('2026-12-30', 0)).toBe('2027-01-04');
  });
});

describe('addMinutesTo', () => {
  it('moves a time forward and stops at the end of the day', () => {
    expect(addMinutesTo('18:30', 60)).toBe('19:30');
    expect(addMinutesTo('09:45', 60)).toBe('10:45');
    expect(addMinutesTo('23:30', 60)).toBe('23:59');
  });

  it('gives nothing for a time that is not complete', () => {
    expect(addMinutesTo('', 60)).toBe('');
  });
});
