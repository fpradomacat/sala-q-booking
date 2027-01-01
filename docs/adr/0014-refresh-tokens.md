# ADR-0014: Staying signed in with rotating refresh tokens

- Status: Accepted
- Date: 2027-01-01
- Refines: ADR-0005 (which left refresh tokens for later)

## Context

The access token lives only in memory, so a page reload, a new tab or an e-mailed link
signed the person out, and so did the 30-minute expiry. For a booking site that people open
from links and phones, that is a poor experience. Storing the access token in `localStorage`
would fix it but hands it to any script that runs on the page (XSS).

## Decision

- **Two tokens.** The short-lived JWT access token stays in memory. A **refresh token**, an
  opaque random value (256 bits), is stored in an **HttpOnly, SameSite=Strict** cookie
  (`Secure` when `PUBLIC_URL` is https) whose **path is `/api/auth`**: scripts cannot read it
  and the browser sends it only to the sign-in endpoints.
- **Only the SHA-256 hash is stored** (`refresh_token`), like the e-mailed link tokens.
- **Rotation.** `POST /api/auth/refresh` returns a new access token and replaces the refresh
  token; every token works once. Using the app keeps the session going; 30 days without use
  ends it (`salaq.security.refresh-token-ttl`).
- **Reuse detection.** Presenting an already-used token ends every session of that person,
  because it may have been copied. A 10-second grace period covers two tabs or a retried
  request, which are refused without ending anything. The claim that only one of several
  simultaneous refreshes wins is enforced by a conditional `UPDATE` and has a concurrent test.
- **Logout** (`POST /api/auth/logout`) deletes the token and clears the cookie. A completed
  password reset ends all of the person's sessions.
- **CSRF.** The endpoints that read the cookie only hand a token back to the caller: a
  cross-site request cannot read the response, and `SameSite=Strict` stops browsers sending
  the cookie cross-site anyway. Nothing that changes data reads the cookie, so CSRF protection
  stays off for the rest of the API.
- **Client.** At start-up the app calls `refresh` if this browser has a session hint in
  `localStorage` (no secret, it only avoids a pointless failing request for visitors). When an
  API call gets 401 it renews once, shared between concurrent calls, and repeats the request.

## Consequences

- Access tokens still cannot be revoked before they expire (up to 30 minutes); ending a
  session stops renewals.
- A role change applies at the next refresh, so at most 30 minutes, as before.
- The cookie needs the app and the API on the same site (the nginx proxy already does that).
  If they ever live on different sites, `SameSite` and CORS must be revisited.
- Expired rows are deleted when somebody signs in.
- Not done: a list of devices/sessions for the person, and "sign out everywhere".
