import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { I18nService } from '../../core/i18n/i18n.service';
import { SessionDetail } from './session-detail';

const future = new Date(Date.now() + 3 * 86_400_000);
const dto = (overrides: object = {}) => ({
  id: 's1',
  activityId: 'a1',
  activityName: 'Breathwork',
  instructorId: 'i1',
  startsAt: future.toISOString(),
  endsAt: new Date(future.getTime() + 3_600_000).toISOString(),
  capacity: 6,
  status: 'SCHEDULED',
  activityDescription: 'Conscious breathing.',
  instructorName: 'Clara Vidal',
  hasInstructions: true,
  ...overrides,
});

describe('SessionDetail', () => {
  /** Opens the page, answers the session request and then the availability it triggers. */
  async function render(
    body: object,
    init: { status: number; statusText: string } = { status: 200, statusText: 'OK' },
  ) {
    TestBed.configureTestingModule({
      imports: [SessionDetail],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ id: 's1' }) } },
        },
      ],
    });
    TestBed.inject(I18nService).setLocale('ca');
    const http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(SessionDetail);
    const tick = async () => {
      fixture.detectChanges();
      TestBed.tick();
      await new Promise((resolve) => setTimeout(resolve, 0));
    };
    await tick();
    http.expectOne('/api/sessions/s1').flush(body, init);
    await tick();
    await tick();
    await tick();
    http
      .match((r) => r.url === '/api/sessions/availability')
      .forEach((r) => r.flush([{ sessionId: 's1', confirmed: 2, waiting: 0 }]));
    await tick();
    await tick();
    return fixture.nativeElement as HTMLElement;
  }

  it('shows the class, its instructor and description, and a note about the indications', async () => {
    const root = await render(dto());

    expect(root.querySelector('h1')!.textContent).toContain('Breathwork');
    expect(root.textContent).toContain('Clara Vidal');
    expect(root.textContent).toContain('Conscious breathing.');
    expect(root.querySelector('.detail__note')).not.toBeNull();
    expect(root.textContent).toContain('4');
  });

  it('offers the login to a visitor', async () => {
    const root = await render(dto());

    expect(root.querySelector('a[href^="/login"]')).not.toBeNull();
  });

  it('says so when the class does not exist', async () => {
    const root = await render({}, { status: 404, statusText: 'Not Found' });

    expect(root.querySelector('[role="alert"]')).not.toBeNull();
  });

  it('offers no booking for a cancelled class', async () => {
    const root = await render(dto({ status: 'CANCELLED', hasInstructions: false }));

    expect(root.querySelector('.detail__actions')).toBeNull();
    expect(root.textContent).toContain('Breathwork');
  });
});
