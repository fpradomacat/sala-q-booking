# ADR-0008: E-mail notifications from booking events

- Status: Accepted
- Date: 2026-12-31

## Context

People must hear about changes they did not make: moving up from the waiting list, being
enrolled or removed by the studio, a cancelled session. `booking` must not know about
e-mail, and a mail failure must never undo or delay a booking.

## Decision

- `booking` publishes `BookingNotice` (kind, session, person) inside the transaction that
  changes the booking. `notifications` listens with `@TransactionalEventListener(AFTER_COMMIT)`
  and `@Async`: nothing is sent for a rolled-back attempt (so optimistic-lock retries never
  duplicate), and the request does not wait for the mail server.
- Names and addresses come from `identity.UserDirectory`; the activity and time from the new
  public `scheduling.SessionLookup`. `notifications` may depend on those public APIs and on
  booking's events, nothing else.
- Sending sits behind the `EmailGateway` port. `salaq.mail.enabled=false` (default) only logs
  that a message was produced (never the address); `true` sends through `spring.mail.*` (SMTP).
  Docker Compose points it at Mailpit, a local catcher.
- Messages are Catalan followed by Spanish, times in Europe/Madrid, until a person's language
  is stored.
- Failures are logged and swallowed in the listener.

## Consequences

- At-most-once delivery: if the process dies after commit and before sending, the e-mail is
  lost. A transactional outbox would fix it; worth it only if losing a notice proves costly.
- No reminders or "someone cancelled" digests yet; those need a scheduler and are v2.
- A person cancelling their own booking is not e-mailed (they know).
