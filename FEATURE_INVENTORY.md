# Feature Inventory — Original Project (`lovable-clone`)

Every feature in `source/lovable-clone/` is classified using exactly one of these four statuses:

- **Implemented and working** — Complete in source code with no major structural blocker found during static inspection. *(Note: live runtime verification against PostgreSQL was not performed in `source/`; see Section 12.)*
- **Partially implemented** — Core code or contract exists, but contains missing enforcement, bugs, missing persistence, or stubbed paths.
- **Not implemented** — Stub returns `null`/empty, POJO/DTO only with no logic, or absent from source entirely.
- **Cannot verify** — Requires a live database, external infrastructure, credentials, or execution environment not available in a read-only audit of `source/`.

---

## 1. Authentication & User Profile

| Feature | Endpoint / Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| User Signup | `POST /api/auth/signup` (`AuthServiceImpl.signup`) | **Partially implemented** | Encodes password with BCrypt, saves `User`, returns JWT + profile. Missing `@Valid` on controller, missing `@Transactional`, missing DB `UNIQUE` constraint on `username`, weak password min-length (`4`). |
| User Login | `POST /api/auth/login` (`AuthServiceImpl.login`) | **Partially implemented** | Uses `AuthenticationManager` + BCrypt + JWT. Missing `@Valid`; `UserServiceImpl.loadUserByUsername` throws `ResourceNotFoundException` (404) instead of `UsernameNotFoundException`; soft-deleted users are not blocked. |
| Get Current User Profile | `GET /api/auth/me` (`UserServiceImpl.getProfile`) | **Not implemented** | Hardcodes `Long userId = 1L;`, accidentally exposed via `/api/auth/**` `permitAll()`, and service returns `null`. |
| JWT Generation & Verification | `AuthUtil`, `JwtAuthFilter` | **Partially implemented** | Signs/parses HS256 JWT with `jjwt 0.12.6`, 10-min expiry. Secret hardcoded in `application.yaml`; filter does not catch `JwtException` and uses unsafe `split("Bearer ")[1]`. |
| Token Refresh / Logout / Revocation | — | **Not implemented** | Not present in `source/`. |
| Email Verification / Password Reset / OAuth | — | **Not implemented** | Not present in `source/`. |

---

## 2. Authorization & Security

| Feature | Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| Stateless Spring Security Chain | `WebSecurityConfig` | **Partially implemented** | Disables CSRF, enforces stateless sessions, registers `JwtAuthFilter`. Missing CORS config, JSON `AuthenticationEntryPoint`/`AccessDeniedHandler`, and exposes `/api/auth/me`. |
| JWT Principal Extraction (`AuthUtil.getCurrentUserId`) | `AuthUtil` | **Implemented and working** | Correctly reads `JwtUserPrincipal` from `SecurityContextHolder` (used by `ProjectServiceImpl` and `ProjectMemberServiceImpl`, but bypassed in 4 other controllers). |
| Project-Level RBAC (`OWNER` / `EDITOR` / `VIEWER`) | `ProjectServiceImpl`, `ProjectMemberServiceImpl` | **Not implemented** | `ProjectRole` enum exists, but neither service checks the caller's role before mutating projects or members. |
| Global Roles (`USER` / `ADMIN`) | `User`, `JwtUserPrincipal` | **Not implemented** | `getAuthorities()` and JWT principal authorities are always empty lists. |
| Rate Limiting / Brute-Force Protection | — | **Not implemented** | Not present in `source/`. |
| CORS Configuration (for separate React frontend) | `WebSecurityConfig` | **Not implemented** | No `CorsConfigurationSource` bean or rules defined. |

---

## 3. Project Management

| Feature | Endpoint / Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| List My Projects | `GET /api/projects` (`ProjectServiceImpl.getUserProjects`) | **Implemented and working** | Uses JWT `userId`, queries accessible non-deleted projects ordered by `updatedAt DESC`, maps to `ProjectSummaryResponse`. *(Index leading with `user_id` missing on `project_members` for performance.)* |
| Create Project (+ auto-assign `OWNER`) | `POST /api/projects` (`ProjectServiceImpl.createProject`) | **Partially implemented** | Creates `Project` and `ProjectMember` (`OWNER`) using JWT `userId`. However, `ProjectResponse.owner` is always returned as `null` (unmapped in `ProjectMapper`). |
| Get Project By ID | `GET /api/projects/{id}` (`ProjectServiceImpl.getUserProjectById`) | **Partially implemented** | Enforces membership and soft-delete check, returns 404 via `ResourceNotFoundException`. `ProjectResponse.owner` is always `null`; `isPublic` flag is ignored. |
| Update Project Name | `PATCH /api/projects/{id}` (`ProjectServiceImpl.updateProject`) | **Partially implemented** | Validates `@NotBlank` name and updates `Project`. **Missing RBAC:** any `VIEWER`/`EDITOR` can rename; `ProjectResponse.owner` is `null`. |
| Soft-Delete Project | `DELETE /api/projects/{id}` (`ProjectServiceImpl.softDelete`) | **Partially implemented** | Sets `deletedAt = Instant.now()`. **Missing RBAC:** any `VIEWER`/`EDITOR` can soft-delete the project. |
| Public Project Access (`isPublic`) | `Project.isPublic`, `ProjectRepository` | **Not implemented** | Field exists on `Project`, but no endpoint sets it and repository queries ignore it. |

---

## 4. Team Collaboration (Project Members)

| Feature | Endpoint / Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| List Project Members | `GET /api/projects/{projectId}/members` | **Partially implemented** | Uses JWT `userId` and verifies access. However, `getAccessibleProjectById` throws raw `NoSuchElementException` instead of `ResourceNotFoundException` (404). |
| Invite Project Member | `POST /api/projects/{projectId}/members` | **Partially implemented** | Checks self-invite and duplicate membership, persists `ProjectMember`. **Bugs:** no `OWNER` role check; allows inviting with `OWNER` role; ignores soft-deleted invitees; throws raw `RuntimeException`/`NoSuchElementException`; no invitation acceptance workflow (`acceptedAt` stays `null`). |
| Update Member Role | `PATCH /api/projects/{projectId}/members/{memberId}` | **Partially implemented** | Updates `projectRole`. **Bugs:** no `OWNER` role check; allows self-promotion/demoting last `OWNER`; throws raw `NoSuchElementException`. |
| Remove Project Member | `DELETE /api/projects/{projectId}/members/{memberId}` | **Partially implemented** | Deletes `ProjectMember` row. **Bugs:** no `OWNER` role check; allows removing the sole `OWNER`; throws raw `RuntimeException`/`NoSuchElementException`. |
| Invitation Acceptance / Email Invites | `ProjectMember.acceptedAt` | **Not implemented** | Timestamp field exists on entity, never updated via any endpoint or email flow. |

---

## 5. File Management

| Feature | Endpoint / Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| Get Project File Tree | `GET /api/projects/{projectId}/files` (`FileServiceImpl.getFileTree`) | **Not implemented** | Hardcodes `userId = 1L`; service returns `List.of()`. `ProjectFile` is an unannotated POJO with no repository. |
| Get File Content | `GET /api/projects/{projectId}/files/{*path}` (`FileServiceImpl.getFileContent`) | **Not implemented** | Hardcodes `userId = 1L`; service returns `null`. No MinIO/S3 SDK or disk storage exists. |
| Create / Update / Delete Project Files | — | **Not implemented** | No endpoints or service methods exist. |
| MinIO / Object Storage Integration | `ProjectFile.minioObjectKey` | **Not implemented** | Field only; no dependency, client, or config. |

---

## 6. Subscriptions & Billing

| Feature | Endpoint / Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| List Active Plans | `GET /api/plans` (`PlanServiceImpl.getAllActivePlans`) | **Not implemented** | Service returns `List.of()`. `Plan` is an unannotated POJO missing `price` field. |
| Get Current Subscription | `GET /api/me/subscription` (`SubscriptionServiceImpl.getCurrentSubscription`) | **Not implemented** | Hardcodes `userId = 1L`; service returns `null`. `Subscription` is an unannotated POJO. |
| Create Stripe Checkout Session | `POST /api/stripe/checkout` (`SubscriptionServiceImpl.createCheckoutSessionUrl`) | **Not implemented** | Hardcodes `userId = 1L`; missing `@Valid`; service returns `null`. No Stripe SDK in `pom.xml`. |
| Open Stripe Customer Portal | `POST /api/stripe/portal` (`SubscriptionServiceImpl.openCustomerPortal`) | **Not implemented** | Hardcodes `userId = 1L`; service returns `null`. No Stripe SDK in `pom.xml`. |
| Stripe Webhook Receiver | — | **Not implemented** | No webhook endpoint, signature verification, or event sync exists. |

---

## 7. Usage Tracking & Quotas

| Feature | Endpoint / Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| Get Today's Usage | `GET /api/usage/today` (`UsageServiceImpl.getTodayUsageOfUser`) | **Not implemented** | Hardcodes `userId = 1L`; service returns `null`. `UsageLog` is an unannotated POJO lacking Lombok accessors. |
| Get Plan Limits | `GET /api/usage/limits` (`UsageServiceImpl.getCurrentSubscriptionLimitsOfUser`) | **Not implemented** | Hardcodes `userId = 1L`; service returns `null`. |
| Record Token / Action Usage | `UsageLog` | **Not implemented** | No repository, recorder service, or AI hook exists. |
| Enforce Project / Token / Preview Quotas | `Plan.maxProjects`, `maxTokensPerDay`, `maxPreviews`, `unlimitedAi` | **Not implemented** | No checks anywhere in `ProjectServiceImpl` or other services. |

---

## 8. AI Integrations & Chat Generation

| Feature | Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| Chat Sessions | `ChatSession` POJO, `MessageRole` | **Not implemented** | Unannotated POJO missing `id` field. No repository, service, or controller. |
| Chat Messages & Tool Calls | `ChatMessage` POJO | **Not implemented** | Unannotated POJO. No repository, service, or controller. |
| AI / LLM Provider Integration | — | **Not implemented** | Zero AI SDK dependencies, clients, prompts, or API endpoints exist. |
| Code Generation / Streaming Output | — | **Not implemented** | Not present in `source/`. |

---

## 9. Live Previews

| Feature | Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| Preview Model & Status Enum | `Preview` POJO, `PreviewStatus` | **Not implemented** | Unannotated POJO with Kubernetes-style fields (`namespace`, `podName`, `previewUrl`). |
| Start / Stop / List Previews | — | **Not implemented** | No repository, service, controller, Docker/K8s client, or sandbox engine exists. |

---

## 10. Frontend & UI

| Feature | Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| Web Frontend Application | `static/`, `templates/` | **Not implemented** | Both directories are empty. No React, Vite, JS, TS, CSS, or HTML files exist in `source/`. |

---

## 11. Infrastructure, Validation & Error Handling

| Feature | Component | Status | Evidence / Notes |
| :--- | :--- | :--- | :--- |
| Structured API Error Model | `ApiError`, `GlobalExceptionHandler` | **Partially implemented** | Handles `BadRequestException`, `ResourceNotFoundException`, and `MethodArgumentNotValidException`. Missing security, JWT, `NoSuchElementException`, DB integrity, and fallback handlers. |
| Database Schema Migrations | `application.yaml` | **Not implemented** | Uses `hibernate.ddl-auto: update`. No Flyway or Liquibase migrations exist. |
| OpenAPI / Swagger Docs | — | **Not implemented** | Not present in `source/`. |
| Actuator / Health Endpoints | — | **Not implemented** | Not present in `source/`. |
| Unit / Integration / Security Tests | `LovableCloneApplicationTests` | **Not implemented** | Only 1 empty generated `contextLoads()` test; zero functional test coverage. |

---

## 12. Items Classified as Cannot Verify

| Item | Status | Reason |
| :--- | :--- | :--- |
| Live PostgreSQL connectivity & DDL generation (`localhost:9000/testDB`) | **Cannot verify** | No target DB running during read-only audit; `source/` was not modified or booted. |
| `LovableCloneApplicationTests#contextLoads()` pass/fail | **Cannot verify** | Requires live PostgreSQL connection and would write build artifacts (`target/`) into `source/`. |
| Runtime behavior of Auth, Project, and Member endpoints | **Cannot verify** | End-to-end HTTP verification requires a running DB and booting `source/` (deferred until rebuilt in `backend/`). |
| External infrastructure expectations (Stripe products, MinIO buckets, K8s cluster, LLM provider) | **Cannot verify** | No config, env samples, IaC, README, or docs exist in `source/` to confirm external setup. |

---

## 13. Summary Count by Classification

| Classification | Count |
| :--- | :---: |
| **Implemented and working** | **2** |
| **Partially implemented** | **13** |
| **Not implemented** | **33** |
| **Cannot verify** | **4** |
| **Total inventory rows** | **52** |
