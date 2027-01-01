import ca from './ca.json';
import es from './es.json';

/** The texts of the interface, one JSON file per language (Catalan first). See ADR-0016. */
export const translations = { ca, es } as const;

export type Locale = keyof typeof translations;
export const LOCALES: readonly Locale[] = ['ca', 'es'];

/** Every key the interface can ask for: the Catalan file is the reference. */
export type TranslationKey = keyof typeof ca;

// A Spanish text missing for a Catalan key is a compile error.
export const spanishIsComplete: Record<TranslationKey, string> = es;
