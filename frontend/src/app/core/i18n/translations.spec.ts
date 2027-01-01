import { translations } from './translations';

describe('translations', () => {
  const placeholders = (text: string) =>
    [...text.matchAll(/\{\{\s*(\w+)\s*\}\}/g)].map((m) => m[1]).sort();

  it('have the same keys in both languages', () => {
    expect(Object.keys(translations.es).sort()).toEqual(Object.keys(translations.ca).sort());
  });

  it('use the same placeholders in both languages', () => {
    const ca = translations.ca as Record<string, string>;
    const es = translations.es as Record<string, string>;
    for (const key of Object.keys(ca)) {
      expect(placeholders(es[key]), key).toEqual(placeholders(ca[key]));
    }
  });

  it('never leave a text empty', () => {
    for (const texts of Object.values(translations)) {
      for (const [key, text] of Object.entries(texts)) {
        expect(text.trim(), key).not.toBe('');
      }
    }
  });
});
