# ADR-0009: E-mail verification before booking, and a login rate limit

- Status: Accepted
- Date: 2027-01-01

## Context

Anyone can register with any address. Without proof of ownership, bookings (and the
notification e-mails that follow) could be tied to somebody else's address. Accounts an
administrator creates for a person are vouched for by the centre. Separately, the login
endpoint allowed unlimited password guessing.

## Decision

**Verification.** A self-registered client starts with `emailVerified = false` and gets a
single-use link (`/verify?token=…`, 24 h). Only the SHA-256 of the token is stored. Signing in
and browsing are allowed; booking is refused with 403 and `code: EMAIL_NOT_VERIFIED`. The
check asks identity (`UserDirectory.isEmailVerified`) at booking time rather than reading a
JWT claim, so following the link takes effect at once. Resending is limited to once a minute
and invalidates older links. Accounts created by an administrator, the bootstrap admin and
existing accounts start verified. The admin enrolling someone is not blocked.

**Rate limit.** After 5 wrong passwords for an e-mail within 15 minutes, that e-mail is
locked for 15 minutes (429 with `Retry-After`). Unknown e-mails are counted too, so the
response never reveals which accounts exist. Counters are in memory.

## Consequences

- A person who mistypes their e-mail at sign-up cannot book, and must ask the centre.
- An attacker can lock a known e-mail out for 15 minutes (a deliberate trade against guessing).
  Per-IP limits are not used: behind Netlify and Render every request shares the proxy address.
- In-memory counters reset on restart and are per instance; use a shared store if the backend
  ever runs on more than one instance.
- The verification token travels in an event and is briefly held by the event registry until
  the e-mail is sent; it is never logged.
- Admin-created accounts get an initial password the admin hands over; they can change it
  from their profile (current password required, guesses share the login limiter). A
  "forgot my password" link by e-mail covers the rest: single use, valid 1 hour, hash stored, a
  new request voids the old link, the answer is identical for unknown addresses, and requests
  share the limiter (5 per 15 minutes per address). Following it also verifies the address.
