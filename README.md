# LabVerse AI

The foundation includes a public landing page, email/password accounts, optional Google and GitHub OAuth, and private profiles. The research workspace adds private projects and structured experiment plans with immutable revision history. Phase 3 adds a bounded, deterministic logistic population-growth model for Biology experiments. Phase 4 adds a bounded Three.js universe simulator connected to Physics experiments. Phase 5 adds a conceptual, versioned robot-arm and gripper design studio with a validated kinematics workflow. Phase 6 adds project-history analysis, user-approved Gemini follow-up suggestions, experiment branching, and synthetic-result comparison. Phase 7 adds editable, source-linked research manuscripts with revision history, optional AI-assisted prose, and DOCX, LaTeX, and print-to-PDF export.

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
Vite proxies API and OAuth requests to `http://localhost:8080` by default. If the API uses another port, set `VITE_API_PROXY_TARGET` in the frontend terminal before starting Vite (for example, `$env:VITE_API_PROXY_TARGET = "http://localhost:8081"` in PowerShell).

## Research workspace

Signed-in users can create, edit, and archive their own projects. Each active project can contain experiment plans with a title and structured specification: scientific domain, research question, optional hypothesis/methodology, and independent/dependent/control variables with units and notes. Projects are private by default; invited collaborators gain access only after accepting an invitation, with reads and writes enforced by their project role. Users without access see another user's project as not found.

Every experiment starts at revision 1. Saving an edit creates a new revision. Restoring an older revision copies its specification into a new revision rather than deleting or replacing history. Archived projects and their experiments remain readable but cannot be edited.

The API is under `/api/projects`: `GET`/`POST /api/projects`, `GET`/`PUT /api/projects/{id}`, `POST /api/projects/{id}/archive`, and nested `/experiments` routes for listing, creating, editing, reading revision history, and restoring a revision. All write requests require the authenticated session and CSRF header returned by `/api/csrf`.

Experiment plans and revisions are stored privately per account.

## Biology population-growth model

Biology experiments can run a deterministic, single-population logistic growth model: `dN/dt = rN(1 − N/K)`, where `N` is population abundance, `r` is the intrinsic growth rate per day, and `K` is carrying capacity. The model evaluates the closed-form trajectory at the requested time intervals and returns population and instantaneous-growth-rate samples. These are calculated values, not measurements or species-specific predictions.

Each immutable saved run records its parameters, model key/version, results, and the experiment revision used to create it. Run creation is limited to active Biology experiments; owner-scoped history and results remain readable for archived projects. The API is under `/api/projects/{projectId}/experiments/{experimentId}/population-growth-runs`.

The model assumes a closed, well-mixed population with constant growth rate and carrying capacity. It has no age or spatial structure and excludes migration, predation, species interactions, environmental variation, and stochastic effects. Population values are continuous deterministic abundances rather than integer counts. Inputs are bounded (initial population 1–1,000,000,000; carrying capacity 1–1,000,000,000,000 and greater than initial population; growth rate 0–2 per day; duration 0.1–3,650 days; timestep 0.1–30 days), and each run is limited to 5,000 time intervals.

## 3D universe simulator

Physics experiments can run a deterministic Newtonian N-body model visualized in an interactive Three.js scene. Users edit and place 2–12 point masses by setting their initial position and velocity, then inspect the resulting trajectory with orbit/zoom controls, selectable objects, a play/pause and scrub timeline, object-position readouts, and time-series charts for distance and system energy. Each run is saved with its model version and exact Physics experiment revision; run history is private and can still be viewed when a project is archived.

The model uses AU, years, and solar masses, so `G = 4π² AU³/(M☉·year²)`. It uses fixed-step velocity-Verlet integration and 0.01 AU gravitational softening. Positions are bounded to ±100 AU, velocities to ±50 AU/year, masses to 0.000001–100 solar masses, duration to 0.1–100 years, and timestep to 0.001–0.1 years; each run is capped at 2,000 intervals. A dynamical-timescale guard rejects steps that cannot resolve the closest interaction, and a numeric bound rejects divergent states. Rendering sizes are not physical scale. This is an educational point-mass model, not an astronomical prediction: it omits relativistic effects, physical radii/collisions, external forces, and effects outside the modeled bodies.

## Synthetic measurement generation

The provider-neutral `SyntheticMeasurementProvider` contract and Google Gemini implementation use the `generateContent` REST API with structured JSON output. Set `GEMINI_API_KEY` in the backend process environment to enable it; without a key, generation remains disabled and the API returns `503 Service Unavailable`. `GEMINI_MODEL` optionally overrides the default `gemini-3.8-flash` model. Create/manage a key with Gemini API access in [Google AI Studio](https://aistudio.google.com/apikey); never commit a real key. For local PowerShell, set `$env:GEMINI_API_KEY = "..."` before starting the API.

Before generation, the user must explicitly consent to sending the experiment title, revision, research question, hypothesis, methodology, domain, and variables to Google. The request asks for synthetic data only and requests that Gemini not store the request. Output must match the experiment variables and requested 1–100 rows; invalid, incomplete, or oversized output is rejected. Accepted datasets are stored immutably with the source experiment revision and provider/model/adapter metadata. Every response and UI view labels the values synthetic and warns they are not real observations or scientific evidence.

The API is under `/api/projects/{projectId}/experiments/{experimentId}/measurement-runs`: `GET .../availability`, `POST` to generate, `GET` for owner-scoped history, and `GET /{runId}` for one saved dataset. Generation is available only for active projects.

## Mechanical & Robotics Lab

The project-level Robotics Lab supports a parameterized two-link planar arm with a parallel gripper. Users save a natural-language design brief alongside explicit geometry, masses, actuator ratings, joint limits, and gripper dimensions. The brief is descriptive: the application does not automatically translate prose into CAD or control commands.

The interactive Three.js view renders the arm and hand in assembled or exploded form. The generated bill of materials is a generic component list without vendor, price, or procurement claims. A block-level wiring diagram illustrates power and signal relationships; it is not a pinout or construction schematic. The static feasibility estimate includes both link masses, gripper mass, and the maximum payload at horizontal extension, and applies a 2× torque factor. Its result and model version are stored with each immutable design revision.

The validated workflow is a bounded pick-and-place kinematics simulation. It linearly interpolates an end-effector path and solves inverse kinematics for the two revolute joints; unreachable points and joint-limit violations are rejected. Each run stores its inputs, sampled trajectory, model version, and exact design revision. It is not a dynamic model or hardware controller. It omits acceleration, collision detection, gearbox efficiency, thermal limits, material strength, and real actuator response; feasibility results are not engineering certification.

Designs and runs are private to the owning project. Archived projects can view saved versions and runs but cannot create or edit them. Parameter ranges are bounded by the API (link lengths 50–1,000 mm, link masses 0.1–20 kg, gripper mass 0.1–10 kg, payload 0–20 kg, gripper opening 0–200 mm, actuator ratings 0.1–500 N·m, trajectory duration 0.1–60 seconds, and at most 200 samples).

Open-source provenance is preserved with a source repository URL and license/attribution. Import and export use the `labverse-robot-arm/v1` JSON format; importing is a local file operation and does not fetch remote repositories or arbitrary CAD files. A source URL must use HTTPS and include a license before it can be saved.

The API is under `/api/projects/{projectId}/robot-designs`: list and create designs; read the current revision or history; create a new revision; and simulate against a specified revision. Simulation history is available under each design's `/simulations` route.

## Experiment evolution

The project-level evolution workspace summarizes up to the 10 most recently updated experiments, with up to two recent synthetic measurement summaries per experiment. A follow-up suggestion request sends those experiment plans and numeric means—not raw measurement rows, account details, or project identifiers—to Google Gemini. The user must explicitly consent for each request. Gemini output is validated and saved as a pending suggestion; it does not change an experiment until the user approves it.

Approving a suggestion creates a new experiment at revision 1 and stores its lineage to the source experiment revision. Users can also branch any saved revision directly; the original experiment and its history remain unchanged. Dismissing a suggestion records the decision. Archived projects remain viewable but do not allow generating, approving, dismissing, or branching.

Saved synthetic datasets can be compared on numeric variables with matching names and units. The comparison picker uses the same bounded history window: the 10 most recently updated experiments and up to two recent datasets per experiment. It reports observation counts, means, mean differences, and relative differences when defined. It does not run significance tests or infer causality, and the datasets remain synthetic rather than scientific evidence. Only the 30 newest saved suggestions and 50 newest branch records are returned.

The API is under `/api/projects/{projectId}/evolution`: `GET /availability`, `GET /history`, `GET /recommendations`, `POST /recommendations`, `POST /recommendations/{id}/approve`, `POST /recommendations/{id}/dismiss`, `POST /branches`, and `POST /comparisons`. All writes require authentication and CSRF protection. Recommendation generation uses the same backend-only `GEMINI_API_KEY` and optional `GEMINI_MODEL` configuration as synthetic measurement generation.

## Research paper drafts

Phase 7 creates private, editable Markdown manuscripts from an experiment revision and up to 12 explicitly selected saved results. Sources include synthetic measurement summaries and saved Biology, universe, and robotics simulation runs. Each manuscript snapshots its selected results, source revision, provider/model provenance, summary table, and chart data, so later edits to a plan or new runs do not silently change a manuscript. Synthetic values and simulation outputs are explicitly distinguished from real observations.

Manuscripts support manual editing, optimistic revision checks, revision history, and restore-as-a-new-revision. DOCX export contains manuscript tables and embedded charts. LaTeX export includes tables and pgfplots-based figures; compile it with a LaTeX distribution that provides `pgfplots`. **Print / Save PDF** opens the browser's print dialog; choose “Save as PDF” there. No server-side PDF renderer is required.

Optional Gemini drafting is available only when the backend has `GEMINI_API_KEY` configured. Each generation request requires explicit consent. The request sends the pinned experiment title/specification and selected result summaries to Google Gemini; raw measurement rows, account details, project identifiers, result tables, and chart points are excluded. Gemini only drafts prose sections; generated citations and references are rejected, and the saved results remain deterministic. AI-assisted prose includes provider/model and review disclosures. Authors must still verify every statement and add references themselves; manuscripts are working drafts and are not peer-reviewed.

The API is under `/api/projects/{projectId}/experiments/{experimentId}/papers`: `GET` lists drafts, `GET /sources` lists bounded saved sources, `GET /availability` reports Gemini configuration, `POST` creates a template, `GET /{draftId}` reads a draft, `PUT /{draftId}` saves edits, `POST /{draftId}/generate` drafts prose, `GET /{draftId}/revisions` reads history, `POST /{draftId}/revisions/{revisionNumber}/restore` restores a version, and `GET /{draftId}/latex` or `GET /{draftId}/docx` downloads exports. Drafts and source lookups are owner-scoped; archived projects are read-only. Flyway migration V8 creates manuscript and revision storage.

## Project collaboration

Phase 8 adds project collaborators, role-based access, in-app invitations, project comments, and authenticated WebSocket updates. An invitation targets an existing LabVerse account by email; no invitation email is sent. The recipient sees pending invitations in the workspace and must accept before getting access. Owners and admins can invite, revoke invitations, change collaborator roles, and remove collaborators. Only owners can grant or manage the Admin role; project ownership cannot be transferred.

Roles are enforced by the API, not only the interface:

- **Owner/Admin/Editor:** read and edit project plans, designs, and manuscripts, and run supported models. Admins can manage collaborators; only the owner can grant Admin.
- **Experiment Runner:** read project data and run supported simulations, but cannot edit plans, designs, or manuscripts.
- **Reviewer:** read and comment.
- **Viewer:** read-only access.

Project membership grants access to the project's existing experiment and result history. Comment and collaborator changes emit updates to authorized project WebSocket subscribers at `/ws`. Clients authenticate with their existing session cookie and subscribe by sending `{"action":"subscribe","projectId":"<uuid>"}`; the server checks project membership before accepting the subscription. The event broadcaster is in-process, so multi-instance production deployments need a shared broker before relying on cross-instance delivery. Flyway migration V9 adds collaboration, invitation, and comment records.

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
