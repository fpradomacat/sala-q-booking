# ADR-0010: Session series and conflict detection

- Status: Accepted
- Date: 2027-01-01

## Context

Sessions were created one at a time. The centre runs the same classes every week, and a double
booking (two classes in the room at once, an instructor in two places) is the mistake that costs
the most. It has to be impossible, not just unlikely, and it has to hold when two people schedule
at the same moment.

## Decision

**Series.** A request may carry a recurrence: `ONCE`, `WEEKLY` or `MONTHLY`, ending after `count`
sessions (max 52) or on a date (max one year ahead). All sessions are created up front and share a
`series_id`; there is no series table, the id is enough. This replaces R10's rolling horizon for
series on purpose: clients see the whole plan, and editing "this and the following" needs the
rows to exist. Dates are computed on the venue's wall clock (Europe/Madrid), so 19:00 stays 19:00
across the clock change. Monthly means the same nth weekday as the first session; a fifth
weekday means the last one of each month.

**Conflicts.** Room and instructor are each exclusive over time. The application checks first and
answers `409` listing every clashing date and whether the room or the instructor is taken, so the
person knows what to change. Any clash rejects the whole series: nothing is created. The same rule
is also enforced by the database, as two PostgreSQL exclusion constraints
(`btree_gist`, `tstzrange(starts_at, ends_at) WITH &&`) over live (`SCHEDULED`) sessions, because
a check-then-insert alone loses races. A violation at insert time is reported as the same `409`
(without dates). Cancelled sessions free their slot; back-to-back sessions do not clash
(ranges are half-open). A real concurrent test sends two racing series and expects exactly one to
succeed.

**Scope of changes.** Cancel, capacity and indications accept `scope=THIS` (default) or
`THIS_AND_FOLLOWING`, which applies to the session and every later live one of the series, all or
nothing. Permissions are checked for each session affected.

## Consequences

- Existing tests and demo data must not share a room at the same time; tests use distinct slots.
- Partial relaxation later (skip clashing dates instead of rejecting) would only change the
  application check; the constraints stay.
- Instructor proposals needing admin approval (pending sessions) build on this: pending sessions
  will count as live for conflicts.
