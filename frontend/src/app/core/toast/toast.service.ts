import { Injectable, inject, signal } from '@angular/core';
import { I18nService } from '../i18n/i18n.service';
import { TranslationKey } from '../i18n/translations';

export interface Toast {
  readonly id: number;
  readonly kind: 'success' | 'error';
  readonly text: string;
}

/** How long a notice stays before it goes away on its own. */
export const TOAST_MS = 4500;

/** Short notices that confirm what the person has just done. */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private readonly i18n = inject(I18nService);
  private nextId = 1;
  private readonly timers = new Map<number, ReturnType<typeof setTimeout>>();

  readonly toasts = signal<readonly Toast[]>([]);

  success(key: TranslationKey, params?: Record<string, string | number>): void {
    this.add('success', key, params);
  }

  error(key: TranslationKey, params?: Record<string, string | number>): void {
    this.add('error', key, params);
  }

  dismiss(id: number): void {
    clearTimeout(this.timers.get(id));
    this.timers.delete(id);
    this.toasts.update((all) => all.filter((toast) => toast.id !== id));
  }

  private add(kind: Toast['kind'], key: TranslationKey, params?: Record<string, string | number>) {
    const id = this.nextId++;
    // Three at most: an old one makes room for a new one.
    this.toasts.update((all) => [...all.slice(-2), { id, kind, text: this.i18n.t(key, params) }]);
    this.timers.set(
      id,
      setTimeout(() => this.dismiss(id), TOAST_MS),
    );
  }
}
