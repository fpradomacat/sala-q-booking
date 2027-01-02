# ADR-0011: Instructor proposals reviewed by an administrator

- Status: Accepted
- Date: 2027-01-01

## Context

Instructors know when they can teach, but only administrators may put sessions on the calendar.
Instructors should be able to propose sessions and series (ADR-0010) without making them public
or bookable until someone at the centre agrees.

## Decision

- Two new session statuses: `PENDING_APPROVAL` and `REJECTED`. A proposal is a normal `Session`
  row with `proposed_by` (the instructor) and, when rejected, a `rejection_reason`.
- A pending proposal **holds its slot**: conflict detection (application check and the two
  PostgreSQL exclusion constraints, V11) treat it like a scheduled session. Rejecting or
  withdrawing it frees the slot.
- **Not public**: the calendar and `GET /api/sessions/{id}` hide pending and rejected sessions.
  The booking module hears nothing (`SessionScheduled`) until an administrator confirms, so a
  pending session cannot be booked, and cancelling or resizing it publishes no booking events.
- **A series is decided as one.** Confirming or rejecting any session of a pending series applies
  to all of them; half a series is never left. Rejecting needs a reason (max 500 characters),
  which is e-mailed to the instructor. Confirming fails if any session has already started.
- **The instructor decides the capacity**, never above the room maximum. It is shown to the
  reviewer as "decided by <instructor>" and kept as `capacity`; the administrator may change it
  afterwards with the usual capacity rule (R11).
- Instructors always lead what they propose; they cannot propose for someone else. They may
  withdraw a pending proposal (the whole series).
- API: `/api/instructor/proposals` (role INSTRUCTOR: propose, list own, withdraw, and read the
  catalogue) and `/api/admin/proposals` (role ADMIN: list pending, confirm, reject).
- E-mails (after commit, asynchronous): administrators are told of a new proposal, with a link to
  the review screen; the instructor is told of the decision, with the reason when rejected.
  Identity exposes `UserDirectory.administrators()` for this.

## Consequences

- Admin-created sessions are unaffected: they are confirmed from the start.
- A proposal that nobody reviews keeps its slot until its date passes; an expiry could be added.
- Existing proposals of an instructor who loses the role stay pending for the administrator.

## Update (2027-01-02): proposing a week

The form starts as a weekly schedule: one row per weekday, each with a checkbox, a start and an
end time and the resulting length ("1h 15min"); a single or monthly session asks for a date and
the two times instead. Each chosen weekday becomes its own weekly series (one proposal per day,
sent one after another; if one is refused the days already created are switched off so sending
again only repeats the missing ones). The length of each session comes from its start and end
time (`durationMinutes`), so different days of one activity may last differently.
`GET /api/sessions/upcoming` also takes `q` to search by activity name.
