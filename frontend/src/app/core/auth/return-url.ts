/**
 * Where to go after signing in. Only paths inside this app are accepted, so a crafted
 * link cannot send the user to another site (open redirect).
 */
export function safeReturnUrl(raw: string | null | undefined): string {
  if (!raw || !raw.startsWith('/') || raw.startsWith('//') || raw.includes('\\')) {
    return '/';
  }
  return raw;
}
