# ADR-0005: Stateless JWT authentication with Argon2id password hashing

- Status: Accepted
- Date: 2026-12-31

## Context

Clients, instructors and admins must sign in. The app runs on free-tier hosting
whose instances sleep and restart, and it stores personal data (GDPR).

## Decision

- **Stateless access tokens**: signed JWTs (HS256), valid 30 minutes, carrying the
  user id as `sub` and the role as a claim. The SPA keeps the token in memory and
  sends it as `Authorization: Bearer`.
- **No cookies, no sessions**: nothing to lose when an instance restarts, and no
  CSRF exposure, so CSRF protection is disabled on purpose.
- **Argon2id** for passwords with the OWASP minimum parameters (19 MiB, 2
  iterations, 1 lane). Hashes carry an id prefix (`{argon2id}`) through
  `DelegatingPasswordEncoder`, so parameters can change later and old hashes keep
  working; bcrypt hashes also verify.
- **Secret from the environment**: `JWT_SECRET` (at least 32 characters) has no
  default and the app fails to start without it.
- **Deny by default**: one `SecurityFilterChain` lists every public route
  (calendar read, register, login, health); everything else is rejected.
- **Minimal personal data**: e-mail (unique, normalized), name, optional phone,
  password hash, role and the privacy-policy consent (version and time).
- **Roles**: self-registration always creates a `CLIENT`. The first `ADMIN` comes
  from `ADMIN_EMAIL` and `ADMIN_PASSWORD` at startup.
- **Login hardening**: unknown e-mail and wrong password give the identical answer,
  and a decoy hash is compared for unknown e-mails to keep timing similar.

## Consequences

- Tokens cannot be revoked before they expire; the short lifetime limits the risk.
- The signing key is shared (HS256). That is fine for one deployable, and would
  change to asymmetric keys if tokens had to be verified by other services.
- The security rules live in `identity` yet name routes of other modules. They are
  kept in a single file so the exposed surface is easy to review.
- Argon2id needs BouncyCastle (`bcprov-jdk18on`), which the Boot BOM does not
  manage, so its version is pinned in `pom.xml`.

- The role travels inside the token, so a promotion or demotion applies at the
  user's next login (at most 30 minutes). The `/api/admin/**` routes are limited to
  `ADMIN` in `SecurityConfig`; the use cases do not repeat the check.
- Other modules ask identity about people only through `identity.UserDirectory`
  (for example "can this person lead sessions?"), never through its internals.

## Not done yet (tracked as risks)

- No rate limiting or lockout on login: required before a public launch.
- No refresh tokens: users sign in again after 30 minutes.
- No e-mail verification: anyone can register with an address they do not own.
- No password reset and no account deletion or data export endpoints.

## Alternatives considered

- **Server-side sessions in cookies**: simpler and revocable, but need a shared
  session store, which conflicts with free-tier instances that restart.
- **bcrypt**: no extra dependency, but Argon2id is the current OWASP first choice.
- **An external identity provider (Keycloak, Auth0)**: more features, but more
  infrastructure than this project justifies.
