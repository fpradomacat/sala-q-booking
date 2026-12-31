const ca = {
  appTitle: 'Sala Q',
  language: 'Idioma',
  calendarTitle: 'Calendari de sessions',
  weekRange: 'Setmana del {from} al {to}',
  previousWeek: 'Setmana anterior',
  nextWeek: 'Setmana següent',
  today: 'Avui',
  noSessions: 'Cap sessió programada',
  loading: 'Carregant sessions…',
  loadError: "No s'han pogut carregar les sessions.",
  retry: 'Torna-ho a provar',
  capacity: 'Aforament: {count}',
  cancelled: 'Cancel·lada',
} as const;

export type TranslationKey = keyof typeof ca;

// Typed against the Catalan keys: a missing Spanish key is a compile error.
const es: Record<TranslationKey, string> = {
  appTitle: 'Sala Q',
  language: 'Idioma',
  calendarTitle: 'Calendario de sesiones',
  weekRange: 'Semana del {from} al {to}',
  previousWeek: 'Semana anterior',
  nextWeek: 'Semana siguiente',
  today: 'Hoy',
  noSessions: 'No hay sesiones programadas',
  loading: 'Cargando sesiones…',
  loadError: 'No se han podido cargar las sesiones.',
  retry: 'Reintentar',
  capacity: 'Aforo: {count}',
  cancelled: 'Cancelada',
};

export const translations = { ca, es } as const;

export type Locale = keyof typeof translations;
export const LOCALES: readonly Locale[] = ['ca', 'es'];
