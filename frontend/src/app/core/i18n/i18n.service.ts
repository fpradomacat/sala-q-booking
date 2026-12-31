import { Injectable, computed, effect, signal } from '@angular/core';
import { Locale, LOCALES, TranslationKey, translations } from './translations';

const STORAGE_KEY = 'sala-q.locale';
const DEFAULT_LOCALE: Locale = 'ca';

/** Minimal runtime i18n: Catalan first, Spanish second. See ADR-0004. */
@Injectable({ providedIn: 'root' })
export class I18nService {
  readonly locale = signal<Locale>(this.initialLocale());

  /** BCP 47 tag for `Intl` formatting. */
  readonly intlLocale = computed(() => (this.locale() === 'ca' ? 'ca-ES' : 'es-ES'));

  constructor() {
    effect(() => {
      const locale = this.locale();
      document.documentElement.lang = locale;
      localStorage.setItem(STORAGE_KEY, locale);
    });
  }

  setLocale(locale: Locale): void {
    this.locale.set(locale);
  }

  /** Translates a key; reads the locale signal, so templates update on change. */
  t(key: TranslationKey, params: Record<string, string | number> = {}): string {
    const template: string = translations[this.locale()][key];
    return template.replace(/\{(\w+)\}/g, (_, name: string) => String(params[name] ?? `{${name}}`));
  }

  private initialLocale(): Locale {
    const saved = localStorage.getItem(STORAGE_KEY);
    return LOCALES.find((locale) => locale === saved) ?? DEFAULT_LOCALE;
  }
}
