# ADR-0006: Protecting the capacity rule with optimistic locking and retries

- Status: Accepted
- Date: 2026-12-31

## Context

R1 (confirmed bookings never exceed capacity) must hold when several clients book the
last spots at the same instant. ADR-0002 made `booking` own the rule; this decision is
about how the database enforces it.

## Decision

- A session with its bookings and waiting list is one aggregate (`SessionBookings`).
  The rules (R1 to R7) live in its methods and are tested without Spring or a database.
- The aggregate root row (`session_bookings`) has a **version** column. Loading for
  modification uses `OPTIMISTIC_FORCE_INCREMENT`, so every change bumps the version even
  when only child rows (bookings) changed. Two transactions that change the same session
  cannot both commit: the second fails its version check.
- `TransactionalRetry` runs each use case in its own transaction and, on a version
  conflict, repeats the whole thing with fresh data (up to 25 times, with a short random
  pause). The rules are applied again to current data, so the retry cannot overbook. If
  the attempts run out, the API answers 409 and the client may try again.
- The conflict can be raised while saving or only at commit, so the retry handles both.
- The database backs the rules with constraints: one active booking per client and
  session (partial unique index, R2) and unique queue positions per session.
- `booking` keeps its own view of each session, updated by scheduling's events through
  synchronous listeners, so a session and its booking view are created and cancelled in
  the same transaction.
- The values of R4 (24 h) and R6 (2 h) are configuration (`salaq.booking.*`), read into
  one `BookingPolicy`.

## Consequences

- No locks are held while users wait; the cost is repeated work under contention. That is
  fine for a room of 8: contention is small and short.
- Cancellations and bookings of the same session are serialised by the version check,
  which also makes promotion from the waiting list safe.
- Because listeners run inside the publisher's transaction, a failure in `booking` rolls
  back the scheduling change. This keeps both views consistent; it would need an outbox if
  the modules were ever split into services.
- Sessions that existed before the module are copied by the V4 migration.

## Alternatives considered

- **Pessimistic lock (`SELECT ... FOR UPDATE`)**: simpler, no retries, but holds a row lock
  and hides the invariant in a database feature. Optimistic locking is explicit in the model.
- **Counting rows with a database constraint**: PostgreSQL cannot express "at most N rows"
  declaratively without triggers.
- **Asynchronous listeners (`@ApplicationModuleListener`)**: a session would be bookable
  only some milliseconds after scheduling; not worth the extra moving parts yet.

## Not done yet

- Admin enrolment and removal of any person, with exceeding capacity up to the room maximum (R9).
- Changing a session's capacity and the rule against lowering it below confirmed bookings (R8, R11).
- Notifying people who were promoted from the waiting list or whose session was cancelled.
