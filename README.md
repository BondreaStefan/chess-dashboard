# Chess Coach Dashboard

![CI](https://github.com/BondreaStefan/chess-dashboard/actions/workflows/ci.yml/badge.svg)

A web dashboard for chess coaches to manage their students, follow their games and track their progress.

Games arrive automatically from Lichess and Chess.com, or can be uploaded as PGN. The application works out which side the student played, removes duplicates across sources, and builds per-student statistics, rating histories and a dashboard of recent activity.

> **Status:** work in progress. The backend and the main frontend pages are functional and tested; game viewing, analysis and deployment are next.

---

## Features

**Implemented**

- Coach accounts with JWT authentication and two roles: `ADMIN` and `COACH`
- Ownership-based authorization: each coach sees and manages only their own students and games
- Student management, including Lichess and Chess.com usernames
- **Automatic synchronization with Lichess and Chess.com**
  - the last 24 months are fetched as soon as an account is added or changed
  - every student is synced once a day
  - coaches can start a sync at any time and follow its status
- PGN import: single game, multi-game batch, or `.pgn` file upload
- Automatic detection of the student's colour from their online usernames
- Detection of the platform and time class of each game, using each platform's own rules
- Duplicate detection across all sources, including over-the-board games
- Per-student statistics: results overall and by colour, with win rates
- Rating cards for every platform and time class, with a six-month rating history
- Dashboard: active students, most active student, activity levels and rating trends over the last 14 days
- Frontend: login, dashboard, students list and creation, student page with ratings, results, games, PGN import and sync status

**Planned**

- Editing students from the frontend
- Game viewer with move-by-move navigation
- Stockfish analysis: accuracy, mistakes and blunders, evaluation graph
- Opening statistics
- Deployment: Docker images, infrastructure as code with Terraform, server configuration with Ansible

---

## Tech stack

| Layer | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 4.2, Spring Data JPA, Spring Security, Bean Validation |
| Database | PostgreSQL 17, Flyway migrations |
| Auth | JWT (jjwt), BCrypt |
| Integrations | Spring `RestClient` for the Lichess and Chess.com APIs, scheduled and asynchronous jobs |
| Chess | [chesslib](https://github.com/bhlangonijr/chesslib) for PGN parsing |
| Testing | JUnit 5, Mockito, AssertJ, MockMvc, MockRestServiceServer, Testcontainers |
| Frontend | React, JavaScript, Vite, TanStack Query, React Router, Recharts |
| Tooling | Maven, Docker Compose, GitHub Actions |

---

## Getting started

### Prerequisites

- Java 21
- Docker (for the database and for Testcontainers)
- Node.js LTS (for the frontend)

### 1. Configure the environment

```bash
cp .env.example .env
```

Then edit `.env`:

| Variable | Purpose |
|---|---|
| `DB_PASSWORD` | Password for the local PostgreSQL container |
| `JWT_SECRET` | Signing key for tokens — at least 32 characters, randomly generated |
| `ADMIN_EMAIL` | Email of the admin account created on first startup |
| `ADMIN_PASSWORD` | Password of that admin account |

The same `.env` file is read by both Docker Compose and Spring Boot. It is git-ignored and must never be committed.

### 2. Start the database

```bash
docker compose up -d
```

PostgreSQL is exposed on port `5433` to avoid clashing with a local installation.

### 3. Start the backend

```bash
./mvnw spring-boot:run
```

To use the development profile (formatted SQL and debug logging):

```bash
./mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Flyway applies the migrations on startup. On first run, an admin account is created from `ADMIN_EMAIL` and `ADMIN_PASSWORD`.

The API is available at `http://localhost:8080/api/v1`.

### 4. Start the frontend

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. The Vite dev server proxies `/api` requests to the backend, so no CORS configuration is needed in development.

### 5. Log in

Use the admin credentials from `.env`, or register a coach account through `POST /api/v1/auth/register`.

### Daily sync schedule

The daily sync runs at 04:30 Europe/Bucharest by default. The schedule is set by the `sync.daily-cron` property (a six-field Spring cron expression); the value `-` disables it.

---

## Running the tests

```bash
./mvnw verify
```

Docker must be running: repository and integration tests start a real PostgreSQL container through Testcontainers.

On every push and pull request, GitHub Actions runs the backend test suite and lints and builds the frontend.

---

## API overview

All endpoints are prefixed with `/api/v1`. Errors are returned as [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) Problem Details.

| Method | Path | Access | Description |
|---|---|---|---|
| `POST` | `/auth/register` | public | Register a coach account |
| `POST` | `/auth/login` | public | Obtain a JWT |
| `GET` / `PUT` | `/coaches/me` | authenticated | Read or update own profile |
| `GET` | `/coaches` | admin | List coaches |
| `GET` / `PUT` / `DELETE` | `/coaches/{id}` | admin | Manage a coach |
| `GET` / `POST` | `/students` | authenticated | List own students / create one |
| `GET` / `PUT` / `DELETE` | `/students/{id}` | owner | Manage a student |
| `PUT` | `/students/{id}/coach` | admin | Reassign a student to another coach |
| `GET` | `/students/{id}/sync` | owner | Sync status for each platform |
| `POST` | `/students/{id}/sync` | owner | Start a sync in the background (`202 Accepted`) |
| `POST` | `/games` | owner | Upload a single PGN game |
| `POST` | `/games/import` | owner | Import multiple games from one PGN |
| `POST` | `/games/import/file` | owner | Upload a `.pgn` file (multipart) |
| `GET` | `/games?studentId=` | owner | Paginated game history (`page`, `size`, `sort`) |
| `GET` / `DELETE` | `/games/{id}` | owner | Read or delete a game |
| `GET` | `/stats?studentId=` | owner | Student statistics |
| `GET` | `/stats/ratings?studentId=` | owner | Rating history for each platform and time class |
| `GET` | `/dashboard` | authenticated | Dashboard data for the coach's students |

Ready-to-run requests are available in the `.http` files in the repository root (VS Code REST Client).

---

## Architecture and design decisions

**Package by feature, with boundaries enforced by the compiler.**
The backend is organised into `auth`, `coach`, `student`, `game`, `sync` and `dashboard` packages. Entities, repositories and mappers are package-private; only services, controllers and DTOs are public. A package can reach another only through its service, so persistence details never leak across features.

**Ownership checks return 404, not 403.**
A coach requesting another coach's student receives `404 Not Found`. A resource that does not belong to you does not exist for you, so its existence is never confirmed.

**Role checks are declarative; ownership checks live in services.**
Admin-only endpoints use `@PreAuthorize`, applied at class level where possible so that new endpoints are secure by default. Ownership depends on data, so it is enforced in the service layer through filtered queries. Internal methods used by background jobs skip the check and document that their callers must pass authorized data.

**Stateless JWT authentication.**
Tokens carry the coach's id, email and role, so authorization needs no database lookup per request. Unauthenticated requests receive `401`, unauthorized ones `403`, both as Problem Details.

**Flyway owns the schema.**
Hibernate runs with `ddl-auto=validate`: it checks that entities match the schema but never changes it. Every schema change is a versioned migration.

**The raw PGN is the source of truth.**
Each game stores its full PGN alongside the extracted metadata, so games can be reprocessed if the parser improves.

**The parser is isolated.**
All use of chesslib is confined to a single class that turns PGN text into a plain record. The rest of the application does not depend on the library.

**Time classes follow each platform's rules.**
Lichess and Chess.com classify the same time control differently (`5+5` is rapid on Lichess and blitz on Chess.com), and ratings are kept separately per class. Each game is classified with the rules of its own platform, so rating charts never mix pools.

**Duplicates are detected by content, not by platform id.**
Chess.com bulk exports carry no game link, and the same game exported in two formats can carry different start or end times. A fingerprint of the players, the game date and the moves identifies a game consistently across all sources, including over-the-board games with no id at all. Uniqueness is per student, so a game between two students of the same coach is stored once for each.

**The dashboard is computed in one request.**
A single endpoint aggregates activity, the most played platform and time class, and rating trends in SQL, instead of one request per student from the browser. The decision rules live in a plain class tested without Spring or a database.

**Synchronization is safe to repeat.**
- A sync is claimed with an atomic update, so two syncs of the same student never run at once; a sync stuck for 30 minutes is reclaimed.
- Lichess syncs overlap the previous run by two days, so games still in progress at sync time are not lost; the fingerprint removes the overlap.
- Chess.com is synced month by month: unchanged months return `304 Not Modified` through ETags, and each imported month is recorded, so an interrupted sync resumes where it stopped.
- Only standard chess is imported: Lichess is filtered by performance type, Chess.com by its `rules` field.

**"Sync now" answers before the work starts.**
The sync is claimed inside the request and the download runs in the background, so the response already reports `RUNNING` and the frontend can poll until it finishes.

**Account changes reach the sync through events.**
The student package publishes an event when an online account changes; the sync package listens after the transaction commits, resets the sync state for that platform and starts a new 24-month sync. The student package does not depend on the sync package.

**The daily job runs sequentially at 04:30.**
Students are synced one after another to respect platform rate limits. The time avoids 03:00–04:00, the daylight saving transition hour in Europe/Bucharest.

**Secrets fail fast.**
`JWT_SECRET` and `DB_PASSWORD` have no defaults: if they are missing, the application refuses to start instead of running with a weak key.

---

## Known limitations

- **PGN is normalised on import.** Stored PGN is re-serialised by chesslib: tag order may change, and the `Termination` tag is not preserved.
- **Chess.com bulk exports have no ECO codes.** Games synced through the API do include them.
- **A file import is all-or-nothing on parse errors.** One malformed game or non-standard variant rejects the whole file; exclude variants when exporting. Games without moves are skipped.
- **One unparseable game blocks its Chess.com month** during sync until it can be parsed; parsing each game separately is a possible improvement.
- **Imports are limited to 1000 games and 10 MB per file.** Synchronization has no such limit.
- **Lichess correspondence games** are classified as `UNKNOWN`, because chesslib maps the `-` time control to `?`, and games longer than the two-day sync overlap may be missed.
- **Two games with identical moves** between the same players on the same day are treated as one.
- **Games keep the source they first arrived through.** A game uploaded from a file and later found by the sync stays marked as a manual import.
- **Games from a previous account are kept** when a student's username changes.
- **Username uniqueness is case-sensitive** in the database, while sync treats usernames case-insensitively.
- **Student emails are globally unique**, so the same student cannot belong to two coaches.
- **Tokens are stored in `localStorage`**, a common trade-off for an MVP; an `HttpOnly` cookie would be more resistant to XSS.
- **No token refresh.** Tokens expire after one hour and the user logs in again.

---

## Project structure

```
chess-dashboard/
├── src/main/java/.../chess_dashboard/
│   ├── auth/       authentication, JWT, security filter
│   ├── coach/      coach accounts and admin bootstrap
│   ├── student/    student management
│   ├── game/       PGN parsing, games, statistics, rating queries
│   ├── sync/       Lichess and Chess.com clients, sync state, daily job
│   ├── dashboard/  dashboard rules and endpoint
│   └── common/     configuration, exception handling
├── src/main/resources/db/migration/   Flyway migrations
├── src/test/                          unit, web and repository tests
├── frontend/                          React application
├── compose.yaml                       local PostgreSQL
└── .github/workflows/ci.yml           CI pipeline
```

---

## License

This project is licensed under the [MIT License](LICENSE).
