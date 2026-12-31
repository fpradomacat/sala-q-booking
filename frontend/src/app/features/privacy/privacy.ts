import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';

interface Section {
  readonly title: TranslationKey;
  readonly body: TranslationKey;
}

/**
 * The privacy policy. The wording lives in the translation files; it is a draft that the
 * business owner must review (see the notice at the top of the page) before real use.
 */
@Component({
  selector: 'app-privacy',
  templateUrl: './privacy.html',
  styleUrl: './privacy.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Privacy {
  protected readonly i18n = inject(I18nService);

  protected readonly sections: readonly Section[] = [
    { title: 'privacyControllerTitle', body: 'privacyControllerBody' },
    { title: 'privacyDataTitle', body: 'privacyDataBody' },
    { title: 'privacyPurposeTitle', body: 'privacyPurposeBody' },
    { title: 'privacyStorageTitle', body: 'privacyStorageBody' },
    { title: 'privacyRightsTitle', body: 'privacyRightsBody' },
  ];
}
