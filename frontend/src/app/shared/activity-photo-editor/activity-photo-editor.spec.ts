import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { I18nService } from '../../core/i18n/i18n.service';
import { ActivityPhotoEditor } from './activity-photo-editor';

describe('ActivityPhotoEditor', () => {
  let http: HttpTestingController;

  function setup(version: number | null, scope: 'ME' | 'DEFAULT' = 'ME') {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(I18nService).setLocale('ca');
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ActivityPhotoEditor);
    fixture.componentRef.setInput('activityId', 'a1');
    fixture.componentRef.setInput('scope', scope);
    fixture.componentRef.setInput('version', version);
    fixture.componentRef.setInput('label', 'Yoga');
    let changes = 0;
    fixture.componentInstance.changed.subscribe(() => changes++);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const file = root.querySelector<HTMLInputElement>('input[type=file]')!;
    const pick = (f: File) => {
      Object.defineProperty(file, 'files', { value: [f], configurable: true });
      file.dispatchEvent(new Event('change'));
      fixture.detectChanges();
    };
    return { fixture, root, pick, changes: () => changes };
  }

  const picture = (type = 'image/jpeg', size = 10) =>
    new File([new Uint8Array(size)], 'p.jpg', { type });

  it('offers to add when there is none, and to change or remove when there is', () => {
    const none = setup(null);
    expect(none.root.textContent).toContain('Afegeix una foto');
    expect(none.root.querySelector('img')).toBeNull();

    TestBed.resetTestingModule();
    const some = setup(7);
    expect(some.root.querySelector('img')?.getAttribute('src')).toBe(
      '/api/activities/a1/photo?v=7',
    );
    expect(some.root.textContent).toContain('Canvia la foto');
    expect(some.root.textContent).toContain('Elimina la foto');
  });

  it('sends the picture with its scope and tells the parent', () => {
    const { pick, changes } = setup(null, 'DEFAULT');

    pick(picture());

    const request = http.expectOne((r) => r.url === '/api/activities/a1/photo');
    expect(request.request.method).toBe('PUT');
    expect(request.request.params.get('scope')).toBe('DEFAULT');
    expect((request.request.body as FormData).get('file')).toBeInstanceOf(File);
    request.flush(null, { status: 204, statusText: 'No Content' });
    expect(changes()).toBe(1);
  });

  it('refuses a wrong type or a huge file without calling the server', () => {
    const { root, pick, fixture } = setup(null);

    pick(picture('image/gif'));
    fixture.detectChanges();
    expect(root.querySelector('[role=alert]')?.textContent).toContain('JPEG');

    pick(picture('image/jpeg', 6 * 1024 * 1024));
    fixture.detectChanges();
    expect(root.querySelector('[role=alert]')?.textContent).toContain('5 MB');
    http.expectNone((r) => r.url.startsWith('/api/activities'));
  });

  it('removes its own picture', () => {
    const { root, fixture, changes } = setup(3);

    Array.from(root.querySelectorAll('button'))
      .find((b) => b.textContent?.trim() === 'Elimina la foto')!
      .click();
    fixture.detectChanges();

    const request = http.expectOne((r) => r.url === '/api/activities/a1/photo');
    expect(request.request.method).toBe('DELETE');
    expect(request.request.params.get('scope')).toBe('ME');
    request.flush(null, { status: 204, statusText: 'No Content' });
    expect(changes()).toBe(1);
  });

  it('explains a refusal from the server', () => {
    const { root, pick, fixture } = setup(null);

    pick(picture());
    http
      .expectOne((r) => r.url === '/api/activities/a1/photo')
      .flush({}, { status: 429, statusText: 'Too Many Requests' });
    fixture.detectChanges();

    expect(root.querySelector('[role=alert]')?.textContent).toContain('Massa intents');
  });
});
