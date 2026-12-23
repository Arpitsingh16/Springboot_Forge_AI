-- V5: Seed default subscription plans (no secrets or real Stripe price IDs)

INSERT INTO plans (name, stripe_price_id, price_cents, currency, billing_interval, max_projects, max_tokens_per_day, max_previews, unlimited_ai, active)
VALUES
    ('Free', NULL, 0, 'USD', 'FREE', 3, 25000, 1, FALSE, TRUE),
    ('Pro', NULL, 2000, 'USD', 'MONTH', 25, 250000, 5, FALSE, TRUE),
    ('Enterprise', NULL, 9900, 'USD', 'MONTH', 1000, 5000000, 25, TRUE, TRUE)
ON CONFLICT (name) DO NOTHING;
