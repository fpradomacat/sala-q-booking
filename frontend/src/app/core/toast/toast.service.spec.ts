import { TestBed } from '@angular/core/testing';
import { I18nService } from '../i18n/i18n.service';
import { TOAST_MS, ToastService } from './toast.service';

describe('ToastService', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.inject(I18nService).setLocale('ca');
  });
  afterEach(() => vi.useRealTimers());

  it('shows the text in the language of the page', () => {
    const toasts = TestBed.inject(ToastService);

    toasts.success('toastBooked');

    expect(toasts.toasts()).toHaveLength(1);
    expect(toasts.toasts()[0]).toMatchObject({ kind: 'success', text: 'Reserva feta.' });
  });

  it('goes away by itself, and can be dismissed earlier', () => {
    const toasts = TestBed.inject(ToastService);
    toasts.success('toastBooked');
    toasts.error('errorGeneric');

    toasts.dismiss(toasts.toasts()[0].id);
    expect(toasts.toasts()).toHaveLength(1);

    vi.advanceTimersByTime(TOAST_MS + 1);
    expect(toasts.toasts()).toHaveLength(0);
  });

  it('keeps three at most', () => {
    const toasts = TestBed.inject(ToastService);

    for (let i = 0; i < 5; i++) {
      toasts.success('toastBooked');
    }

    expect(toasts.toasts()).toHaveLength(3);
  });
});
