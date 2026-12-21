CREATE TABLE carrier_shipments (
    reference UUID PRIMARY KEY,
    destination TEXT NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('DISPATCHED', 'REJECTED')),
    reason TEXT
);
