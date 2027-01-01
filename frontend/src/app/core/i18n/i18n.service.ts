import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { TranslocoService } from '@jsverse/transloco';
import { Locale, LOCALES, TranslationKey } from './translations';

const STORAGE_KEY = 'sala-q.locale';
const DEFAULT_LOCALE: Locale = 'ca';

/**
 * The interface's language and its texts. Transloco does the translating and interpolation;
 * this service keeps the language as a signal and the keys typed. See ADR-0016.
 */
@Injectable({ providedIn: 'root' })
export class I18nService {
  private readonly transloco = inject(TranslocoService);

  readonly locale = signal<Locale>(this.initialLocale());

  /** BCP 47 tag for `Intl` formatting. */
  readonly intlLocale = computed(() => (this.locale() === 'ca' ? 'ca-ES' : 'es-ES'));

  constructor() {
    // Loaders answer at once (the files are bundled), so every text is ready before the first read.
    LOCALES.forEach((locale) => this.transloco.load(locale).subscribe());
    effect(() => {
      const locale = this.locale();
      this.transloco.setActiveLang(locale);
      document.documentElement.lang = locale;
      localStorage.setItem(STORAGE_KEY, locale);
    });
  }

  setLocale(locale: Locale): void {
    this.locale.set(locale);
  }

  /** Translates a key; reads the locale signal, so templates update on change. */
  t(key: TranslationKey, params: Record<string, string | number> = {}): string {
    return this.transloco.translate(key, params, this.locale());
  }

  private initialLocale(): Locale {
    const saved = localStorage.getItem(STORAGE_KEY);
    return LOCALES.find((locale) => locale === saved) ?? DEFAULT_LOCALE;
  }
}
