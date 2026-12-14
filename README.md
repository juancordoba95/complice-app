# Cómplice — date ideas for couples

> A full-stack web app that suggests **real places** for a date, based on where the couple is, what both partners like, how far they want to go and how much they want to spend.

**Live demo:** https://complice-app.vercel.app
**Demo account:** `demo@example.com` / `democomplice2027` *(already paired with a partner, so every feature works right away)*
<!-- TODO (Juan Diego): replace DEMO_EMAIL / DEMO_PASSWORD with the main demo account only, after testing the login in a clean window -->

<!-- TODO (Juan Diego): add 2–3 mobile screenshots or a short GIF here, e.g.
<p align="center">
  <img src="docs/screenshots/ask-for-a-date.png" width="250" alt="Ask for a date">
  <img src="docs/screenshots/options.png" width="250" alt="Three real places">
  <img src="docs/screenshots/assistant.png" width="250" alt="AI assistant">
</p>
-->

I built Cómplice to solve a real problem: my partner and I kept asking "what do we do today?". We use it ourselves, from our phones. It's also my main portfolio project as a backend developer, so I built it with production practices: stateless JWT security, layered architecture, typed error handling, unit tests, Docker, secrets in environment variables, health checks and uptime monitoring.

---

## Features

- **Accounts & security**: register and log in with JWT. The current user always comes from the token, never from the URL.
- **Couples**: one partner generates a 6-character invite code (single use, expires in 48 h) and the other joins with it.
- **Taste profile**: each partner picks what they like per category (food, outdoors, culture) with subcategories.
- **Ask for a date**: choose a category and subcategories, max distance (km) and budget → get **3 real places** nearby, never repeating places already in the couple's history.
- **"Surprise us"**: uses the tastes both partners share; if there are none, it falls back to either partner's tastes.
- **History**: the couple saves the place they picked and can delete entries (with ownership checks).
- **AI assistant**: describe the date in plain language ("something cheap and outdoors, not too far") and the AI turns it into search filters. The places themselves always come from Geoapify. **The AI never invents places.**

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 17, Spring Boot 4, Spring Web MVC, Spring Data JPA (Hibernate), Spring Security, JJWT, Spring Boot Actuator |
| Database | MySQL-compatible ([TiDB Cloud](https://tidbcloud.com) in production, MySQL locally) |
| Frontend | React 19, Vite, Tailwind CSS, React Router (mobile-first) |
| External APIs | Geoapify Places (place search), Groq and Google Gemini (AI assistant) |
| Testing | JUnit 5, Mockito, AssertJ, MockRestServiceServer; end-to-end smoke test with `curl` |
| Infrastructure | Docker (multi-stage build), Render (API), Vercel (frontend), TiDB Cloud (DB), cron-job.org + UptimeRobot (keep-alive and monitoring) |

### Why this stack

- **Java + Spring Boot**: the most common backend stack in the job market I'm targeting. It also gives me mature, well-tested building blocks for the parts that must not fail: authentication, validation and persistence.
- **Relational database (MySQL / TiDB)**: the data is naturally relational (users → couples → preferences → proposals) and needs consistency, for example "a user can only be in one active couple". TiDB Cloud is MySQL-compatible, so moving from the previous provider only meant changing environment variables, not code.
- **React + Vite + Tailwind**: a fast way to build a mobile-first UI that showcases the API. The frontend is intentionally thin; the business logic lives in the backend.
- **Geoapify instead of Google Places**: a free tier with no credit card required, and enough place categories and filters for this use case.
- **Free-tier hosting**: Render + Vercel + TiDB Cloud keep the whole system online at zero cost, which is realistic for a side project and taught me to work around free-tier limits (cold starts, SSL-only DBs).

## Architecture

```
┌───────────────┐   /api/*   ┌─────────────────────┐     ┌──────────────────┐
│ React (Vercel)├───proxy───►│ Spring Boot (Render)├────►│ TiDB Cloud (SQL) │
└───────────────┘            │  Docker container   │     └──────────────────┘
                             │                     ├────► Geoapify Places
                             │                     ├────► Groq (primary AI)
                             └─────────────────────┴────► Gemini (fallback AI)
```

Backend package structure (`com.juancordoba.complice_app`):

```
config/       Security config, JWT filter
controller/   REST controllers (thin: read the request, delegate to services)
service/      Business rules, external API clients (Geoapify, AI providers)
repository/   Spring Data JPA repositories
entity/       JPA entities: User, Couple, Preference, DateProposal
dto/          Request/response objects and Geoapify response mapping
exception/    Domain exceptions + GlobalExceptionHandler → consistent HTTP errors
```

## Technical decisions

**Security**
- **Stateless JWT authentication.** The user is resolved from the token with `@AuthenticationPrincipal`. Endpoints never take a user or couple ID in the URL, which removes a whole class of IDOR bugs ("change the ID in the URL and see someone else's data").
- **Ownership checks on writes**: a proposal can only be deleted by the couple that owns it.
- **Passwords hashed with BCrypt**, plus unique emails.
- **Secrets only in environment variables** (`DB_*`, `JWT_SECRET`, API keys). Nothing sensitive is committed.
- **Docker image runs as a non-root user**; the build uses a multi-stage image (Maven + JDK → JRE only).

**Domain model**
- **`Couple` stores `user1Id` / `user2Id` instead of a join table.** A couple is always exactly two people, so a join table added complexity without benefit. The trade-off: "one active couple per user" can't be a simple DB constraint in MySQL with this model, so it's enforced in the service layer.
- **The `Couple` is created when the invite is generated** (with `user2Id = null`) and completed when the partner joins. Codes are single-use and expire after 48 h. Users can't join their own code or join while already in a couple.
- **One `Preference` row per user + category, written as an upsert**, so updating tastes never creates duplicates.

**Date proposals**
- **Proposals mix "near" and "far" results.** Results are sorted by proximity only up to a 10 km radius; beyond it they aren't, so suggestions don't all cluster in the city centre.
- **No repeats**: places already in the couple's history are filtered out (by place ID, or by name + address for older records).
- **Budget filter**: each taste has a minimum budget (sushi isn't offered on a "cheap" date), and "cheap" asks Geoapify to drop places marked as having a paid entrance; places with no data are kept rather than wrongly excluded.

**AI assistant: designed to fail safely**
- **The AI only translates language into filters.** It returns JSON that matches a schema (category, tags, distance, budget). The backend validates it: an invalid category cancels the search, and invalid tags, distances or budgets are corrected. Places always come from Geoapify, so the AI cannot invent a place.
- **Privacy by design**: the prompt only includes tastes and the valid catalog, never names, emails or user IDs. Chat history is capped in both message count and length.
- **Resilient provider chain (Template Method + fallback).** `AbstractAiClient` holds the shared logic (retries on 429/503, alternative models, timeouts); `GroqAiClient` and `GeminiAiClient` only define URL, auth, request body and response parsing. `FallbackAiClient` (`@Primary`) calls the primary provider and switches to the backup if it fails, all within a total time budget of about 10 s, so the user never waits forever.

**Operations**
- **Public health check** at `/actuator/health`. It exposes no details and returns `503` if the database is down.
- **Monitoring**: UptimeRobot checks the health endpoint every 5 minutes and alerts by email; a cron job keeps the free Render instance from sleeping.
- **Same-origin frontend**: Vercel proxies `/api/*` to the backend, so there's no CORS configuration to maintain.

## API overview

All endpoints except register, login and the health check require `Authorization: Bearer <token>`.

| Method | Endpoint | Description |
|---|---|---|
| POST | `/users/register` | Create an account |
| POST | `/users/login` | Log in, returns a JWT |
| GET | `/users/me` | Current user and couple status |
| POST | `/couples/invite` | Generate an invite code |
| POST | `/couples/join` | Join a couple with a code |
| POST | `/preferences` | Save tastes for a category (upsert) |
| GET | `/preferences` | Get my tastes |
| GET | `/proposals/options` | Get 3 real place options (category, tags, distance, budget, location) |
| POST | `/proposals` | Save the chosen place to the history |
| GET | `/proposals/history` | Couple's date history |
| DELETE | `/proposals/{id}` | Delete a history entry (owner only) |
| POST | `/assistant/chat` | AI assistant: natural language → real places |
| GET | `/actuator/health` | Health check (public) |

Errors are mapped by a `GlobalExceptionHandler` to consistent status codes: `400` invalid input, `401` missing or invalid token, `403` not the owner, `404` not found, `409` business conflicts (already in a couple, no active couple, place already in the history), `410` expired invite code and `502` when the place search provider fails.

## Running locally

**Requirements:** Java 17, Maven (or the included wrapper), Node 20+, a MySQL-compatible database.

1. Set the environment variables:

   | Variable | Purpose |
   |---|---|
   | `DB_URL` | JDBC URL, e.g. `jdbc:mysql://localhost:3306/complice_db` |
   | `DB_USERNAME` / `DB_PASSWORD` | Database credentials |
   | `JWT_SECRET` | Secret used to sign tokens (at least 32 characters) |
   | `GEOAPIFY_API_KEY` | Geoapify Places API key |
   | `GROQ_API_KEY` / `GEMINI_API_KEY` | AI providers (optional: without them, the assistant replies with a fallback message) |

2. Start the backend:
   ```bash
   ./mvnw spring-boot:run
   ```
3. Start the frontend:
   ```bash
   cd frontend
   npm install
   npm run dev
   ```

**With Docker:**
```bash
docker build -t complice-app .
docker run --env-file complice.env -p 8080:8080 complice-app
```

### Demo data

`scripts/seed-demo.sh` creates the demo couple through the API: two accounts, paired, with tastes loaded and two real places in their history. Passwords are never stored in the repo; they're passed as environment variables:

```bash
DEMO_PASSWORD='...' DEMO_PARTNER_PASSWORD='...' ./scripts/seed-demo.sh
```

It targets `http://localhost:8080` by default (set `BASE_URL` to use another instance) and is safe to run more than once.

## Testing

**Unit tests** cover `DateProposalService`, where most of the business logic lives: budget and taste filters, "Surprise us", no-repeat history, distance and ordering rules, Geoapify errors, and ownership checks when saving or deleting. Repositories and services are mocked with Mockito, and Geoapify is simulated with `MockRestServiceServer`, so they run in about two seconds with no network or database.

```bash
./mvnw test -Dtest='DateProposalServiceTest*'
```

**End-to-end smoke test**: `scripts/smoke-test.sh` is written with `curl` (75 cases). It covers the full flow (register → login → couple → preferences → proposals → history), plus authorization, validation and error codes. It runs against both a local instance and production.

```bash
./scripts/smoke-test.sh
```

## Roadmap

- Integration tests with Testcontainers (real MySQL)
- CI with GitHub Actions (build + tests on every PR)
- `docker-compose` for one-command local setup
- Mark a date as "done" and rate it in the history

## Author

**Juan Diego Córdoba**, backend developer (Java / Spring Boot)
GitHub: [@juancordoba95](https://github.com/juancordoba95) · LinkedIn: https://www.linkedin.com/in/juan-c%C3%B3rdoba-7159a023b/
