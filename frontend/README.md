# Sala Q frontend

Angular app (standalone components, signals, zoneless) for browsing and booking
Sala Q sessions. See the [root README](../README.md) and [`docs/`](../docs/).

## Commands

```
npm ci            # install exactly what package-lock.json says
npm start         # dev server on http://localhost:4200, proxies /api to localhost:8080
npm test          # unit tests (Vitest); add -- --watch=false for a single run
npm run build     # production build into dist/
```

## Structure

```
src/app/
  core/       API client, i18n and time-zone utilities shared by features
  features/   one folder per feature (calendar, ...)
```

Dates are shown in the venue's time zone (`Europe/Madrid`), not the visitor's.
