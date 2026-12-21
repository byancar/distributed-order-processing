import { dispatch } from './common.js';

const profile = __ENV.PROFILE || 'normal';
const workloads = {
    quick: { executor: 'constant-vus', vus: 5, duration: '30s' },
    baseline: { executor: 'constant-vus', vus: 10, duration: '5m' },
    normal: { executor: 'constant-vus', vus: 50, duration: '10m' },
    high: { executor: 'constant-vus', vus: 100, duration: '10m' },
    stress: { executor: 'ramping-vus', startVUs: 200,
        stages: [{ target: 500, duration: '5m' }, { target: 500, duration: '10m' }] },
    spike: { executor: 'ramping-vus', startVUs: 10,
        stages: [{ target: 10, duration: '1m' }, { target: 500, duration: '15s' },
            { target: 500, duration: '2m30s' }, { target: 10, duration: '15s' },
            { target: 10, duration: '1m' }] },
    soak: { executor: 'constant-vus', vus: 50, duration: '60m' },
};
if (!workloads[profile]) {
    throw new Error(`Unknown profile ${profile}`);
}
const thresholds = {
    order_failures: ['rate==0'],
    checks: ['rate==1'],
};
if (profile === 'normal') {
    thresholds.http_req_failed = ['rate<0.01'];
    thresholds['http_req_duration{name:create_order}'] = ['p(95)<500'];
    thresholds['http_req_duration{name:poll_status}'] = ['p(95)<200'];
    thresholds.order_end_to_end = ['p(95)<5000'];
}

export const options = {
    scenarios: { traffic: { ...workloads[profile], gracefulStop: '50s' } },
    thresholds,
};

export default function () {
    dispatch();
}
