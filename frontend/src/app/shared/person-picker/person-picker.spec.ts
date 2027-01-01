import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { I18nService } from '../../core/i18n/i18n.service';
import { PersonPicker } from './person-picker';

const person = (n: number, role: 'CLIENT' | 'INSTRUCTOR' | 'ADMIN' = 'CLIENT') => ({
  id: `u${n}`,
  email: `p${n}@example.com`,
  displayName: `Person ${n}`,
  phone: null,
  emailVerified: true,
  role,
});
const wait = () => new Promise((resolve) => setTimeout(resolve, 320));

describe('PersonPicker', () => {
  let http: HttpTestingController;

  function setup(roles: readonly ('CLIENT' | 'INSTRUCTOR' | 'ADMIN')[] = []) {
    TestBed.configureTestingModule({
      imports: [PersonPicker],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(PersonPicker);
    fixture.componentRef.setInput('inputId', 'p');
    fixture.componentRef.setInput('label', 'Persona');
    fixture.componentRef.setInput('roles', roles);
    const picked: unknown[] = [];
    fixture.componentInstance.picked.subscribe((value) => picked.push(value));
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const input = root.querySelector<HTMLInputElement>('#p')!;
    const type = async (text: string) => {
      input.value = text;
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
      TestBed.tick();
      await wait();
    };
    const key = (name: string) => {
      input.dispatchEvent(new KeyboardEvent('keydown', { key: name, cancelable: true }));
      fixture.detectChanges();
    };
    return { fixture, root, input, type, key, picked };
  }

  afterEach(() => http.verify());

  it('asks nothing until the person interacts with it', async () => {
    setup();
    TestBed.tick();
    await wait();

    http.expectNone(() => true);
  });

  it('searches on the server while typing and picks with the keyboard', async () => {
    const { fixture, root, input, type, key, picked } = setup();
    await type('an');
    const request = http.expectOne((r) => r.url === '/api/admin/users');
    expect(request.request.params.get('q')).toBe('an');
    expect(request.request.params.get('limit')).toBe('8');
    request.flush([person(1), person(2)]);
    await fixture.whenStable();
    fixture.detectChanges();
    expect(root.querySelectorAll('[role="option"]')).toHaveLength(2);

    key('ArrowDown');
    key('ArrowDown');
    expect(input.getAttribute('aria-activedescendant')).toBe('p-option-1');
    key('Enter');

    expect(picked).toEqual([person(2)]);
    expect(input.value).toBe('Person 2 (p2@example.com)');
    expect(root.querySelector('[role="listbox"]')).toBeNull();
  });

  it('forgets the choice when the text is edited', async () => {
    const { fixture, root, type, key, picked } = setup();
    await type('p');
    http.expectOne((r) => r.url === '/api/admin/users').flush([person(1)]);
    await fixture.whenStable();
    fixture.detectChanges();
    key('ArrowDown');
    key('Enter');
    expect(picked).toEqual([person(1)]);

    await type('pe');
    http.expectOne((r) => r.url === '/api/admin/users').flush([]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(picked).toEqual([person(1), null]);
    expect(root.textContent).toContain('Cap resultat');
  });

  it('can be restricted to some roles, merging the answers', async () => {
    const { fixture, root, type } = setup(['INSTRUCTOR', 'ADMIN']);
    await type('a');
    const requests = http.match((r) => r.url === '/api/admin/users');
    expect(requests.map((r) => r.request.params.get('role')).sort()).toEqual([
      'ADMIN',
      'INSTRUCTOR',
    ]);
    requests
      .find((r) => r.request.params.get('role') === 'INSTRUCTOR')!
      .flush([person(3, 'INSTRUCTOR')]);
    requests.find((r) => r.request.params.get('role') === 'ADMIN')!.flush([person(1, 'ADMIN')]);
    await fixture.whenStable();
    fixture.detectChanges();

    const names = Array.from(root.querySelectorAll('[role="option"]')).map((o) => o.textContent);
    expect(names[0]).toContain('Person 1');
    expect(names[1]).toContain('Person 3');
  });

  it('never offers people it was told to exclude', async () => {
    const { fixture, root, type } = setup();
    fixture.componentRef.setInput('excludeIds', ['u1']);
    await type('p');
    http.expectOne((r) => r.url === '/api/admin/users').flush([person(1), person(2)]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.querySelectorAll('[role="option"]')).toHaveLength(1);
    expect(root.textContent).not.toContain('Person 1');
  });
});
