CREATE TABLE stock (
    sku TEXT PRIMARY KEY,
    available BIGINT NOT NULL CHECK (available >= 0)
);
CREATE TABLE reservations (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL UNIQUE,
    status TEXT NOT NULL CHECK (status IN ('HELD', 'REJECTED', 'RELEASED', 'CONSUMED')),
    items TEXT NOT NULL
);
INSERT INTO stock(sku, available) VALUES ('BOX', 1000000), ('LAST_UNIT', 1), ('PALLET', 1000000);
