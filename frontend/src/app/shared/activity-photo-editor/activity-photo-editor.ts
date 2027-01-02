import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { ActivityPhotoApi, activityPhotoUrl } from '../../core/activity-photos/activity-photo.api';
import { I18nService } from '../../core/i18n/i18n.service';
import { TranslationKey } from '../../core/i18n/translations';

const MAX_PHOTO_BYTES = 5 * 1024 * 1024;

/** A small picture of an activity with buttons to set, replace or remove it (owner only). */
@Component({
  selector: 'app-activity-photo-editor',
  template: `
    <div class="editor">
      @if (version(); as v) {
        <img class="editor__thumb" [src]="url(v)" alt="" width="90" height="60" loading="lazy" />
      } @else {
        <span class="editor__thumb editor__thumb--empty" aria-hidden="true"></span>
      }
      <div class="editor__actions">
        <input
          #picker
          class="editor__file"
          type="file"
          accept="image/jpeg,image/png"
          [attr.aria-label]="i18n.t('activityPhotoChange') + ' · ' + label()"
          (change)="choose(picker)"
        />
        <button type="button" (click)="picker.click()" [disabled]="busy()">
          {{
            busy()
              ? i18n.t('sending')
              : version()
                ? i18n.t('activityPhotoChange')
                : i18n.t('activityPhotoAdd')
          }}
        </button>
        @if (version()) {
          <button type="button" (click)="remove()" [disabled]="busy()">
            {{ i18n.t('photoRemove') }}
          </button>
        }
      </div>
      @if (error(); as key) {
        <p class="editor__error" role="alert">{{ i18n.t(key) }}</p>
      }
    </div>
  `,
  styles: `
    .editor {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.5rem 0.75rem;
    }
    .editor__thumb {
      width: 5.625rem;
      height: 3.75rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius-sm, 4px);
      object-fit: cover;
      background: var(--color-surface);
    }
    .editor__actions {
      display: flex;
      flex-wrap: wrap;
      gap: 0.4rem;
    }
    button {
      min-height: 2.25rem;
      padding: 0 1rem;
      border: 1px solid var(--color-brand-deep);
      border-radius: var(--radius);
      background: transparent;
      color: var(--color-brand-deep);
      font: inherit;
      font-size: 0.75rem;
      font-weight: 700;
      letter-spacing: 0.08em;
      text-transform: uppercase;
      cursor: pointer;
    }
    button:hover:not(:disabled) {
      background: var(--color-accent-soft);
    }
    button:disabled {
      opacity: 0.6;
      cursor: progress;
    }
    .editor__file {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip-path: inset(50%);
    }
    .editor__error {
      flex-basis: 100%;
      margin: 0;
      color: var(--color-danger, #b3261e);
      font-size: 0.85rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ActivityPhotoEditor {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(ActivityPhotoApi);

  readonly activityId = input.required<string>();
  /** Version of the picture already set, or null. */
  readonly version = input<number | null>(null);
  /** The activity's name, for the accessible name of the file picker. */
  readonly label = input('');
  /** The picture was set or removed: the parent should reload what it shows. */
  readonly changed = output<void>();

  protected readonly busy = signal(false);
  protected readonly error = signal<TranslationKey | null>(null);

  protected url(version: number): string {
    return activityPhotoUrl(this.activityId(), version);
  }

  protected choose(input: HTMLInputElement): void {
    const file = input.files?.[0];
    input.value = '';
    if (!file) {
      return;
    }
    if (!['image/jpeg', 'image/png'].includes(file.type)) {
      this.error.set('errorPhotoType');
      return;
    }
    if (file.size > MAX_PHOTO_BYTES) {
      this.error.set('errorPhotoTooBig');
      return;
    }
    this.run(this.api.upload(this.activityId(), file));
  }

  protected remove(): void {
    this.run(this.api.remove(this.activityId()));
  }

  private run(request: ReturnType<ActivityPhotoApi['remove']>): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: () => {
        this.busy.set(false);
        this.changed.emit();
      },
      error: (failure: unknown) => {
        this.busy.set(false);
        const status = failure instanceof HttpErrorResponse ? failure.status : 0;
        this.error.set(
          status === 422
            ? 'errorPhotoType'
            : status === 413
              ? 'errorPhotoTooBig'
              : status === 429
                ? 'errorTooManyAttempts'
                : status === 403
                  ? 'errorNoPermission'
                  : 'errorGeneric',
        );
      },
    });
  }
}
