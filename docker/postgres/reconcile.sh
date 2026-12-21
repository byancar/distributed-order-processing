#!/bin/sh
set -eu

# Run against a quiescent local demonstration environment, after stopping traffic.
query() {
    psql -X -v ON_ERROR_STOP=1 -U postgres -d "$1" -At -c "$2"
}

work=$(mktemp -d)
trap 'rm -r "$work"' EXIT
attempt=0
while :; do
    unfinished=$(query orders "SELECT count(*) FROM orders WHERE status NOT IN ('DISPATCHED','REJECTED','CANCELLED')")
    pending=0
    for database in orders inventory shipping; do
        count=$(query "$database" "SELECT count(*) FROM outbox WHERE published_at IS NULL")
        pending=$((pending + count))
    done
    held=$(query inventory "SELECT count(*) FROM reservations WHERE status = 'HELD'")
    if [ "$unfinished" -eq 0 ] && [ "$pending" -eq 0 ] && [ "$held" -eq 0 ]; then
        break
    fi
    attempt=$((attempt + 1))
    if [ "$attempt" -ge 60 ]; then
        echo "Unfinished orders=$unfinished unpublished messages=$pending held reservations=$held" >&2
        exit 1
    fi
    sleep 1
done

query orders "SELECT id::text || '|' || CASE status WHEN 'DISPATCHED' THEN 'CONSUMED' WHEN 'CANCELLED' THEN 'RELEASED' ELSE 'REJECTED' END FROM orders ORDER BY id" > "$work/expected-inventory"
query inventory "SELECT order_id::text || '|' || status FROM reservations ORDER BY order_id" > "$work/actual-inventory"
diff -u "$work/expected-inventory" "$work/actual-inventory"

query orders "SELECT id::text || '|' || CASE status WHEN 'DISPATCHED' THEN 'DISPATCHED' ELSE 'REJECTED' END FROM orders WHERE status IN ('DISPATCHED','CANCELLED') ORDER BY id" > "$work/expected-shipping"
query shipping "SELECT order_id::text || '|' || status FROM shipments ORDER BY order_id" > "$work/actual-shipping"
query carrier "SELECT reference::text || '|' || status FROM carrier_shipments ORDER BY reference" > "$work/actual-carrier"
diff -u "$work/expected-shipping" "$work/actual-shipping"
diff -u "$work/expected-shipping" "$work/actual-carrier"

violations=$(query inventory "
    WITH initial(sku, quantity) AS (VALUES ('BOX', 1000000), ('PALLET', 1000000), ('LAST_UNIT', 1)),
    allocated AS (
        SELECT item->>'sku' AS sku, sum((item->>'quantity')::bigint) AS quantity
        FROM reservations, jsonb_array_elements(items::jsonb) item
        WHERE status IN ('HELD', 'CONSUMED') GROUP BY item->>'sku'
    )
    SELECT count(*) FROM initial
    FULL JOIN stock USING (sku) FULL JOIN allocated USING (sku)
    WHERE initial.quantity IS NULL OR stock.available IS NULL
       OR stock.available < 0 OR stock.available + coalesce(allocated.quantity, 0) <> initial.quantity
")
if [ "$violations" -ne 0 ]; then
    echo "Inventory conservation failed for $violations SKUs" >&2
    exit 1
fi
echo "Reconciled $(query orders 'SELECT count(*) FROM orders') orders; stock conserved."
