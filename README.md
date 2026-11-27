# ATLAS

Enterprise RFP & Knowledge Intelligence Platform. Java 21 / Spring Boot 3 / PostgreSQL, with React and TypeScript.

## Phase 1 scope

- Database-backed readiness endpoint.
- Local development organization, initialized once and reused across restarts.
- RFP project CRUD with customer, description, deadline, and status.
- Search by project/customer, status filtering, sorting, and pagination.
- Question CRUD with section and display order.
- React project list and questionnaire workspace, including empty/loading/error states.

Documents, knowledge, AI responses, authentication, reviewer approval, and dashboard analytics are future phases. Project status is currently an editable tracking field; it does not represent an enforced human approval workflow. No AI or fabricated response data is included.

## Prerequisites

- Java **21** and Maven 3.6.3 or newer.
- PostgreSQL **17** (a native local installation; no Docker required).
- Node.js **22.12+**, or a newer compatible LTS version, and npm.

macOS with Homebrew:

```sh
brew install openjdk@21 maven postgresql@17
brew services start postgresql@17
export JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
export PATH="$JAVA_HOME/bin:$(brew --prefix postgresql@17)/bin:$PATH"
```

The backend launcher selects Homebrew's Java 21 explicitly. Maven may install another JDK as a dependency; that does not change the application's Java target. Other platforms should set `JAVA_HOME` to a Java 21 installation before running Maven.

## Database setup

From the repository root, create a random password for this local workspace:

```sh
export ATLAS_DB_PASSWORD="$(openssl rand -hex 24)"
psql -d postgres -f scripts/bootstrap.sql
cp backend/.env.example backend/.env
```

Put the generated value into `DB_PASSWORD` in `backend/.env`. To see it in your own terminal, use `printf '%s\n' "$ATLAS_DB_PASSWORD"`. Do not commit or share this password.

`bootstrap.sql` creates `atlas_app`, the `atlas` database, and a separate `atlas_test` database. Run it using a local PostgreSQL administrative role. If your installation requires authentication, set standard `PGHOST`, `PGPORT`, `PGUSER`, and `PGPASSWORD` environment variables. The script preserves existing roles and databases; if `atlas_app` already exists, use its existing password rather than a newly generated one.

The `.env` file is sourced by Bash, so use shell-compatible values and quote values containing spaces:

```sh
DB_URL=jdbc:postgresql://localhost:5432/atlas
DB_USERNAME=atlas_app
DB_PASSWORD=your-local-password
SERVER_PORT=8080
ATLAS_ORGANIZATION_NAME='Local Development'
```

Spring Boot does not automatically load `.env`; the launcher does this explicitly. Without the launcher, supply these environment variables yourself.

## Run

Backend, from the repository root:

```sh
bash scripts/backend.sh spring-boot:run
```

Frontend, in a second terminal:

```sh
cd frontend
npm ci
npm run dev
```

Open [ATLAS](http://127.0.0.1:5173). The API runs at `http://127.0.0.1:8080/api`. Vite proxies `/api` to Spring Boot; there is no Node.js backend. To change the backend port, update `SERVER_PORT` and copy `frontend/.env.example` to `frontend/.env`, adjusting `API_PROXY_TARGET` to match.

Check PostgreSQL connectivity:

```sh
curl --fail http://127.0.0.1:8080/api/health
```

Expected: `{"status":"UP","database":"UP"}` (key order may vary). The endpoint executes `SELECT 1`; it returns HTTP 503 if the running application loses database access. Missing credentials or an unreachable database prevent normal startup.

## Verify

Integration tests use real PostgreSQL, not an in-memory substitute. Point the test variables at **atlas_test**, never a production database. Test changes are rolled back; the development organization is initialized outside test transactions.

```sh
export TEST_DB_URL=jdbc:postgresql://localhost:5432/atlas_test
export TEST_DB_USERNAME=atlas_app
export TEST_DB_PASSWORD=your-local-password
bash scripts/backend.sh verify
```

```sh
cd frontend
npm run build
```

Manual persistence check: create a project and a question in the UI, restart the backend, refresh, and verify both remain. Verify editing/deleting questions, project filters, and project deletion. Project deletion permanently removes its questions, with a UI confirmation.

An optional smoke check uses Python 3's standard library to create temporary records, start a fresh Java process against the same database, and verify it can retrieve those records. It stops only that temporary process and removes its own test data; the running application is left alone. Run after the backend build, while the main backend is running:

```sh
set -a
source backend/.env
set +a
export JAVA_HOME="$(brew --prefix openjdk@21)/libexec/openjdk.jdk/Contents/Home"
python3 scripts/verify-persistence.py
```

### Initial verification

Verified locally on 27 November 2026 with Java 21, Spring Boot 3.5.16, and PostgreSQL 17:

- Maven `verify`: three PostgreSQL integration tests passed.
- Frontend TypeScript check and Vite production build passed.
- A fresh Java process retrieved committed project and question records.
- Browser checks covered project creation, question creation/editing, search, and mobile/desktop layouts.

The original backend was left running; the fresh-process check verifies persistence without stopping it. A clearly labeled local verification project is retained for inspecting the questionnaire UI.

## API contract

| Method | Endpoint | Result |
|---|---|---|
| GET | `/api/health` | Database readiness |
| GET | `/api/rfps` | Paginated projects |
| POST | `/api/rfps` | Create project (201 + Location) |
| GET | `/api/rfps/{id}` | Project details |
| PUT | `/api/rfps/{id}` | Replace editable project fields |
| DELETE | `/api/rfps/{id}` | Delete project and questions (204) |
| GET | `/api/rfps/{id}/questions` | Paginated questions |
| POST | `/api/rfps/{id}/questions` | Create question (201) |
| PUT | `/api/questions/{id}` | Replace editable question fields |
| DELETE | `/api/questions/{id}` | Delete question (204) |

Project example:

```json
{
  "title": "Enterprise security assessment",
  "customerName": "Customer name",
  "description": "Submission requirements",
  "deadline": "2027-01-20",
  "status": "DRAFT"
}
```

Question example:

```json
{
  "section": "Security",
  "questionText": "Which SSO protocols are supported?",
  "displayOrder": 0
}
```

Project statuses: `DRAFT`, `IN_PROGRESS`, `UNDER_REVIEW`, `APPROVED`, `COMPLETED`. Deadline is optional and uses `YYYY-MM-DD`. Existing deadlines are allowed so historical RFPs can be recorded.

Collections return `{content, page, size, totalElements, totalPages}`. Pages are zero-based, with `size` between 1 and 100. Project filters: `search`, `status`. Sort options: `createdAt` (newest first, default), `updatedAt` (newest first), `title` (ascending), `deadline` (ascending, PostgreSQL places unset deadlines last). Questions sort by display order, then creation time, then ID. IDs provide a stable tie-breaker. Validation returns HTTP 400 with Problem Details and field errors when available; missing records return 404.

## Structure and decisions

```text
backend/src/main/java/com/atlas/
  common/         Shared entity timestamps, readiness, API errors
  config/         Local organization initialization
  organization/   Organization entity and repository
  rfp/            Entities, DTOs, repositories, service, controller
frontend/src/
  app/            React entry, router, TanStack Query provider
  components/     Layout and shared controls
  features/rfps/  Project and question screens
  lib/            Axios API client
  types/          API types
  styles/         Tailwind import and application styles
scripts/          Database setup and backend launcher
```

- **One modular Java application:** feature packages keep related code together without introducing microservices or abstraction layers.
- **DTOs at the HTTP boundary:** JPA entities and lazy relationships are never serialized. Business logic and transactions live in the service.
- **PostgreSQL from the start:** UUID identifiers, foreign keys, indexes, and UTC timestamps. Parent/child deletion happens in one transaction.
- **Local schema evolution:** Hibernate `ddl-auto=update` is temporary for Phase 1. Adopt Flyway before shared or production environments; Hibernate update is not a migration strategy.
- **Local organization:** configuration chooses a single development organization. This is not authenticated tenant isolation. Keep the app local until authentication and authorization are implemented. Changing the organization name selects/creates another local workspace.
- **Local network binding:** Spring Boot and Vite listen on loopback. No CORS wildcard is necessary because Vite proxies API requests.
- **No premature dependencies:** no Gemini client, vector database, document parsers, cache, or queue.

Java 21 is supported by the [Spring Boot 3.5 requirements](https://docs.spring.io/spring-boot/3.5/system-requirements.html). Frontend runtime requirements follow [Vite's getting started guide](https://vite.dev/guide/).
