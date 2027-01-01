import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Avatar } from './avatar';

describe('Avatar', () => {
  function render(inputs: Record<string, unknown>) {
    TestBed.configureTestingModule({
      imports: [Avatar],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(Avatar);
    for (const [key, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(key, value);
    }
    fixture.detectChanges();
    return { fixture, root: fixture.nativeElement as HTMLElement };
  }

  it('shows the initials when the person has no photo', () => {
    const { root } = render({ userId: 'u1', name: 'Ana Vidal Roca', version: null });

    expect(root.querySelector('img')).toBeNull();
    expect(root.textContent!.trim()).toBe('AV');
  });

  it('points a public photo at its versioned address', () => {
    const { root } = render({ userId: 'u1', name: 'Ana', version: 1234 });

    expect(root.querySelector('img')!.getAttribute('src')).toBe('/api/users/u1/photo?v=1234');
  });

  it('fetches a restricted photo with the session and shows it from memory', async () => {
    URL.createObjectURL = () => 'blob:photo';
    const { fixture, root } = render({ userId: 'u1', name: 'Ana', version: 7, restricted: true });
    const http = TestBed.inject(HttpTestingController);

    http.expectOne('/api/users/u1/photo?v=7').flush(new Blob(['x'], { type: 'image/jpeg' }));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(root.querySelector('img')!.getAttribute('src')).toBe('blob:photo');
  });
});
