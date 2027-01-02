# ADR-0017: Pagination

- Status: Accepted
- Date: 2027-01-02

## Context

With series that never end (ADR-0015) the number of sessions grows every week, and the lists used
by staff (the agenda, the administration of sessions) would grow with it. Other lists (proposals,
activities, bookings) are short today but have no upper bound either.

## Decision

- **Long lists are paged by the server.** `GET /api/sessions/upcoming?page=0&size=20` returns
  `{ items, page, size, total, pages }`: what is coming up, soonest first, scheduled sessions only.
  Administrators get every session, instructors their own, everybody else 403 (and anonymous 401:
  the route is declared before the public `GET /api/sessions/*` in `SecurityConfig`). `size` is
  capped at 100. The page of sessions and the counts of people (another module) are joined in the
  browser: the availability request covers exactly the page's time span.
- **Offset pagination**, not keyset: pages are small, the list is ordered by one indexed column,
  and staff jump to a page number. It is simple and good enough; a keyset cursor can replace it
  behind the same response shape if a list ever gets very large.
- **Short lists are paged in the browser** (`clientPage`, 10 per page): proposals, my activities,
  my bookings. They already load in full, so this is about readability. Each moves to the server
  the day it needs it.
- The calendar keeps its time-range query (a week at a time, at most 92 days): a range is already
  a page.
- A shared `<app-pager>` component draws "previous / page 2 of 7 / next" and hides itself when
  one page is enough.

## Consequences

- The admin's list of sessions no longer shows cancelled sessions (it lists what is coming up).
- A filter or search on the agenda, if wanted later, is a parameter of the same endpoint.

## Update (2027-01-02): one list of sessions

The administration's "Sessions" page and the "Agenda" showed the same paged list. They are now
one: the agenda, for administrators and instructors, with occupancy, a search by activity name and,
for administrators only, scheduling and cancelling. `/admin/sessions` redirects to `/agenda`.
