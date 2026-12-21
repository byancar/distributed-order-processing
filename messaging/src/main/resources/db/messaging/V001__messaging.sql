CREATE TABLE outbox (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    message_id UUID NOT NULL UNIQUE,
    order_id UUID NOT NULL,
    topic TEXT NOT NULL,
    body TEXT NOT NULL,
    trace_context TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ
);
CREATE INDEX outbox_pending ON outbox(id) WHERE published_at IS NULL;
CREATE INDEX outbox_pending_order ON outbox(order_id, id) WHERE published_at IS NULL;
CREATE TABLE processed_events (
    message_id UUID PRIMARY KEY,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
