# ADR-0001: Modular monolith with hexagonal modules

- Status: Accepted
- Date: 2026-12-31

## Context

Sala Q Booking is a small system for one business, built and operated by one
developer. It must stay easy to run on free-tier hosting, yet demonstrate
well-structured, evolvable code.

## Decision

- Build **one deployable application** (a modular monolith), split internally
  into modules: `identity`, `scheduling`, `booking`, `notifications`.
- Enforce module boundaries with **Spring Modulith** verification tests.
- Inside each module use **hexagonal layering**: `domain` (pure business rules,
  no framework), `application` (use cases), `infrastructure` (persistence, REST,
  email adapters). Dependencies point inwards only.
- Use a single PostgreSQL database.

## Consequences

- Simple to build, test, deploy and debug; one pipeline, one process.
- Domain rules are testable without Spring, HTTP or a database.
- Boundaries are verified, so a module can later be extracted into a service if
  that ever becomes necessary.
- Slightly more code than a layered CRUD (ports/adapters, mappers). Accepted:
  the portfolio goal and the non-trivial rules (capacity, waitlist,
  recurrence) justify it.

## Alternatives considered

- **Microservices**: operational overhead with no benefit at this scale.
- **Plain layered CRUD**: quicker, but business rules leak into controllers and
  entities, and it demonstrates less.
