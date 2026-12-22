import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend, Rate } from 'k6/metrics';
import crypto from 'k6/crypto';
import encoding from 'k6/encoding';

export const endToEnd = new Trend('order_end_to_end', true);
export const failures = new Rate('order_failures');
export const orders = __ENV.ORDERS_URL || 'http://orders:8080';
export const inventory = __ENV.INVENTORY_URL || 'http://inventory:8080';
export const carrier = __ENV.CARRIER_URL || 'http://carrier:8080';

const suppliedToken = __ENV.API_TOKEN;
const signingKey = suppliedToken ? null : open('/run/auth/jwt-secret').trim();
let token;
let tokenExpiry = 0;

export function authHeaders(headers = {}) {
    const now = Math.floor(Date.now() / 1000);
    if (!suppliedToken && (!token || tokenExpiry - now < 60)) {
        tokenExpiry = now + 3600;
        const header = encoding.b64encode(JSON.stringify({ alg: 'HS256', typ: 'JWT' }), 'rawurl');
        const claims = encoding.b64encode(JSON.stringify({
            iss: 'https://distributed-order-processing.local',
            sub: 'k6', aud: ['distributed-order-processing'], iat: now, exp: tokenExpiry,
        }), 'rawurl');
        const message = header + '.' + claims;
        token = message + '.' + crypto.hmac('sha256', signingKey, message, 'base64rawurl');
    }
    return { ...headers, Authorization: 'Bearer ' + (suppliedToken || token) };
}

export function key() {
    return `k6-${Date.now()}-${__VU}-${__ITER}-${Math.random()}`;
}

export function submit(id, sku = 'BOX', destination = 'DEPOT-4') {
    return http.post(`${orders}/orders`, JSON.stringify({
        items: [{ sku, quantity: 1 }], destination,
    }), {
        headers: authHeaders({ 'Content-Type': 'application/json', 'Idempotency-Key': id }),
        tags: { name: 'create_order' },
        responseCallback: http.expectedStatuses(202),
    });
}

export function poll(url, predicate, seconds = 30, expected = [200], name = 'poll_status') {
    const deadline = Date.now() + seconds * 1000;
    while (Date.now() < deadline) {
        const response = http.get(url, {
            headers: authHeaders(),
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
            const shipment = http.get(`${carrier}/shipments/${id}`, {headers: authHeaders(), tags: {name: 'carrier_lookup'}});
            success = check(reservation, { 'reservation consumed': r => r !== null })
                && check(shipment, { 'carrier confirmed reference': r => r.status === 200 && r.json('reference') === id });
        }
    }
    failures.add(!success);
}
