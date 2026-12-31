import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { AdminApi } from '../../core/admin/admin.api';
import { Role, UserProfile } from '../../core/auth/auth.model';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';

const ROLES: readonly Role[] = ['CLIENT', 'INSTRUCTOR', 'ADMIN'];

@Component({
  selector: 'app-users-panel',
  templateUrl: './users-panel.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UsersPanel {
  protected readonly i18n = inject(I18nService);
  protected readonly auth = inject(AuthService);
  private readonly api = inject(AdminApi);

  readonly users = input<readonly UserProfile[]>([]);
  readonly changed = output<void>();

  protected readonly roles = ROLES;
  protected readonly savedFor = signal<string | null>(null);
  protected readonly error = signal<TranslationKey | null>(null);

  protected roleLabel(role: Role): TranslationKey {
    return role === 'ADMIN' ? 'roleADMIN' : role === 'INSTRUCTOR' ? 'roleINSTRUCTOR' : 'roleCLIENT';
  }

  protected change(user: UserProfile, event: Event): void {
    const role = (event.target as HTMLSelectElement).value;
    this.savedFor.set(null);
    this.error.set(null);
    this.api.changeRole(user.id, role as Role).subscribe({
      next: () => {
        this.savedFor.set(user.id);
        this.changed.emit();
      },
      error: (failure: unknown) => {
        this.error.set(
          failure instanceof HttpErrorResponse && failure.status === 422
            ? 'errorRoleSelf'
            : 'errorGeneric',
        );
        this.changed.emit(); // show what the server really has
      },
    });
  }
}
