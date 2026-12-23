# Database Design — Target PostgreSQL Schema

This document compares the **actual persisted state** in `source/lovable-clone/` with the **proposed normalized PostgreSQL schema** for `backend/` (managed with **Flyway** migrations and `spring.jpa.hibernate.ddl-auto=validate`).

---

## 1. Current vs Target Domain Status

| Domain Class (`source/`) | Original Persistence State | Target Table | Migration Action |
| :--- | :--- | :--- | :--- |
| `User` | `@Entity` (`users`) | `users` | **Harden** — add `UNIQUE NOT NULL` on `username`, `NOT NULL` on `password`/`name`, add `role` (`USER`/`ADMIN`) optional column |
| `Project` | `@Entity` (`projects`) | `projects` | **Harden** — clean overlapping indexes, keep `is_public`, add `owner_id` FK (or derive consistently via `project_members`) |
| `ProjectMember` + `ProjectMemberId` | `@Entity` (`project_members`) | `project_members` | **Harden** — implement `equals`/`hashCode`/`Serializable` on `ProjectMemberId`, add `(user_id, project_id)` index, check constraint on role |
| `ProjectFile` | Plain POJO (no table) | `project_files` | **Convert to `@Entity`** + unique `(project_id, path)` |
| `Plan` | Plain POJO (no table) | `plans` | **Convert to `@Entity`** + add `price_cents`, `currency`, `billing_interval` |
| `Subscription` | Plain POJO (no table) | `subscriptions` | **Convert to `@Entity`** + indexes & Stripe uniqueness |
| `UsageLog` | Plain POJO (no Lombok, no table) | `usage_logs` | **Convert to `@Entity`** + `JSONB` metadata + time-series index |
| `Preview` | Plain POJO (no table) | `previews` | **Convert to `@Entity`** + active preview index |
| `ChatSession` | Plain POJO (**no `id` field**, no table) | `chat_sessions` | **Convert to `@Entity`** + add `BIGSERIAL id` PK |
| `ChatMessage` | Plain POJO (no table) | `chat_messages` | **Convert to `@Entity`** + `JSONB` `tool_calls` |
| *(New — not in `source/`)* | — | `refresh_tokens` | **Proposed addition** for JWT rotation & logout revocation |
| *(New — not in `source/`)* | — | `stripe_webhook_events` | **Proposed addition** for idempotent Stripe webhook processing |

> Note: `refresh_tokens` and `stripe_webhook_events` are explicitly **new proposals** for security and billing reliability; they do not exist in `source/`.

---

## 2. Entity-Relationship Diagram (PostgreSQL Target)

```mermaid
erDiagram
    users ||--o{ project_members : "joins"
    projects ||--o{ project_members : "has members"
    users ||--o{ projects : "owns (optional FK)"
    projects ||--o{ project_files : "contains"
    users ||--o{ project_files : "created/updated by"
    users ||--o{ subscriptions : "holds"
    plans ||--o{ subscriptions : "defines"
    users ||--o{ usage_logs : "incurs"
    projects ||--o{ usage_logs : "tracks"
    projects ||--o{ previews : "runs"
    projects ||--o{ chat_sessions : "hosts"
    users ||--o{ chat_sessions : "starts"
    chat_sessions ||--o{ chat_messages : "contains"
    users ||--o{ refresh_tokens : "authenticates with"

    users {
        BIGINT id PK
        VARCHAR username UK "email, NOT NULL"
        VARCHAR password "BCrypt hash, NOT NULL"
        VARCHAR name "NOT NULL"
        VARCHAR system_role "USER | ADMIN"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        TIMESTAMPTZ deleted_at "soft delete"
    }

    projects {
        BIGINT id PK
        VARCHAR name "NOT NULL"
        BIGINT owner_id FK "-> users.id"
        BOOLEAN is_public "default false"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        TIMESTAMPTZ deleted_at "soft delete"
    }

    project_members {
        BIGINT project_id PK, FK "-> projects.id"
        BIGINT user_id PK, FK "-> users.id"
        VARCHAR project_role "OWNER | EDITOR | VIEWER"
        TIMESTAMPTZ invited_at
        TIMESTAMPTZ accepted_at
    }

    project_files {
        BIGINT id PK
        BIGINT project_id FK "-> projects.id"
        VARCHAR path "NOT NULL"
        VARCHAR storage_key "MinIO/S3/local key"
        BIGINT size_bytes
        VARCHAR content_type
        BIGINT created_by FK "-> users.id"
        BIGINT updated_by FK "-> users.id"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    plans {
        BIGINT id PK
        VARCHAR name UK "NOT NULL"
        VARCHAR stripe_price_id UK
        INTEGER price_cents "NOT NULL"
        VARCHAR currency "default USD"
        VARCHAR billing_interval "MONTH | YEAR | FREE"
        INTEGER max_projects
        INTEGER max_tokens_per_day
        INTEGER max_previews
        BOOLEAN unlimited_ai "default false"
        BOOLEAN active "default true"
    }

    subscriptions {
        BIGINT id PK
        BIGINT user_id FK "-> users.id"
        BIGINT plan_id FK "-> plans.id"
        VARCHAR status "ACTIVE | TRIALING | CANCELED | PAST_DUE | INCOMPLETE"
        VARCHAR stripe_customer_id
        VARCHAR stripe_subscription_id UK
        TIMESTAMPTZ current_period_start
        TIMESTAMPTZ current_period_end
        BOOLEAN cancel_at_period_end "default false"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    usage_logs {
        BIGINT id PK
        BIGINT user_id FK "-> users.id"
        BIGINT project_id FK "-> projects.id"
        VARCHAR action "NOT NULL"
        INTEGER tokens_used "default 0"
        INTEGER duration_ms
        JSONB metadata
        TIMESTAMPTZ created_at
    }

    previews {
        BIGINT id PK
        BIGINT project_id FK "-> projects.id"
        VARCHAR namespace
        VARCHAR pod_name
        VARCHAR preview_url
        VARCHAR status "CREATING | RUNNING | FAILED | TERMINATED"
        TIMESTAMPTZ started_at
        TIMESTAMPTZ terminated_at
        TIMESTAMPTZ created_at
    }

    chat_sessions {
        BIGINT id PK
        BIGINT project_id FK "-> projects.id"
        BIGINT user_id FK "-> users.id"
        VARCHAR title "NOT NULL"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        TIMESTAMPTZ deleted_at "soft delete"
    }

    chat_messages {
        BIGINT id PK
        BIGINT chat_session_id FK "-> chat_sessions.id"
        VARCHAR role "USER | ASSISTANT | SYSTEM | TOOL"
        TEXT content "NOT NULL"
        JSONB tool_calls
        INTEGER tokens_used "default 0"
        TIMESTAMPTZ created_at
    }

    refresh_tokens {
        BIGINT id PK
        BIGINT user_id FK "-> users.id"
        VARCHAR token_hash UK "SHA-256 hash"
        TIMESTAMPTZ expires_at
        TIMESTAMPTZ revoked_at
        TIMESTAMPTZ created_at
    }

    stripe_webhook_events {
        VARCHAR event_id PK "Stripe event.id"
        VARCHAR event_type "NOT NULL"
        TIMESTAMPTZ processed_at
    }
```

---

## 3. Detailed Table Specifications & Constraints

### 3.1 `users` (hardened from `source/`)
- `id BIGSERIAL PRIMARY KEY`
- `username VARCHAR(255) NOT NULL` — normalized lowercase email; **Unique partial index** `ux_users_username_active ON users (LOWER(username))` (or strict `UNIQUE` constraint on `username` to prevent duplicate signup race conditions — recommend strict `UNIQUE` unless re-signup after soft delete is explicitly required).
- `password VARCHAR(255) NOT NULL` — BCrypt hash only (never plaintext).
- `name VARCHAR(100) NOT NULL`
- `system_role VARCHAR(32) NOT NULL DEFAULT 'USER'` — `CHECK (system_role IN ('USER', 'ADMIN'))`. *(Addition for global RBAC; defaults cleanly to `USER`.)*
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `deleted_at TIMESTAMPTZ NULL`

### 3.2 `projects` (hardened from `source/`)
- `id BIGSERIAL PRIMARY KEY`
- `name VARCHAR(120) NOT NULL`
- `owner_id BIGINT NOT NULL REFERENCES users(id)` — *Fixes the original bug where `ProjectResponse.owner` is always `null`! Kept consistent with `project_members` row having `project_role = 'OWNER'` inside one transaction.*
- `is_public BOOLEAN NOT NULL DEFAULT FALSE`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `deleted_at TIMESTAMPTZ NULL`
- **Indexes (cleaned up from original 3 overlapping indexes):**
  - `idx_projects_active_updated ON projects (updated_at DESC) WHERE deleted_at IS NULL`
  - `idx_projects_owner_id ON projects (owner_id)`

### 3.3 `project_members` (hardened from `source/`)
- `project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE`
- `user_id BIGINT NOT NULL REFERENCES users(id)`
- `project_role VARCHAR(20) NOT NULL` — `CHECK (project_role IN ('OWNER', 'EDITOR', 'VIEWER'))`
- `invited_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `accepted_at TIMESTAMPTZ NULL`
- `PRIMARY KEY (project_id, user_id)`
- **Indexes:**
  - `idx_project_members_user_project ON project_members (user_id, project_id)` *(Critical fix: original query `findAllAccessibleByUser(userId)` filters by `user_id`, which was the trailing column of the composite PK!)*
- **Java Entity Fix:** `ProjectMemberId` must implement `Serializable`, `equals()`, and `hashCode()`.

### 3.4 `project_files` (converted from POJO)
- `id BIGSERIAL PRIMARY KEY`
- `project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE`
- `path VARCHAR(512) NOT NULL` — normalized relative path without leading `..` or absolute roots.
- `storage_key VARCHAR(1024) NOT NULL` — generalizes `minioObjectKey` so backend can use local dev storage, MinIO, or AWS S3.
- `size_bytes BIGINT NOT NULL DEFAULT 0`
- `content_type VARCHAR(128) NULL`
- `created_by BIGINT REFERENCES users(id)`
- `updated_by BIGINT REFERENCES users(id)`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- **Constraint:** `UNIQUE (project_id, path)`
- **Index:** `idx_project_files_project ON project_files (project_id)`

### 3.5 `plans` (converted from POJO)
- `id BIGSERIAL PRIMARY KEY`
- `name VARCHAR(64) NOT NULL UNIQUE`
- `stripe_price_id VARCHAR(128) UNIQUE NULL`
- `price_cents INTEGER NOT NULL DEFAULT 0 CHECK (price_cents >= 0)` *(Addresses missing `price` field referenced by `PlanResponse.price`.)*
- `currency VARCHAR(3) NOT NULL DEFAULT 'USD'`
- `billing_interval VARCHAR(16) NOT NULL DEFAULT 'MONTH'` — `CHECK (billing_interval IN ('FREE', 'MONTH', 'YEAR'))`
- `max_projects INTEGER NOT NULL CHECK (max_projects >= 0)`
- `max_tokens_per_day INTEGER NOT NULL CHECK (max_tokens_per_day >= 0)`
- `max_previews INTEGER NOT NULL CHECK (max_previews >= 0)`
- `unlimited_ai BOOLEAN NOT NULL DEFAULT FALSE`
- `active BOOLEAN NOT NULL DEFAULT TRUE`

### 3.6 `subscriptions` (converted from POJO)
- `id BIGSERIAL PRIMARY KEY`
- `user_id BIGINT NOT NULL REFERENCES users(id)`
- `plan_id BIGINT NOT NULL REFERENCES plans(id)`
- `status VARCHAR(24) NOT NULL` — `CHECK (status IN ('ACTIVE', 'TRIALING', 'CANCELED', 'PAST_DUE', 'INCOMPLETE'))`
- `stripe_customer_id VARCHAR(128) NULL`
- `stripe_subscription_id VARCHAR(128) UNIQUE NULL`
- `current_period_start TIMESTAMPTZ NULL`
- `current_period_end TIMESTAMPTZ NULL`
- `cancel_at_period_end BOOLEAN NOT NULL DEFAULT FALSE`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- **Indexes:**
  - `idx_subscriptions_user_status ON subscriptions (user_id, status)`
  - `ux_subscriptions_user_active ON subscriptions (user_id) WHERE status IN ('ACTIVE', 'TRIALING', 'PAST_DUE')` *(Ensures at most one active subscription per user.)*

### 3.7 `usage_logs` (converted from POJO)
- `id BIGSERIAL PRIMARY KEY`
- `user_id BIGINT NOT NULL REFERENCES users(id)`
- `project_id BIGINT NULL REFERENCES projects(id) ON DELETE SET NULL`
- `action VARCHAR(64) NOT NULL` (e.g., `AI_GENERATE`, `AI_CHAT`, `PREVIEW_START`)
- `tokens_used INTEGER NOT NULL DEFAULT 0 CHECK (tokens_used >= 0)`
- `duration_ms INTEGER NULL CHECK (duration_ms >= 0)`
- `metadata JSONB NULL` *(replaces raw `String metaData`)*
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- **Index:** `idx_usage_logs_user_created ON usage_logs (user_id, created_at DESC)` *(Powers `GET /api/usage/today` and cycle token aggregation efficiently.)*

### 3.8 `previews` (converted from POJO)
- `id BIGSERIAL PRIMARY KEY`
- `project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE`
- `namespace VARCHAR(128) NULL`
- `pod_name VARCHAR(128) NULL`
- `preview_url VARCHAR(512) NULL`
- `status VARCHAR(24) NOT NULL` — `CHECK (status IN ('CREATING', 'RUNNING', 'FAILED', 'TERMINATED'))`
- `started_at TIMESTAMPTZ NULL`
- `terminated_at TIMESTAMPTZ NULL`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- **Index:** `idx_previews_project_status ON previews (project_id, status)`

### 3.9 `chat_sessions` (converted from POJO — **adds missing PK**)
- `id BIGSERIAL PRIMARY KEY` *(Missing in original POJO)*
- `project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE`
- `user_id BIGINT NOT NULL REFERENCES users(id)`
- `title VARCHAR(200) NOT NULL`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- `deleted_at TIMESTAMPTZ NULL`
- **Index:** `idx_chat_sessions_project_active ON chat_sessions (project_id, updated_at DESC) WHERE deleted_at IS NULL`

### 3.10 `chat_messages` (converted from POJO)
- `id BIGSERIAL PRIMARY KEY`
- `chat_session_id BIGINT NOT NULL REFERENCES chat_sessions(id) ON DELETE CASCADE`
- `role VARCHAR(20) NOT NULL` — `CHECK (role IN ('USER', 'ASSISTANT', 'SYSTEM', 'TOOL'))`
- `content TEXT NOT NULL`
- `tool_calls JSONB NULL` *(replaces raw `String toolCalls`)*
- `tokens_used INTEGER NOT NULL DEFAULT 0 CHECK (tokens_used >= 0)`
- `created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()`
- **Index:** `idx_chat_messages_session_created ON chat_messages (chat_session_id, created_at ASC)`

### 3.11 Proposed Supporting Tables *(New — not in `source/`)*

- **`refresh_tokens`**: stores SHA-256 hash of opaque refresh tokens (`user_id`, `token_hash UNIQUE`, `expires_at`, `revoked_at`, `created_at`) to support rotation, logout, and short-lived access tokens.
- **`stripe_webhook_events`**: stores processed Stripe `event_id` PK, `event_type`, `processed_at` to guarantee idempotent webhook handling.

---

## 4. Flyway Migration Plan & Seed Strategy

Replace `spring.jpa.hibernate.ddl-auto: update` with `validate` and versioned SQL files under `backend/src/main/resources/db/migration/`:

1. `V1__init_core_auth_projects.sql` — `users`, `projects`, `project_members`, `refresh_tokens`, indexes & checks.
2. `V2__project_files.sql` — `project_files`.
3. `V3__billing_and_usage.sql` — `plans`, `subscriptions`, `usage_logs`, `stripe_webhook_events`.
4. `V4__chat_and_previews.sql` — `chat_sessions`, `chat_messages`, `previews`.
5. `R__seed_dev_plans.sql` *(dev profile only, optional)* — Free/Pro/Team plans with placeholder `stripe_price_id` values (no secrets).

---

## 5. Key Data-Model Decisions Pending Approval

1. **`projects.owner_id` column:** Keep `owner_id` on `projects` (in sync with `project_members.OWNER`) vs derive solely via `project_members` join. *(Recommended: keep `owner_id` FK for simple querying and reliable `ProjectResponse.owner` mapping, with transactional consistency.)*
2. **Soft-deleted user email reuse:** Strict `UNIQUE(username)` (blocks re-registration with deleted email) vs partial unique index `WHERE deleted_at IS NULL`.
3. **Global `system_role` column on `users`:** Include now (default `USER`) for future admin endpoints (e.g., managing plans).
