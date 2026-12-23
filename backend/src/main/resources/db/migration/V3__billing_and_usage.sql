-- V3: Plans, subscriptions, usage logs, and idempotent Stripe webhook events

CREATE TABLE plans (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    stripe_price_id VARCHAR(128) NULL,
    price_cents INTEGER NOT NULL DEFAULT 0,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    billing_interval VARCHAR(16) NOT NULL DEFAULT 'MONTH',
    max_projects INTEGER NOT NULL,
    max_tokens_per_day INTEGER NOT NULL,
    max_previews INTEGER NOT NULL,
    unlimited_ai BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_plans_name UNIQUE (name),
    CONSTRAINT uk_plans_stripe_price_id UNIQUE (stripe_price_id),
    CONSTRAINT chk_plans_price_cents CHECK (price_cents >= 0),
    CONSTRAINT chk_plans_billing_interval CHECK (billing_interval IN ('FREE', 'MONTH', 'YEAR')),
    CONSTRAINT chk_plans_max_projects CHECK (max_projects >= 0),
    CONSTRAINT chk_plans_max_tokens_per_day CHECK (max_tokens_per_day >= 0),
    CONSTRAINT chk_plans_max_previews CHECK (max_previews >= 0)
);

CREATE TABLE subscriptions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    plan_id BIGINT NOT NULL REFERENCES plans(id),
    status VARCHAR(24) NOT NULL,
    stripe_customer_id VARCHAR(128) NULL,
    stripe_subscription_id VARCHAR(128) NULL,
    current_period_start TIMESTAMPTZ NULL,
    current_period_end TIMESTAMPTZ NULL,
    cancel_at_period_end BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_subscriptions_stripe_sub_id UNIQUE (stripe_subscription_id),
    CONSTRAINT chk_subscriptions_status CHECK (status IN ('ACTIVE', 'TRIALING', 'CANCELED', 'PAST_DUE', 'INCOMPLETE'))
);

CREATE INDEX idx_subscriptions_user_status ON subscriptions (user_id, status);
CREATE UNIQUE INDEX ux_subscriptions_user_active
    ON subscriptions (user_id)
    WHERE status IN ('ACTIVE', 'TRIALING', 'PAST_DUE');

CREATE TABLE usage_logs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    project_id BIGINT NULL REFERENCES projects(id) ON DELETE SET NULL,
    action VARCHAR(64) NOT NULL,
    tokens_used INTEGER NOT NULL DEFAULT 0,
    duration_ms INTEGER NULL,
    metadata JSONB NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_usage_logs_tokens CHECK (tokens_used >= 0),
    CONSTRAINT chk_usage_logs_duration CHECK (duration_ms IS NULL OR duration_ms >= 0)
);

CREATE INDEX idx_usage_logs_user_created ON usage_logs (user_id, created_at DESC);

CREATE TABLE stripe_webhook_events (
    event_id VARCHAR(255) PRIMARY KEY,
    event_type VARCHAR(128) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
