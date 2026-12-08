function numberValue(data, metric, stat) {
  const value = data.metrics?.[metric]?.values?.[stat];
  return typeof value === 'number' ? value : null;
}

export function persistSummary(scenario, data) {
  const total = numberValue(data, 'http_reqs', 'count') ?? 0;
  const errorRate = numberValue(data, 'http_req_failed', 'rate');
  const failed = errorRate === null ? null : Math.round(total * errorRate);
  const summary = {
    scenario,
    finishedAt: new Date().toISOString(),
    virtualUsers: numberValue(data, 'vus_max', 'max') ?? numberValue(data, 'vus', 'value'),
    durationMillis: data.state?.testRunDurationMs ?? null,
    totalRequests: total,
    requestsPerSecond: numberValue(data, 'http_reqs', 'rate'),
    averageLatencyMillis: numberValue(data, 'http_req_duration', 'avg'),
    p95LatencyMillis: numberValue(data, 'http_req_duration', 'p(95)'),
    p99LatencyMillis: numberValue(data, 'http_req_duration', 'p(99)'),
    errorRate,
    successfulRequests: failed === null ? null : total - failed,
    failedRequests: failed,
  };
  const directory = __ENV.RESULTS_DIR && __ENV.RESULTS_DIR !== '' ? __ENV.RESULTS_DIR : 'results';
  const file = `${directory}/${scenario}-${Date.now()}.json`;
  const text = [
    `scenario=${scenario}`,
    `virtualUsers=${summary.virtualUsers}`,
    `durationMillis=${summary.durationMillis}`,
    `totalRequests=${total}`,
    `requestsPerSecond=${summary.requestsPerSecond}`,
    `averageLatencyMillis=${summary.averageLatencyMillis}`,
    `p95LatencyMillis=${summary.p95LatencyMillis}`,
    `p99LatencyMillis=${summary.p99LatencyMillis}`,
    `errorRate=${errorRate}`,
    `successfulRequests=${summary.successfulRequests}`,
    `failedRequests=${failed}`,
    `saved=${file}`,
  ].join('\n');
  return {
    stdout: `${text}\n`,
    [file]: `${JSON.stringify(summary, null, 2)}\n`,
  };
}
