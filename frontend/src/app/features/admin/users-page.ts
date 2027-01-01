import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, debounceTime, distinctUntilChanged, of, switchMap } from 'rxjs';
import { AdminApi } from '../../core/admin/admin.api';
import { Role, UserProfile } from '../../core/auth/auth.model';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';

const ROLES: readonly Role[] = ['CLIENT', 'INSTRUCTOR', 'ADMIN'];
const PAGE = 20;

/** People and their roles, found by typing part of a name or e-mail. */
@Component({
  selector: 'app-users-page',
  templateUrl: './users-page.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UsersPage {
  protected readonly i18n = inject(I18nService);
  protected readonly auth = inject(AuthService);
  private readonly api = inject(AdminApi);

  protected readonly roles = ROLES;
  protected readonly page = PAGE;
  protected readonly text = signal('');
  protected readonly roleFilter = signal<Role | ''>('');
  private readonly reloads = signal(0);
  protected readonly savedFor = signal<string | null>(null);
  protected readonly error = signal<TranslationKey | null>(null);

  /** One value that changes whenever the search, the filter or a reload asks for new data. */
  private readonly query = computed(() =>
    JSON.stringify([this.text(), this.roleFilter(), this.reloads()]),
  );

  protected readonly users = toSignal(
    toObservable(this.query).pipe(
      debounceTime(250),
      distinctUntilChanged(),
      switchMap((query) => {
        const [text, role] = JSON.parse(query) as [string, Role | '', number];
        this.error.set(null);
        return this.api.users(role || undefined, text, PAGE).pipe(
          catchError(() => {
            this.error.set('loadError');
            return of([] as UserProfile[]);
          }),
        );
      }),
    ),
    { initialValue: [] as UserProfile[] },
  );

  protected roleLabel(role: Role): TranslationKey {
    return role === 'ADMIN' ? 'roleADMIN' : role === 'INSTRUCTOR' ? 'roleINSTRUCTOR' : 'roleCLIENT';
  }

  protected onSearch(event: Event): void {
    this.text.set((event.target as HTMLInputElement).value);
  }

  protected onFilter(event: Event): void {
    this.roleFilter.set((event.target as HTMLSelectElement).value as Role | '');
  }

  protected change(user: UserProfile, event: Event): void {
    const role = (event.target as HTMLSelectElement).value as Role;
    this.savedFor.set(null);
    this.error.set(null);
    this.api.changeRole(user.id, role).subscribe({
      next: () => {
        this.savedFor.set(user.id);
        this.reloads.update((n) => n + 1);
      },
      error: (failure: unknown) => {
        this.error.set(
          failure instanceof HttpErrorResponse && failure.status === 422
            ? 'errorRoleSelf'
            : 'errorGeneric',
        );
        this.reloads.update((n) => n + 1); // show what the server really has
      },
    });
  }
}
