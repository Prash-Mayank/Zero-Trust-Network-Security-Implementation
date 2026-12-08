import http from 'k6/http';
import { sleep } from 'k6';

const TARGET = __ENV.TARGET;
const TEST = __ENV.TEST || 'load';
const RUN = __ENV.RUN || '1';
const LOAD_SECONDS = 60;
const WARMUP_SECONDS = Number(__ENV.WARMUP_SECONDS || 30);
const WARMUP_PARALLEL = 20;
const KEYCLOAK = 'http://localhost:8081';
const BASES = {
  baseline: 'http://localhost:8090/api',
  zerotrust: 'http://localhost:8080/service-1/api',
};
const BASE = BASES[TARGET];

if (!BASE) {
  throw new Error('TARGET must be baseline or zerotrust');
}

const scenarios = TEST === 'latency'
  ? { latency: { executor: 'per-vu-iterations', vus: 1, iterations: 500, maxDuration: '3m' } }
  : { load: { executor: 'constant-vus', vus: 20, duration: `${LOAD_SECONDS}s` } };

export const options = {
  setupTimeout: '5m',
  scenarios,
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
  thresholds: {
    'http_req_duration{phase:measure}': ['max>=0'],
    'http_reqs{phase:measure}': ['count>=0'],
    'http_req_failed{phase:measure}': ['rate>=0'],
  },
};

function waitUntilServing(params) {
  for (let attempt = 1; attempt <= 30; attempt++) {
    const res = http.get(`${BASE}/records`, params);
    if (res.status === 200) {
      console.log(`target ready after ${attempt} attempt(s)`);
      return res;
    }
    console.log(`readiness attempt ${attempt} returned status ${res.status} after ${res.timings.duration.toFixed(0)} ms`);
    sleep(2);
  }
  throw new Error('target did not return 200 within 30 attempts');
}

function warmUp(params) {
  const requests = [];
  for (let i = 0; i < WARMUP_PARALLEL; i++) {
    requests.push(['GET', `${BASE}/records`, null, params]);
  }
  const end = Date.now() + WARMUP_SECONDS * 1000;
  let total = 0;
  let notOk = 0;
  let slowest = 0;
  while (Date.now() < end) {
    const responses = http.batch(requests);
    for (const res of responses) {
      total++;
      if (res.status === 429) {
        throw new Error('rate limiting is active; start the stack with docker-compose.loadtest.yml');
      }
      if (res.status !== 200) {
        notOk++;
      }
      if (res.timings.duration > slowest) {
        slowest = res.timings.duration;
      }
    }
  }
  console.log(`warm-up of ${WARMUP_SECONDS}s: ${total} requests, ${notOk} not 200, slowest ${slowest.toFixed(0)} ms`);
  if (notOk > total * 0.1) {
    throw new Error(`warm-up failed: ${notOk} of ${total} requests were not 200`);
  }
}

export function setup() {
  const login = http.post(`${KEYCLOAK}/realms/zerotrust/protocol/openid-connect/token`, {
    client_id: 'zt-client',
    grant_type: 'password',
    username: 'alice',
    password: __ENV.ALICE_PASSWORD || 'Alice@12345',
  });
  if (login.status !== 200) {
    throw new Error('token request failed with status ' + login.status);
  }
  const token = login.json('access_token');
  const headers = { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' };
  const params = { headers, timeout: '10s' };

  const list = waitUntilServing(params);
  const missing = 10 - list.json().length;
  for (let i = 0; i < missing; i++) {
    const created = http.post(`${BASE}/records`, JSON.stringify({ text: `load record ${i}` }), params);
    if (created.status !== 201) {
      throw new Error('creating a record failed with status ' + created.status + ' ' + (created.error || ''));
    }
  }

  warmUp(params);

  return { token };
}

export default function (data) {
  http.get(`${BASE}/records`, {
    headers: { Authorization: `Bearer ${data.token}` },
    tags: { phase: 'measure' },
  });
}

export function handleSummary(data) {
  const dur = data.metrics['http_req_duration{phase:measure}'].values;
  const reqs = data.metrics['http_reqs{phase:measure}'].values;
  const failed = data.metrics['http_req_failed{phase:measure}'].values;
  const row = {
    target: TARGET,
    test: TEST,
    run: Number(RUN),
    requests: reqs.count,
    rps: TEST === 'load' ? reqs.count / LOAD_SECONDS : null,
    avg_ms: dur.avg,
    p50_ms: dur.med,
    p90_ms: dur['p(90)'],
    p95_ms: dur['p(95)'],
    p99_ms: dur['p(99)'],
    max_ms: dur.max,
    failed_rate: failed.rate,
  };
  const line = `${TARGET} ${TEST} run ${RUN}: requests=${row.requests} avg=${row.avg_ms.toFixed(2)}ms p95=${row.p95_ms.toFixed(2)}ms failed=${(row.failed_rate * 100).toFixed(2)}%\n`;
  return {
    [`loadtests/results/${TARGET}-${TEST}-run${RUN}.json`]: JSON.stringify(row),
    stdout: line,
  };
}
