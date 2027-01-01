# ADR-0015: Open-ended series with a rolling horizon

- Status: Accepted
- Date: 2027-01-01
- Refines: ADR-0011 (instructor proposals and series)

## Context

Classes at the centre are almost always weekly or monthly and run until somebody decides to
stop them. Asking for a number of sessions or a last date forced instructors to invent an end.

## Decision

- A repeating series may have **no end** (neither a count nor a last date). It is the default.
- Sessions stay real rows (booking, capacity, waiting list and e-mails all work on a session),
  so only the next **183 days** of an open-ended series are on the calendar. A series is
  described in `session_series` (kind, open-ended flag, first date).
- A **nightly job** (`SeriesExtensionService`, 03:30 Madrid time) adds the sessions that have
  come into range, copying the latest session (capacity, length, indications), so a change of
  indications carries forward. It announces each new session like any scheduled one.
- It extends only a series that still has a **confirmed** session ahead: a series cancelled with
  "this and following", or still waiting for approval, stops or does not start growing.
- A date that would clash with another session is **skipped with a warning**, never
  double-booked; the room and instructor rules of R-series still hold.
- Series that end (count or date) keep the one-year limit.
- The proposal is approved once as a whole; the administrator sees "every week, since 14 Jan,
  no end date" instead of a list of dates.

## Consequences

- If the server is down at night, the next run catches up (it adds everything in range).
- The calendar never shows more than six months of an open series; that is intended.
- An instructor stops a series by cancelling "this and following" from its session.
- The single room is implied: requests no longer need a room id. The activity is still chosen from the instructor's own activities (a text field was tried and rolled back, because activities have their own CRUD).
