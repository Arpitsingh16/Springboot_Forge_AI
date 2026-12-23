# Project Audit — Original AI Website Builder (`lovable-clone`)

> **Audit Mode:** Read-only inspection of `source/lovable-clone/`. No files in `source/` were modified, executed, or deleted. No credentials or secret values are reproduced in this document.

---

## 1. Executive Summary

The original project in `source/lovable-clone/` is an **early-stage Spring Boot backend skeleton** originating from an instructional course (`"Lovable Clone in Spring Boot 0 To 100 Course"`). Git history ends at **Part 5 (`c329647` — "Part - 5, JWT Authentication completed")**.

| Dimension | Finding |
| :--- | :--- |
| **Application Type** | Backend-only REST API (Spring Boot 4.0.0, Java 21, Maven) |
| **Frontend Present?** | **No.** `src/main/resources/static/` and `src/main/resources/templates/` are empty; no JS/TS/React/HTML/CSS assets exist. |
| **Database Layer** | PostgreSQL configured. **3 of 10** domain classes are JPA `@Entity` classes (`User`, `Project`, `ProjectMember`). The remaining **7** are unannotated POJOs with no repositories or tables. |
| **API Surface** | **20** controller endpoints defined across 6 controllers. **7** are wired to real service logic (with RBAC/validation bugs); **8** hardcode `Long userId = 1L;`; **13** call stubbed services returning `null` or `List.of()`. |
| **Security Posture** | **Critical issues found.** Hardcoded DB password and JWT secret in Git, `/api/auth/me` accidentally public, 8 hardcoded user IDs, no RBAC on project/member mutations, no CORS config, fragile JWT filter, missing `@Valid` on auth/checkout endpoints. |
| **AI / Billing / Storage / Preview** | **Not implemented.** No AI/LLM SDK, no Stripe SDK or webhook, no MinIO/S3 SDK, no Kubernetes client. Only placeholder DTOs, stub services, and unannotated POJOs exist. |
| **Automated Tests** | **1** generated empty smoke test (`LovableCloneApplicationTests#contextLoads`). No unit, slice, security, or integration tests. |
| **Runtime Verification** | **Not executed.** Running tests or booting the app inside `source/` would create `target/` artifacts and require a live PostgreSQL instance at `localhost:9000/testDB`. |

---

## 2. Scope & Methodology

- Inspected directory: `d:\MCA-Portfolio\Lovable-Conversion\source\lovable-clone\`
- Ignored macOS archive artifacts: `source/__MACOSX/` and `.DS_Store` files.
- Verified workspace destinations: `backend/` and `frontend/` are currently empty.
- Files inspected under `src/`: **73 files total** (**72 `.java` files** — 71 main, 1 test — and **1 `.yaml` file**), plus `pom.xml`, `.gitignore`, `.mvn/wrapper/maven-wrapper.properties`, and Git history.
- Every finding below is tied directly to files observed in `source/lovable-clone/`. Nothing outside the codebase was invented or assumed.

---

## 3. Repository & Build Metadata

| Property | Value |
| :--- | :--- |
| Maven Coordinates | `com.codingshuttle.projects:lovable-clone:0.0.1-SNAPSHOT` |
| Project Name | `lovable-clone` |
| Description (`pom.xml`) | `Lovable Clone in Spring Boot 0 To 100 Course` |
| Spring Boot Parent | `4.0.0` |
| Java Version | `21` |
| Maven Wrapper | Apache Maven `3.9.11` |
| Git Commits (newest → oldest) | `c329647` Part - 5, JWT Authentication completed<br>`3d2516f` Part - 4, Spring Security added<br>`d91bd05` Part - 3, ProjectMemberServiceImpl added<br>`f70c8e9` Part - 3, ProjectServiceImpl and MapStruct added<br>`2c260da` Part 2, Controller Layer (APIs) Added<br>`1441e8a` Part 1, Added Entity Classes |
| Working Tree Notes (`source/`) | `mvnw` and `src/main/java/com/codingshuttle/projects/lovable_clone/.DS_Store` show uncommitted modifications as extracted; left untouched. |

### 3.1 Declared Dependencies (`pom.xml`)

| Dependency | Version / Scope | Notes |
| :--- | :--- | :--- |
| `spring-boot-starter-data-jpa` | Boot 4.0.0 | JPA / Hibernate ORM |
| `spring-boot-starter-webmvc` | Boot 4.0.0 | Spring Boot 4 WebMVC starter |
| `spring-boot-starter-security` | Boot 4.0.0 | Spring Security |
| `spring-boot-starter-validation` | Boot 4.0.0 | Jakarta Bean Validation |
| `postgresql` | Runtime | PostgreSQL JDBC driver |
| `lombok` | Optional / AP | Boilerplate generation |
| `mapstruct` | **`1.6.3`** | **Mismatch:** `mapstruct-processor` in `maven-compiler-plugin` is **`1.6.0`** |
| `lombok-mapstruct-binding` | `0.2.0` | Annotation processor binding |
| `io.jsonwebtoken:jjwt-api` / `jjwt-impl` / `jjwt-jackson` | `0.12.6` | JWT signing and parsing |
| `spring-boot-starter-data-jpa-test` | Test | Spring Boot 4 test starter |
| `spring-boot-starter-webmvc-test` | Test | Spring Boot 4 test starter |

### 3.2 Missing Dependencies for Planned Capabilities

- No **Flyway** or **Liquibase** (uses unsafe `hibernate.ddl-auto: update`).
- No **Stripe Java SDK** (`com.stripe:stripe-java`).
- No **MinIO / AWS S3 SDK** for `ProjectFile.minioObjectKey`.
- No **AI / LLM SDK** (e.g., Spring AI, OpenAI, Anthropic, LangChain4j).
- No **Kubernetes Client** (e.g., Fabric8 / official client) for `Preview.namespace` / `Preview.podName`.
- No **OpenAPI / Swagger** (`springdoc-openapi`).
- No **Spring Security Test** (`spring-security-test`) or **Testcontainers / H2**.
- No **Actuator** for health checks and operational endpoints.
- No **WebSocket / SSE** streaming libraries beyond base WebMVC.

---

## 4. Current Architecture

```mermaid
flowchart TB
    Client["Client (No Frontend Exists)"]
    Sec["Security Layer\nWebSecurityConfig + JwtAuthFilter + AuthUtil"]
    Ctrl["6 REST Controllers\n(20 Endpoints)"]
    SvcImpl["Implemented Services\nAuthServiceImpl, ProjectServiceImpl,\nProjectMemberServiceImpl, UserServiceImpl (partial)"]
    SvcStub["Stubbed Services (null / empty)\nFileServiceImpl, PlanServiceImpl,\nSubscriptionServiceImpl, UsageServiceImpl,\nUserServiceImpl.getProfile()"]
    Repo["3 JPA Repositories\nUserRepository, ProjectRepository,\nProjectMemberRepository"]
    Ent["3 @Entity Classes\nUser, Project, ProjectMember (+ProjectMemberId)"]
    Pojo["7 Unannotated POJOs\nProjectFile, Plan, Subscription,\nUsageLog, Preview, ChatSession, ChatMessage"]
    PG[("PostgreSQL\n(localhost:9000/testDB)")]

    Client --> Sec --> Ctrl
    Ctrl --> SvcImpl
    Ctrl --> SvcStub
    SvcImpl --> Repo --> Ent --> PG
    Pojo -. "No @Entity / No Repository / No Table" .- PG
```

---

## 5. Component-by-Component Audit

### 5.1 Controllers (6 files, 20 endpoints)

| Controller | File | Endpoints | Observations |
| :--- | :--- | :---: | :--- |
| `AuthController` | `controller/AuthController.java` | 3 | `signup` and `login` missing `@Valid`. `GET /api/auth/me` hardcodes `userId = 1L` and is exposed by `/api/auth/**` `permitAll()`. |
| `ProjectController` | `controller/ProjectController.java` | 5 | Uses `@Valid` on `POST`/`PATCH`. Delegates cleanly via `AuthUtil.getCurrentUserId()` inside service. Unused `AuthUtil` import. |
| `ProjectMemberController` | `controller/ProjectMemberController.java` | 4 | Uses `@Valid` on `POST`/`PATCH`. Delegates via service, but service lacks `OWNER`/role checks. |
| `FileController` | `controller/FileController.java` | 2 | Both endpoints hardcode `userId = 1L`. Uses Spring path pattern `/{*path}` for nested paths. Service is stubbed. |
| `BillingController` | `controller/BillingController.java` | 4 | 3 of 4 endpoints hardcode `userId = 1L`. `POST /api/stripe/checkout` missing `@Valid`. All backing services are stubbed. No webhook endpoint. |
| `UsageController` | `controller/UsageController.java` | 2 | Both endpoints hardcode `userId = 1L`. Service is stubbed. |

### 5.2 Services (8 interfaces, 8 implementations)

| Service | Status | Notes |
| :--- | :--- | :--- |
| `AuthServiceImpl` | Implemented (with issues) | BCrypt password encoding, `AuthenticationManager`, JWT issuance. Missing `@Transactional`, missing DB uniqueness guard, allows duplicate-account enumeration error message, no refresh/logout. |
| `UserServiceImpl` | Partial | `loadUserByUsername()` works via `UserRepository` (bug: throws `ResourceNotFoundException` instead of `UsernameNotFoundException`). `getProfile(Long)` returns `null`. |
| `ProjectServiceImpl` | Implemented (with issues) | Creates project + `OWNER` membership, lists accessible projects, gets/updates/soft-deletes project. Bugs: `ProjectResponse.owner` is always `null`; `updateProject` and `softDelete` do not check `ProjectRole` (`VIEWER`/`EDITOR` can rename or delete!). Uses `jakarta.transaction.Transactional` with no `readOnly = true`. |
| `ProjectMemberServiceImpl` | Implemented (with issues) | Lists, invites, updates role, removes members. Bugs: no role enforcement (`VIEWER` can invite/promote/remove anyone including `OWNER`); allows inviting with `ProjectRole.OWNER`; throws raw `NoSuchElementException` / `RuntimeException` instead of `ResourceNotFoundException` / `BadRequestException`; does not check soft-deleted invitee. |
| `FileServiceImpl` | **Stub** | `getFileTree` returns `List.of()`; `getFileContent` returns `null`. |
| `PlanServiceImpl` | **Stub** | `getAllActivePlans` returns `List.of()`. |
| `SubscriptionServiceImpl` | **Stub** | All 3 methods return `null`. |
| `UsageServiceImpl` | **Stub** | Both methods return `null`. Contains unused imports (`UserProfileResponse`, `UserService`). |

### 5.3 Domain Model & Repositories (11 entity-package classes, 4 enums, 3 repositories)

- **Persisted `@Entity` classes (3 + 1 embeddable key):**
  - `User` (`users`) — implements `UserDetails`, returns empty authorities `List.of()`, does **not** override `isEnabled()` for `deletedAt`, missing `@Column(unique = true, nullable = false)` on `username`.
  - `Project` (`projects`) — defines 3 indexes (two overlapping on `deleted_at`/`updated_at`), `isPublic = false` lacks `@Builder.Default`, has no `owner` relationship (relies on `ProjectMember` with `ProjectRole.OWNER`).
  - `ProjectMember` (`project_members`) — composite key `ProjectMemberId(projectId, userId)` with `@MapsId`. No index leading with `user_id` for `findAllAccessibleByUser(userId)`.
  - `ProjectMemberId` — **missing `equals()`, `hashCode()`, and `Serializable`** (JPA contract violation).
- **Unannotated POJOs (7 — NOT persisted by JPA):**
  - `ProjectFile` — references `minioObjectKey` (no MinIO integration).
  - `Plan` — missing `price`/`currency`/`billingInterval` despite `PlanResponse.price`.
  - `Subscription` — `cancelAtPeriodEnd = false` (no `@Builder.Default` / no entity).
  - `UsageLog` — **missing Lombok `@Getter`/`@Setter` and constructors**; `metaData` is plain `String`.
  - `Preview` — references Kubernetes `namespace`, `podName`, `previewUrl`.
  - `ChatSession` — **missing `id` primary key field**.
  - `ChatMessage` — `toolCalls` is plain `String`.
- **Enums (4):** `MessageRole`, `PreviewStatus`, `ProjectRole`, `SubscriptionStatus`.
- **Repositories (3):** `UserRepository`, `ProjectRepository`, `ProjectMemberRepository`. None exist for the 7 POJOs.

### 5.4 DTOs & Mappers (19 DTO records, 3 MapStruct mappers)

- **Auth DTOs:** `AuthResponse`, `LoginRequest`, `SignupRequest`, `UserProfileResponse`.
- **Project DTOs:** `ProjectRequest`, `ProjectResponse`, `ProjectSummaryResponse`, `FileNode`, `FileContentResponse`.
- **Member DTOs:** `InviteMemberRequest`, `MemberResponse`, `UpdateMemberRoleRequest`.
- **Subscription/Usage DTOs:** `CheckoutRequest`, `CheckoutResponse`, `PlanLimitsResponse`, `PlanResponse`, `PortalResponse`, `SubscriptionResponse`, `UsageTodayResponse`.
- **Mappers:**
  - `UserMapper`: maps `SignupRequest -> User` and `User -> UserProfileResponse` (`getProfile` doesn't even use it yet).
  - `ProjectMapper`: `toProjectResponse(Project)` leaves `ProjectResponse.owner` **unmapped (`null`)**. `toProjectSummaryResponse` maps `name -> projectName` (naming inconsistency with `ProjectResponse.name`).
  - `ProjectMemberMapper`: `toProjectMemberResponseFromOwner(User)` is **unused dead code**.

### 5.5 Error Handling (`error/`)

- `ApiError` record returns `(status, message, timestamp, errors)` — good base structure.
- `GlobalExceptionHandler` handles only 3 exceptions: `BadRequestException`, `ResourceNotFoundException`, and `MethodArgumentNotValidException`.
- **Missing handlers:** `AuthenticationException` / `BadCredentialsException`, `AccessDeniedException`, `JwtException`, `NoSuchElementException`, `DataIntegrityViolationException`, `HttpMessageNotReadableException`, `RuntimeException` / fallback `Exception`.
- `BadRequestException` has an unused `AllArgsConstructor` import.

### 5.6 Existing Frontend & Tests

- **Frontend:** None. No React, Vite, HTML, JS, CSS, or `package.json` anywhere in `source/`.
- **Tests:** Only `src/test/java/com/codingshuttle/projects/lovable_clone/LovableCloneApplicationTests.java` with an empty `contextLoads()` test. No assertions, mocks, H2, or Testcontainers configuration.

---

## 6. Hardcoded User IDs Inventory

There are **8 occurrences** of `Long userId = 1L;` across **4 controllers**:

| # | Controller | File & Line | Endpoint |
| :-: | :--- | :--- | :--- |
| 1 | `AuthController` | `controller/AuthController.java:36` | `GET /api/auth/me` |
| 2 | `BillingController` | `controller/BillingController.java:29` | `GET /api/me/subscription` |
| 3 | `BillingController` | `controller/BillingController.java:37` | `POST /api/stripe/checkout` |
| 4 | `BillingController` | `controller/BillingController.java:43` | `POST /api/stripe/portal` |
| 5 | `FileController` | `controller/FileController.java:24` | `GET /api/projects/{projectId}/files` |
| 6 | `FileController` | `controller/FileController.java:33` | `GET /api/projects/{projectId}/files/{*path}` |
| 7 | `UsageController` | `controller/UsageController.java:21` | `GET /api/usage/today` |
| 8 | `UsageController` | `controller/UsageController.java:27` | `GET /api/usage/limits` |

**Impact:** Every one of these endpoints ignores the authenticated JWT principal. Once their services are implemented, any authenticated user (or unauthenticated caller for `/api/auth/me`) would read or mutate user `1`'s profile, files, subscription, Stripe checkout/portal, and usage data (IDOR / privilege impersonation).

---

## 7. Exposed Secrets & Configuration Findings

Actual secret values are **intentionally redacted**.

| Severity | File | Key | Issue | Git Exposure | Remediation |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **Critical** | `src/main/resources/application.yaml` | `jwt.secret-key` | Hardcoded plaintext HMAC signing secret committed to repository. Anyone with repo access can forge arbitrary JWTs for any `userId`. | Committed in `c329647` | Replace with `${JWT_SECRET_KEY}` env var (Base64-encoded ≥ 256-bit random key). **Rotate immediately** if ever reused. |
| **High** | `src/main/resources/application.yaml` | `spring.datasource.password` | Hardcoded plaintext PostgreSQL password committed to repository. | Committed in `c329647` (and earlier `password` matches in Git history) | Replace with `${DB_PASSWORD}` env var. **Rotate password** if shared/non-disposable. |
| **Medium** | `src/main/resources/application.yaml` | `spring.datasource.username` | Hardcoded database username. | Committed in Git | Externalize via `${DB_USERNAME}`. |
| **Low** | `src/main/resources/application.yaml` | `spring.datasource.url` | Hardcoded non-standard local endpoint (`localhost:9000/testDB`). | Committed in Git | Externalize via `${DB_URL}` (defaulting to standard port `5432` in local `.env.example`). |

*Note:* `source/` Git history retains prior commits containing these values. In the new `backend/` repository, start with clean config using environment placeholders only and verify `.env` is in `.gitignore`.

---

## 8. Security Findings Summary

| ID | Severity | Area | Finding | Location |
| :--- | :---: | :--- | :--- | :--- |
| SEC-01 | **Critical** | Secrets | Hardcoded JWT signing secret and DB password in version control. | `src/main/resources/application.yaml` |
| SEC-02 | **Critical** | Broken Access Control | `/api/auth/**` is `permitAll()`, leaving `GET /api/auth/me` unauthenticated while hardcoding `userId = 1L`. | `WebSecurityConfig.java`, `AuthController.java:36` |
| SEC-03 | **Critical** | Missing RBAC | Project `updateProject` and `softDelete` check only membership, not role. A `VIEWER` or `EDITOR` can rename or soft-delete a project. | `ProjectServiceImpl.java` |
| SEC-04 | **Critical** | Missing RBAC | `inviteMember`, `updateMemberRole`, and `removeProjectMember` check only membership, not `OWNER` role. Any `VIEWER` can invite members, assign `OWNER`, or remove the real owner. | `ProjectMemberServiceImpl.java` |
| SEC-05 | **High** | IDOR / Auth Bypass | 8 endpoints hardcode `Long userId = 1L;` instead of reading JWT principal via `AuthUtil.getCurrentUserId()`. | 4 controllers (see Section 6) |
| SEC-06 | **High** | JWT Filter Crash | `JwtAuthFilter` does not catch `JwtException` / `ExpiredJwtException` / `IllegalArgumentException`, and uses `split("Bearer ")[1]` (vulnerable to `ArrayIndexOutOfBoundsException` on `"Bearer "`). | `JwtAuthFilter.java` |
| SEC-07 | **High** | Input Validation | Missing `@Valid` on `signup`, `login`, and `createCheckoutResponse`. Weak password rule (`@Size(min = 4)`, no max on signup — BCrypt 72-byte behavior). `CheckoutRequest.planId` lacks `@NotNull`. | `AuthController.java`, `BillingController.java`, `SignupRequest.java`, `CheckoutRequest.java` |
| SEC-08 | **High** | CORS | No CORS configuration exists. A separate React/Vite frontend cannot call the API across origins. | `WebSecurityConfig.java` |
| SEC-09 | **Medium** | JWT Lifecycle | Hardcoded 10-minute expiration (`1000*60*10`), no refresh token, no logout/revocation, no issuer/audience check, raw UTF-8 secret bytes instead of Base64-decoded key. | `AuthUtil.java` |
| SEC-10 | **Medium** | Soft-Deleted Accounts | `User` does not override `isEnabled()` / `isAccountNonLocked()` to reject `deletedAt != null`; `UserRepository.findByUsername` ignores `deletedAt`. | `User.java`, `UserRepository.java` |
| SEC-11 | **Medium** | Error Handling / Enumeration | `loadUserByUsername` throws `ResourceNotFoundException` (returns 404) instead of `UsernameNotFoundException` (generic 401); `GlobalExceptionHandler` misses security/runtime/DB handlers; no JSON `AuthenticationEntryPoint` or `AccessDeniedHandler`. | `UserServiceImpl.java`, `GlobalExceptionHandler.java`, `WebSecurityConfig.java` |
| SEC-12 | **Medium** | Race Condition | `User.username` has no DB `UNIQUE` or `NOT NULL` constraint. Concurrent signups can create duplicate accounts. | `User.java`, `AuthServiceImpl.java` |
| SEC-13 | **Medium** | Missing Rate Limiting | No brute-force/abuse protection on `/api/auth/login` and `/api/auth/signup`. | Auth endpoints |
| SEC-14 | **Medium** | Future Path Traversal | `GET /api/projects/{projectId}/files/{*path}` will need strict path normalization and project-prefix scoping when wired to MinIO/S3 or disk. | `FileController.java` |
| SEC-15 | **Low** | Schema Safety | `hibernate.ddl-auto: update` and `show-sql: true` enabled globally with no profiles or Flyway migrations. | `application.yaml` |
| SEC-16 | **Low** | Authorization Design | `JwtUserPrincipal` and `User.getAuthorities()` always return empty authority lists; no global roles (`ROLE_USER`, `ROLE_ADMIN`) exist. | `User.java`, `AuthUtil.java`, `JwtAuthFilter.java` |
| SEC-17 | **Low** | Logging Hygiene | `JwtAuthFilter` logs every raw `request.getRequestURI()` at `INFO`. | `JwtAuthFilter.java` |

---

## 9. Code Quality, JPA & Logic Bugs

1. **`ProjectResponse.owner` is always `null`**: `Project` has no `owner` field and `ProjectMapper.toProjectResponse` leaves `owner` unmapped.
2. **`ProjectMemberId` violates JPA contract**: lacks `equals()`, `hashCode()`, and `Serializable`.
3. **Suboptimal / redundant indexes**: `Project` defines 3 overlapping indexes; `project_members` has no index leading with `user_id` for `findAllAccessibleByUser(userId)`.
4. **`Project.isPublic` is dead code and lacks `@Builder.Default`**: `findAccessibleProjectById` ignores `isPublic`.
5. **Wrong exception types in `ProjectMemberServiceImpl`**: raw `.orElseThrow()` (`NoSuchElementException`) and `RuntimeException` instead of `ResourceNotFoundException` / `BadRequestException`.
6. **Self-management / last-owner gaps**: `ProjectMemberServiceImpl` does not forbid assigning `OWNER` via invite, demoting/removing the last `OWNER`, or validating `invitee.getDeletedAt() == null`.
7. **MapStruct version mismatch**: `mapstruct` `1.6.3` vs `mapstruct-processor` `1.6.0` in `pom.xml`.
8. **Transaction hygiene**: `AuthServiceImpl` lacks `@Transactional`; `ProjectServiceImpl` and `ProjectMemberServiceImpl` use `jakarta.transaction.Transactional` with no `@Transactional(readOnly = true)` on read operations.
9. **Unused imports & dead code**: `AuthUtil` in `ProjectController`, `Collectors` in `ProjectServiceImpl`, `UserProfileResponse`/`UserService` in `UsageServiceImpl`, `AllArgsConstructor` in `BadRequestException`, `@Nullable` across service interfaces, `ProjectMemberMapper.toProjectMemberResponseFromOwner`.
10. **Naming inconsistency**: `ProjectResponse` uses `name`, whereas `ProjectSummaryResponse` uses `projectName`.
11. **Incomplete domain POJOs**: `ChatSession` lacks an `id` field; `UsageLog` lacks Lombok accessors; `Plan` lacks `price` (which `PlanResponse` exposes).

---

## 10. Non-Existent Components (Explicit Confirmation)

The following components do **not** exist anywhere in `source/`:
- React or any frontend UI (HTML/CSS/JS/TS)
- AI prompt-to-website generation, LLM calls, streaming chat, or tool-calling engine
- Object storage client (MinIO / AWS S3) for file reads/writes
- Stripe SDK calls, checkout creation, customer portal creation, or webhook receiver
- Usage recording / quota enforcement logic
- Kubernetes / Docker / container sandbox preview orchestration
- Refresh tokens, password reset, email verification, OAuth/SSO
- API documentation (OpenAPI / Swagger)
- Unit, integration, or security tests beyond the empty generated `contextLoads()` stub
