# Load tests

These k6 scripts call a running ScaleURL API. They are not part of the Maven build and they do not change application code paths.

Install k6 from [grafana.com/docs/k6](https://grafana.com/docs/k6/latest/set-up/install-k6/), then run the commands below from this directory.

Every script reads the same environment variables.

| Variable | Default | Used by |
| --- | --- | --- |
| `BASE_URL` | `http://localhost:8080` | all |
| `VUS` | per script | concurrency |
| `DURATION` | per script | time budget |
| `RATE` | `10` | cache-hit arrivals per second |
| `MAX_VUS` | `20` | cache-hit VU ceiling |
| `MAX_CREATES` | `10` | hard cap on new URLs |
| `SHORT_CODES` | empty | redirect scripts; must already exist |
| `ITERATIONS` | one per code | cache-miss pass |
| `ALLOW_REPEAT` | unset | set to `1` only when a miss run may repeat codes |
| `RAMP_UP`, `HOLD`, `RAMP_DOWN` | per script | ramp and stress stages |

The printed k6 summary is the measurement. Each script also writes `results/<scenario>-<timestamp>.json`. The API reads that directory and the dashboard lists completed runs. It cannot start a test. A threshold breach means this run was slower or less reliable than the local guard in that script. Those guards are tripwires for a developer machine. They are not a production SLA.

## Test data

Redirect scripts only request codes you pass in `SHORT_CODES`. They do not create short codes.

```powershell
$env:SHORT_CODES = (.\print-short-codes.ps1) -join ','
```

`print-short-codes.ps1` reads `short_code` from PostgreSQL. It does not delete rows.

URL creation is capped by `MAX_CREATES` (default 10, the same as the default per-IP rate limit). Each created row uses `https://example.com/load-test/...`. A 429 is counted in `urls_rate_limited` and is an expected response once the rate limit is reached. Other 4xx and 5xx responses still fail `http_req_failed`. To measure creation above 10 requests, restart the API with a larger `SCALEURL_RATE_LIMIT_REQUESTS` for that process, set `MAX_CREATES` to the same budget, and delete the rows afterwards. Leave the normal rate limit in place for everyday runs.

Every successful redirect publishes one click. Redirect scripts send `User-Agent: k6-scaleurl`, so those clicks can be removed without touching other analytics rows. Ramp and stress warm the cache and then redirect, so their click volume is about the number of measured 302 responses.

Cleanup is intentional and is not run by the scripts:

```text
load-tests/cleanup.sql
```

`flush-redirect-cache.ps1` deletes only Redis keys `url:{code}` for `SHORT_CODES`. It does not flush Redis and it does not touch PostgreSQL or rate-limit keys.

## Experiments

Health baseline. No URLs and no clicks.

```powershell
k6 run scripts/health.js
k6 run -e VUS=5 -e DURATION=30s scripts/health.js
```

URL creation throughput. Stops after `MAX_CREATES`.

```powershell
k6 run -e MAX_CREATES=10 -e VUS=1 scripts/create-urls.js
```

Redirects after the cache is warm. Setup requests each code once, then the timed section runs at `RATE` per second.

```powershell
k6 run -e SHORT_CODES=$env:SHORT_CODES -e RATE=10 -e DURATION=15s -e VUS=5 scripts/redirect-hit.js
```

Redirects on a cold cache. Flush the listed keys, then start the script immediately. The default is one request per code, so each measured call is a miss. A later repeat of the same code is a hit. Set `ALLOW_REPEAT=1` only when you accept that mix.

```powershell
.\flush-redirect-cache.ps1
k6 run -e SHORT_CODES=$env:SHORT_CODES scripts/redirect-miss.js
```

Gradual concurrency against warm redirects.

```powershell
k6 run -e SHORT_CODES=$env:SHORT_CODES -e VUS=10 -e RAMP_UP=10s -e HOLD=10s -e RAMP_DOWN=5s scripts/ramp.js
```

Controlled stress against warm redirects. The run aborts if the measured failure rate stays at or above 5% for 5 seconds. Raise `VUS` only for a run you intend to clean up.

```powershell
k6 run -e SHORT_CODES=$env:SHORT_CODES -e VUS=20 scripts/stress.js
```

Small smoke test. One virtual user, five seconds, health only.

```powershell
k6 run scripts/smoke.js
```

## Cache hits against misses

Use the same `BASE_URL` and `SHORT_CODES` for both runs, and keep the API, PostgreSQL, and Redis otherwise idle.

1. Run `redirect-hit.js` and record `http_req_duration` average, p50, p95, and p99 for `phase=measure`.
2. Run `flush-redirect-cache.ps1`, then `redirect-miss.js`, and record the same statistics.
3. Compare those four numbers. The miss run also includes the PostgreSQL lookup and the cache write. The hit run reads Redis and does not query PostgreSQL.
4. Open the counters after each run:

```powershell
curl.exe http://localhost:8080/actuator/metrics/scaleurl.cache.lookups?tag=result:hit
curl.exe http://localhost:8080/actuator/metrics/scaleurl.cache.lookups?tag=result:miss
```

A hit experiment should move `result=hit`. A one-pass miss experiment should move `result=miss` by about the number of codes. `result=error` means Redis threw and the redirect used PostgreSQL.

The miss sample cannot be larger than the number of distinct codes unless `ALLOW_REPEAT=1`, because the first request stores the URL for the rest of the TTL.

## Reading a bottleneck

k6 reports the client-side view. The API adds server-side counters at `/actuator/metrics`. `/actuator/health` is a dependency check and is not the load-test target. Load tests call `GET /api/v1/health`. Actuator details stay hidden.

| What you see | Where to look next |
| --- | --- |
| Health and redirects are both slow | CPU, GC, or the machine running k6 and the API together. `http.server.requests` shows server time without the client. |
| Miss percentiles are far above hit percentiles | PostgreSQL lookup and cache fill. Confirm `scaleurl.cache.lookups` `result=miss` increased. |
| Hit and miss percentiles match | Cache is not the limiter on this machine. Compare `http.server.requests` for `GET /{shortCode}` with k6 time. A large gap is client or localhost overhead. |
| Create calls return 429 and `urls_rate_limited` rises | The per-IP rate limit, not database throughput. |
| `http_req_failed` rises on redirects | Codes that are not real 302s, or a database error. The body stays a generic API error. |
| `scaleurl.analytics.executor.queue.remaining` falls toward 0, or `scaleurl.analytics.events` `state=dropped` rises | The in-memory publish queue is full. Redirects still return 302. The worker or RabbitMQ is behind the API. |
| `state=publish_failed` rises | The API could not hand the event to RabbitMQ. |
| RabbitMQ queue `scaleurl.clicks` grows while the API stays fast | The worker is the consumer bottleneck, not the redirect path. |

Request counts and latency are `http.server.requests` (p50, p95, and p99 are on that timer). Cache results are `scaleurl.cache.lookups`. Publish activity is `scaleurl.analytics.events` and `scaleurl.analytics.executor.queue.size`.

## Local limits

k6, the API, PostgreSQL, Redis, and RabbitMQ share one computer, so the numbers include that contention. There is no separate network. Windows localhost may be IPv6 (`0:0:0:0:0:0:0:1`), and every create from this machine shares one rate-limit key. DevTools is on the API process. A short sample, especially a miss pass over a handful of codes, has a wide percentile. Record the k6 summary from the run you care about and compare later runs on the same machine. Do not treat a single local number as the capacity of a deployed service.
