import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { AdminApi } from '../../core/admin/admin.api';
import { Activity } from '../../core/admin/admin.model';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';

@Component({
  selector: 'app-activities-panel',
  imports: [ReactiveFormsModule],
  templateUrl: './activities-panel.html',
  styleUrl: './admin.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ActivitiesPanel {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(AdminApi);

  readonly activities = input<readonly Activity[]>([]);
  /** The largest room; 0 while it is not known yet. */
  readonly maxCapacity = input(0);
  readonly created = output<void>();

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, Validators.maxLength(120)]],
    description: ['', [Validators.maxLength(2000)]],
    defaultCapacity: [4, [Validators.required, Validators.min(1)]],
    durationMinutes: [60, [Validators.required, Validators.min(1), Validators.max(480)]],
  });
  protected readonly submitting = signal(false);
  protected readonly done = signal(false);
  protected readonly error = signal<TranslationKey | null>(null);

  protected overCapacity(): boolean {
    const max = this.maxCapacity();
    return max > 0 && this.form.controls.defaultCapacity.value > max;
  }

  protected submit(): void {
    if (this.form.invalid || this.overCapacity()) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.done.set(false);
    this.error.set(null);
    this.api.createActivity(this.form.getRawValue()).subscribe({
      next: () => {
        this.submitting.set(false);
        this.done.set(true);
        this.form.reset();
        this.created.emit();
      },
      error: (failure: unknown) => {
        this.submitting.set(false);
        this.error.set(
          failure instanceof HttpErrorResponse && failure.status === 403
            ? 'errorNoPermission'
            : failure instanceof HttpErrorResponse &&
                (failure.status === 400 || failure.status === 422)
              ? 'errorOutOfRange'
              : 'errorGeneric',
        );
      },
    });
  }
}
