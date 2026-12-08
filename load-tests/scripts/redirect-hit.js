import { envInt, envString, requireShortCodes, summaryTrendStats } from '../lib/config.js';
import { persistSummary } from '../lib/summary.js';
import { requestRedirect, warmRedirectCache } from '../lib/redirect.js';

const codes = requireShortCodes();
const rate = envInt('RATE', 10);
const duration = envString('DURATION', '15s');
const preAllocatedVUs = envInt('VUS', 5);
const maxVUs = envInt('MAX_VUS', 20);

export const options = {
  scenarios: {
    cacheHits: {
      executor: 'constant-arrival-rate',
      rate,
      timeUnit: '1s',
      duration,
      preAllocatedVUs,
      maxVUs,
    },
  },
  summaryTrendStats,
  thresholds: {
    'http_req_failed{phase:measure}': ['rate<0.01'],
    'checks{phase:measure}': ['rate>0.99'],
    'http_req_duration{endpoint:redirect,phase:measure}': ['avg<300', 'p(50)<250', 'p(95)<500', 'p(99)<1000'],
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
  return persistSummary('redirect-hit', data);
}
