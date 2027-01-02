import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { I18nService } from '../../core/i18n/i18n.service';
import { ToastService } from '../../core/toast/toast.service';

/** Draws the notices: bottom centre, polite for screen readers, a click closes one. */
@Component({
  selector: 'app-toasts',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="toasts" role="status" aria-live="polite">
      @for (toast of service.toasts(); track toast.id) {
        <div class="toast" [class.toast--error]="toast.kind === 'error'">
          <svg class="toast__icon" viewBox="0 0 20 20" width="18" height="18" aria-hidden="true">
            @if (toast.kind === 'success') {
              <path
                d="M4.5 10.5l3.5 3.5 7.5-8"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                stroke-linecap="round"
                stroke-linejoin="round"
              />
            } @else {
              <path
                d="M10 5v6m0 3.5v.01"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
                stroke-linecap="round"
              />
            }
          </svg>
          <span class="toast__text">{{ toast.text }}</span>
          <button
            type="button"
            class="toast__close"
            [attr.aria-label]="i18n.t('close')"
            (click)="service.dismiss(toast.id)"
          >
            ×
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    .toasts {
      position: fixed;
      right: 0;
      bottom: 1.25rem;
      left: 0;
      z-index: 40;
      display: grid;
      justify-items: center;
      gap: 0.5rem;
      padding-inline: 1rem;
      pointer-events: none;
    }

    .toast {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      max-width: min(26rem, 100%);
      padding: 0.75rem 0.5rem 0.75rem 1rem;
      border-radius: 999px;
      background: var(--color-ink);
      box-shadow: var(--shadow-lift);
      color: var(--color-cream);
      font-size: 0.9375rem;
      pointer-events: auto;
      animation: toast-in 0.2s ease-out;
    }

    .toast__icon {
      flex: none;
      color: #9fd8a8;
    }

    .toast--error .toast__icon {
      color: #f2a59c;
    }

    .toast__close {
      flex: none;
      width: 2rem;
      height: 2rem;
      border: 0;
      border-radius: 50%;
      background: transparent;
      color: inherit;
      font-size: 1.25rem;
      line-height: 1;
      opacity: 0.7;
      cursor: pointer;
    }

    .toast__close:hover {
      opacity: 1;
    }

    .toast__close:focus-visible {
      outline: 2px solid var(--color-cream);
    }

    @keyframes toast-in {
      from {
        opacity: 0;
        transform: translateY(0.5rem);
      }
    }

    @media (prefers-reduced-motion: reduce) {
      .toast {
        animation: none;
      }
    }
  `,
})
export class Toasts {
  protected readonly service = inject(ToastService);
  protected readonly i18n = inject(I18nService);
}
