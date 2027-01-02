import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthApi } from '../../core/auth/auth.api';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';
import { Avatar } from '../../shared/avatar/avatar';

/** The server refuses bigger pictures; checking here saves the upload. */
const MAX_PHOTO_BYTES = 5 * 1024 * 1024;

/** The signed-in person's own data and the places they can go from here. */
@Component({
  selector: 'app-account',
  imports: [ReactiveFormsModule, Avatar],
  templateUrl: './account.html',
  styleUrl: './account.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Account {
  protected readonly i18n = inject(I18nService);
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly api = inject(AuthApi);

  constructor() {
    inject(DestroyRef).onDestroy(() => this.setPreview(null));
  }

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

  /** The window for changing the picture. */
  protected readonly photoOpen = signal(false);
  protected readonly uploading = signal(false);
  protected readonly photoError = signal<TranslationKey | null>(null);

  /** The picture chosen but not yet sent, shown to the person so they can confirm it. */
  protected readonly preview = signal<{ file: File; url: string } | null>(null);

  protected choosePhoto(input: HTMLInputElement): void {
    const file = input.files?.[0];
    input.value = ''; // so that choosing the same file again still fires
    if (!file) {
      return;
    }
    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      this.photoError.set('errorPhotoType');
      return;
    }
    if (file.size > MAX_PHOTO_BYTES) {
      this.photoError.set('errorPhotoTooBig');
      return;
    }
    this.photoError.set(null);
    this.setPreview({ file, url: URL.createObjectURL(file) });
  }

  protected openPhoto(): void {
    this.photoError.set(null);
    this.photoOpen.set(true);
  }

  protected closePhoto(): void {
    if (this.uploading()) {
      return;
    }
    this.cancelPhoto();
    this.photoOpen.set(false);
  }

  protected cancelPhoto(): void {
    this.photoError.set(null);
    this.setPreview(null);
  }

  protected savePhoto(): void {
    const pending = this.preview();
    if (!pending) {
      return;
    }
    this.uploading.set(true);
    this.photoError.set(null);
    this.api.uploadPhoto(pending.file).subscribe({
      next: (user) => {
        this.uploading.set(false);
        this.auth.user.set(user);
        this.setPreview(null);
        this.photoOpen.set(false);
      },
      error: (failure: unknown) => {
        this.uploading.set(false);
        const status = failure instanceof HttpErrorResponse ? failure.status : 0;
        this.photoError.set(
          status === 422
            ? 'errorPhotoType'
            : status === 413
              ? 'errorPhotoTooBig'
              : status === 429
                ? 'errorTooManyAttempts'
                : 'errorGeneric',
        );
      },
    });
  }

  private setPreview(next: { file: File; url: string } | null): void {
    const previous = this.preview();
    if (previous) {
      URL.revokeObjectURL(previous.url);
    }
    this.preview.set(next);
  }

  protected removePhoto(): void {
    this.uploading.set(true);
    this.photoError.set(null);
    this.api.removePhoto().subscribe({
      next: () => {
        this.uploading.set(false);
        const user = this.auth.user();
        if (user) {
          this.auth.user.set({ ...user, photoVersion: null });
        }
        this.photoOpen.set(false);
      },
      error: () => {
        this.uploading.set(false);
        this.photoError.set('errorGeneric');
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
