# ADR-0004: Runtime i18n with a small typed service

- Status: Accepted (revisit if requirements grow)
- Date: 2026-12-31

## Context

The UI must be Catalan first and Spanish second, and visitors should switch
language without reloading. Angular's built-in i18n compiles one bundle per
language, so switching means loading a different build. Runtime libraries
(for example Transloco) solve this but add a dependency, which the project rules
say to approve first.

## Decision

Use a small in-house `I18nService`:

- Translations are two typed objects. The Spanish one is typed against the
  Catalan keys, so a missing translation fails the build.
- The active locale is a signal, so templates re-render on change. It is saved
  in `localStorage` and set on `<html lang>`.
- Dates use `Intl.DateTimeFormat` with the venue's time zone.
- No pluralization: wording avoids counts ("Aforament: 6" instead of "6 places").

## Consequences

- No new dependency and about 40 lines of code, fully covered by tests.
- Missing features compared with a library: pluralization, ICU messages, lazy
  loading of languages, translation tooling.
- If those become necessary, migrating to Transloco is mechanical because all
  text already goes through `t(key)`.

## Alternatives considered

- **Angular built-in i18n**: no runtime switching; one build per language.
- **Transloco / ngx-translate**: more capable, but an extra dependency that is
  not justified yet.
