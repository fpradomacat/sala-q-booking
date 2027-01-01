import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { linkify } from '../../core/text/linkify';

/** Text with its web addresses shown as links that open in a new tab; line breaks are kept. */
@Component({
  selector: 'app-linked-text',
  template: `@for (part of parts(); track $index) {
    @if (part.href) {
      <a [href]="part.href" target="_blank" rel="noopener noreferrer">{{ part.text }}</a>
    } @else {
      {{ part.text }}
    }
  }`,
  styles: `
    :host {
      white-space: pre-line;
      overflow-wrap: anywhere;
    }
    a {
      color: var(--color-brand-deep);
      text-decoration: underline;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LinkedText {
  readonly text = input.required<string>();
  protected readonly parts = computed(() => linkify(this.text()));
}
