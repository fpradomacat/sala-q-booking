import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { toObservable, toSignal } from '@angular/core/rxjs-interop';
import { catchError, debounceTime, filter, forkJoin, map, of, switchMap } from 'rxjs';
import { ManagementApi } from '../../core/management/management.api';
import { AdminApi } from '../../core/admin/admin.api';
import { Role, UserProfile } from '../../core/auth/auth.model';
import { I18nService } from '../../core/i18n/i18n.service';

const SUGGESTIONS = 8;
const DEBOUNCE_MS = 250;

/**
 * Picks one person by typing part of their name or e-mail. The server does the search, so it
 * keeps working when there are thousands of people; only a few suggestions are ever loaded.
 * Follows the ARIA combobox pattern: arrows move, Enter picks, Escape closes.
 */
@Component({
  selector: 'app-person-picker',
  templateUrl: './person-picker.html',
  styleUrl: './person-picker.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PersonPicker {
  protected readonly i18n = inject(I18nService);
  private readonly api = inject(AdminApi);
  private readonly management = inject(ManagementApi);

  readonly inputId = input.required<string>();
  readonly label = input.required<string>();
  /** Only people with one of these roles; empty means everybody. */
  readonly roles = input<readonly Role[]>([]);
  /** People who must not be offered (already in the session, for example). */
  readonly excludeIds = input<readonly string[]>([]);
  /** Administrators search everybody with e-mails; instructors get names only. */
  readonly directory = input<'admin' | 'instructor'>('admin');
  readonly invalid = input(false);
  readonly picked = output<UserProfile | null>();

  protected readonly text = signal('');
  protected readonly selected = signal<UserProfile | null>(null);
  protected readonly open = signal(false);
  protected readonly active = signal(-1);
  /** `null` until the person focuses or types, so nothing is requested for an unused field. */
  private readonly query = signal<string | null>(null);

  private readonly found = toSignal(
    toObservable(this.query).pipe(
      filter((text): text is string => text !== null),
      debounceTime(DEBOUNCE_MS),
      switchMap((text) => this.search(text)),
    ),
    { initialValue: [] as UserProfile[] },
  );

  protected readonly suggestions = computed(() => {
    const excluded = new Set(this.excludeIds());
    return this.found().filter((person) => !excluded.has(person.id));
  });

  protected listId(): string {
    return `${this.inputId()}-list`;
  }

  protected optionId(index: number): string {
    return `${this.inputId()}-option-${index}`;
  }

  protected onFocus(): void {
    this.open.set(true);
    this.query.set(this.text());
  }

  protected onInput(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.text.set(value);
    this.open.set(true);
    this.active.set(-1);
    if (this.selected()) {
      this.selected.set(null);
      this.picked.emit(null);
    }
    this.query.set(value);
  }

  protected onKey(event: KeyboardEvent): void {
    const count = this.suggestions().length;
    if (event.key === 'ArrowDown') {
      event.preventDefault();
      this.open.set(true);
      this.active.set(count === 0 ? -1 : (this.active() + 1) % count);
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      this.active.set(count === 0 ? -1 : (this.active() - 1 + count) % count);
    } else if (event.key === 'Enter' && this.open() && this.active() >= 0) {
      event.preventDefault(); // choose, do not submit the form around us
      this.choose(this.suggestions()[this.active()]);
    } else if (event.key === 'Escape') {
      this.open.set(false);
    }
  }

  protected choose(person: UserProfile, event?: Event): void {
    event?.preventDefault(); // keep focus in the input
    this.selected.set(person);
    this.text.set(person.email ? `${person.displayName} (${person.email})` : person.displayName);
    this.open.set(false);
    this.picked.emit(person);
  }

  protected clear(): void {
    this.text.set('');
    this.selected.set(null);
    this.active.set(-1);
    this.picked.emit(null);
    this.query.set('');
  }

  /** Forget the current choice from outside, after a form is submitted. */
  reset(): void {
    this.clear();
    this.open.set(false);
  }

  private search(text: string) {
    if (this.directory() === 'instructor') {
      return this.management.people(text).pipe(
        map((people) => people.map((person) => ({ ...person, email: '' }) as UserProfile)),
        catchError(() => of([] as UserProfile[])),
      );
    }
    const roles = this.roles();
    const requests = (roles.length === 0 ? [undefined] : roles).map((role) =>
      this.api.users(role, text, SUGGESTIONS).pipe(catchError(() => of([] as UserProfile[]))),
    );
    return forkJoin(requests).pipe(
      map((lists) =>
        lists
          .flat()
          .sort((a, b) => a.email.localeCompare(b.email))
          .slice(0, SUGGESTIONS),
      ),
    );
  }
}
