export function envString(name, fallback) {
  const raw = __ENV[name];
  return raw === undefined || raw === '' ? fallback : raw;
}

export function envInt(name, fallback) {
  const raw = __ENV[name];
  if (raw === undefined || raw === '') {
    return fallback;
  }
  const value = Number(raw);
  if (!Number.isInteger(value) || value < 0) {
    throw new Error(`${name} must be a non-negative integer`);
  }
  return value;
}

export function baseUrl() {
  return envString('BASE_URL', 'http://localhost:8080').replace(/\/$/, '');
}

export function shortCodes() {
  const codes = envString('SHORT_CODES', '')
    .split(',')
    .map((code) => code.trim())
    .filter((code) => code.length > 0);
  codes.forEach((code) => {
    if (!/^[0-9A-Za-z]{6}$/.test(code)) {
      throw new Error(`SHORT_CODES entry is not an existing 6-character code: ${code}`);
    }
  });
  return codes;
}

export function requireShortCodes() {
  const codes = shortCodes();
  if (codes.length === 0) {
    throw new Error('Set SHORT_CODES to comma-separated codes that already exist. Load tests do not invent short codes.');
  }
  return codes;
}

// Local regression guards for one developer machine. They are not a production SLA.
export const summaryTrendStats = ['avg', 'min', 'med', 'p(50)', 'p(90)', 'p(95)', 'p(99)', 'max', 'count'];
