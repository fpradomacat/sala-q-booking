# ADR-0016: Transloco for the interface texts

- Status: Accepted
- Date: 2027-01-02
- Supersedes: ADR-0004

## Context

ADR-0004 chose a small in-house service and said to revisit it if requirements grew, naming
Transloco as the way out because all text already went through `t(key)`. The project owner
decided to adopt it now, while the interface is still being shaped, rather than later when more
screens depend on the current format.

## Decision

- Add `@jsverse/transloco`. It does the translating and the `{{ name }}` interpolation.
- Texts live in two JSON files, `core/i18n/ca.json` and `es.json` (Catalan is the reference),
  instead of TypeScript objects. Translators and tools can work on them without touching code.
- `I18nService` stays as the single entry point for components: `t(key, params)`, the `locale`
  signal, `intlLocale`. Components and tests did not change. It delegates to `TranslocoService`.
  Keys stay typed: `TranslationKey` is derived from `ca.json`, so a typo is a compile error,
  and a Spanish text missing for a Catalan key is a compile error too.
- A unit test checks that both files have the same keys, the same placeholders, and no empty text.
- Both languages are bundled and loaded synchronously: they are small, the page never shows keys
  while waiting, and tests stay synchronous. `provideI18n()` configures the app and the tests
  (`src/test-setup.ts`).

## Consequences

- One more dependency (about 5 kB gzipped for the core).
- Now possible without rewriting anything: lazy loading of a language, plural and ICU messages
  (with the `@jsverse/transloco-messageformat` plugin), key extraction and missing-key checks
  (`transloco-keys-manager`), scoped translations per feature.
- Not done: the `transloco` pipe or directive in templates. Templates keep `i18n.t('key')`, which is
  typed and works with signals; it can be replaced feature by feature if ever wanted.

## Alternatives considered

- **Keep the in-house service** (ADR-0004): enough today, but it would need building by hand
  whatever the project asks next (plurals, tooling).
- **ngx-translate**: similar, less active and without signals support.
