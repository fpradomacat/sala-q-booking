# ADR-0007: Running a session: capacity changes, roster access and who may do what

- Status: Accepted
- Date: 2026-12-31

## Context

Administrators and instructors need to see who is in a session, change its capacity (R8,
R11) and administrators need to put people in beyond the capacity (R9). Capacity lives in
two places: `scheduling` owns the session, `booking` owns the confirmed people and the
rule that capacity cannot drop below them (ADR-0002, ADR-0006). Modules may not call each
other's internals.

## Decision

- **Capacity change** starts in `scheduling` (`ChangeSessionCapacityService`), which
  validates against the room and publishes `SessionCapacityChanged` inside the same
  transaction. `booking` listens synchronously; if the new capacity is below the confirmed
  people it throws `CapacityChangeRejected` (a type scheduling publishes as part of its
  public API). The exception rolls back scheduling's save, so the two modules cannot
  disagree. A larger capacity promotes the waiting list in order (R5, R6).
- **Enrolment above capacity** (R9) is a separate aggregate method, `enrol`, not a flag on
  `book`: it goes past the session's capacity up to the room maximum, which `booking` now
  stores (it receives it in `SessionScheduled`). Both paths use the same optimistic
  locking and retry, and a concurrent test mixes them.
- **Who may run a session**: administrators any session; an instructor only a session they
  lead **and** only while they still have the instructor role. The role is read from the
  token, so a demotion applies at the next sign-in (at most 30 minutes, ADR-0005). The
  instructor sees names but not e-mail addresses.
- **People's names** come from a new `identity.UserDirectory.summaries` (id, display name,
  e-mail). `booking` is now allowed to depend on `identity`'s public API, nothing else.

## Consequences

- No extra messaging infrastructure: synchronous events with a veto keep the rule simple
  while it is a monolith. If `booking` is ever split out, this becomes a request/response
  between services and the rollback guarantee goes away; that would need its own ADR.
- Removing a person (R9) reuses the existing cancellation use case with the admin bypass.
- A demoted instructor keeps a valid token for up to 30 minutes; the server still checks
  the role claim of that token, so within that window they behave as the old role.

## Update (2027-01-02): instructors manage the roster of their sessions

The instructor of a session may also put people in and take them out (R9), through the same
endpoints and the same rule as for capacity: the role **and** leading that session
(`Requester.mayRun`). Putting someone in goes through `POST /api/sessions/{id}/roster`
(the admin path stays as an alias). To find people, instructors use
`GET /api/instructor/people?q=`, which returns names only (no e-mail, phone or role) and needs
at least two letters, so it cannot be used to list every client.
