# Gulfshore Resort PMS

![CI](https://github.com/polyglotarist/gulfshore-resort-pms/actions/workflows/ci.yml/badge.svg)

A property management system for **Gulfshore Resort**, a fictional beachfront resort on the Gulf of Mexico: rooms, guests, reservations, front desk, billing, housekeeping, staff and dining, with a REST API and an Angular front end.

> **Status:** early development: project skeleton and dependencies are in place. See the [progress checklist](#progress).
>
> Gulfshore Resort is a made-up brand. Any resemblance to a real hotel is coincidental.

## Tech stack

| Area | Technology |
| --- | --- |
| Language | Java 21 (Amazon Corretto) |
| Framework | Spring Boot 4.1 (Web, Data JPA, Validation, Security, Actuator) |
| Build | Maven (wrapper included) |
| Database | PostgreSQL 16, Flyway migrations |
| API docs | Swagger UI via springdoc-openapi 3 |
| Mapping | MapStruct + Lombok |
| Security | Spring Security with JWT (OAuth2 Resource Server) |
| Front end | Angular 22 (standalone components, signals), Angular Material 3, Vitest |
| Testing | JUnit 5, Mockito, AssertJ, Testcontainers, REST Assured, JaCoCo (≥ 80% coverage) |
| Containers | Docker, Docker Compose |
| CI | GitHub Actions |

## Prerequisites

- JDK 21 (Amazon Corretto recommended)
- Node 24 for the front end (`frontend/.nvmrc`; `nvm use` picks it up)
- Docker Desktop
- Git
- IntelliJ IDEA (Community Edition works) and DBeaver for database inspection

## Getting started

```bash
git clone https://github.com/polyglotarist/gulfshore-resort-pms.git
cd gulfshore-resort-pms
./mvnw compile
```

Run everything in Docker (app + database), e.g. for a demo:

```bash
cp .env.example .env              # then set POSTGRES_PASSWORD and APP_JWT_SECRET
docker compose up -d --build      # the Angular app at http://localhost:8081, API docs at /swagger-ui.html
docker compose stop app           # back to running the app from the IDE
```

Or, for day-to-day coding, only the database in Docker and the app from the IDE:

```bash
docker compose up -d postgres     # start PostgreSQL 16 on port 5434
./mvnw spring-boot:run            # Flyway creates and seeds the tables; app on :8081
```

Front end, with live reload, against the backend on :8081:

```bash
cd frontend
nvm use && npm ci
npm start                         # http://localhost:4200; /api calls are proxied to :8081
npm test                          # unit tests (Vitest)
```

The Docker image builds the Angular app and Spring Boot serves it from the same port as the API.

The staff app is at `/`; the guest booking site is at **`/stay`** (e.g. http://localhost:4200/stay).

Dev logins: `<role>@gulfshore.test` / `Admin123!` (admin, manager, receptionist, housekeeper, concierge, fnb_staff, spa_staff, guest). The demo data adds two guests who can sign in to the booking site: `amelia.hart@example.com` and `sofia.marchetti@example.com` / `Guest123!`. Test cards: `tok_visa` approves, `tok_decline` is declined.

### Demo data

On an empty database the `local` profile also fills in a believable week, so every screen has something to show:

| Screen | What's there |
|---|---|
| Front desk | 2 arrivals still to check in, 2 departures due out (one has paid, one still owes for room service), 3 guests in house including a VIP in the penthouse |
| Guests and bookings | 14 guests, 2 past stays, future stays, a returning guest, one late cancellation with a fee and one free cancellation |
| Housekeeping | This morning's stayovers, some handed to `housekeeper@`, one in progress; room 812 out of order |
| Dining | A room-service order waiting and one being prepared; tables tonight and tomorrow |
| Staff | 7 more employees and this week's roster, with a night auditor on 23:00–07:00 |

It is made through the real services, not SQL, so it follows the same rules as the app. To replay the past days, the seeder moves a dev-only clock back (`config/demo/DemoClock`), then returns it to the real time.
- **When it runs:** in `local` and `demo`, only when the database has no guests; never in tests or `prod`.
- **Starting without it:** set `APP_DEMO_DATA=false`.
- **Getting it into a database you've already used:** the seeder won't touch one that has guests, so start from an empty database. `docker compose down -v` gives you one, but it deletes all your local data.

## Production profile

`prod` reads every setting from environment variables, writes JSON log lines and turns Swagger off unless `SWAGGER_ENABLED=true`. Dev users are only seeded in `local` and `demo`.

```bash
SPRING_PROFILES_ACTIVE=prod DB_HOST=localhost DB_PORT=5434 DB_NAME=gulfshore DB_USERNAME=gulfshore \
DB_PASSWORD=<your password> APP_JWT_SECRET=$(openssl rand -base64 32) SWAGGER_ENABLED=true \
./mvnw spring-boot:run
```

Health probes for a load balancer: `/actuator/health`, `/actuator/health/liveness`, `/actuator/health/readiness` (public).

## Public demo (Render + Neon)

**Live:** [booking site](https://gulfshore-demo.onrender.com/stay) · [staff app](https://gulfshore-demo.onrender.com/login) (the first visit can take about a minute while it wakes up)

A free link to share: the whole app (API + Angular, one Docker image) on [Render](https://render.com)'s free plan, with the database on [Neon](https://neon.tech)'s free Postgres.

The `demo` profile makes a public link safe to share:

| Guardrail | How |
|---|---|
| Made-up data only | The same week as `local`; a banner on every page says not to enter real details |
| One-tap sign-in | Every staff role on `/login`, two guests on `/stay/signin` |
| Daily reset | Once the data is 24 h old (`APP_DEMO_RESET_AFTER`), every table is dropped, migrated and re-seeded, so "today" at the front desk is always today. Checked at start-up and hourly, because free hosts sleep when idle |
| No real money | The mock payment gateway only knows test cards |

`GET /api/v1/public/demo-info` tells the pages whether this is the demo and when the next reset is.

### Set it up (once)

1. **Neon:** *New project* `gulfshore`, Postgres 16, region **AWS US East 1 (N. Virginia)**. Give it a project of its own: the daily reset drops every table in its database. *Connect* shows `postgresql://neondb_owner:<password>@ep-xxxx.us-east-1.aws.neon.tech/neondb?sslmode=require`. Use the host **without** `-pooler`, because the reset needs a direct connection.
2. **Render:** *New* → *Blueprint* → pick this repo. Render reads `render.yaml` and asks for `DB_HOST`, `DB_NAME`, `DB_USERNAME` and `DB_PASSWORD`. *Apply*.
3. When the build finishes, Render shows the link. Staff sign in at `/login`; guests book at `/stay`.

Every merge to `main` redeploys. On the free plan the app sleeps after 15 minutes without visitors, and the next visit waits about a minute while it wakes.

## Logging

Every request gets an `X-Correlation-Id` (reused from the caller or generated), returned in the response and added to every log line.

- `log.info` for business events ("Reservation GS7K2P9Q created")
- `log.warn` for rejected business rules ("Double booking attempt on room 916")
- `log.error` only for failures someone must act on
- Never log passwords, tokens, card numbers or full emails; log ids instead

## Project structure

```
src/main/java/com/gulfshore/pms/
├── config/        # Security, OpenAPI, CORS configuration; demo/ = local demo data
├── controller/    # REST controllers (DTOs in, DTOs out)
├── dto/request/   # Incoming payloads with validation
├── dto/response/  # Outgoing payloads
├── entity/        # JPA entities
├── enums/         # Status and role enums
├── exception/     # Custom exceptions + global handler
├── mapper/        # MapStruct entity <-> DTO mappers
├── repository/    # Spring Data JPA repositories
├── security/      # JWT and user details
├── service/       # Service interfaces
│   └── impl/      # Service implementations
├── util/          # Helpers
└── integration/   # Mock payment, key-card, message and channel-manager services

frontend/src/app/
├── core/api/      # API types, services, error interceptor
├── core/auth/     # Login token, bearer interceptor, guards, roles
├── core/nav.ts    # Side menu, with the roles allowed on each screen
├── layout/        # Toolbar + role-filtered side menu
├── login/         # Staff login (demo logins on localhost)
├── dashboard/     # Room status and occupancy
├── rooms/         # Room list, out of order, add a room
├── availability/  # Free rooms per type for a stay
├── guests/        # Guest search, profile and stays, create and edit
├── booking/       # New booking: guest, stay, room type, rate
├── reservations/  # Reservation page and cancellation
├── front-desk/    # Arrivals, departures, in house; check-in, room changes
├── folio/         # Charges, payments, check-out
├── housekeeping/  # Task board, my tasks, maintenance reports
├── staff/         # Weekly roster, add shifts, employees
├── my-shifts/     # Anyone's own next two weeks
└── stay/          # Guest booking site: search, sign-in, checkout, my trips (pictures in public/img/rooms)
```

## Progress

This app is built by following the step-by-step instructions of [LuxStay HMS](https://github.com/polyglotarist/luxstay-hms/tree/main/docs/documentation). Step numbers here match those instructions, and every commit names its step, so the Git history can be replayed to rebuild the app.

- [x] Step 1 – Machine setup
- [x] Step 2 – Project skeleton, GitHub, PR templates
- [x] Step 3 – PostgreSQL with Docker Compose and Flyway
- [x] Step 4 – Foundation code
- [x] Step 5 – Rooms module
- [x] Step 6 – CI with GitHub Actions and 80% coverage gate
- [x] Step 7 – JWT security and roles
- [x] Step 8 – Logging and production profile
- [x] Step 9 – Guests
- [x] Step 10 – Reservations
- [x] Step 11 – Billing
- [x] Step 12 – Front desk
- [x] Step 13 – Staff
- [x] Step 14 – Housekeeping
- [x] Step 15 – Room service and restaurant
- [x] Step 16 – End-to-end tests
- [x] Step 17 – Production Docker image
- [x] Step 25 – Angular front end *(Gulfshore addition)*: login, dashboard, rooms, availability, guests, booking, front desk, folio, housekeeping, dining, staff roster, my shifts, and local demo data
- [x] Step 26 – Guest booking site *(Gulfshore addition)*: `/stay` room search with pictures and prices, guest sign-in and sign-up, checkout with a test card, my trips with cancel
- [x] Step 27 – Food flow *(Gulfshore addition)*: guests order room service, the kitchen delivers and takes payment or charges the room, printable receipts and bill; date range calendar on the booking site
- [x] Step 28 – Free public demo *(Gulfshore addition)*: `demo` profile with a daily reset, one-tap sign-in, Render Blueprint with a Neon database
- [x] Step 29 – Email or text a receipt or bill *(Gulfshore addition)*: besides printing, receipts for staff and guests, the bill for the front desk; a mock gateway previews the message and sends nothing
- [ ] Steps 18–20 – AWS infrastructure, deploy pipeline, release *(on hold)*

## Commit convention

Commits follow [Conventional Commits](https://www.conventionalcommits.org/) and reference the build step, so the history reads as a step-by-step log:

```
<type>: Step <n>.<item> – <what was done>
```

Types used: `feat`, `fix`, `build`, `test`, `docs`, `chore`, `ci`, `refactor`.
