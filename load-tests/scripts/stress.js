import { envInt, envString, requireShortCodes, summaryTrendStats } from '../lib/config.js';
import { persistSummary } from '../lib/summary.js';
import { requestRedirect, warmRedirectCache } from '../lib/redirect.js';

const codes = requireShortCodes();
const target = envInt('VUS', 20);

export const options = {
  scenarios: {
    stress: {
      executor: 'ramping-vus',
      startVUs: 1,
      stages: [
        { duration: envString('RAMP_UP', '15s'), target },
        { duration: envString('HOLD', '15s'), target },
        { duration: envString('RAMP_DOWN', '10s'), target: 0 },
      ],
      gracefulRampDown: '5s',
    },
  },
  summaryTrendStats,
  thresholds: {
    'http_req_failed{phase:measure}': [
      { threshold: 'rate<0.05', abortOnFail: true, delayAbortEval: '5s' },
    ],
    'http_req_duration{endpoint:redirect,phase:measure}': ['p(95)<1000', 'p(99)<2000'],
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
  return persistSummary('stress', data);
}
