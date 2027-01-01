import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { AuthApi } from '../../core/auth/auth.api';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';

/** Reminds a signed-in client that they cannot book until they confirm their e-mail. */
@Component({
  selector: 'app-verify-banner',
  templateUrl: './verify-banner.html',
  styleUrl: './verify-banner.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class VerifyBanner {
  protected readonly i18n = inject(I18nService);
  protected readonly auth = inject(AuthService);
  private readonly api = inject(AuthApi);

  protected readonly sending = signal(false);
  protected readonly message = signal<TranslationKey | null>(null);

  protected resend(): void {
    this.sending.set(true);
    this.message.set(null);
    this.api.resendVerification().subscribe({
      next: () => {
        this.sending.set(false);
        this.message.set('verificationSent');
      },
      error: (failure: unknown) => {
        this.sending.set(false);
        this.message.set(
          failure instanceof HttpErrorResponse && failure.status === 429
            ? 'verificationWait'
            : 'errorGeneric',
        );
      },
    });
  }
}
