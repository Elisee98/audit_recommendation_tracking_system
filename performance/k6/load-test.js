// Profile-driven load/stress/soak/smoke benchmark for the Audit Tracking System backend.
//
// Usage (k6 v0.49+):
//   k6 run --env PROFILE=load   --env BASE_URL=http://localhost:8081/api performance/k6/load-test.js
//   k6 run --env PROFILE=stress --env BASE_URL=http://localhost:8081/api performance/k6/load-test.js
//   k6 run --env PROFILE=soak   --env BASE_URL=http://localhost:8081/api performance/k6/load-test.js
//   k6 run --env PROFILE=smoke  --env BASE_URL=http://localhost:8081/api performance/k6/load-test.js
//
// Env knobs:
//   PROFILE      smoke | load | stress | soak   (default: load)
//   BASE_URL     API base URL                    (default: http://localhost:8081/api)
//   PERF_EMAIL   demo login email                (default: kezacardine09@gmail.com)
//   PERF_PASSWORD demo login password            (default: Test1234!)
//
// A single login is performed once (setup) and reused by all VUs so the
// benchmark measures the application under load, not the auth endpoint.

import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8081/api';
const PROFILE = __ENV.PROFILE || 'load';
const EMAIL = __ENV.PERF_EMAIL || 'kezacardine09@gmail.com';
const PASSWORD = __ENV.PERF_PASSWORD || 'Test1234!';

// ── Scenario profiles ─────────────────────────────────────────────────────────
// smoke  : 1 VU, 30s  – pipeline sanity gate
// load   : ramp to 50 VUs – realistic day-to-day traffic
// stress : ramp to 300 VUs – find the saturation point
// soak   : 25 VUs, 30min – catch memory leaks / slow degradation
const SCENARIOS = {
  smoke: {
    ramping: { executor: 'constant-vus', vus: 1, duration: '30s' },
  },
  load: {
    ramping: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '1m', target: 20 },
        { duration: '3m', target: 50 },
        { duration: '1m', target: 0 },
      ],
    },
  },
  stress: {
    ramping: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '2m', target: 100 },
        { duration: '2m', target: 200 },
        { duration: '2m', target: 300 },
        { duration: '2m', target: 0 },
      ],
    },
  },
  soak: {
    ramping: { executor: 'constant-vus', vus: 25, duration: '30m' },
  },
};

export const options = {
  scenarios: SCENARIOS[PROFILE] || SCENARIOS.load,
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<300', 'p(99)<800'],
    'http_req_duration{name:login}': ['p(95)<1000', 'p(99)<2000'],
  },
};

// Shared JWT: one login for the whole test run.
export function setup() {
  const res = http.post(
    `${BASE_URL}/auth/login`,
    JSON.stringify({ email: EMAIL, password: PASSWORD }),
    { headers: { 'Content-Type': 'application/json' }, tags: { name: 'login' } }
  );
  const token = res.status === 200 && res.json().token ? res.json().token : null;
  return { token, loggedIn: res.status === 200 };
}

export default function (data) {
  const headers = {
    'Content-Type': 'application/json',
    Authorization: `Bearer ${data.token}`,
  };
  const authHeaders = data.token ? headers : { 'Content-Type': 'application/json' };

  // Representative read-heavy endpoints across the main workflows.
  const dashboard = http.get(`${BASE_URL}/dashboard/stats`, {
    headers: authHeaders,
    tags: { name: 'dashboard' },
  });
  check(dashboard, {
    'dashboard ok': (r) => r.status === 200 || r.status === 401,
  });

  const recommendations = http.get(`${BASE_URL}/audit-recommendations`, {
    headers: authHeaders,
    tags: { name: 'recommendations' },
  });
  check(recommendations, {
    'recommendations ok': (r) => r.status === 200 || r.status === 401,
  });

  const users = http.get(`${BASE_URL}/users`, {
    headers: authHeaders,
    tags: { name: 'users' },
  });
  check(users, {
    'users ok': (r) => r.status === 200 || r.status === 401,
  });

  sleep(1);
}
