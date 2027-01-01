/** A piece of text, with the address it links to when it is a web address. */
export interface TextPart {
  readonly text: string;
  readonly href?: string;
}

const URL_PATTERN = /https?:\/\/[^\s<]+/g;
const TRAILING_PUNCTUATION = /[.,;:!?)]+$/;

/**
 * Splits text into plain pieces and web addresses (http and https only, so nothing like
 * `javascript:` is ever linked). Punctuation that closes a sentence stays outside the link.
 */
export function linkify(text: string): TextPart[] {
  const parts: TextPart[] = [];
  let last = 0;
  for (const match of text.matchAll(URL_PATTERN)) {
    const start = match.index ?? 0;
    const url = match[0].replace(TRAILING_PUNCTUATION, '');
    if (start > last) {
      parts.push({ text: text.slice(last, start) });
    }
    parts.push({ text: url, href: url });
    last = start + url.length;
  }
  if (last < text.length) {
    parts.push({ text: text.slice(last) });
  }
  return parts;
}
