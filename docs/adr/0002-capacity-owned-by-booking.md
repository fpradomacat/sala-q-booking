# ADR-0002: Capacity is owned by `booking`; `scheduling` publishes events

- Status: Accepted
- Date: 2026-12-31

## Context

A session belongs to scheduling (what, when, who), while bookings and the
waiting list belong to booking. The rule "never exceed capacity" spans both
concepts and must hold under concurrent requests.

## Decision

- `scheduling` owns `Activity`, `Series` and `Session` data and publishes domain
  events: `SessionScheduled`, `SessionCancelled`, `SessionRescheduled`,
  `SessionCapacityChanged`.
- `booking` keeps its own minimal view of each session (id, start, capacity,
  status) updated from those events, and owns the aggregate that holds bookings
  and the waiting list.
- The aggregate is persisted with **optimistic locking** (version column) so the
  capacity invariant (R1) is enforced in one place.
- `booking` never calls `scheduling`; dependencies point one way.

## Consequences

- The invariant lives in one aggregate and is easy to test, including with
  parallel booking attempts.
- Modules are decoupled; the cost is eventual consistency of the session view,
  which is in-process and effectively immediate with Spring Modulith events.
- Changing capacity is a `scheduling` command that `booking` validates against
  current confirmed bookings (R8).

## Alternatives considered

- **Single module for sessions and bookings**: simpler, but one oversized
  module and weaker boundaries.
- **Direct calls from `booking` to `scheduling`**: couples the modules and
  splits the invariant across both.
