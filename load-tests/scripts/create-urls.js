import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import { baseUrl, envInt, envString, summaryTrendStats } from '../lib/config.js';
import { persistSummary } from '../lib/summary.js';

const maxCreates = envInt('MAX_CREATES', 10);
const vus = Math.max(1, Math.min(envInt('VUS', 1), maxCreates));
const duration = envString('DURATION', '30s');
const created = new Counter('urls_created');
const rateLimited = new Counter('urls_rate_limited');

http.setResponseCallback(http.expectedStatuses(201, 429));

export const options = {
  scenarios: {
    create: {
      executor: 'shared-iterations',
      vus,
      iterations: maxCreates,
      maxDuration: duration,
    },
  },
  summaryTrendStats,
  thresholds: {
    http_req_failed: ['rate<0.01'],
    urls_created: [`count<=${maxCreates}`],
  },
};

export default function () {
  const body = JSON.stringify({
    originalUrl: `https://example.com/load-test/${__VU}-${__ITER}-${Date.now()}`,
  });
  const response = http.post(`${baseUrl()}/api/v1/urls`, body, {
    headers: {
      'Content-Type': 'application/json',
      'User-Agent': 'k6-scaleurl',
    },
    tags: { endpoint: 'create', phase: 'measure' },
  });
  const wasCreated = check(response, {
    'status is 201': (result) => result.status === 201,
  });
  if (wasCreated) {
    created.add(1);
  }
  if (response.status === 429) {
    rateLimited.add(1);
    check(response, {
      'rate limit has retry-after': (result) => result.headers['Retry-After'] !== undefined
        || result.headers['retry-after'] !== undefined,
    });
  }
}

export function handleSummary(data) {
  return persistSummary('create-urls', data);
}
