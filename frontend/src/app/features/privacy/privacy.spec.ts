import { TestBed } from '@angular/core/testing';
import { I18nService } from '../../core/i18n/i18n.service';
import { Privacy } from './privacy';

describe('Privacy', () => {
  it.each(['ca', 'es'] as const)('shows every section in %s', (locale) => {
    TestBed.inject(I18nService).setLocale(locale);
    const fixture = TestBed.createComponent(Privacy);
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('h1')).not.toBeNull();
    expect(root.querySelectorAll('section')).toHaveLength(5);
    expect(root.querySelector('[role="note"]')).not.toBeNull();
  });
});
