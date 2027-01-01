# Deploying for free

Three pieces, all with a free tier and no credit card needed (check each site's current
terms before relying on them):

| Piece | Service | Why |
|---|---|---|
| Database | **Neon** (PostgreSQL 17) | Free Postgres that does not expire. |
| Backend | **Render** (Docker web service) | Builds from this repository's `backend/Dockerfile`. |
| Frontend | **Netlify** | Static hosting; it also forwards `/api/*` to the backend, so the browser talks to one origin and CORS is not needed. |

**Trade-offs to know about:** the free Render service goes to sleep after ~15 minutes
without traffic and takes about a minute to wake up (the first visit after a quiet
period is slow). Fine for a pilot; move to a paid plan (a few euros a month) when the
centre depends on it. Free tiers change: verify before committing to a plan.

## 1. Database (Neon)

1. Create an account at neon.tech and a project (region: Frankfurt, closest to Spain).
2. In **Connection details** pick *Parameters only* and note host, database, user and password.
3. Build the JDBC URL: `jdbc:postgresql://HOST/DATABASE?sslmode=require`
   (user and password go in their own variables, not inside the URL).

The schema is created by Flyway on first start; there is nothing to run by hand.

### Is Render the best place for the backend?

For a free pilot it is the simplest option, not the best one. It builds straight from the
Dockerfile and needs no server administration, but the free instance sleeps after ~15
minutes and has little memory for a JVM (hence the heap limits in the Dockerfile).
Alternatives, from my knowledge at the time of writing (free tiers change, verify first):

| Option | Good | Watch out |
|---|---|---|
| **Render free** | Easiest; Git push deploys; no card. | Sleeps when idle (about a minute to wake); 512 MB RAM. |
| **Render paid** (a few euros/month) | Never sleeps; same setup. | Not free. The sensible step once the centre depends on it. |
| **Google Cloud Run** | Generous free quota; scales to zero. | Needs a card; JVM cold start is several seconds. |
| **Oracle Cloud Always Free VM** | Powerful, never sleeps. | You administer the server; sign-up and capacity are picky. |
| **Fly.io / Railway / Koyeb** | Nice developer experience. | Free allowances are small or trial-only; check the current terms. |

Recommendation: start on Render free to validate, and move to Render paid (or a small VPS
with `docker compose`) before announcing it to clients. Do not use Render's own free
Postgres: it expires; that is why the database lives on Neon.

## 2. Backend (Render)

1. Create an account at render.com and connect your GitHub repository.
2. **New → Blueprint**, select this repository: Render reads `render.yaml`.
3. Fill in the variables it asks for:
   - `DB_URL`, `DB_USER`, `DB_PASSWORD`: from step 1.
   - `ADMIN_EMAIL`, `ADMIN_PASSWORD`: the first administrator (use a long, unique
     password; it is only used if no admin exists yet).
   - `JWT_SECRET` is generated for you. Never reuse the development value.
4. Deploy. When the log says `Started SalaQBookingApplication`, open
   `https://YOUR-SERVICE.onrender.com/actuator/health`: it should answer `{"status":"UP"}`.

Do **not** set `SPRING_PROFILES_ACTIVE=demo` in production: it seeds example data.

## 3. Frontend (Netlify)

1. Edit `netlify.toml` and replace `YOUR-BACKEND.onrender.com` with your Render address.
   Commit and push.
2. At netlify.com: **Add new site → Import from Git**, pick the repository. The build
   settings come from `netlify.toml`.
3. Open the Netlify address, sign in with the admin account and check `/admin`.

## 4. E-mail (optional)

Without this, notification e-mails are only logged. For real delivery use any SMTP
provider with a free tier (for example Brevo) and set on Render:

```
MAIL_ENABLED=true
MAIL_HOST=smtp-relay.brevo.com     (your provider's host)
MAIL_PORT=587
MAIL_USER=...                      MAIL_PASSWORD=...
MAIL_AUTH=true                     MAIL_STARTTLS=true
MAIL_FROM=Sala Q <no-reply@your-domain>
```

Use a sender address your provider has verified, or messages will be rejected or land in spam.

**On your own machine** (`docker compose up`) e-mail never leaves it: it is caught by
Mailpit (http://localhost:8025). That is on purpose, so tests cannot mail real people. To
receive real e-mail locally, copy `.env.example` to `.env`, fill in the SMTP settings
(the file has a Gmail example with an app password) and run `docker compose up -d`
again. Never commit `.env`.

## 5. Before real clients use it

- Set `PUBLIC_URL` on Render to your Netlify address: it is the base of the link in the
  confirmation e-mail. Without working e-mail (step 4) nobody but admin-created accounts can
  book, because new clients must confirm their address first.

- [ ] Complete and review the privacy policy text (`/privacy` is a draft).
- [ ] Change the admin password you used for the first deploy if it was ever shared.
- [ ] Make sure `JWT_SECRET` is the generated one and the demo profile is off.
- [ ] Back up the database: Neon keeps point-in-time history on the free plan for a short
      window; export a dump (`pg_dump`) before risky changes.
- [ ] Decide who is the data controller and put their contact in the privacy page.

## Limits worth remembering

- People stay signed in through a refresh cookie for 30 days of use (ADR-0014). Serve the
  app over https and set `PUBLIC_URL` to the https address so the cookie is marked `Secure`;
  the app and `/api` must share one origin.
- Login is rate limited per e-mail, in memory (ADR-0009).
- The first request after the backend sleeps can time out in the browser; retrying works.

## Troubleshooting

- **The backend stops at start-up with a Flyway error about `session_room_no_overlap`** (older
  builds): the database held sessions that overlap in the same room or with the same instructor.
  Current builds resolve them in migration V10 by cancelling the later one and its bookings. If you
  see it, update to the latest version and restart.
