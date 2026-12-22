import http from 'k6/http';
import { check, fail } from 'k6';
import { orders, inventory, carrier, key, submit, awaitOrder, poll, authHeaders } from './common.js';

export const options = {
    scenarios: { smoke: { executor: 'shared-iterations', vus: 1, iterations: 1, maxDuration: '3m' } },
    thresholds: { checks: ['rate==1'], http_req_failed: ['rate==0'], iterations: ['count==1'] },
};

function expect(value, name, predicate) {
    if (!check(value, { [name]: predicate })) {
        fail(name);
    }
}

function create(sku, destination, status) {
    const token = key();
    const response = submit(token, sku, destination);
    expect(response, 'accepted', r => r.status === 202);
    const id = response.json('orderId');
    const duplicate = submit(token, sku, destination);
    expect(duplicate, 'idempotent response', r => r.status === 202 && r.json('orderId') === id);
    const view = awaitOrder(id, status, 60);
    expect(view, `reached ${status}`, v => v !== null);
    return id;
}

export default function () {
    for (const url of [orders, inventory, carrier, 'http://shipping:8080']) {
        expect(http.get(`${url}/actuator/health/readiness`), 'ready', r => r.status === 200);
    }
    const unknown = '00000000-0000-0000-0000-000000000000';
    const protectedUrls = [orders + '/orders/' + unknown, inventory + '/inventory',
        carrier + '/shipments/' + unknown];
    for (const url of protectedUrls) {
        expect(http.get(url, { responseCallback: http.expectedStatuses(401) }),
            'requires bearer token', r => r.status === 401);
        expect(http.get(url, {
            headers: { Authorization: 'Bearer invalid-token' },
            responseCallback: http.expectedStatuses(401),
        }), 'rejects invalid bearer token', r => r.status === 401);
    }
    for (const [url, path] of [[orders, '/orders'], [inventory, '/inventory'],
        [carrier, '/shipments/{reference}']]) {
        expect(http.get(url + '/v3/api-docs'), 'OpenAPI documents JWT-secured routes',
            r => r.status === 200 && r.json().paths[path]
                && r.json().components.securitySchemes.bearerAuth.scheme === 'bearer'
                && r.json().security.some(requirement => 'bearerAuth' in requirement));
        expect(http.get(url + '/swagger-ui.html'), 'Swagger UI is available', r => r.status === 200);
    }
    expect(http.post(orders + '/orders', JSON.stringify({ items: [{ sku: 'BOX', quantity: 1 }], destination: 'DEPOT-4' }), {
        headers: { 'Content-Type': 'application/json', 'Idempotency-Key': key() },
        responseCallback: http.expectedStatuses(401),
    }), 'rejects unauthenticated write', r => r.status === 401);

    const dispatched = create('BOX', 'DEPOT-4', 'DISPATCHED');
    const reservation = poll(`${inventory}/inventory/reservations/${dispatched}`,
        body => body.status === 'CONSUMED', 30, [200, 404]);
    expect(reservation, 'reservation consumed', v => v !== null);
    expect(http.get(`${carrier}/shipments/${dispatched}`, { headers: authHeaders() }), 'carrier reference persisted',
        r => r.status === 200 && r.json('reference') === dispatched);
    create('NON_EXISTENT_SKU', 'DEPOT-4', 'REJECTED');
    const cancelled = create('BOX', 'REFUSE', 'CANCELLED');
    expect(poll(`${inventory}/inventory/reservations/${cancelled}`,
        body => body.status === 'RELEASED', 30, [200, 404]), 'compensation released stock', r => r !== null);
    const reconciled = create('BOX', 'LOST_RESPONSE', 'DISPATCHED');
    expect(http.get(`${carrier}/shipments/${reconciled}`, { headers: authHeaders() }), 'reconciled the stable reference',
        r => r.status === 200 && r.json('reference') === reconciled);
    const token = key();
    expect(submit(token), 'first idempotency request', r => r.status === 202);
    const conflict = http.post(`${orders}/orders`, JSON.stringify({
        items: [{ sku: 'BOX', quantity: 2 }], destination: 'DEPOT-4',
    }), {
        headers: authHeaders({ 'Content-Type': 'application/json', 'Idempotency-Key': token }),
        responseCallback: http.expectedStatuses(409),
    });
    expect(conflict, 'changed request rejected', r => r.status === 409);
}
