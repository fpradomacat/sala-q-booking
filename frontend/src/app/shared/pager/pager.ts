import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { I18nService } from '../../core/i18n/i18n.service';

/** Previous / next and "page 2 of 7" under a long list. Shows nothing when one page is enough. */
@Component({
  selector: 'app-pager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (pages() > 1) {
      <nav class="pager" [attr.aria-label]="i18n.t('pagerLabel')">
        <button type="button" [disabled]="page() === 0" (click)="pageChange.emit(page() - 1)">
          ‹ {{ i18n.t('pagerPrevious') }}
        </button>
        <span class="pager__where" aria-live="polite">
          {{ i18n.t('pagerWhere', { page: page() + 1, pages: pages() }) }}
        </span>
        <button
          type="button"
          [disabled]="page() >= pages() - 1"
          (click)="pageChange.emit(page() + 1)"
        >
          {{ i18n.t('pagerNext') }} ›
        </button>
      </nav>
    }
  `,
  styles: `
    .pager {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 1rem;
      margin-top: 1.25rem;
    }
    .pager__where {
      color: var(--color-muted);
      font-size: 0.875rem;
    }
    button {
      min-height: 2.5rem;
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
      opacity: 0.4;
      cursor: default;
    }
  `,
})
export class Pager {
  protected readonly i18n = inject(I18nService);

  /** The page shown, counted from 0. */
  readonly page = input.required<number>();
  readonly pages = input.required<number>();
  readonly pageChange = output<number>();

  protected readonly single = computed(() => this.pages() <= 1);
}
