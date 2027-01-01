import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';

/** The signed-in person's own data and the places they can go from here. */
@Component({
  selector: 'app-account',
  imports: [RouterLink],
  templateUrl: './account.html',
  styleUrl: './account.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Account {
  protected readonly i18n = inject(I18nService);
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly initials = computed(() =>
    (this.auth.user()?.displayName ?? '')
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((word) => word[0].toUpperCase())
      .join(''),
  );

  protected readonly roleKey = computed<TranslationKey>(() => {
    const role = this.auth.user()?.role;
    return role === 'ADMIN' ? 'roleADMIN' : role === 'INSTRUCTOR' ? 'roleINSTRUCTOR' : 'roleCLIENT';
  });

  protected logout(): void {
    this.auth.logout();
    void this.router.navigateByUrl('/');
  }
}
