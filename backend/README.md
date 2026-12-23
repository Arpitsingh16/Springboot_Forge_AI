# AI Website Builder — Backend (`backend/`)

Independently runnable Spring Boot REST API rebuilt from `source/lovable-clone/` with hardened security, RBAC, PostgreSQL + Flyway migrations, JWT access/refresh token rotation, OpenAPI/Swagger documentation, and automated tests.

## Stack

- **Java 21**, **Spring Boot 3.5.8**, **Maven**
- **Spring Security** + **JJWT 0.12.6** (stateless Bearer JWT + SHA-256 hashed rotating refresh tokens)
- **Spring Data JPA / Hibernate** (`ddl-auto: validate`)
- **PostgreSQL** + **Flyway** (`V1`–`V5` migrations)
- **MapStruct 1.6.3**, **Lombok**, **Jakarta Validation**, **Spring Actuator**
- **springdoc-openapi** (Swagger UI enabled in `dev` profile)

## Environment Setup

Copy `.env.example` values into your shell environment (never commit real secrets). See `src/main/resources/application-example.yaml` for all configuration options.

```bash
# Required
export DB_URL="jdbc:postgresql://localhost:5432/lovable_builder"
export DB_USERNAME="<YOUR_DB_USERNAME>"
export DB_PASSWORD="<YOUR_DB_PASSWORD>"
export JWT_SECRET_KEY="$(openssl rand -base64 32)"

# Optional (safe defaults shown)
export SPRING_PROFILES_ACTIVE=dev
export CORS_ALLOWED_ORIGINS="http://localhost:5173"
export STORAGE_PROVIDER=local
export BILLING_PROVIDER=mock
export AI_PROVIDER=mock
```

On Windows PowerShell:

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/lovable_builder"
$env:DB_USERNAME="<YOUR_DB_USERNAME>"
$env:DB_PASSWORD="<YOUR_DB_PASSWORD>"
$env:JWT_SECRET_KEY=[Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))
$env:SPRING_PROFILES_ACTIVE="dev"
```

## Run & Verify

```bash
# Run unit, controller, repository, and end-to-end integration tests (uses H2 in PostgreSQL mode)
./mvnw clean verify

# Start the API server against PostgreSQL (runs Flyway migrations automatically)
./mvnw spring-boot:run
```

- **Health Check:** `http://localhost:8080/actuator/health`
- **Swagger UI (`dev` profile):** `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON (`dev` profile):** `http://localhost:8080/v3/api-docs`

## API Endpoints Summary

| Group | Method & Path | Access |
| :--- | :--- | :--- |
| Auth | `POST /api/auth/signup`, `/login`, `/refresh`, `/logout` | Public |
| Auth | `GET /api/auth/me` | Authenticated |
| Projects | `GET /api/projects`, `POST /api/projects` | Authenticated |
| Projects | `GET /api/projects/{id}` | Member or `isPublic=true` |
| Projects | `PATCH /api/projects/{id}` | `OWNER` or `EDITOR` |
| Projects | `DELETE /api/projects/{id}` | `OWNER` only |
| Members | `GET /api/projects/{projectId}/members` | Any member |
| Members | `POST /api/projects/{projectId}/members`, `PATCH /{memberId}` | `OWNER` only |
| Members | `DELETE /api/projects/{projectId}/members/{memberId}` | `OWNER` or self-leave (non-owner) |
| Files | `GET /api/projects/{projectId}/files`, `GET /files/{*path}` | Member or `isPublic=true` |
| Files | `PUT /api/projects/{projectId}/files/{*path}`, `DELETE /files/{*path}` | `OWNER` or `EDITOR` |
| Billing | `GET /api/plans` | Public |
| Billing | `GET /api/me/subscription`, `POST /api/stripe/checkout`, `/portal` | Authenticated |
| Billing | `POST /api/stripe/webhook` | Public (HMAC signature verified) |
| Usage | `GET /api/usage/today`, `GET /api/usage/limits` | Authenticated |
| AI Chat | `GET /api/projects/{projectId}/chats`, `GET /{sessionId}/messages` | Any member |
| AI Chat | `POST /api/projects/{projectId}/chats`, `POST /{sessionId}/messages` | `OWNER` or `EDITOR` |
| Previews | `GET /api/projects/{projectId}/previews` | Any member |
| Previews | `POST /api/projects/{projectId}/previews`, `DELETE /{previewId}` | `OWNER` or `EDITOR` |

## Security Fixes vs. Original Project

- Removed all 8 hardcoded `Long userId = 1L;` occurrences; identity comes strictly from `SecurityContextHolder`.
- Removed hardcoded DB credentials and JWT secret from version control; all secrets are env-driven.
- Fixed `/api/auth/me` exposure (requires valid Bearer JWT).
- Enforced strict project RBAC (`OWNER` / `EDITOR` / `VIEWER`) and prevented inviting `OWNER` or removing/demoting the sole `OWNER`.
- Hardened `JwtAuthFilter` against malformed headers, expired/invalid tokens, and soft-deleted accounts.
- Enforced `@Valid` validation, DB unique constraint on `users.username`, and safe path-traversal rejection in `PathValidator`.
- Replaced `ddl-auto: update` with versioned Flyway PostgreSQL migrations (`V1`–`V5`).
- Added comprehensive `GlobalExceptionHandler` covering `400`, `401`, `403`, `404`, `409`, `429`, and `500`.

## Adapter Notes

- **Storage (`STORAGE_PROVIDER=local`):** Persists project files safely under `STORAGE_LOCAL_ROOT` scoped by `projects/{projectId}/...`. Ready for a MinIO/S3 implementation of `FileStoragePort`.
- **Billing (`BILLING_PROVIDER=mock`):** Returns local mock checkout/portal URLs so the app works without Stripe keys. Real webhook signature verification and idempotency (`stripe_webhook_events`) are included.
- **AI (`AI_PROVIDER=gemini` or `mock`):**
  - When `AI_PROVIDER=gemini`, calls Google Gemini's `generateContent` REST API (via the `x-goog-api-key` header — never in URL query strings) with structured JSON output, returning real custom HTML/CSS/JS files, recording tool calls, and logging real `usageMetadata.totalTokenCount` into `usage_logs`. Default model: `gemini-2.5-flash`.
  - When `AI_PROVIDER=mock`, generates a starter HTML/CSS/JS template for offline development.
  - PowerShell example:
    ```powershell
    $env:AI_PROVIDER="gemini"
    $env:GEMINI_API_KEY="<YOUR_GEMINI_API_KEY>"
    $env:LLM_MODEL="gemini-2.5-flash"
    ```
- **Previews (`PREVIEW_PROVIDER=sandbox`):** Tracks preview lifecycle (`RUNNING` / `TERMINATED`) and enforces `maxPreviews` quotas.
