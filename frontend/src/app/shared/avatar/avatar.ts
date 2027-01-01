import { HttpClient } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';

/**
 * A person's photo, or their initials when they have none. Public photos (instructors') are plain
 * images the browser caches by address; a restricted photo is fetched with the session token and
 * shown from memory, because an image tag cannot send it.
 */
@Component({
  selector: 'app-avatar',
  template: `
    @if (url(); as src) {
      <img class="avatar" [src]="src" alt="" [attr.width]="size()" [attr.height]="size()" />
    } @else {
      <span class="avatar avatar--initials" aria-hidden="true">{{ initials() }}</span>
    }
  `,
  styles: `
    :host {
      display: inline-grid;
      flex: none;
    }
    .avatar {
      display: grid;
      width: var(--avatar-size, 3.5rem);
      height: var(--avatar-size, 3.5rem);
      place-items: center;
      border: 2px solid var(--color-cream);
      border-radius: 50%;
      object-fit: cover;
      font-weight: 700;
      letter-spacing: 0.05em;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Avatar {
  private readonly http = inject(HttpClient);

  readonly userId = input.required<string>();
  /** The photo version the server reported; without one the person has no photo. */
  readonly version = input<number | null | undefined>(null);
  readonly name = input('');
  /** Needs the session token to be read (a client's own photo). */
  readonly restricted = input(false);
  readonly size = input(56);

  protected readonly initials = computed(() =>
    this.name()
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((word) => word[0].toUpperCase())
      .join(''),
  );

  private readonly address = computed(() => {
    const version = this.version();
    return version ? `/api/users/${this.userId()}/photo?v=${version}` : null;
  });
  private readonly fetched = signal<string | null>(null);
  protected readonly url = computed(() => (this.restricted() ? this.fetched() : this.address()));

  constructor() {
    effect((onCleanup) => {
      const address = this.address();
      if (!this.restricted() || !address) {
        this.fetched.set(null);
        return;
      }
      const request = this.http.get(address, { responseType: 'blob' }).subscribe({
        next: (blob) => this.fetched.set(URL.createObjectURL(blob)),
        error: () => this.fetched.set(null),
      });
      onCleanup(() => request.unsubscribe());
    });
    inject(DestroyRef).onDestroy(() => {
      const url = this.fetched();
      if (url) {
        URL.revokeObjectURL(url);
      }
    });
  }
}
