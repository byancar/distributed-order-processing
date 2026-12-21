CREATE TABLE shipments (
    order_id UUID PRIMARY KEY,
    destination TEXT NOT NULL,
    reservation_id UUID NOT NULL,
    request_id UUID NOT NULL,
    trace_context TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'MANUAL_REVIEW', 'DISPATCHED', 'REJECTED')),
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt TIMESTAMPTZ NOT NULL DEFAULT now(),
    lease_token UUID,
    lease_until TIMESTAMPTZ
);
CREATE INDEX shipments_pending ON shipments(next_attempt) WHERE status IN ('PENDING', 'MANUAL_REVIEW');
