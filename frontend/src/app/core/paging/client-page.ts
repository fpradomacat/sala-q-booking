import { computed, signal } from '@angular/core';

/**
 * Pagination of a list that is already in the browser (short lists, or ones the server cannot
 * page yet). Long lists are paged by the server instead, see `Paged` in the backend.
 */
export function clientPage<T>(items: () => readonly T[], size: number) {
  const requested = signal(0);
  const pages = computed(() => Math.max(1, Math.ceil(items().length / size)));
  // A list that shrinks (something was removed) never leaves you on a page that no longer exists.
  const page = computed(() => Math.min(requested(), pages() - 1));
  const visible = computed(() => items().slice(page() * size, (page() + 1) * size));
  return { page, pages, visible, go: (next: number) => requested.set(next) };
}
