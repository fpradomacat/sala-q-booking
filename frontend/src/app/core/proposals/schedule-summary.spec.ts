import { TestBed } from '@angular/core/testing';
import { I18nService } from '../i18n/i18n.service';
import { duration, summariseSchedule } from './schedule-summary';

// Wednesday 14 January 2026, 15:30 Madrid time (UTC+1)
const FIRST = new Date('2026-01-14T14:30:00Z');
const ENDS = new Date('2026-01-14T15:30:00Z');
const week = (n: number) => new Date(FIRST.getTime() + n * 7 * 86_400_000);

describe('summariseSchedule', () => {
  let i18n: I18nService;
  const t = (key: Parameters<I18nService['t']>[0], params?: Record<string, string | number>) =>
    i18n.t(key, params);

  beforeEach(() => {
    i18n = TestBed.inject(I18nService);
  });

  it('says the day, the hours and the length, and that a series has no end date', () => {
    i18n.setLocale('es');
    const summary = summariseSchedule(
      { startsAt: [FIRST, week(1), week(2)], endsAt: ENDS, repeats: 'WEEKLY', openEnded: true },
      t,
      'es-ES',
    );

    expect(summary.when).toBe('Miércoles · 15:30 – 16:30 (1 h)');
    expect(summary.repeats).toBe('Cada semana · desde el 14 ene · sin fecha de fin');
  });

  it('counts the sessions of a series that does end', () => {
    i18n.setLocale('es');
    const summary = summariseSchedule(
      {
        startsAt: [FIRST, week(1), week(2), week(3)],
        endsAt: ENDS,
        repeats: 'WEEKLY',
        openEnded: false,
      },
      t,
      'es-ES',
    );

    expect(summary.repeats).toBe('Cada semana · del 14 ene al 4 feb · 4 sesiones');
  });

  it('gives the date of a single session', () => {
    i18n.setLocale('ca');
    const summary = summariseSchedule(
      { startsAt: [FIRST], endsAt: ENDS, repeats: 'ONCE', openEnded: false },
      t,
      'ca-ES',
    );

    expect(summary.when).toBe('Dimecres, 14 de gener · 15:30 – 16:30 (1 h)');
    expect(summary.repeats).toBe('Una sola vegada');
  });

  it('describes a monthly series by the weekday of the month', () => {
    i18n.setLocale('es');
    const summary = summariseSchedule(
      { startsAt: [FIRST], endsAt: ENDS, repeats: 'MONTHLY', openEnded: true },
      t,
      'es-ES',
    );

    expect(summary.repeats).toContain('Cada mes, el segundo miércoles');
  });

  it('writes lengths the way people say them', () => {
    expect(duration(60)).toBe('1 h');
    expect(duration(75)).toBe('1 h 15 min');
    expect(duration(45)).toBe('45 min');
  });
});
