# Sala Q Booking — Vision

## What it is

Sala Q Booking is an activity scheduling and booking platform for **Sala Q**, the
new activity room of the Acqua wellness centre. Clients book and cancel spots in
yoga classes, workshops, breathwork and movement sessions. Instructors manage
their sessions and attendees. The administration controls the calendar,
capacity and waiting lists.

It is built for real use by a real business, and doubles as a portfolio
project demonstrating senior-level Java and Angular engineering.

## Goals

- Replace ad-hoc scheduling (messages, paper) with a single source of truth.
- Never overbook the room (physical limit: 8 people).
- Be usable on mobile, in Catalan (default) and Spanish.
- Be a showcase of clean architecture, testing and delivery practices.

## Non-goals (for now)

- Online payments. Everything is paid in cash outside the system.
- Native mobile apps.
- Multiple venues (the model keeps `Room` as data so this stays possible).

## Actors

| Actor | Description |
|---|---|
| Visitor | Not signed in. Browses the public calendar and activity details. |
| Client | Registers themselves. Books, cancels, joins waiting lists. |
| Instructor | Sees own sessions and attendees. Can change capacity of own sessions. |
| Admin | Manages series, sessions, instructors and clients (activities are the instructors' own). Can enrol and remove anyone. |
| System | Technical actor: promotes waiting-list entries, generates sessions, sends notifications. |

Roles are implemented as permissions (`CLIENT`, `INSTRUCTOR`, `ADMIN`), so a
"receptionist" can be added later without new code paths.

## Scope

### v1 (MVP)

- Self-registration, login, account deletion (GDPR).
- Public calendar of sessions.
- Client: book, cancel (until the cancellation deadline), see "my bookings".
- Waiting list with automatic promotion.
- Instructor: list own sessions and attendees, change capacity of own sessions.
- Instructor: CRUD for their own activities (with a picture); Admin: one-off and recurring sessions; enrol and remove
  clients; cancel a session and notify enrolled clients.

### v2

- Room requests by instructors, approved by admin.
- Attendance tracking (attended / no-show).
- Class packs ("bonos") and manual "paid" marker.
- Email notifications and reminders.
- Basic reports (occupancy per activity).

## Non-functional requirements

- **Languages**: UI in Catalan (default) and Spanish. Code, commits and technical
  docs in English.
- **Privacy**: GDPR-aware. Minimal personal data, explicit consent, account
  deletion and data export, hashed passwords.
- **Correctness**: capacity can never be exceeded, even under concurrent bookings.
- **Operability**: runs on free-tier hosting; reproducible with Docker Compose.
- **Quality**: automated tests at every level, CI on every push.

## Tech stack (initial)

Java 21, Spring Boot 4, PostgreSQL, Angular (current stable), Docker Compose,
GitHub Actions. See `docs/adr/` for the reasoning behind each decision.
