import http from 'k6/http';
import { check } from 'k6';
import { baseUrl, summaryTrendStats } from '../lib/config.js';
import { persistSummary } from '../lib/summary.js';

export const options = {
  vus: 1,
  duration: '5s',
  summaryTrendStats,
  thresholds: {
    http_req_failed: ['rate<0.01'],
    checks: ['rate>0.99'],
    http_req_duration: ['avg<500', 'p(50)<400', 'p(95)<800', 'p(99)<1500'],
  },
};

export default function () {
  const response = http.get(`${baseUrl()}/api/v1/health`, {
    tags: { endpoint: 'health', phase: 'smoke' },
  });
  check(response, {
    'status is 200': (result) => result.status === 200,
    'body is UP': (result) => result.json('status') === 'UP',
  });
}

export function handleSummary(data) {
  return persistSummary('smoke', data);
}
