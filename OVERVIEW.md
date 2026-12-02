# ATLAS — Project Overview

**ATLAS** (Enterprise RFP & Knowledge Intelligence Platform) helps teams answer RFP questionnaires faster by storing reusable knowledge, generating AI draft answers, and running a simple human review loop before answers are approved.

---

## What problem it solves

RFP / security questionnaires ask the same kinds of questions again and again (SSO, encryption, compliance, etc.). ATLAS lets a team:

1. Keep approved knowledge in one place
2. Attach source documents (PDF, DOCX, etc.)
3. Generate draft answers with Gemini from that knowledge
4. Edit, submit, claim, approve, or send answers back for changes
5. Track projects, deadlines, and library health on a dashboard

Everything is scoped to one organization workspace with login.

---

## Tech stack

| Layer | Choice |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Security (session cookie) |
| Database | PostgreSQL 17 |
| AI | Google Gemini (`gemini-2.5-flash` by default) |
| Frontend | React, TypeScript, Vite, TanStack Query |
| Local run | Maven launcher (`scripts/backend.sh`), Vite proxy `/api` → `:8080` |

---

## Who uses it

| Role | What they do |
|---|---|
| **Admin** | Bootstrapped once from `ATLAS_ADMIN_EMAIL` / `ATLAS_ADMIN_PASSWORD` |
| **Member** | Anyone who registers joins the same workspace as `MEMBER` |

Today there is **one shared organization** (e.g. “Local Development”). Multi-org self-serve signup is not built yet.

---

## Features (what ATLAS does today)

### 1. Authentication

- Email / password login and registration
- HTTP session cookie (`JSESSIONID`, HttpOnly)
- Login, register, logout, and “current user” APIs
- All app APIs require a signed-in user (except health + login)
- Sidebar shows org name, user, and role

### 2. Dashboard

Home screen with live workspace metrics:

- Project totals, active vs completed, completion rate
- Question counts
- Document and knowledge counts (archives separated)
- Overdue / due-soon deadlines
- Knowledge review reminders
- Recently updated records
- Response counts: pending drafts, awaiting review, approved

Refreshes every 30 seconds while open; manual refresh available.

### 3. RFP Projects

- Create / edit / delete RFP projects (customer, description, deadline, status)
- Search, filter by status, sort, paginate
- Project statuses: Draft, In progress, Under review, Approved, Completed
- Per-project questionnaire: add / edit / delete questions (section + display order)

### 4. Knowledge Library

Reusable answers and policy text used for generation and citations:

- Create, edit, archive / restore entries
- Title, content, category, tags, optional source reference and review date
- Statuses: **Draft**, **Approved**, **Outdated**, **Archived**
- Search / filter / sort / pagination
- Only **Approved** knowledge is used when generating Gemini drafts
- Entries can be manual or imported from a document

### 5. Documents

- Upload PDF, DOCX, XLSX, TXT, Markdown (up to 10 MiB)
- Metadata: title, category, description, tags
- Text extraction + preview for PDF / DOCX / TXT / Markdown (XLSX stored only)
- Download original, archive / restore
- **Add to knowledge library** from extracted text (starts as Draft, keeps source link)
- Files stored under `DOCUMENT_STORAGE_PATH` (default `backend/.local/documents`)

### 6. Gemini draft answers

On a project question:

1. Match **Approved** knowledge by simple keyword overlap
2. Call Gemini with the question + knowledge excerpts
3. Upsert a **Draft** answer with citations
4. Author can edit and **Save draft**, or **Regenerate with Gemini**

Needs `GEMINI_API_KEY` in `backend/.env`. Returns an error if the key is missing or no approved knowledge matches.

### 7. Answer review workflow

| Status | Meaning |
|---|---|
| `DRAFT` | Author is writing / regenerating |
| `IN_REVIEW` | Submitted; waiting on a reviewer |
| `CHANGES_REQUESTED` | Reviewer sent it back with a note |
| `APPROVED` | Locked as approved |
| `READY` | Legacy status; treat as pending until re-submitted |

Flow:

```text
Generate / edit draft
        ↓
  Submit for review
        ↓
 Claim for review  →  Approve
        ↓                or
 Request changes  ←——————┘
        ↓
   Edit again → re-submit
```

- **Review Queue** lists everything currently `IN_REVIEW`
- Review history (audit events) is stored per answer
- Authors and reviewers use the same signed-in workspace today (no separate reviewer role gate yet)

---

## Typical end-to-end flow

```text
1. Register / log in
2. Upload a policy PDF (Documents) → extract text → Add to knowledge
3. Mark that knowledge entry Approved
4. Create an RFP project + add questions
5. On a question → Generate with Gemini
6. Edit if needed → Save draft → Submit for review
7. Claim → Approve (or Request changes)
8. Watch counts move on Dashboard / Review Queue
```

---

## Application map (UI)

| Screen | Purpose |
|---|---|
| `/login`, `/register` | Sign in / create member account |
| `/dashboard` | Workspace metrics (default home) |
| `/rfps` | Project list |
| `/rfps/:id` | Questionnaire + answers + review actions |
| `/knowledge` | Knowledge library |
| `/knowledge/:id` | Entry detail / edit |
| `/documents` | Document library |
| `/documents/:id` | Preview, extract, import to knowledge |
| `/reviews` | Review queue |

---

## Backend layout (high level)

```text
backend/src/main/java/com/atlas/
  auth/          Login, register, session security, user/org context
  organization/  Organization entity
  config/        Workspace bootstrap, schema repair, time/clock
  rfp/           Projects and questions
  knowledge/     Knowledge entries and tags
  document/      Uploads, storage, text extraction
  response/      Gemini generation, answers, review events
  dashboard/     Aggregated metrics
  common/        Pagination, errors, shared helpers
```

Frontend mirrors this under `frontend/src/features/` (`auth`, `rfps`, `knowledge`, `documents`, `reviews`, `dashboard`).

---

## Data & security model

- One bootstrapped organization; all rows are organization-scoped
- Session auth; Vite proxies `/api` with credentials so the cookie works locally
- Hibernate `ddl-auto=update` for local schema evolution (Flyway still pending for production)
- No vector DB yet — retrieval is keyword overlap over approved knowledge text

---

## How to run locally

**Prerequisites:** Java 21, Maven, PostgreSQL 17, Node 22+

```sh
# DB once
export ATLAS_DB_PASSWORD="$(openssl rand -hex 24)"
psql -d postgres -f scripts/bootstrap.sql
cp backend/.env.example backend/.env   # set DB_PASSWORD, admin, GEMINI_API_KEY

# Backend
bash scripts/backend.sh spring-boot:run

# Frontend (second terminal)
cd frontend && npm ci && npm run dev
```

Open [http://127.0.0.1:5173](http://127.0.0.1:5173). API: `http://127.0.0.1:8080/api`.

---

## Done vs not done

### Built

- [x] Org-scoped workspace + session auth (login / register / logout)
- [x] RFP projects and questionnaires
- [x] Knowledge library (CRUD, statuses, search)
- [x] Document upload, extract, import to knowledge
- [x] Dashboard aggregates (including response metrics)
- [x] Gemini draft generation with citations
- [x] Submit / claim / approve / request-changes + review history + Review Queue

### Not built yet (reasonable next steps)

- [ ] **Deploy** to a shared host (so teammates can register and use it)
- [ ] Stronger retrieval (embeddings / vector search)
- [ ] Document OCR, richer XLSX extraction, file version history
- [ ] Flyway migrations (replace Hibernate update for shared/prod DBs)
- [ ] Separate reviewer permissions / multi-organization signup
- [ ] Email notifications for review assignments

---

## One-line summary

ATLAS is a local-first RFP workspace: store knowledge and documents, generate Gemini drafts from approved knowledge, then review and approve answers before they ship in a questionnaire.
