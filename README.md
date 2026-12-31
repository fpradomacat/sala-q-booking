# Sala Q Booking

Activity scheduling and booking for **Sala Q**, the activity room of the Acqua
wellness centre: yoga, workshops, breathwork and movement sessions.

> Status: design phase. See [`docs/`](docs/).

## Highlights

- Capacity can never be exceeded, even with concurrent bookings.
- Recurring sessions, waiting list with automatic promotion.
- Catalan and Spanish UI.
- Modular monolith with hexagonal modules, verified by tests.

## Stack

Java 21, Spring Boot 4, PostgreSQL, Angular, Docker Compose, GitHub Actions.

## Run it locally

Needs Docker. From the repository root:

```
docker compose up --build
```

Then open <http://localhost:8081>. The `demo` profile fills an empty database with
example activities and four weeks of sessions, and local development secrets
(JWT key, first admin) are set in `docker-compose.yml`; never reuse them elsewhere. Stop with `docker compose down`
(add `-v` to also delete the database).

To work on the code, run only the database with `docker compose up db`, start the
backend from `backend/` (`./mvnw spring-boot:run`) and the frontend from
`frontend/` (`npm start`, http://localhost:4200).

## Documentation

- [Vision and scope](docs/vision.md)
- [Domain model](docs/domain.md)
- [Architecture decisions](docs/adr/)
