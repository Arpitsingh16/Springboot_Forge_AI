# End-to-End Test Report — Rebuilt AI Website Builder

> **Date:** 2026-12-24  
> **Scope:** Independent `backend/` (Java 21, Spring Boot 3.5.8, Maven) and `frontend/` (React 19, Vite 6, TypeScript, Tailwind CSS v4).  
> **Reference folder (`source/`):** Untouched throughout.  
> **Deployment:** None performed.

---

## 1. Build & Automated Verification Summary

| Check | Command | Result | Details |
| :--- | :--- | :---: | :--- |
| Backend build + test suite | `mvn -o clean verify` (`backend/pom.xml`) | **PASS** | `26` tests run, `0` failures, `0` errors, `0` skipped; repackaged JAR built. |
| Frontend type-check + build | `npm run build` (`tsc -b && vite build`) | **PASS** | `1713` modules transformed; `dist/index.html` (`0.53 kB`), CSS (`37.62 kB`), JS (`398.88 kB`). |
| Backend health & OpenAPI | `GET /actuator/health`, `GET /v3/api-docs` | **PASS** | `{"status":"UP"}`; OpenAPI JSON HTTP `200`. |
| CORS preflight | `OPTIONS http://localhost:8080/api/projects` (`Origin: http://localhost:5173`) | **PASS** | HTTP `200`, `Access-Control-Allow-Origin: http://localhost:5173`. |
| Live API E2E suite (via Vite `/api` proxy) | `e2e_api_verify.ps1` + `curl.exe` confirmation for `2b` | **PASS** | `36/36` verified PASS (see Section 2). |
| Live Browser UI E2E (`http://localhost:5173`) | Built-in browser subagent (desktop + `390x844` mobile) | **PASS** | All `9` steps passed, `0` JS console errors, `0` failed network requests (see Section 3). |

*Note on database during live E2E:* Port `5432` was listening locally, but no database credentials were supplied to avoid touching or guessing user DB state. Both `mvn clean verify` (`test` profile) and the live E2E server (`e2e` profile) ran against **H2 in PostgreSQL compatibility mode** (`MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE`). **Live PostgreSQL Flyway migration execution (`V1`–`V5`) was NOT executed** and should be verified when connecting your PostgreSQL credentials.

---

## 2. Live API End-to-End Verification (36/36 Checks)

All requests below were sent through the Vite dev server proxy (`http://localhost:5173/api/...` → Spring Boot on `http://localhost:8080`), except health/OpenAPI/CORS which probed `http://localhost:8080` directly.

| Category | Checks Executed | Result | Observed Evidence |
| :--- | :--- | :---: | :--- |
| **0. Readiness & Docs** | `/actuator/health`, `/v3/api-docs`, CORS `OPTIONS` | **PASS** | `200`, `200`, `200` (`ACAO=http://localhost:5173`) |
| **1. Registration & Login** | Invalid signup rejected; Alice & Bob signup; duplicate email case-insensitive; bad password; valid login | **PASS** | `400` (4 field errors), `201`/`201`, `409`, `401`, `200` |
| **2. JWT Authentication** | `/api/auth/me` unauth; invalid Bearer JWT (`curl.exe`); isolated identities; refresh rotation & old-token reuse; logout revocation | **PASS** | `401`, `401` JSON `UNAUTHORIZED`, `aliceId=1` vs `bobId=2`, rotate `200` / reuse `401`, logout `204` / refresh `401` |
| **3. Project Lifecycle** | Blank name rejected; create with populated `owner`; owner list; soft-delete & post-delete `404` | **PASS** | `400`, `201` (`owner=e2e.alice@example.com`), `200`, `204` / `404` |
| **4. Ownership Isolation** | Non-member & anonymous read of private project; owner rename | **PASS** | `bob=404`, `anon=404`, rename `200` |
| **5. File Operations** | Write, read, delete, post-delete `404`, path traversal (`..%2Fevil.txt`) | **PASS** | `200`, `200`, `204`, `404`, traversal `400` |
| **6. Team & RBAC** | Reject direct `OWNER` invite; invite `VIEWER`; duplicate invite; `VIEWER` read vs mutate/delete/write; promote to `EDITOR`; `EDITOR` cannot delete project; cannot demote sole `OWNER` | **PASS** | `400`, `201`, `409`, `read=200 / patch=403 / del=403 / write=403`, `200`, `403`, `400` |
| **7. Billing & Webhooks** | `GET /api/plans` (3 plans), `GET /api/me/subscription` (`Free`), `POST /api/stripe/checkout`, `POST /api/stripe/portal`, unsigned `POST /api/stripe/webhook` | **PASS** | `200` (3 plans), `Free`, mock checkout/portal URLs returned, unsigned webhook `401` |
| **8. Usage Tracking** | `GET /api/usage/today` after AI turn, `GET /api/usage/limits` | **PASS** | `bobTokens=154`, `limit=25000`, `planName=Free` |
| **9. AI Chat & Previews** | Create chat session, send prompt generating 3 real files, read history, start preview, enforce Free quota (`maxPreviews=1`), stop preview | **PASS** | `201`, `200` (`index.html,styles.css,app.js`), `2` persisted messages, preview `201` / 2nd preview `429`, stop `204` |
| **10. Frontend SPA** | `GET http://localhost:5173/login` | **PASS** | `200`, contains `id="root"` |

*Investigation note on check `2b`:* The initial PowerShell script flagged `2b` because PowerShell 5.1's `Invoke-WebRequest` drained the 401 response stream before `GetResponseStream()` read it. Re-testing with `curl.exe -sS -i` confirmed both `http://localhost:8080/api/auth/me` and `http://localhost:5173/api/auth/me` return HTTP `401` with body:
`{"status":"UNAUTHORIZED","message":"Invalid or expired access token","timestamp":"..."}`.

---

## 3. Live Browser UI Verification (`http://localhost:5173`)

| Step | Action | Result |
| :---: | :--- | :---: |
| 1 | Open `http://localhost:5173` → redirects to `/login` (`ForgeAI — AI Website Builder`) | **PASS** |
| 2 | Sign up `UI Tester` (`ui.tester@example.com`) → redirects to `/dashboard` | **PASS** |
| 3 | Create project `UI Demo Site` → appears on `/dashboard` as `Private` | **PASS** |
| 4 | Open editor (`/projects/2`) → shows `UI Demo Site` with `OWNER` badge | **PASS** |
| 5 | Send AI prompt → creates chat session (`201`), generates `index.html`, `styles.css`, `app.js` (`150 tokens`), opens sandboxed preview iframe showing `UI Demo Site` | **PASS** |
| 6 | Switch to `Code` tab, open `index.html` → renders HTML source; open `Team` → shows `UI Tester (you)` as `OWNER` | **PASS** |
| 7 | Open `/billing` → shows `Free` (`$0`), `Pro` (`$20/mo`), `Enterprise` (`$99/mo`); Current Plan shows `Free` (`ACTIVE`, `150` tokens this cycle) | **PASS** |
| 8 | Open `/usage` → shows `150 / 25,000` AI tokens today, `0 / 1` active previews, `Free` effective plan | **PASS** |
| 9 | Resize to `390x844` mobile on `/usage` and `/dashboard` → collapsible sidebar drawer works; `body`/`main` `390px` wide with no horizontal overflow (screenshot inspected) | **PASS** |

- **JavaScript Console Errors:** None observed.
- **Failed Network Requests (4xx/5xx):** None observed during UI journey.

---

## 4. Defects Found & Fixed During Verification

| # | Defect | Fix Applied | Re-verified? |
| :-: | :--- | :--- | :---: |
| 1 | `JwtAuthFilter` and `SecurityConfig` wrote error JSON without explicit UTF-8 charset, resulting in `Content-Type: application/json;charset=ISO-8859-1`. | Added `response.setCharacterEncoding(StandardCharsets.UTF_8.name())` in `JwtAuthFilter.java` and `SecurityConfig.java`. | Compiled & passed `mvn clean verify`. |
| 2 | `/billing` rendered `"1 concurrent previews"` (pluralization defect). | Fixed singular/plural formatting for both `maxProjects` and `maxPreviews` in `frontend/src/pages/BillingPage.tsx`. | Rebuilt cleanly with `npm run build`. |
| 3 | Initial `spring-boot:run` attempt with `e2e` profile failed to override `${DB_URL}` placeholder from `application.yaml`. | Invoked with explicit `--spring.config.additional-location=file:...application-e2e.yaml`. *(Production `application.yaml` intentionally keeps env placeholders with zero hardcoded secrets.)* | Confirmed running with `/actuator/health` `UP`. |

---

## 5. Honest Scope & Not-Yet-Verified External Integrations

The following capabilities use clean port/adapter interfaces with local dev implementations and were **NOT** tested against live paid/external infrastructure:

- **PostgreSQL Flyway migrations (`V1`–`V5`):** Written and packaged, but not executed against a live PostgreSQL server (no DB credentials provided during audit/test).
- **Live Stripe billing API (`BILLING_PROVIDER=stripe`):** Tested with `BILLING_PROVIDER=mock`; real Stripe SDK calls require adding `com.stripe:stripe-java` and real API/price keys.
- **Live LLM provider (`AI_PROVIDER!=mock`):** Tested with `AI_PROVIDER=mock`; real OpenAI/Anthropic/Gemini generation requires plugging in a concrete adapter and `LLM_API_KEY`.
- **MinIO / S3 object storage:** Local filesystem storage adapter (`STORAGE_PROVIDER=local`) was tested end-to-end; MinIO/S3 adapter not yet wired.
- **Kubernetes / Docker preview pods:** Sandbox iframe preview lifecycle and quota enforcement were tested; external container orchestration is not wired.
- **React StrictMode double fetch in dev:** In `vite dev`, React StrictMode invokes mount effects twice (normal dev-only behavior, all returned `200 OK`; does not happen in production builds).
