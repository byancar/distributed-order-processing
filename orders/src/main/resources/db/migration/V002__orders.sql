CREATE TABLE orders (
    id UUID PRIMARY KEY,
    idempotency_key TEXT NOT NULL UNIQUE,
    request_body TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('PENDING', 'SHIPMENT_PENDING', 'REJECTED',
        'COMPENSATING', 'CANCELLED', 'DISPATCHED', 'MANUAL_REVIEW')),
    version BIGINT NOT NULL CHECK (version > 0),
    reservation_id UUID,
    carrier_reference TEXT,
    reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX orders_status_age ON orders(status, updated_at);
