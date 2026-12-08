import http from 'k6/http';
import { check } from 'k6';
import { baseUrl, envInt, envString, summaryTrendStats } from '../lib/config.js';
import { persistSummary } from '../lib/summary.js';

const vus = envInt('VUS', 2);
const duration = envString('DURATION', '15s');

export const options = {
  vus,
  duration,
  summaryTrendStats,
  thresholds: {
    http_req_failed: ['rate<0.01'],
    checks: ['rate>0.99'],
    'http_req_duration{endpoint:health}': ['avg<250', 'p(50)<200', 'p(95)<400', 'p(99)<800'],
  },
};

export default function () {
  const response = http.get(`${baseUrl()}/api/v1/health`, {
    tags: { endpoint: 'health', phase: 'measure' },
  });
  check(response, {
    'status is 200': (result) => result.status === 200,
    'body is UP': (result) => result.json('status') === 'UP',
  });
}

export function handleSummary(data) {
  return persistSummary('health', data);
}
