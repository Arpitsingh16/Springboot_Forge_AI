# API Design — Target REST API Contract

This document catalogs all **20 existing endpoints** discovered in `source/lovable-clone/` alongside **clearly marked `[NEW — Proposed]` endpoints** required for the full AI Website Builder backend and React frontend.

---

## 1. Conventions & Security Contract

- **Base Path:** Preserve `/api` parity with the original backend (optional future migration to `/api/v1` noted in `MIGRATION_PLAN.md`).
- **Content-Type:** `application/json` (except SSE streaming endpoint proposal for AI chat, and raw webhook body for Stripe).
- **Authentication:** `Authorization: Bearer <accessToken>` on all protected routes. Access token is derived strictly from the JWT principal via `AuthUtil.getCurrentUserId()` — **zero hardcoded user IDs**.
- **CORS:** Explicitly allow configured `${CORS_ALLOWED_ORIGINS}` (e.g., `http://localhost:5173` in local dev) with methods `GET,POST,PUT,PATCH,DELETE,OPTIONS`, headers `Authorization,Content-Type`, credentials if refresh cookie is used.
- **Validation:** Every request body annotated with `@Valid`; path parameters validated for positive IDs where applicable.
- **Pagination (new/list growth):** Recommend adding optional `page`, `size`, `sort` query parameters on large lists (chat messages, usage logs) in later phases; keep simple arrays initially where backward compatibility matters.
- **Standard Error Format (`ApiError`):**
  ```json
  {
    "status": "BAD_REQUEST",
    "message": "Input Validation Failed",
    "timestamp": "2026-12-24T00:00:00Z",
    "errors": [{ "field": "username", "message": "must be a well-formed email address" }]
  }
  ```

### 1.1 Standardized Exception-to-HTTP Mapping (Fixes Missing Handlers)

| Exception | HTTP Status | Behavior |
| :--- | :---: | :--- |
| `MethodArgumentNotValidException` / `ConstraintViolationException` | `400` | Field-level `ApiFieldError` list |
| `BadRequestException` / `HttpMessageNotReadableException` | `400` | Safe client error message |
| `AuthenticationException` / `BadCredentialsException` / `JwtException` | `401` | Generic auth failure (never leak whether email exists) |
| `AccessDeniedException` | `403` | Missing project role or global permission |
| `ResourceNotFoundException` | `404` | Clean `"Resource with id X not found"` |
| `DataIntegrityViolationException` / duplicate conflict | `409` | Safe conflict message (e.g., duplicate email/member) |
| Quota / Rate Limit exceeded *(future)* | `429` | Plan limit or auth rate-limit hit |
| Unhandled `Exception` | `500` | Log full stack trace server-side; return generic message |

---

## 2. Existing Endpoints (20 Total — Full Audit & Target Behavior)

### 2.1 Auth & Profile (`AuthController`)

| Method & Path | Source Status | Original Bug | Target Auth | Request Body | Response |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST /api/auth/signup` | Partial | Missing `@Valid`, no DB unique constraint, weak password min `4` | Public | `{ username (email), name (1..100), password (8..72) }` | `201 Created` `{ token, user }` *(+ refresh cookie/token)* |
| `POST /api/auth/login` | Partial | Missing `@Valid`, 404 on unknown email, allows soft-deleted user | Public | `{ username (email), password (1..72) }` | `200 OK` `{ token, user }` *(401 generic on bad creds)* |
| `GET /api/auth/me` | Stub + Bug | **Public via `/api/auth/**`**, hardcodes `userId = 1L`, returns `null` | **Authenticated** | — | `200 OK` `UserProfileResponse { id, username, name }` |

### 2.2 Projects (`ProjectController`)

| Method & Path | Source Status | Original Bug | Target Role / Auth | Request Body | Response |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET /api/projects` | Implemented | Missing index on `project_members(user_id, project_id)` | Authenticated | — | `200 OK` `ProjectSummaryResponse[]` |
| `GET /api/projects/{id}` | Partial | `owner` always `null`; `isPublic` ignored | Member (`OWNER`/`EDITOR`/`VIEWER`) or `isPublic=true` | — | `200 OK` `ProjectResponse { id, name, isPublic, createdAt, updatedAt, owner }` |
| `POST /api/projects` | Partial | `owner` always `null`; no plan `maxProjects` check | Authenticated | `{ name (@NotBlank, max 120) }` | `201 Created` `ProjectResponse` |
| `PATCH /api/projects/{id}` | Partial | **No RBAC** (`VIEWER` can rename); `owner` always `null` | **`OWNER` or `EDITOR`** | `{ name (@NotBlank, max 120), isPublic? }` | `200 OK` `ProjectResponse` |
| `DELETE /api/projects/{id}` | Partial | **No RBAC** (`VIEWER` can delete) | **`OWNER` only** | — | `204 No Content` |

*DTO Note:* Align `ProjectSummaryResponse.projectName` vs `ProjectResponse.name` during redesign (recommended: keep `name` consistently, or document mapping clearly for the React client).

### 2.3 Team Collaboration (`ProjectMemberController`)

| Method & Path | Source Status | Original Bug | Target Role / Auth | Request Body | Response |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET /api/projects/{projectId}/members` | Partial | Throws raw `NoSuchElementException` | Member (`OWNER`/`EDITOR`/`VIEWER`) | — | `200 OK` `MemberResponse[]` |
| `POST /api/projects/{projectId}/members` | Partial | **No RBAC**, allows inviting `OWNER`, raw exceptions, ignores `deletedAt` | **`OWNER` only** | `{ username (email), role (EDITOR \| VIEWER) }` | `201 Created` `MemberResponse` |
| `PATCH /api/projects/{projectId}/members/{memberId}` | Partial | **No RBAC**, can demote last `OWNER`, raw exceptions | **`OWNER` only** (cannot demote sole owner) | `{ role (EDITOR \| VIEWER) }` | `200 OK` `MemberResponse` |
| `DELETE /api/projects/{projectId}/members/{memberId}` | Partial | **No RBAC**, can remove last `OWNER`, raw exceptions | **`OWNER` only** (or self-leave if not sole owner) | — | `204 No Content` |

### 2.4 Files (`FileController`)

| Method & Path | Source Status | Original Bug | Target Role / Auth | Request / Response |
| :--- | :--- | :--- | :--- | :--- |
| `GET /api/projects/{projectId}/files` | Stub | Hardcodes `userId = 1L`; returns `[]` | Member (`OWNER`/`EDITOR`/`VIEWER`) or public | `200 OK` `FileNode[] { path, modifiedAt, size, type }` |
| `GET /api/projects/{projectId}/files/{*path}` | Stub | Hardcodes `userId = 1L`; returns `null`; needs path-traversal guard | Member (`OWNER`/`EDITOR`/`VIEWER`) or public | `200 OK` `FileContentResponse { path, content }` |

### 2.5 Billing & Subscriptions (`BillingController`)

| Method & Path | Source Status | Original Bug | Target Auth | Request / Response |
| :--- | :--- | :--- | :--- | :--- |
| `GET /api/plans` | Stub | Returns `[]` | **Public** (catalog read — confirm in `WebSecurityConfig`) | `200 OK` `PlanResponse[] { id, name, maxProjects, maxTokensPerDay, maxPreviews, unlimitedAi, price, currency, interval }` |
| `GET /api/me/subscription` | Stub | Hardcodes `userId = 1L`; returns `null` | Authenticated | `200 OK` `SubscriptionResponse { plan, status, periodEnd, cancelAtPeriodEnd, tokensUsedThisCycle }` |
| `POST /api/stripe/checkout` | Stub | Hardcodes `userId = 1L`; missing `@Valid`; returns `null` | Authenticated | Req: `{ planId (@NotNull) }` → Res: `200 OK` `{ checkoutUrl }` |
| `POST /api/stripe/portal` | Stub | Hardcodes `userId = 1L`; returns `null` | Authenticated | Res: `200 OK` `{ portalUrl }` |

### 2.6 Usage Tracking (`UsageController`)

| Method & Path | Source Status | Original Bug | Target Auth | Response |
| :--- | :--- | :--- | :--- | :--- |
| `GET /api/usage/today` | Stub | Hardcodes `userId = 1L`; returns `null` | Authenticated | `200 OK` `UsageTodayResponse { tokensUsed, tokensLimit, previewsRunning, previewsLimit }` |
| `GET /api/usage/limits` | Stub | Hardcodes `userId = 1L`; returns `null` | Authenticated | `200 OK` `PlanLimitsResponse { planName, maxTokensPerDay, maxProjects, unlimitedAi }` |

---

## 3. Proposed New Endpoints (`[NEW — Proposed]`)

These do **not** exist in `source/` and are proposed to complete the target architecture:

### 3.1 Auth Lifecycle `[NEW — Proposed]`
- `POST /api/auth/refresh` — exchanges valid refresh token (HttpOnly cookie or body) for a rotated access + refresh token.
- `POST /api/auth/logout` — revokes refresh token and clears cookie.

### 3.2 File Write Operations `[NEW — Proposed]`
- `PUT /api/projects/{projectId}/files/{*path}` — (`OWNER`/`EDITOR`) creates or updates file content (with strict path normalization & size limit).
- `DELETE /api/projects/{projectId}/files/{*path}` — (`OWNER`/`EDITOR`) deletes file from storage and `project_files`.

### 3.3 Billing Webhook `[NEW — Proposed]`
- `POST /api/stripe/webhook` — **Public (Stripe signature verified via `Stripe-Signature` header)**; processes subscription lifecycle events idempotently via `stripe_webhook_events`.

### 3.4 AI Chat & Generation `[NEW — Proposed]`
- `GET /api/projects/{projectId}/chats` — (`OWNER`/`EDITOR`/`VIEWER`) lists project chat sessions.
- `POST /api/projects/{projectId}/chats` — (`OWNER`/`EDITOR`) creates a new chat session.
- `GET /api/projects/{projectId}/chats/{sessionId}/messages` — (Member) lists session messages & tool calls.
- `POST /api/projects/{projectId}/chats/{sessionId}/messages` — (`OWNER`/`EDITOR`) submits prompt, checks daily token quota, invokes LLM adapter, records `usage_logs`, applies generated file changes; optional SSE stream (`text/event-stream`).

### 3.5 Live Previews `[NEW — Proposed]`
- `GET /api/projects/{projectId}/previews` — (Member) lists previews & statuses.
- `POST /api/projects/{projectId}/previews` — (`OWNER`/`EDITOR`) starts preview (enforces `maxPreviews` quota).
- `DELETE /api/projects/{projectId}/previews/{previewId}` — (`OWNER`/`EDITOR`) stops/terminates preview.

### 3.6 Operations `[NEW — Proposed]`
- `GET /actuator/health` — Public minimal liveness/readiness check (no sensitive details exposed).
- `GET /swagger-ui.html` / `/v3/api-docs` — Enabled in `dev` profile only (or authenticated in prod).

---

## 4. Target RBAC Authorization Matrix

| Action / Resource | Unauthenticated | Authenticated (Non-Member) | `VIEWER` | `EDITOR` | `OWNER` |
| :--- | :---: | :---: | :---: | :---: | :---: |
| `POST /api/auth/signup`, `login`, `refresh`, `logout` | ✅ | ✅ | ✅ | ✅ | ✅ |
| `GET /api/auth/me` | ❌ (401) | ✅ (self) | ✅ (self) | ✅ (self) | ✅ (self) |
| `GET /api/plans` | ✅ | ✅ | ✅ | ✅ | ✅ |
| `GET /api/me/subscription`, `/api/usage/*`, `POST /api/stripe/*` | ❌ | ✅ (self) | ✅ (self) | ✅ (self) | ✅ (self) |
| `POST /api/projects` | ❌ | ✅ | ✅ | ✅ | ✅ |
| `GET /api/projects` | ❌ | ✅ (own/joined) | ✅ | ✅ | ✅ |
| `GET /api/projects/{id}` | Only if `isPublic` | Only if `isPublic` | ✅ | ✅ | ✅ |
| `PATCH /api/projects/{id}` | ❌ | ❌ (404/403) | ❌ (403) | ✅ | ✅ |
| `DELETE /api/projects/{id}` | ❌ | ❌ | ❌ (403) | ❌ (403) | ✅ |
| `GET /api/projects/{id}/members` | ❌ | ❌ | ✅ | ✅ | ✅ |
| `POST/PATCH/DELETE /api/projects/{id}/members/**` | ❌ | ❌ | ❌ (403) | ❌ (403) | ✅ *(self-leave allowed for non-owner)* |
| `GET /api/projects/{id}/files/**` | Only if `isPublic` | Only if `isPublic` | ✅ | ✅ | ✅ |
| `PUT/DELETE /api/projects/{id}/files/**` `[NEW]` | ❌ | ❌ | ❌ (403) | ✅ | ✅ |
| `GET /api/projects/{id}/chats/**`, `/previews` `[NEW]` | ❌ | ❌ | ✅ | ✅ | ✅ |
| `POST /api/projects/{id}/chats/**`, `POST/DELETE /previews` `[NEW]` | ❌ | ❌ | ❌ (403) | ✅ | ✅ |

*Note on non-member responses:* Returning `404` for inaccessible project IDs prevents project ID enumeration; returning `403` when the caller *is* a member with insufficient role gives clear UI feedback.
