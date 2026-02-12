CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE events_outbox
(
    id               UUID PRIMARY KEY     DEFAULT gen_random_uuid(),
    event_id         UUID        NOT NULL,
    event_type       TEXT        NOT NULL,
    payload          JSONB       NOT NULL,
    status           VARCHAR(20) NOT NULL DEFAULT 'NEW',
    publish_attempts INTEGER     NOT NULL DEFAULT 0,
    available_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at     TIMESTAMPTZ,
    last_error       TEXT,
    CONSTRAINT uk_events_outbox_event_id UNIQUE (event_id)
);

CREATE INDEX idx_events_outbox_dispatch_queue
    ON events_outbox (status, available_at, created_at);

CREATE TABLE subscriptions
(
    id           UUID PRIMARY KEY     DEFAULT gen_random_uuid(),
    event_type   TEXT        NOT NULL,
    callback_url TEXT        NOT NULL,
    secret       TEXT        NOT NULL,
    is_active    BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_subscriptions_event_type_callback_url UNIQUE (event_type, callback_url)
);

CREATE INDEX idx_subscriptions_active_event_type
    ON subscriptions (event_type)
    WHERE is_active = TRUE;

CREATE TABLE deliveries
(
    id              UUID PRIMARY KEY     DEFAULT gen_random_uuid(),
    event_outbox_id UUID        NOT NULL,
    subscription_id UUID        NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempt_count   INTEGER     NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    delivered_at    TIMESTAMPTZ,
    response_status INTEGER,
    error_message   TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_deliveries_event_outbox
        FOREIGN KEY (event_outbox_id) REFERENCES events_outbox (id) ON DELETE CASCADE,
    CONSTRAINT fk_deliveries_subscription
        FOREIGN KEY (subscription_id) REFERENCES subscriptions (id) ON DELETE CASCADE,
    CONSTRAINT uk_deliveries_event_outbox_subscription UNIQUE (event_outbox_id, subscription_id)
);

CREATE INDEX idx_deliveries_retry_queue
    ON deliveries (status, next_attempt_at);

CREATE INDEX idx_deliveries_event_outbox_id
    ON deliveries (event_outbox_id);

CREATE INDEX idx_deliveries_subscription_id
    ON deliveries (subscription_id);
