import { linkify } from './linkify';

describe('linkify', () => {
  it('leaves plain text alone', () => {
    expect(linkify('Trae una esterilla')).toEqual([{ text: 'Trae una esterilla' }]);
    expect(linkify('')).toEqual([]);
  });

  it('links web addresses and keeps the text around them', () => {
    expect(linkify('Mira https://example.com/ruta?a=1&b=2, gracias')).toEqual([
      { text: 'Mira ' },
      { text: 'https://example.com/ruta?a=1&b=2', href: 'https://example.com/ruta?a=1&b=2' },
      { text: ', gracias' },
    ]);
  });

  it('keeps the punctuation that ends a sentence outside the link', () => {
    const parts = linkify('Ficha (http://sala.test/info).');

    expect(parts).toEqual([
      { text: 'Ficha (' },
      { text: 'http://sala.test/info', href: 'http://sala.test/info' },
      { text: ').' },
    ]);
  });

  it('never links anything but http and https', () => {
    expect(linkify('javascript:alert(1) ftp://x.test data:text/html,hi')).toEqual([
      { text: 'javascript:alert(1) ftp://x.test data:text/html,hi' },
    ]);
  });

  it('links several addresses, also on separate lines', () => {
    const hrefs = linkify('a https://one.test\nb https://two.test').filter((p) => p.href);

    expect(hrefs.map((p) => p.href)).toEqual(['https://one.test', 'https://two.test']);
  });
});
