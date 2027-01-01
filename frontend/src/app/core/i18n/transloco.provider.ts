import { isDevMode } from '@angular/core';
import { provideTransloco, Translation, TranslocoLoader } from '@jsverse/transloco';
import { Observable, of } from 'rxjs';
import { Locale, LOCALES, translations } from './translations';

/** Both languages are bundled: they are small, and the page never waits to show its texts. */
class BundledTranslations implements TranslocoLoader {
  getTranslation(lang: string): Observable<Translation> {
    return of(translations[lang as Locale]);
  }
}

export const provideI18n = () =>
  provideTransloco({
    config: {
      availableLangs: [...LOCALES],
      defaultLang: 'ca',
      fallbackLang: 'ca',
      reRenderOnLangChange: true,
      prodMode: !isDevMode(),
    },
    loader: BundledTranslations,
  });
