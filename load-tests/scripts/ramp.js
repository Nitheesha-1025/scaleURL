import { envInt, envString, requireShortCodes, summaryTrendStats } from '../lib/config.js';
import { persistSummary } from '../lib/summary.js';
import { requestRedirect, warmRedirectCache } from '../lib/redirect.js';

const codes = requireShortCodes();

export const options = {
  scenarios: {
    ramp: {
      executor: 'ramping-vus',
      startVUs: 1,
      stages: [
        { duration: envString('RAMP_UP', '10s'), target: envInt('VUS', 10) },
        { duration: envString('HOLD', '10s'), target: envInt('VUS', 10) },
        { duration: envString('RAMP_DOWN', '5s'), target: 0 },
      ],
      gracefulRampDown: '5s',
    },
  },
  summaryTrendStats,
  thresholds: {
    'http_req_failed{phase:measure}': ['rate<0.01'],
    'http_req_duration{endpoint:redirect,phase:measure}': ['p(95)<400', 'p(99)<800'],
  },
};

export function setup() {
  warmRedirectCache(codes);
  return { codes };
}

export default function (data) {
  const code = data.codes[(__ITER + __VU) % data.codes.length];
  requestRedirect(code, 'measure');
}

export function handleSummary(data) {
  return persistSummary('ramp', data);
}
