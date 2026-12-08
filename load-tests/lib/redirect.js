import http from 'k6/http';
import { check } from 'k6';
import { baseUrl } from './config.js';

export function redirectParams(phase) {
  return {
    redirects: 0,
    headers: {
      'User-Agent': 'k6-scaleurl',
      Referer: 'https://example.com/load-test',
    },
    tags: { phase, endpoint: 'redirect' },
  };
}

export function requestRedirect(code, phase) {
  const response = http.get(`${baseUrl()}/${code}`, redirectParams(phase));
  check(response, {
    'status is 302': (result) => result.status === 302,
    'location is present': (result) => {
      const location = result.headers.Location || result.headers.location;
      return typeof location === 'string' && location.indexOf('http') === 0;
    },
  }, { phase, endpoint: 'redirect' });
  return response;
}

export function warmRedirectCache(codes) {
  codes.forEach((code) => {
    const response = requestRedirect(code, 'warmup');
    if (response.status !== 302) {
      throw new Error(`Short code ${code} did not redirect (HTTP ${response.status}). Use a code that already exists.`);
    }
  });
}
