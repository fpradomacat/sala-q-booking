import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthApi } from '../../core/auth/auth.api';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';

/** Where the link in the confirmation e-mail lands: `/verify?token=…`. */
@Component({
  selector: 'app-verify-email',
  imports: [RouterLink],
  templateUrl: './verify-email.html',
  styleUrl: '../auth/auth-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class VerifyEmail {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(AuthApi);
  private readonly auth = inject(AuthService);

  protected readonly state = signal<'working' | 'done' | 'failed'>('working');

  constructor() {
    const token = inject(ActivatedRoute).snapshot.queryParamMap.get('token') ?? '';
    if (!token) {
      this.state.set('failed');
      return;
    }
    this.api.verifyEmail(token).subscribe({
      next: () => {
        this.state.set('done');
        if (this.auth.isAuthenticated()) {
          this.auth.refreshUser().subscribe({ error: () => undefined });
        }
      },
      error: () => this.state.set('failed'),
    });
  }
}
