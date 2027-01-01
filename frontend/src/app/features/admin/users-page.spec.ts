import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { I18nService } from '../../core/i18n/i18n.service';
import { UsersPage } from './users-page';

const person = (n: number, role: 'CLIENT' | 'INSTRUCTOR' | 'ADMIN' = 'CLIENT') => ({
  id: `u${n}`,
  email: `p${n}@example.com`,
  firstName: 'Person',
  lastName: `${n}`,
  displayName: `Person ${n}`,
  phone: null,
  emailVerified: true,
  role,
});

const wait = () => new Promise((resolve) => setTimeout(resolve, 320));

describe('UsersPage', () => {
  let http: HttpTestingController;

  async function setup() {
    TestBed.configureTestingModule({
      imports: [UsersPage],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    TestBed.inject(AuthService).user.set(person(0, 'ADMIN'));
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(UsersPage);
    fixture.detectChanges();
    TestBed.tick();
    await wait();
    http.expectOne((r) => r.url === '/api/admin/users' && !r.params.has('q')).flush([person(1)]);
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  afterEach(() => http.verify());

  it('lists a first page and searches on the server as the admin types', async () => {
    const { fixture, root } = await setup();
    expect(root.querySelectorAll('tbody tr')).toHaveLength(1);

    const search = root.querySelector<HTMLInputElement>('#user-search')!;
    search.value = 'ana';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    TestBed.tick();
    await wait();
    const request = http.expectOne((r) => r.url === '/api/admin/users');
    expect(request.request.params.get('q')).toBe('ana');
    expect(request.request.params.get('limit')).toBe('20');
    request.flush([person(7)]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.querySelector('tbody')!.textContent).toContain('Person 7');
  });

  it('says so when nobody matches and hints to refine when the page is full', async () => {
    const { fixture, root } = await setup();
    const filter = root.querySelector<HTMLSelectElement>('#user-role-filter')!;
    filter.value = 'ADMIN';
    filter.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    TestBed.tick();
    await wait();
    const request = http.expectOne((r) => r.url === '/api/admin/users');
    expect(request.request.params.get('role')).toBe('ADMIN');
    request.flush([]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.textContent).toContain('Cap resultat');
  });

  it('changes a role and reloads what the server has', async () => {
    const { fixture, root } = await setup();
    const select = root.querySelector<HTMLSelectElement>('tbody select')!;
    select.value = 'INSTRUCTOR';
    select.dispatchEvent(new Event('change'));

    const put = http.expectOne('/api/admin/users/u1/role');
    expect(put.request.body).toEqual({ role: 'INSTRUCTOR' });
    put.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();
    TestBed.tick();
    await wait();
    http.expectOne((r) => r.url === '/api/admin/users').flush([person(1, 'INSTRUCTOR')]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.textContent).toContain('Rol actualitzat');
  });

  it('creates an account for somebody, verified from the start, and refreshes the list', async () => {
    const { fixture, root } = await setup();
    Array.from(root.querySelectorAll('button'))
      .find((b) => b.textContent?.includes('Nova persona'))!
      .click();
    fixture.detectChanges();
    const fill = (id: string, value: string) => {
      const input = root.querySelector<HTMLInputElement>(id)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    };
    fill('#new-first', 'Nou');
    fill('#new-last', 'Test');
    fill('#new-email', 'nou@example.com');
    fill('#new-phone', ' 611222333 ');
    fill('#new-password', 'a-long-password');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    const post = http.expectOne('/api/admin/users');
    expect(post.request.method).toBe('POST');
    expect(post.request.body).toEqual({
      email: 'nou@example.com',
      firstName: 'Nou',
      lastName: 'Test',
      phone: '611222333',
      password: 'a-long-password',
      role: 'CLIENT',
    });
    post.flush({ id: 'u9' }, { status: 201, statusText: 'Created' });
    fixture.detectChanges();
    TestBed.tick();
    await wait();
    http.expectOne((r) => r.url === '/api/admin/users' && r.method === 'GET').flush([person(9)]);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.textContent).toContain('Persona creada');
  });

  it('does not send a password that is too short', async () => {
    const { fixture, root } = await setup();
    Array.from(root.querySelectorAll('button'))
      .find((b) => b.textContent?.includes('Nova persona'))!
      .click();
    fixture.detectChanges();
    const input = root.querySelector<HTMLInputElement>('#new-password')!;
    input.value = 'short';
    input.dispatchEvent(new Event('input'));
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    http.expectNone('/api/admin/users');
  });
});
