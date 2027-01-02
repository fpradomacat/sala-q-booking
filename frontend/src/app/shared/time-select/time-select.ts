import { ChangeDetectionStrategy, Component, forwardRef, input, signal } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

/** The minutes a class may start or end at: on the quarter hour. */
export const MINUTES: readonly string[] = ['00', '15', '30', '45'];
export const HOURS: readonly string[] = Array.from({ length: 24 }, (_, h) =>
  String(h).padStart(2, '0'),
);

/**
 * A time of day as two lists, hours and quarter-hours, because nobody teaches a class that
 * starts at 18:07. The value is "HH:MM", or "" until both are chosen.
 */
@Component({
  selector: 'app-time-select',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [
    { provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => TimeSelect), multi: true },
  ],
  template: `
    <span class="time" role="group" [attr.aria-label]="label()">
      <select
        [id]="inputId()"
        [attr.aria-label]="label() + ' (h)'"
        [disabled]="disabled()"
        [value]="hour()"
        (change)="setHour($any($event.target).value)"
        (blur)="touched()"
      >
        <option value="">--</option>
        @for (h of hours; track h) {
          <option [value]="h" [selected]="h === hour()">{{ h }}</option>
        }
      </select>
      <span aria-hidden="true">:</span>
      <select
        [attr.aria-label]="label() + ' (min)'"
        [disabled]="disabled()"
        [value]="minute()"
        (change)="setMinute($any($event.target).value)"
        (blur)="touched()"
      >
        <option value="">--</option>
        @for (m of minutes; track m) {
          <option [value]="m" [selected]="m === minute()">{{ m }}</option>
        }
      </select>
    </span>
  `,
  styles: `
    :host {
      display: block;
    }

    .time {
      display: inline-flex;
      align-items: center;
      gap: 0.25rem;
    }

    select {
      min-height: 2.75rem;
      padding: 0.5rem 0.5rem;
      border: 1px solid var(--color-border);
      border-radius: var(--radius);
      background: #fff;
      color: inherit;
      font: inherit;
      font-variant-numeric: tabular-nums;
    }

    select:disabled {
      opacity: 0.45;
    }

    select:focus-visible {
      border-color: var(--color-brand-deep);
    }
  `,
})
export class TimeSelect implements ControlValueAccessor {
  readonly label = input('');
  /** The id of the hours list, so that an outside label can point at it. */
  readonly inputId = input('');

  protected readonly hours = HOURS;
  protected readonly minutes = MINUTES;
  protected readonly hour = signal('');
  protected readonly minute = signal('');
  protected readonly disabled = signal(false);

  private onChange: (value: string) => void = () => undefined;
  protected touched: () => void = () => undefined;

  writeValue(value: string | null): void {
    const [hour = '', minute = ''] = (value ?? '').split(':');
    this.hour.set(hour);
    // A time that is not on the quarter hour (an old one) is shown rounded down to it.
    this.minute.set(minute ? MINUTES.filter((m) => m <= minute).pop() || '00' : '');
  }

  registerOnChange(fn: (value: string) => void): void {
    this.onChange = fn;
  }

  registerOnTouched(fn: () => void): void {
    this.touched = fn;
  }

  setDisabledState(isDisabled: boolean): void {
    this.disabled.set(isDisabled);
  }

  protected setHour(hour: string): void {
    this.hour.set(hour);
    if (hour && !this.minute()) {
      this.minute.set('00'); // choosing an hour is enough: on the hour unless said otherwise
    }
    this.emit();
  }

  protected setMinute(minute: string): void {
    this.minute.set(minute);
    this.emit();
  }

  private emit(): void {
    this.onChange(this.hour() && this.minute() ? `${this.hour()}:${this.minute()}` : '');
  }
}
