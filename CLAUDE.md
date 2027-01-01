# Sala Q Booking

Booking platform for Sala Q (Acqua wellness centre). Java + Angular portfolio
project that is also used by a real business.

Read first: `docs/vision.md`, `docs/domain.md`, `docs/adr/`.

## Language

- Code, comments, commits, branch names, docs: **English**.
- UI strings: Catalan (default) and Spanish, via i18n files only. Never hardcode UI text.

## Architecture (see ADRs)

- Modular monolith: `identity`, `scheduling`, `booking`, `notifications`.
- Each module is hexagonal: `domain` (no framework imports) -> `application` -> `infrastructure`.
- Modules talk through published events or public APIs, never through each other's internals.
- Capacity invariant lives in the `booking` aggregate with optimistic locking.

## Planned layout

```
backend/    Spring Boot (Java 21, Maven)
frontend/   Angular (standalone components, signals)
docs/       vision, domain, ADRs
```

## Working rules

- Work in vertical slices (DB, API, UI, tests) per feature. Small, atomic commits.
- Branch per feature; conventional commits (`feat:`, `fix:`, `docs:`, `test:`, `chore:`).
- Plan first for anything non-trivial; ask before introducing a new dependency.
- Domain code must be unit-testable without Spring or a database.
- Tests assert behaviour, not implementation. Concurrency rules need a real concurrent test.
- Any test that needs the database or the Spring context carries `@IntegrationTest` (it then runs
  only in CI); everything else must stay a fast unit test.
- Any significant architectural decision gets an ADR in `docs/adr/`.
- Never commit secrets; configuration comes from environment variables. The app needs
  `JWT_SECRET` (32+ characters) to start; `ADMIN_EMAIL`/`ADMIN_PASSWORD` create the first admin.
- Security is deny-by-default: new public routes must be added explicitly to `SecurityConfig` and tested.

## Commands

Backend (run from `backend/`, needs JDK 21 and `JAVA_HOME`; use the Maven wrapper, not a global Maven):

```
./mvnw test                          # fast: unit tests only (~30 s, no Docker). The default, always
./mvnw test -Dtest=ModularityTests   # module boundaries only
./mvnw verify -Pintegration          # everything, incl. tests tagged @IntegrationTest (database,
                                     # Spring context, concurrency; needs Docker). CI runs this; do not run it locally
```

Whole stack (repository root, needs Docker): `docker compose up --build` serves the app on
http://localhost:8081 with demo data (`demo` Spring profile). `docker compose up db` starts only PostgreSQL.

Frontend (run from `frontend/`, Node 22+):

```
npm ci
npm start                    # dev server; proxies /api to localhost:8080
npm test -- --watch=false    # unit tests (Vitest)
npm run build
```

## Frontend rules

- Standalone components, signals, `OnPush`, new control flow (`@if`, `@for`); no NgModules.
- All UI text goes through `I18nService.t(key)` (Transloco underneath, ADR-0016); add the key to
  `core/i18n/ca.json` and `es.json`, with `{{ name }}` placeholders.
- Show dates in the venue time zone via `core/time/sala-time.ts`, never the browser's.
- Strict TypeScript; format with `npx prettier --write "src/**/*.{ts,html,css}"`.
