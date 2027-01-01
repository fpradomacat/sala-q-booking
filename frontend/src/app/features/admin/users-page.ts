import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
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
  imports: [ReactiveFormsModule],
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

  protected readonly creating = signal(false);
  protected readonly submitting = signal(false);
  protected readonly created = signal(false);
  protected readonly createError = signal<TranslationKey | null>(null);
  protected readonly newForm = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    firstName: ['', [Validators.required, Validators.maxLength(100)]],
    lastName: ['', [Validators.required, Validators.maxLength(100)]],
    phone: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(30)]],
    password: ['', [Validators.required, Validators.minLength(10)]],
    role: ['CLIENT' as Role, Validators.required],
  });

  protected startCreating(): void {
    this.created.set(false);
    this.createError.set(null);
    this.newForm.reset();
    this.creating.set(true);
  }

  protected create(): void {
    if (this.newForm.invalid || this.submitting()) {
      this.newForm.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.createError.set(null);
    const { phone, ...rest } = this.newForm.getRawValue();
    this.api.createUser({ ...rest, phone: phone.trim() }).subscribe({
      next: () => {
        this.submitting.set(false);
        this.creating.set(false);
        this.created.set(true);
        this.reloads.update((n) => n + 1);
      },
      error: (failure: unknown) => {
        this.submitting.set(false);
        this.createError.set(
          !(failure instanceof HttpErrorResponse)
            ? 'errorGeneric'
            : failure.status === 409
              ? 'errorEmailTaken'
              : failure.status === 422 || failure.status === 400
                ? 'errorPasswordShort'
                : 'errorGeneric',
        );
      },
    });
  }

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
