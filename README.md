# LabVerse AI

The foundation includes a public landing page, email/password accounts, optional Google and GitHub OAuth, and private profiles. The research workspace adds private projects and structured experiment plans with immutable revision history. Phase 3 adds a bounded, deterministic logistic population-growth model for Biology experiments. Phase 4 adds a bounded Three.js universe simulator connected to Physics experiments. Phase 5 adds an optional Google Gemini adapter for clearly labeled synthetic measurement datasets.

## Repository layout

This is a small monorepo so the independently deployable frontend and API can share one repository and one local setup:

- `frontend/` — React, TypeScript, Vite, and Tailwind CSS.
- `backend/` — Java 21, Spring Boot, Maven, PostgreSQL, and Flyway.

The frontend development server proxies API and OAuth routes to the backend. In production, serve both behind one site origin (for example, route `/api`, `/oauth2`, and `/login` to the API); the API intentionally does not enable cross-origin credential sharing.

## Prerequisites

- Node.js 20+ and npm.
- Java 21.
- PostgreSQL 15+.
- Maven 3.9+.

## Local setup

1. Create a PostgreSQL database and user (or adapt the connection settings below).
2. Use `.env.example` as a reference and set the variables in the backend process environment; Spring Boot does not load `.env` files automatically. For PowerShell, for example:

   ```powershell
   $env:DATABASE_URL = "jdbc:postgresql://localhost:5432/labverse"
   $env:DATABASE_USERNAME = "labverse"
   $env:DATABASE_PASSWORD = "change-me"
   ```

3. Start the API from `backend/` with `mvn spring-boot:run`.
4. In another terminal, run `npm install` and `npm run dev` from `frontend/`.
5. Open `http://localhost:5173`.

Flyway creates the schema on API startup. Hibernate validates the migrated schema and does not create or alter tables.

## Research workspace

Signed-in users can create, edit, and archive their own projects. Each active project can contain experiment plans with a title and structured specification: scientific domain, research question, optional hypothesis/methodology, and independent/dependent/control variables with units and notes. All reads and writes are scoped to the authenticated owner; another user's project is reported as not found.

Every experiment starts at revision 1. Saving an edit creates a new revision. Restoring an older revision copies its specification into a new revision rather than deleting or replacing history. Archived projects and their experiments remain readable but cannot be edited.

The API is under `/api/projects`: `GET`/`POST /api/projects`, `GET`/`PUT /api/projects/{id}`, `POST /api/projects/{id}/archive`, and nested `/experiments` routes for listing, creating, editing, reading revision history, and restoring a revision. All write requests require the authenticated session and CSRF header returned by `/api/csrf`.

Experiment plans and revisions are stored privately per account. AI recommendations are not generated.

## Biology population-growth model

Biology experiments can run a deterministic, single-population logistic growth model: `dN/dt = rN(1 − N/K)`, where `N` is population abundance, `r` is the intrinsic growth rate per day, and `K` is carrying capacity. The model evaluates the closed-form trajectory at the requested time intervals and returns population and instantaneous-growth-rate samples. These are calculated values, not measurements or species-specific predictions.

Each immutable saved run records its parameters, model key/version, results, and the experiment revision used to create it. Run creation is limited to active Biology experiments; owner-scoped history and results remain readable for archived projects. The API is under `/api/projects/{projectId}/experiments/{experimentId}/population-growth-runs`.

The model assumes a closed, well-mixed population with constant growth rate and carrying capacity. It has no age or spatial structure and excludes migration, predation, species interactions, environmental variation, and stochastic effects. Population values are continuous deterministic abundances rather than integer counts. Inputs are bounded (initial population 1–1,000,000,000; carrying capacity 1–1,000,000,000,000 and greater than initial population; growth rate 0–2 per day; duration 0.1–3,650 days; timestep 0.1–30 days), and each run is limited to 5,000 time intervals.

## 3D universe simulator

Physics experiments can run a deterministic Newtonian N-body model visualized in an interactive Three.js scene. Users edit and place 2–12 point masses by setting their initial position and velocity, then inspect the resulting trajectory with orbit/zoom controls, selectable objects, a play/pause and scrub timeline, object-position readouts, and time-series charts for distance and system energy. Each run is saved with its model version and exact Physics experiment revision; run history is private and can still be viewed when a project is archived.

The model uses AU, years, and solar masses, so `G = 4π² AU³/(M☉·year²)`. It uses fixed-step velocity-Verlet integration and 0.01 AU gravitational softening. Positions are bounded to ±100 AU, velocities to ±50 AU/year, masses to 0.000001–100 solar masses, duration to 0.1–100 years, and timestep to 0.001–0.1 years; each run is capped at 2,000 intervals. A dynamical-timescale guard rejects steps that cannot resolve the closest interaction, and a numeric bound rejects divergent states. Rendering sizes are not physical scale. This is an educational point-mass model, not an astronomical prediction: it omits relativistic effects, physical radii/collisions, external forces, and effects outside the modeled bodies.

## Synthetic measurement generation

Phase 5 provides the provider-neutral `SyntheticMeasurementProvider` contract and a Google Gemini implementation using the `generateContent` REST API with structured JSON output. Set `GEMINI_API_KEY` in the backend process environment to enable it; without a key, generation remains disabled and the API returns `503 Service Unavailable`. `GEMINI_MODEL` optionally overrides the default `gemini-3.8-flash` model. Create/manage a key with Gemini API access in [Google AI Studio](https://aistudio.google.com/apikey); never commit a real key. For local PowerShell, set `$env:GEMINI_API_KEY = "..."` before starting the API.

Before generation, the user must explicitly consent to sending the experiment title, revision, research question, hypothesis, methodology, domain, and variables to Google. The request asks for synthetic data only and requests that Gemini not store the request. Output must match the experiment variables and requested 1–100 rows; invalid, incomplete, or oversized output is rejected. Accepted datasets are stored immutably with the source experiment revision and provider/model/adapter metadata. Every response and UI view labels the values synthetic and warns they are not real observations or scientific evidence.

The API is under `/api/projects/{projectId}/experiments/{experimentId}/measurement-runs`: `GET .../availability`, `POST` to generate, `GET` for owner-scoped history, and `GET /{runId}` for one saved dataset. Generation is available only for active projects.

## Authentication configuration

Email/password registration and login work without third-party credentials. Passwords are BCrypt-hashed; authenticated state uses a server-side session cookie and state-changing requests require a CSRF token.

OAuth is optional and is only exposed for providers with both client ID and secret configured:

- **Google:** create an OAuth 2.0 web client and add `http://localhost:8080/login/oauth2/code/google` as an authorized redirect URI. Set `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`.
- **GitHub:** create an OAuth app and set its callback URL to `http://localhost:8080/login/oauth2/code/github`. Set `GITHUB_CLIENT_ID` and `GITHUB_CLIENT_SECRET`. The app requests `read:user` and `user:email`, and only accepts a verified primary email.

Set `APP_FRONTEND_URL` to the frontend origin and `OAUTH_REDIRECT_BASE_URL` to the API origin in each environment. Use HTTPS and set `SESSION_COOKIE_SECURE=true` in production. Never commit real credentials.

Email verification, password recovery, outbound email, account deletion, and production rate limiting are intentionally not represented as working features in Phase 1. Registration accepts an email address without verifying mailbox ownership; add a mail provider and verification/recovery flows before using the service with public accounts.

## Checks

From `frontend/`: `npm test` and `npm run build`.

From `backend/`: `mvn test`.
