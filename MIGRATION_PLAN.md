# Migration Plan — Separate Spring Boot Backend & React Frontend

> **Status:** Proposal for approval only. Nothing has been implemented, generated, or deployed in `backend/` or `frontend/`. `source/` remains untouched as reference only.

---

## 1. Target Architecture Overview

```mermaid
flowchart LR
    subgraph Browser["Frontend (`frontend/` — Port 5173 dev)"]
        UI["React + Vite + Tailwind CSS\n(Independent Build & Run)"]
    end

    subgraph API["Backend (`backend/` — Port 8080)"]
        SEC["Spring Security + JWT\n+ CORS + RBAC"]
        CTRL["REST Controllers\n(OpenAPI Documented)"]
        SVC["Services & Ports\n(Storage / AI / Billing / Preview)"]
        JPA["Spring Data JPA + Hibernate\n+ Flyway Migrations"]
    end

    subgraph Infra["External & Storage Services"]
        PG[("PostgreSQL 16+")]
        OBJ["Object Storage Port\n(Local Dev / MinIO / S3)"]
        STR["Stripe Billing\n(Dev Mock / Test Mode)"]
        LLM["LLM Provider Port\n(OpenAI / Anthropic / Gemini / Mock)"]
        PRV["Preview Runner Port\n(Iframe Sandbox / Docker / K8s)"]
    end

    UI -- "HTTPS / REST + SSE\n(JWT Bearer + Refresh Cookie)" --> SEC --> CTRL --> SVC --> JPA --> PG
    SVC -.-> OBJ
    SVC -.-> STR
    SVC -.-> LLM
    SVC -.-> PRV
```

Both `backend/` and `frontend/` will be **completely independent**: separate dependency manifests (`pom.xml` vs `package.json`), separate `.env.example` configs, separate start commands, and independent test suites.

---

## 2. Proposed Repository Layout

### 2.1 `backend/` (Java 21, Spring Boot, Maven, PostgreSQL)

```text
backend/
├── pom.xml
├── .env.example                    # Placeholder-only env template
├── .gitignore                      # Ignores .env, target/, logs/
├── src/main/java/com/lovable/builder/
│   ├── LovableBuilderApplication.java
│   ├── config/                     # SecurityConfig, CorsConfig, OpenApiConfig, AppProperties
│   ├── security/                   # JwtService, JwtAuthFilter, JwtPrincipal, AuthContext
│   ├── common/error/               # ApiError, exceptions, GlobalExceptionHandler
│   ├── user/                       # User entity, repo, AuthController, UserController, RefreshToken
│   ├── project/                    # Project, ProjectMember, ProjectMemberId, controllers, services, mappers
│   ├── file/                       # ProjectFile, FileController, FileService, FileStoragePort (local/S3)
│   ├── billing/                    # Plan, Subscription, BillingController, StripeWebhookController, BillingPort
│   ├── usage/                      # UsageLog, UsageController, UsageService, QuotaGuard
│   ├── chat/                       # ChatSession, ChatMessage, ChatController, AiProviderPort
│   └── preview/                    # Preview, PreviewController, PreviewRunnerPort
├── src/main/resources/
│   ├── application.yaml            # Env placeholders only, ddl-auto: validate
│   ├── application-dev.yaml        # Dev defaults (no secrets)
│   ├── application-prod.yaml       # Hardened prod settings
│   └── db/migration/               # Flyway V1..V4 SQL migrations
└── src/test/java/...               # Unit, @WebMvcTest, @DataJpaTest/Testcontainers, Security RBAC tests
```

*(Package-by-feature improves modularity and keeps each domain self-contained while staying idiomatic Spring Boot.)*

### 2.2 `frontend/` (React, Vite, TypeScript recommended, Tailwind CSS)

```text
frontend/
├── package.json
├── vite.config.ts
├── tsconfig.json
├── tailwind.config.ts              # (or Tailwind v4 @import config)
├── .env.example                    # VITE_API_BASE_URL=http://localhost:8080
├── .gitignore
├── index.html
└── src/
    ├── main.tsx
    ├── App.tsx
    ├── api/                        # Axios/fetch client, JWT interceptor, refresh logic, typed DTOs
    ├── auth/                       # AuthContext, ProtectedRoute, login/signup pages
    ├── components/                 # Reusable UI primitives (layout, modals, badges, alerts)
    ├── features/
    │   ├── projects/               # Dashboard list, create/rename/delete modals
    │   ├── workspace/              # Split view: AI chat panel, file tree, code editor, live preview pane
    │   ├── members/                # Member list, invite modal, role selector, remove
    │   ├── billing/                # Plans comparison, subscription status, Stripe checkout/portal
    │   └── usage/                  # Daily token/preview meters, limit banners
    ├── pages/                      # Route-level pages
    └── types/                      # Shared TypeScript interfaces matching backend DTOs
```

---

## 3. Environment Variables & Secret Replacement Plan

All exposed values found in `source/lovable-clone/src/main/resources/application.yaml` are replaced with placeholders. **Zero real credentials will be committed.**

### 3.1 `backend/.env.example`

```env
# Server & CORS
SERVER_PORT=8080
SPRING_PROFILES_ACTIVE=dev
CORS_ALLOWED_ORIGINS=http://localhost:5173

# PostgreSQL (replaces hardcoded localhost:9000/testDB, username, and password)
DB_URL=jdbc:postgresql://localhost:5432/lovable_builder
DB_USERNAME=<YOUR_DB_USERNAME>
DB_PASSWORD=<YOUR_DB_PASSWORD>

# JWT (replaces hardcoded jwt.secret-key; use Base64-encoded 256-bit+ random value)
JWT_SECRET_KEY=<YOUR_BASE64_256BIT_SECRET_KEY>
JWT_ISSUER=lovable-builder-api
JWT_ACCESS_EXPIRATION_MS=900000
JWT_REFRESH_EXPIRATION_MS=604800000

# Optional Future Integrations (safe disabled/mock defaults in dev)
STORAGE_PROVIDER=local
STORAGE_LOCAL_ROOT=./data/project-files
MINIO_ENDPOINT=<YOUR_MINIO_ENDPOINT>
MINIO_ACCESS_KEY=<YOUR_MINIO_ACCESS_KEY>
MINIO_SECRET_KEY=<YOUR_MINIO_SECRET_KEY>
MINIO_BUCKET=<YOUR_MINIO_BUCKET>

BILLING_PROVIDER=mock
STRIPE_SECRET_KEY=<YOUR_STRIPE_SECRET_KEY>
STRIPE_WEBHOOK_SECRET=<YOUR_STRIPE_WEBHOOK_SECRET>
STRIPE_SUCCESS_URL=http://localhost:5173/billing?status=success
STRIPE_CANCEL_URL=http://localhost:5173/billing?status=cancel

AI_PROVIDER=mock
LLM_API_KEY=<YOUR_LLM_API_KEY>
LLM_BASE_URL=<YOUR_LLM_BASE_URL>
LLM_MODEL=<YOUR_LLM_MODEL>
```

### 3.2 `frontend/.env.example`

```env
VITE_API_BASE_URL=http://localhost:8080
```

> **Security Action:** Because `source/lovable-clone/` Git history contains the original DB password and JWT secret, treat both as compromised and **rotate** them if reused anywhere outside a disposable course demo.

---

## 4. Phased Implementation Roadmap

### Phase 0 — Architecture & Decision Approval *(Current Gate)*
- Approve audit findings, database schema, API contract, and open decisions (Section 7).

### Phase 1 — Backend Foundation, Security Hardening & Core Domains
- Scaffold `backend/` with Java 21, Maven, aligned MapStruct `1.6.3` (`mapstruct` + `mapstruct-processor`), Flyway, Validation, Security, Actuator, OpenAPI (`dev` profile).
- Implement `V1__init_core_auth_projects.sql` (`users`, `projects`, `project_members`, `refresh_tokens`) with `ddl-auto: validate`.
- Fix **every** security bug from `PROJECT_AUDIT.md`:
  - Fix `/api/auth/me` (must require JWT; remove hardcoded `userId = 1L`).
  - Harden `JwtAuthFilter` (`substring(7)`, catch `JwtException` -> 401 JSON).
  - Add `AuthenticationEntryPoint`, `AccessDeniedHandler`, CORS, and complete `GlobalExceptionHandler`.
  - Add `@Valid` on all request bodies and stronger password rules (`8..72` chars).
  - Block soft-deleted users in `UserDetails.isEnabled()`.
  - Add `refresh_tokens` rotation and `/api/auth/logout`.
  - Fix `ProjectMemberId` (`equals`/`hashCode`/`Serializable`), add `(user_id, project_id)` index.
  - Populate `ProjectResponse.owner`.
  - Enforce project-level RBAC (`OWNER` / `EDITOR` / `VIEWER`) on all project & member mutations and prevent removing/demoting the sole `OWNER` or inviting `OWNER`.
  - Implement `UserServiceImpl.getProfile(currentUserId)`.

### Phase 2 — File Management & Storage Abstraction
- Add `V2__project_files.sql` and `ProjectFile` entity + repository.
- Define `FileStoragePort` with a working **local dev filesystem adapter** (and optional MinIO/S3 adapter).
- Implement strict path normalization / traversal defense (`../`, null bytes, absolute paths, project-ID prefix isolation).
- Re-implement `GET /api/projects/{projectId}/files` and `GET /api/projects/{projectId}/files/{*path}` using JWT auth (removing hardcoded `1L`), plus `[NEW]` `PUT`/`DELETE` file endpoints for `OWNER`/`EDITOR`.

### Phase 3 — Plans, Subscriptions, Billing & Usage Tracking
- Add `V3__billing_and_usage.sql` (`plans`, `subscriptions`, `usage_logs`, `stripe_webhook_events`) + dev plan seed.
- Implement `PlanService`, `SubscriptionService`, and `UsageService` using JWT auth (removing 5 hardcoded `1L`s).
- Implement `BillingPort` with a safe `mock` dev adapter + real `stripe` adapter (checkout, portal, signature-verified idempotent webhook).
- Add quota enforcement (`maxProjects` on project create, `maxTokensPerDay` before AI calls, `maxPreviews` before preview start).

### Phase 4 — AI Chat & Code Generation
- Add `V4__chat_and_previews.sql` (`chat_sessions`, `chat_messages`, `previews`).
- Define `AiProviderPort` (pluggable LLM provider + deterministic dev mock for testing without paid keys).
- Implement chat session CRUD, prompt → tool/file-edit pipeline, token usage logging into `usage_logs`, and optional SSE streaming.

### Phase 5 — Live Previews
- Implement `PreviewRunnerPort` (start with safe sandboxed preview mode or containerized runner per approved decision).
- Enforce `maxPreviews` quota and preview lifecycle (`CREATING` → `RUNNING` → `TERMINATED` / `FAILED`).

### Phase 6 — Separate React + Vite + Tailwind Frontend (`frontend/`)
- Scaffold independently runnable React + Vite + Tailwind CSS app.
- Build pages and features:
  - Auth (Login, Signup, Auto-refresh interceptor, Protected routes).
  - Dashboard (Project list, create/rename/delete respecting role).
  - Workspace (Split layout: Chat panel, File tree, Code editor/viewer, Live preview frame).
  - Collaboration (Members panel, invite, role updates, remove — `OWNER`-gated).
  - Billing & Usage (Plans table, subscription card, checkout/portal triggers, usage meters).
- Graceful empty/loading/error states mapped to backend `ApiError`.

### Phase 7 — Verification, Hardening & Docs
- Backend: Unit tests, `@WebMvcTest` controller validation/error tests, `@DataJpaTest` / Testcontainers PostgreSQL tests, RBAC security matrix tests (explicitly proving `VIEWER` cannot mutate/delete/invite and no user can access another's resources).
- Frontend: Vitest + React Testing Library tests, TypeScript check (`tsc --noEmit`), production build (`npm run build`).
- Add root `README.md` documenting independent startup instructions for `backend/` and `frontend/`.

---

## 5. Original-to-Target Parity Checklist

| Original Group | Endpoints in `source/` | Accounted For in Target? |
| :--- | :---: | :--- |
| Auth (`AuthController`) | 3 | ✅ Yes — Phase 1 (+ `refresh`/`logout`) |
| Projects (`ProjectController`) | 5 | ✅ Yes — Phase 1 (RBAC & `owner` fixed) |
| Members (`ProjectMemberController`) | 4 | ✅ Yes — Phase 1 (RBAC & exceptions fixed) |
| Files (`FileController`) | 2 | ✅ Yes — Phase 2 (+ write/delete) |
| Billing (`BillingController`) | 4 | ✅ Yes — Phase 3 (+ Stripe webhook) |
| Usage (`UsageController`) | 2 | ✅ Yes — Phase 3 (+ quota enforcement) |
| POJO Domains (`Chat`, `Preview`) | 0 (POJOs only) | ✅ Yes — Phases 4 & 5 |
| **Total Existing Endpoints** | **20** | **100% preserved & hardened** |

---

## 6. Key Risks & Mitigations

| Risk | Mitigation |
| :--- | :--- |
| **Spring Boot 4.0.0 ecosystem compatibility** (e.g., `springdoc`, Testcontainers, third-party SDK starters) | Confirm Spring Boot version before Phase 1 scaffolding (see Decision 1 below). |
| **Exposed secrets in `source/` Git history** | Never copy `source/application.yaml` values; rotate compromised credentials; use `.env.example` placeholders only. |
| **Cross-project / path-traversal file access** | Normalize paths with `Path.normalize()`, reject `..` and absolute paths, verify prefix against project namespace. |
| **Arbitrary untrusted code execution in Live Previews** | Isolate previews in sandboxed iframe (`sandbox` attribute) or isolated ephemeral containers with CPU/RAM/network limits; never run generated code directly on the Spring Boot host JVM. |
| **Runaway LLM / Stripe costs during dev** | Port/adapter pattern with `mock` default adapters in `dev` profile. |

---

## 7. Open Decisions Requiring Your Approval

Before any code is written in `backend/` or `frontend/`, please confirm:

1. **Spring Boot version:** Use **Spring Boot 3.5.x** (broadest mature compatibility with OpenAPI, Stripe, Testcontainers, AI libraries) or stay on **Spring Boot 4.0.x** (matching `source/`)?
2. **Frontend language:** **TypeScript** *(recommended for DTO parity & maintainability)* or **JavaScript**?
3. **API versioning:** Keep **`/api/...`** (exact parity with `source/`) or prefix with **`/api/v1/...`**?
4. **File storage for Phase 2:** Start with **local filesystem adapter** *(zero extra Docker needed)* + optional MinIO/S3 interface, or require **MinIO** from day one?
5. **Billing & AI in local dev:** Start with **mock dev adapters + real Stripe/LLM interfaces** (ready to plug in API keys), or integrate a specific live provider right away (if so, which LLM provider: Gemini / OpenAI / Anthropic)?
6. **Live Preview strategy:** Sandboxed **client-side iframe preview** (HTML/CSS/JS/React preview in browser) or **Docker / Kubernetes** container runner?
7. **Token refresh storage:** **HttpOnly `SameSite` cookie** *(safer against XSS)* or **JSON response body** *(simpler local dev)*?
8. **Scope of initial build:** Implement **Phases 1–3 + core Frontend** first as a verified milestone, or proceed through all phases sequentially?
