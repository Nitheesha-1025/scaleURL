import exec from 'k6/execution';
import { envInt, envString, requireShortCodes, summaryTrendStats } from '../lib/config.js';
import { persistSummary } from '../lib/summary.js';
import { requestRedirect } from '../lib/redirect.js';

const codes = requireShortCodes();
const requested = envInt('ITERATIONS', codes.length);
const allowRepeat = envString('ALLOW_REPEAT', '') === '1';
const iterations = allowRepeat ? requested : Math.min(requested, codes.length);
const vus = Math.max(1, Math.min(envInt('VUS', 1), iterations));

export const options = {
  scenarios: {
    cacheMisses: {
      executor: 'shared-iterations',
      vus,
      iterations,
      maxDuration: envString('DURATION', '30s'),
    },
  },
  summaryTrendStats,
  thresholds: {
    'http_req_failed{phase:measure}': ['rate<0.01'],
    checks: ['rate>0.99'],
    'http_req_duration{endpoint:redirect,phase:measure}': ['avg<300', 'p(50)<250', 'p(95)<500', 'p(99)<1000'],
  },
};

export function setup() {
  return { codes };
}

export default function (data) {
  const index = exec.scenario.iterationInTest % data.codes.length;
  requestRedirect(data.codes[index], 'measure');
}

export function handleSummary(data) {
  return persistSummary('redirect-miss', data);
}
