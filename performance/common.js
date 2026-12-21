import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend, Rate } from 'k6/metrics';

export const endToEnd = new Trend('order_end_to_end', true);
export const failures = new Rate('order_failures');
export const orders = __ENV.ORDERS_URL || 'http://orders:8080';
export const inventory = __ENV.INVENTORY_URL || 'http://inventory:8080';
export const carrier = __ENV.CARRIER_URL || 'http://carrier:8080';

export function key() {
    return `k6-${Date.now()}-${__VU}-${__ITER}-${Math.random()}`;
}

export function submit(id, sku = 'BOX', destination = 'DEPOT-4') {
    return http.post(`${orders}/orders`, JSON.stringify({
        items: [{ sku, quantity: 1 }], destination,
    }), {
        headers: { 'Content-Type': 'application/json', 'Idempotency-Key': id },
        tags: { name: 'create_order' },
        responseCallback: http.expectedStatuses(202),
    });
}

export function poll(url, predicate, seconds = 30, expected = [200], name = 'poll_status') {
    const deadline = Date.now() + seconds * 1000;
    while (Date.now() < deadline) {
        const response = http.get(url, {
            tags: { name },
            responseCallback: http.expectedStatuses(...expected),
        });
        if (response.status === 200 && predicate(response.json())) {
            return response.json();
        }
        sleep(0.25);
    }
    return null;
}

export function awaitOrder(id, expected, seconds = 30) {
    return poll(`${orders}/orders/${id}`, body => body.status === expected, seconds);
}

export function dispatch() {
    const start = Date.now();
    const response = submit(key());
    let success = check(response, { 'order accepted': r => r.status === 202 });
    if (success) {
        const id = response.json('orderId');
        const result = awaitOrder(id, 'DISPATCHED', 30);
        success = check(result, { 'order dispatched within deadline': r => r !== null && r.carrierReference === id });
        if (success) {
            endToEnd.add(Date.now() - start);
            const reservation = poll(`${inventory}/inventory/reservations/${id}`,
                r => r.status === 'CONSUMED', 15, [200, 404], 'reservation_status');
            const shipment = http.get(`${carrier}/shipments/${id}`, {tags: {name: 'carrier_lookup'}});
            success = check(reservation, { 'reservation consumed': r => r !== null })
                && check(shipment, { 'carrier confirmed reference': r => r.status === 200 && r.json('reference') === id });
        }
    }
    failures.add(!success);
}
