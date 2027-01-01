import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthApi } from '../../core/auth/auth.api';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';

/** The signed-in person's own data and the places they can go from here. */
@Component({
  selector: 'app-account',
  imports: [RouterLink, ReactiveFormsModule],
  templateUrl: './account.html',
  styleUrl: './account.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Account {
  protected readonly i18n = inject(I18nService);
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly api = inject(AuthApi);

  protected readonly detailsForm = inject(NonNullableFormBuilder).group({
    firstName: [
      this.auth.user()?.firstName ?? '',
      [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)],
    ],
    lastName: [
      this.auth.user()?.lastName ?? '',
      [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)],
    ],
    phone: [
      this.auth.user()?.phone ?? '',
      [Validators.required, Validators.pattern(/\S/), Validators.maxLength(30)],
    ],
  });
  protected readonly savingDetails = signal(false);
  protected readonly detailsMessage = signal<TranslationKey | null>(null);
  protected readonly detailsError = signal<TranslationKey | null>(null);

  protected saveDetails(): void {
    if (this.detailsForm.invalid || this.savingDetails()) {
      this.detailsForm.markAllAsTouched();
      return;
    }
    this.savingDetails.set(true);
    this.detailsMessage.set(null);
    this.detailsError.set(null);
    const { firstName, lastName, phone } = this.detailsForm.getRawValue();
    this.api
      .updateProfile({
        firstName: firstName.trim(),
        lastName: lastName.trim(),
        phone: phone.trim(),
      })
      .subscribe({
        next: (user) => {
          this.savingDetails.set(false);
          this.auth.user.set(user);
          this.detailsMessage.set('profileSaved');
        },
        error: () => {
          this.savingDetails.set(false);
          this.detailsError.set('errorGeneric');
        },
      });
  }

  protected readonly passwordForm = inject(NonNullableFormBuilder).group({
    current: ['', Validators.required],
    next: ['', [Validators.required, Validators.minLength(10)]],
  });
  protected readonly saving = signal(false);
  protected readonly passwordMessage = signal<TranslationKey | null>(null);
  protected readonly passwordError = signal<TranslationKey | null>(null);

  protected changePassword(): void {
    if (this.passwordForm.invalid || this.saving()) {
      this.passwordForm.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.passwordMessage.set(null);
    this.passwordError.set(null);
    const { current, next } = this.passwordForm.getRawValue();
    this.api.changePassword(current, next).subscribe({
      next: () => {
        this.saving.set(false);
        this.passwordForm.reset();
        this.passwordMessage.set('passwordChanged');
      },
      error: (failure: unknown) => {
        this.saving.set(false);
        this.passwordError.set(
          failure instanceof HttpErrorResponse && failure.status === 422
            ? 'errorWrongPassword'
            : failure instanceof HttpErrorResponse && failure.status === 429
              ? 'errorTooManyAttempts'
              : 'errorGeneric',
        );
      },
    });
  }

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
