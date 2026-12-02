# ATLAS

Enterprise RFP & Knowledge Intelligence Platform. Java 21 / Spring Boot 3 / PostgreSQL, with React and TypeScript.

## Phase 1 scope

- Database-backed readiness endpoint.
- Local development organization, initialized once and reused across restarts.
- RFP project CRUD with customer, description, deadline, and status.
- Search by project/customer, status filtering, sorting, and pagination.
- Question CRUD with section and display order.
- React project list and questionnaire workspace, including empty/loading/error states.

The Dashboard, Knowledge Library, and document uploads are Phase 2. **Session authentication** and **Gemini draft answers** are Phase 3 (see below). Reviewer assignment and approval audit history remain future work. Project and knowledge statuses are editable tracking fields; they do not represent an enforced human approval workflow.

## Authentication

ATLAS uses email/password login with an HTTP session cookie (`JSESSIONID`, `HttpOnly`). All `/api/**` routes require a signed-in user except `/api/health` and `/api/auth/login`.

On startup the app ensures the configured organization exists and, when `ATLAS_ADMIN_EMAIL` / `ATLAS_ADMIN_PASSWORD` are set, creates that admin once if missing. The signed-in user's organization scopes every RFP, knowledge, document, dashboard, and response query.

| Method | Endpoint | Result |
|---|---|---|
| POST | `/api/auth/login` | `{email,password}` → user profile + session cookie |
| POST | `/api/auth/register` | Create a MEMBER in the configured workspace + session cookie |
| POST | `/api/auth/logout` | Invalidate session |
| GET | `/api/auth/me` | Current user and organization |

Open [Login](http://127.0.0.1:5173/login) or [Register](http://127.0.0.1:5173/register). Registration joins `ATLAS_ORGANIZATION_NAME` as a member (same shared workspace). Duplicate emails return 409. After sign-in the sidebar shows the organization and user; use **Sign out** to end the session. For a deployed host, bind Spring Boot beyond loopback (or put it behind a reverse proxy) and serve the UI and API same-site so the cookie is sent.

## Gemini draft responses and review

On a project detail page, each question can **Generate with Gemini** using approved knowledge excerpts ranked by simple keyword overlap (no vector database yet). Authors edit drafts, **Submit for review**, and reviewers **Claim**, **Approve**, or **Request changes**. Open [Review Queue](http://127.0.0.1:5173/reviews) for everything waiting on review. A short review history is stored per answer.

Statuses: `DRAFT` → `IN_REVIEW` → `APPROVED`, or `CHANGES_REQUESTED` back to the author. Legacy `READY` rows still load and count as pending until re-submitted.

| Method | Endpoint | Result |
|---|---|---|
| GET | `/api/reviews/queue` | Answers in `IN_REVIEW` |
| GET | `/api/rfps/{projectId}/responses` | All answers for the project |
| GET | `/api/rfps/{projectId}/questions/{questionId}/response` | One answer |
| GET | `/api/rfps/{projectId}/questions/{questionId}/response/history` | Review audit events |
| POST | `/api/rfps/{projectId}/questions/{questionId}/generate` | Retrieve knowledge + call Gemini + upsert DRAFT |
| PUT | `/api/rfps/{projectId}/questions/{questionId}/response` | Edit draft / changes-requested text |
| POST | `.../response/submit` | Submit for review |
| POST | `.../response/claim` | Claim as reviewer |
| POST | `.../response/approve` | Approve (`note` optional) |
| POST | `.../response/request-changes` | Send back (`note` required) |
| POST | `/api/rfps/{projectId}/generate` | Generate for unanswered questions (max 20) |

Set `GEMINI_API_KEY` in `backend/.env`. Optional `GEMINI_MODEL` defaults to `gemini-2.5-flash`. Generation returns 503 if the key is missing, and 422 if no approved knowledge matches the question. Dashboard counts pending (draft/changes requested), awaiting review, and approved answers.

## Dashboard

Open [Dashboard](http://127.0.0.1:5173/dashboard), now the default home page. All counts come from PostgreSQL for the configured local organization. The dashboard includes project/question totals, active and completed projects, document/knowledge counts, project status breakdown and completion percentage, overdue/upcoming deadlines, knowledge review reminders, and up to eight recently updated records. Navigation links open existing project, knowledge, and document screens. Loading, error/retry, and empty states are included. It refreshes every 30 seconds while visible, refetches when revisited, and has a manual refresh button.

The read-only endpoint is `GET /api/dashboard`. It returns `generatedAt`, `asOfDate`, `timeZone`, `deadlineWindowEnd`, `projects`, `library`, `responses`, `deadlines`, and `recentItems`. A read-only repeatable-read transaction gives a consistent snapshot across its aggregate queries. The implementation uses a dedicated controller/service/repository module and JDBC aggregate queries, without fetching complete document/knowledge bodies or introducing dependencies or tables.

Metric definitions:

- **Total projects:** all projects in the workspace. **Active:** every project not marked `COMPLETED`, including Draft and Approved.
- **Completion rate:** completed projects / total projects × 100, rounded to one decimal; 0% for an empty workspace. This is a project-level measure, not question/answer progress.
- **Questions:** all questions across the workspace's projects, including completed projects. They are not counted as pending answers.
- **Documents/knowledge:** headline counts exclude archived records. Archived totals are separately returned by the API. Documents with text have a non-null extracted preview; approved knowledge is manually marked `APPROVED`.
- **Overdue:** open projects with deadlines strictly before `asOfDate`. **Due soon:** open projects with deadlines from `asOfDate` through `asOfDate + 7 days`, both inclusive. No deadline and Completed projects are excluded. The deadline list shows up to six matching overdue/upcoming projects, earliest first; total counters are not capped.
- **Knowledge reviews due:** active (non-Archived) entries whose review date is today or earlier. This reminder does not change status and can overlap the Outdated count.
- **Recently updated:** latest state of up to eight project, question, document, or knowledge records. Archived records may appear with their current status. Each record appears once; hard-deleted projects/questions disappear. This is not an audit/event history. Question links open the parent project. Internal paths and full source text are not included.
- **Response metrics:** `responses.available` is false and `pendingResponses`, `completedResponses`, and `questionsAwaitingReview` are null. The UI labels them Not available yet because response generation and reviewer workflows do not exist. No invented zeroes or estimated answer progress are shown.

Set `ATLAS_TIME_ZONE` to an IANA timezone for deadline/review boundaries (default `Asia/Kolkata`). Dates come from an injected Java Clock so tests can verify midnight/timezone boundaries deterministically. Existing setups need no environment changes because the default is provided. This setting does not add authenticated organization/user preferences; the app remains local development only.

Dashboard tests verify empty workspaces, real aggregates and archive exclusions, timezone/deadline boundary cases, project completion updates, cross-organization isolation, ordered/bounded recent records, and bounded deadline lists. The five dashboard integration tests use a fixed clock and rolled-back fixtures in `atlas_test`.

Verified locally on 28 November 2026: all 31 backend tests pass (23 PostgreSQL integration tests and eight extraction tests), and the frontend TypeScript check/production build passes. Browser checks covered the root-to-dashboard redirect, live workspace counts, document navigation and return, manual refresh, desktop layout, and mobile layout. No dashboard demo data is seeded.

## Document uploads

Open [Documents](http://127.0.0.1:5173/documents). Upload a nonempty PDF, DOCX, XLSX, UTF-8 TXT, or Markdown (`.md`) file up to **10 MiB**, with a title, category, optional description, and tags. Search, format filtering, archive filtering, sorting, and pagination are available. Edit metadata, download the original, archive, and restore documents from their detail page.

PDF, DOCX, TXT, and Markdown files have text extraction and a plain-text preview. The preview is limited to 50,000 characters, with an explicit notice when truncated; the original download stays complete. Invalid UTF-8 and binary/blank text files are rejected. PDF and DOCX parsing failures leave the uploaded original available with an explicit extraction status. XLSX remains stored/downloadable only. File replacement/version history and OCR remain later work.

For successfully extracted PDF/DOCX/TXT/Markdown files, choose **Add to knowledge library** to review and edit the extracted text before saving. The knowledge entry starts as Draft and retains its source document ID and file name. Archiving a document preserves the file and knowledge links; restore it before importing additional knowledge. Imports are snapshots: later metadata edits do not overwrite existing knowledge, and multiple reviewed entries can come from one document.

Files are stored on the local filesystem under generated UUID names; original names are metadata only. Metadata and extracted text are stored in PostgreSQL. A failed/rolled-back database transaction cleans up the new file. Downloads use attachment disposition and `application/octet-stream` rather than serving uploaded content inline. Document and download APIs use the same local organization scope as the rest of ATLAS.

Configure the storage location using `DOCUMENT_STORAGE_PATH`. The default is `./.local/documents` relative to the backend process working directory (`backend/.local/documents` with the supplied launcher). This directory is ignored by Git. Preserve both PostgreSQL data and the storage directory when backing up or moving a workspace. Tests use an isolated temporary storage directory and `atlas_test`.

### Document API

| Method | Endpoint | Result |
|---|---|---|
| POST | `/api/documents` | Multipart upload (201 + resource Location) |
| GET | `/api/documents` | Paginated active/archived metadata |
| GET | `/api/documents/{id}` | `{document, extractedText}` |
| PUT | `/api/documents/{id}` | Update metadata |
| GET | `/api/documents/{id}/download` | Original bytes as an attachment |
| DELETE | `/api/documents/{id}` | Archive without removing files/source links (204) |
| POST | `/api/documents/{id}/restore` | Restore an archived document |
| POST | `/api/documents/{id}/extract` | Extract/re-extract text from a stored original |
| POST | `/api/documents/{id}/knowledge` | Create reviewed Draft knowledge linked to the document |

Upload parts: `file` (binary) and `metadata` (`application/json`) containing `title`, `category`, `description`, and `tags`. The metadata PUT uses the same JSON object. Limits: title/file name 200 characters, category 100, description 2,000, and up to 20 tags of 50 characters. File names containing path separators/control characters are rejected; client MIME types are not trusted. Empty files return 400, oversized files 413, unsupported extensions 415, and invalid UTF-8 text or missing format signatures 422. A PDF/DOCX with a recognized container but unreadable content is kept with an extraction error status instead of rejecting the upload. Missing upload parts return 400.

List parameters: `search` (title, file name, description, tags), `category` (case-insensitive exact), `format`, `archived` (false by default), `page`, `size` (1–100), and `sort` (`createdAt`, `updatedAt`, `title`, or `sizeBytes`). Title sorts ascending; others descending. The pagination response matches the RFP and knowledge APIs. The detail response's `document.textStatus` is independent of its `archived` flag; see extraction statuses below. Storage paths are not exposed in DTOs.

Knowledge import uses the existing knowledge input JSON, requiring `status: "DRAFT"`. The user-reviewed `content` may refine or select the preview text. The response includes `sourceType: "DOCUMENT"`, `sourceDocumentId`, and `sourceFileName`; manual entries have `sourceType: "MANUAL"` and null document fields. The source association is maintained by the backend and cannot be reassigned through knowledge edit requests.

Verified locally on 28 November 2026: all 16 PostgreSQL integration tests pass (seven document, six knowledge, three RFP), along with the frontend TypeScript check and production build. Document tests cover upload validation and limits, text extraction/truncation, original-byte downloads, PDF and Office storage behavior, archive/restore, source-linked Draft imports, organization scoping, search, pagination, and file cleanup after transaction rollback. Browser checks cover a Markdown upload, preview, reviewed knowledge import, source navigation, document archive/restore, reload, and mobile layout. A clearly labeled sample document and its Draft knowledge entry remain in the local workspace for inspection.

### PDF and DOCX extraction

Uploads automatically attempt extraction. Existing documents can use **Extract text**, and processed documents can use **Re-extract text**. The API is `POST /api/documents/{id}/extract` and returns `{document, extractedText}`. It reads the stored original, updates only its extraction fields and modification time, and preserves the original bytes and existing knowledge entries. Archived documents return 409 until restored; unsupported XLSX extraction returns 422. Existing rows with no extraction status remain compatible: text-bearing records report `TEXT_READY`; others report `STORED` until explicitly processed.

| `textStatus` | Meaning |
|---|---|
| `TEXT_READY` | Extracted text is available for review/import; check `textTruncated` |
| `STORED` | Not yet extracted, or extraction not supported (XLSX) |
| `NO_TEXT` | No readable text found; may be an image-only/scanned document |
| `ENCRYPTED` | Password-protected/encrypted document; upload an unprotected copy |
| `FAILED` | Malformed/damaged file or a parser/ZIP safety check failed |
| `LIMIT_EXCEEDED` | More than 200 PDF pages, or DOCX package exceeds 20 MiB expanded / 1,000 ZIP entries |

`extractionMessage` explains non-ready states. Non-ready states have no importable text. Upload HTTP 201 confirms that the original is stored, not that extraction succeeded. The UI reports both results. No passwords are collected and no OCR is attempted. A blank/image-only file gets `NO_TEXT`; mixed text/image PDFs may extract only their text layer. Reading order, images, and formatting are not reproduced, so review against the original before reuse.

PDF extraction uses [Apache PDFBox 3.0.8](https://pdfbox.apache.org/3.0/getting-started.html), with a bounded text writer that stops once preview truncation is known. DOCX uses [Apache POI 6.0.0](https://poi.apache.org/download.html) and `XWPFWordExtractor` for paragraphs, tables, and headers, after checking the expanded ZIP budget. POI's default [ZIP/XML protections](https://poi.apache.org/components/configuration.html) remain enabled. Encrypted OOXML's [OLE package format](https://poi.apache.org/encryption.html) is identified without password recovery. These are the first specialized parser dependencies; no Tika, OCR engine, external service, queue, or Node backend is added. Extraction is synchronous for this local version; these size/page/preview limits are not a hard CPU or memory sandbox.

Extraction verification on 28 November 2026: all 26 backend tests pass (18 PostgreSQL integration tests and eight extractor tests), and the frontend TypeScript check/production build passes. Tests use generated real PDFs and DOCX packages, checking multi-page text, paragraphs/tables/headers, encrypted files, no-text files, malformed containers, preview truncation, page/expanded-package limits, legacy record extraction, archive and organization scoping, and source-linked Draft imports. Browser checks verified PDF and DOCX upload/preview, PDF re-extraction, a PDF-to-knowledge Draft import with source navigation, reload persistence, and responsive layout. The generated samples remain labeled as local verification files, not company knowledge.

## Knowledge Library

Open [Knowledge Library](http://127.0.0.1:5173/knowledge) after starting the app.

- Create, view, and edit reusable knowledge entries, with a title, plain-text content, category, and tags.
- Mark entries Draft, Approved, Outdated, or Archived. These labels are managed manually; authenticated reviewer assignment and approval audit history are not implemented yet.
- Search titles, content, categories, and tags. Filter by category, tag, or status; sort by update time, creation time, title, or review date. Lists are paginated.
- Add an optional source reference and review date. References are author-supplied text, not verified citations. Imported entries additionally link to their source document. A due review date displays a reminder without changing the entry status.
- Archive entries without deleting their content. Select Archived in the status filter, open the entry, and edit its status to restore it.

The library starts empty. Clearly labeled local test entries may be present after browser verification; they make no company-specific claims. No demo records are seeded by the application. Entries can be manually written or imported from reviewed PDF/DOCX/TXT/Markdown previews. Automatic conflict detection, Gemini generation, and semantic retrieval will follow separately.

### Knowledge API

| Method | Endpoint | Result |
|---|---|---|
| POST | `/api/knowledge` | Create an entry (201 + resource Location) |
| GET | `/api/knowledge` | Paginated entries; archived entries excluded by default |
| GET | `/api/knowledge/categories` | Categories for the current workspace, including archived entries |
| GET | `/api/knowledge/{id}` | Full entry, including archived entries |
| PUT | `/api/knowledge/{id}` | Replace editable fields, including status |
| DELETE | `/api/knowledge/{id}` | Archive (204), preserving the record and tags |

```json
{
  "title": "Knowledge review guidance",
  "content": "Check the source and scope before reusing a response.",
  "category": "Internal guidance",
  "status": "DRAFT",
  "tags": ["review", "responses"],
  "sourceReference": "Internal guidance, section 2",
  "reviewDate": "2027-02-01"
}
```

Title (200 characters), content (50,000), category (100), status, and the tags array are required. An empty tags array is valid. Tags are trimmed, lowercased, and deduplicated, with a maximum of 20 input tags of 50 characters each. Source reference (500 characters) and review date are optional. Content is rendered as text, so HTML is not executed. Responses include source information, UUID, and creation/update timestamps. Tag-only edits also update modification time.

Query parameters: `search` (up to 200 characters, literal case-insensitive substring), `status`, `category` (case-insensitive exact match), `tag` (exact normalized tag), `page` (zero-based), `size` (1–100), and `sort` (`updatedAt`, `createdAt`, `title`, or `reviewDate`). Timestamp sorts are newest first; title and review date are ascending. Missing review dates sort last. Set `status=ARCHIVED` to include archived records instead of active records. The response uses the same `{content, page, size, totalElements, totalPages}` contract as RFP APIs.

Knowledge data is scoped to the configured local organization, with foreign keys and indexes for organization/status, organization/category, and tag ownership. This does not replace authentication. Hibernate update creates the two new tables (`knowledge_entries`, `knowledge_tags`) on startup; existing RFP records are retained. A shared `common/PageView` now supplies the unchanged pagination contract for both modules. Knowledge integration tests use `atlas_test` and cover lifecycle/archive/restore, normalization, search and combined filters, pagination, workspace scoping, validation, and modification timestamps.

Verified on 28 November 2026: all nine PostgreSQL integration tests pass (six knowledge and three RFP), and the frontend TypeScript check/production build passes. Browser checks covered create/edit, outdated status, archive/restore, archived filtering, search empty states, reload persistence, and desktop/mobile layouts.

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
ATLAS_ADMIN_EMAIL=admin@example.com
ATLAS_ADMIN_PASSWORD=change-me-now
GEMINI_API_KEY=
GEMINI_MODEL=gemini-2.5-flash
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
- **Authenticated organization context:** the signed-in user's organization scopes all data access. Bootstrap creates one admin for `ATLAS_ORGANIZATION_NAME`. Multi-org self-serve signup is not included.
- **Local network binding:** Spring Boot and Vite listen on loopback. Vite proxies `/api` with credentials so the session cookie works.
- **Gemini over HTTPS:** draft generation calls Google's Generative Language API when `GEMINI_API_KEY` is set. Semantic/vector retrieval is still future work.

Java 21 is supported by the [Spring Boot 3.5 requirements](https://docs.spring.io/spring-boot/3.5/system-requirements.html). Frontend runtime requirements follow [Vite's getting started guide](https://vite.dev/guide/).
