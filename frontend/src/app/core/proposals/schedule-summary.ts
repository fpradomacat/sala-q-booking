import { TranslationKey } from '../i18n/translations';
import { SALA_TIME_ZONE } from '../time/sala-time';
import { ProposalGroup } from './proposal.model';

type Translate = (key: TranslationKey, params?: Record<string, string | number>) => string;

/** A proposal's schedule in two plain phrases: when the class is, and how it repeats. */
export interface ScheduleSummary {
  /** "Wednesday · 15:30 – 16:30 (1 h)", with the date for a single session. */
  readonly when: string;
  /** "Every week · since 14 Jan · no end date". */
  readonly repeats: string;
}

const ORDINALS: readonly TranslationKey[] = [
  'ordinal1',
  'ordinal2',
  'ordinal3',
  'ordinal4',
  'ordinalLast',
];

export function summariseSchedule(
  group: Pick<ProposalGroup, 'startsAt' | 'endsAt' | 'repeats' | 'openEnded'>,
  t: Translate,
  locale: string,
): ScheduleSummary {
  const format = (options: Intl.DateTimeFormatOptions, date: Date) =>
    new Intl.DateTimeFormat(locale, { timeZone: SALA_TIME_ZONE, ...options }).format(date);
  const first = group.startsAt[0];
  const time = { hour: '2-digit', minute: '2-digit' } as const;
  const range = `${format(time, first)} – ${format(time, group.endsAt)} (${duration(
    (group.endsAt.getTime() - first.getTime()) / 60000,
  )})`;
  const weekday = format({ weekday: 'long' }, first);

  if (group.repeats === 'ONCE') {
    return {
      when: `${capitalise(format({ weekday: 'long', day: 'numeric', month: 'long' }, first))} · ${range}`,
      repeats: t('onceOnly'),
    };
  }

  const every =
    group.repeats === 'WEEKLY'
      ? t('everyWeek')
      : t('everyMonth', { nth: t(ORDINALS[nthOfMonth(first, format)]), weekday });
  const short = { day: 'numeric', month: 'short' } as const;
  const span = group.openEnded
    ? `${t('sinceDate', { date: format(short, first) })} · ${t('noEndDate')}`
    : `${t('untilRange', {
        from: format(short, first),
        to: format(short, group.startsAt[group.startsAt.length - 1]),
      })} · ${t('sessionsCount', { n: group.startsAt.length })}`;
  return { when: `${capitalise(weekday)} · ${range}`, repeats: `${every} · ${span}` };
}

/** Which weekday of the month it is (0 = the first ... 4 = the last, for the fifth). */
function nthOfMonth(
  date: Date,
  format: (options: Intl.DateTimeFormatOptions, date: Date) => string,
): number {
  const day = Number(format({ day: 'numeric' }, date));
  return Math.min(Math.floor((day - 1) / 7), 4);
}

/** 60 → "1 h", 75 → "1 h 15 min", 45 → "45 min". */
export function duration(minutes: number): string {
  const hours = Math.floor(minutes / 60);
  const rest = Math.round(minutes % 60);
  return [hours > 0 ? `${hours} h` : '', rest > 0 ? `${rest} min` : ''].filter(Boolean).join(' ');
}

function capitalise(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}
