import { safeReturnUrl } from './return-url';

describe('safeReturnUrl', () => {
  it('keeps paths inside the app, with their query', () => {
    expect(safeReturnUrl('/account')).toBe('/account');
    expect(safeReturnUrl('/?week=2027-01-11')).toBe('/?week=2027-01-11');
  });

  it('falls back to the home page when there is nothing to return to', () => {
    expect(safeReturnUrl(null)).toBe('/');
    expect(safeReturnUrl(undefined)).toBe('/');
    expect(safeReturnUrl('')).toBe('/');
  });

  it.each([
    'https://evil.example',
    '//evil.example',
    '/\\evil.example',
    'javascript:alert(1)',
    'account',
  ])('refuses %s, which could lead to another site', (raw) => {
    expect(safeReturnUrl(raw)).toBe('/');
  });
});
