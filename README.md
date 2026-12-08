# scaleurl

Backend foundation for a scalable URL shortening and analytics platform.

This repository is a modular monolith. `POST /api/v1/urls` creates a short code and is rate limited per client IP. `GET /{shortCode}` redirects to the original URL and is not rate limited. Redirect lookups use Redis as a cache and PostgreSQL as the source of truth. A successful redirect publishes a click event to RabbitMQ. A second process in this same project, the analytics worker, stores those events in PostgreSQL. Authentication and a frontend are not part of this setup.

## Prerequisites

- JDK 21
- Maven 3.6.3 or later. This repo includes the Maven Wrapper, so a separate Maven install is optional.
- Docker Desktop with Docker Compose v2
- PostgreSQL 16, started from `docker-compose.yml`

The project compiles Java 21 bytecode. A newer JDK that can target release 21, such as JDK 24, can build and run it. Spring Boot 4.1.2 supports Java 17 through 27.

## Local PostgreSQL

Postgres runs in Docker. Spring Boot runs on the host. Credentials are not stored in the repository.

### Compose `.env` and the Spring Boot process

Docker Compose reads a file named `.env` in this directory when you run `docker compose`. It substitutes `${POSTGRES_DB}`, `${POSTGRES_USER}`, and `${POSTGRES_PASSWORD}` into `docker-compose.yml` and passes those values into the Postgres container. The Postgres image uses them on the first initialization of the data volume to create database `scaleurl` and role `scaleurl_user`.

`.\mvnw.cmd spring-boot:run` does not read that file. Spring Boot only sees environment variables of its own process. `application.properties` resolves `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD` from that process. Set them in the shell or in the IDE run configuration. Use the same database name, role, and password as `.env`, and use host port `5433`.

Changing `POSTGRES_PASSWORD` in `.env` after the volume has been initialized does not change the role password already stored in the volume.

### Start PostgreSQL

```powershell
Copy-Item .env.example .env
```

Edit `.env` and set `POSTGRES_PASSWORD` and `RABBITMQ_PASSWORD` to passwords you choose. Leave `POSTGRES_DB=scaleurl`, `POSTGRES_USER=scaleurl_user`, and `RABBITMQ_USERNAME=scaleurl`. `.env` is gitignored. `.env.example` contains placeholders only.

Local development publishes database and broker ports on `127.0.0.1` through the override file. The base Compose file does not publish those ports.

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d
```

The PostgreSQL host port is `5433`, mapped to `5432` in the container. That avoids the PostgreSQL 18 service already installed on this machine. Data is stored in the named volume `scaleurl_postgres_data`. Redis is a cache and has no volume. RabbitMQ message storage is the named volume `scaleurl_rabbitmq_data`.

### Stop PostgreSQL

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev.yml stop
```

`docker compose down` removes containers and keeps named volumes. Do not run `docker compose down -v`. The `-v` flag deletes the volumes and the data in them.

### Run Spring Boot

Hibernate is set to `ddl-auto=none`, so the app does not create tables.

| Variable | Required | Purpose |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | yes | `jdbc:postgresql://localhost:5433/scaleurl` |
| `SPRING_DATASOURCE_USERNAME` | yes | `scaleurl_user` |
| `SPRING_DATASOURCE_PASSWORD` | yes | Same value as `POSTGRES_PASSWORD` in your local `.env` |
| `SPRING_RABBITMQ_USERNAME` | when the broker is the Compose service | Same value as `RABBITMQ_USERNAME` in `.env` |
| `SPRING_RABBITMQ_PASSWORD` | when the broker is the Compose service | Same value as `RABBITMQ_PASSWORD` in `.env` |
| `SERVER_PORT` | no | HTTP port. Defaults to `8080` |

PowerShell:

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5433/scaleurl"
$env:SPRING_DATASOURCE_USERNAME = "scaleurl_user"
$env:SPRING_DATASOURCE_PASSWORD = "<the password from your local .env>"
.\mvnw.cmd spring-boot:run
```

bash:

```bash
export SPRING_DATASOURCE_URL="jdbc:postgresql://localhost:5433/scaleurl"
export SPRING_DATASOURCE_USERNAME="scaleurl_user"
export SPRING_DATASOURCE_PASSWORD="<the password from your local .env>"
mvn spring-boot:run
```

## Build and test

From the project root:

```bash
mvn verify
```

On Windows, without a global Maven install:

```powershell
.\mvnw.cmd verify
```

`verify` compiles the application and runs the unit tests. Those tests do not need PostgreSQL, Redis, or RabbitMQ.

## Run

With the environment variables set:

```bash
mvn spring-boot:run
```

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Packaged run:

```bash
mvn package
java -jar target/scaleurl-0.0.1-SNAPSHOT.jar
```

The packaged jar also needs the same environment variables. A host process uses `localhost` for Redis and RabbitMQ. Inside Compose those hostnames are `redis` and `rabbitmq`, and PostgreSQL is `postgres` on port `5432`.

## Container deployment

One image, `scaleurl:local`, runs both processes. The API is the default command. The worker container sets `SCALEURL_PROCESS=worker`, and the image entrypoint launches `com.scaleurl.analytics.worker.AnalyticsWorkerApplication` through Spring Boot's `loader.main`. The jar uses the ZIP layout so that override works. The worker main class still sets the `worker` profile and disables the web server.

Only the API runs Flyway. `application-worker.properties` sets `spring.flyway.enabled=false`, and the worker waits until the API health check passes, which is after migrations finish.

Containers talk over the Compose network: `postgres`, `redis`, and `rabbitmq`. They do not use `localhost` for those services. `SCALEURL_BASE_URL` is the URL written into `shortUrl` for clients. It defaults to `http://localhost:8080` when the API port is published on the host.

`docker-compose.yml` publishes only port `8080`. PostgreSQL, Redis, and RabbitMQ stay on the Compose network. `docker-compose.dev.yml` adds `127.0.0.1:5433`, `127.0.0.1:6379`, `127.0.0.1:5672`, and `127.0.0.1:15672` for development on this machine.

Build and start:

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build
```

A production-style start, without database or broker ports on the host:

```powershell
docker compose up -d --build
```

Startup is not the same thing as readiness. A container can be running while its health check is still failing. PostgreSQL, Redis, and RabbitMQ become healthy when their own process checks pass. The API becomes healthy when `GET /actuator/health` returns 200, which means the process is up, Flyway has finished, and the database, Redis, and RabbitMQ connections are usable. `GET /api/v1/health` remains the simple liveness response `{"status":"UP"}` and does not check those dependencies. The worker has no HTTP port. Its health check only confirms that process 1 was started as `AnalyticsWorkerApplication`. The log line `Started AnalyticsWorkerApplication` is the point at which the consumer is ready.

Logs:

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev.yml logs -f api worker
```

Stop without deleting data:

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev.yml stop
```

`docker compose down` removes containers and keeps `scaleurl_postgres_data` and `scaleurl_rabbitmq_data`. Do not run `docker compose down -v`.

The API and worker use `restart: unless-stopped` and a 30 second stop grace period. `server.shutdown=graceful` lets the API finish requests for up to 20 seconds. The worker uses the same lifecycle timeout so it can finish the message it is processing.

The RabbitMQ volume is mounted at `/var/lib/rabbitmq/mnesia` only. The image entrypoint starts as root, changes ownership of that directory to the `rabbitmq` user, and then drops privileges. The Erlang cookie stays in the container filesystem. On Docker Desktop, putting the cookie on a named volume has failed with a permission error. The broker hostname is `rabbitmq`, so the stored node name stays stable across container recreates.

Credentials come from `.env`. Copy `.env.example`, replace both passwords, and do not commit `.env`. Changing `POSTGRES_PASSWORD` or `RABBITMQ_PASSWORD` after the volume has been initialized does not change the password already stored in that volume. The management UI, when the dev override is in use, is `http://127.0.0.1:15672` with the RabbitMQ user from `.env`.

Deployment requirements beyond this machine: a Docker engine with Compose v2, the named volumes above, the same environment variables, and a published API port or a proxy in front of port 8080. This repository does not add Kubernetes or a cloud deploy pipeline. Put TLS and network policy in front of the API before exposing it. `/actuator/metrics` has no authentication.

## Create a short URL

`scaleurl.base-url` controls the prefix of `shortUrl`. It defaults to `http://localhost:8080` and can be overridden with `SCALEURL_BASE_URL`.

```http
POST /api/v1/urls
Content-Type: application/json

{"originalUrl":"https://example.com/page"}
```

```json
{"shortCode":"Ab3Xy9","shortUrl":"http://localhost:8080/Ab3Xy9"}
```

The response status is 201. Flyway creates the `urls` table. `short_code` is unique.

## Rate limiting

`POST /api/v1/urls` allows `scaleurl.rate-limit.requests` calls from one client address during `scaleurl.rate-limit.window`. The defaults are 10 requests and 60 seconds. Both can be overridden with `SCALEURL_RATE_LIMIT_REQUESTS` and `SCALEURL_RATE_LIMIT_WINDOW`. Redirects and the health check are not limited.

The counter is the Redis key `ratelimit:create:{clientIp}`. One Lua script increments it and, on the first hit, sets the key TTL to the window. The increment and the limit check are a single Redis operation, so concurrent requests share one count. When the key expires, the next request starts a new window. A request that passes the limit returns HTTP 429:

```json
{"status":429,"message":"Too many requests","fieldErrors":[]}
```

The `Retry-After` header is the remaining window in seconds. Requests that fail validation still consume a slot.

The client address is the TCP socket address. `X-Forwarded-For` is ignored unless that socket address is listed in `scaleurl.rate-limit.trusted-proxies`. The property is a comma-separated list of IP literals and is empty by default, so a caller cannot pick a different bucket by sending the header. `server.forward-headers-strategy=none` keeps Spring from applying the header on its own.

Behind a reverse proxy you trust, set `SCALEURL_RATE_LIMIT_TRUSTED_PROXIES` to that proxy's connecting address. ScaleURL then walks `X-Forwarded-For` from the right and uses the nearest address that is not itself a trusted proxy. That is the client address the proxy appended. Addresses the caller placed further left are not used. Host names are rejected. Put only proxies you operate in the list. Leaving it empty is the right setting when clients connect directly to this process.

If Redis cannot evaluate the script, `scaleurl.rate-limit.fail-open` chooses the outcome. The default is `true` (`SCALEURL_RATE_LIMIT_FAIL_OPEN`): creation is allowed, and the API logs `event=rate_limit_unavailable` with the exception class only. Set it to `false` to reject creation with HTTP 503 and `{"status":503,"message":"The request could not be completed","fieldErrors":[]}`. The response never includes a Redis host, port, password, or exception text. This switch does not apply to redirects. A Redis timeout or error while resolving a short code still falls back to PostgreSQL. Connect and command timeouts are both 500 milliseconds.

## Redirect

```http
GET /Ab3Xy9
```

An existing code responds with **302** and a `Location` header set to the original URL. A code that is missing or not six Base62 characters responds with **404**.

The redirect checks Redis key `url:{shortCode}` first. A miss loads the original URL from PostgreSQL and stores it with `scaleurl.cache.ttl`, which defaults to one hour (`SCALEURL_CACHE_TTL`). If Redis cannot be read or written, the redirect still uses PostgreSQL.

Local Spring Boot connects to `localhost:6379`. To run the application inside Compose, set `SPRING_DATA_REDIS_HOST=redis`. Start Redis with:

```powershell
docker compose up -d redis
```

## Click analytics

A successful redirect builds a `ClickEvent` (event id, short code, timestamp, user agent, referrer, and client address) and hands it to a background executor. The HTTP 302 does not wait for RabbitMQ. Unknown short codes are not published. If the executor or the broker rejects the event, the redirect still returns 302.

The executor has a core size of 2, a maximum of 8, and a queue capacity of 1000 (`scaleurl.analytics.publish.core-pool-size`, `max-pool-size`, and `queue-capacity`). The queue is bounded. A full pool rejects the task instead of holding it in an unbounded buffer. A rejection is logged as `event=click_publish_dropped` and a broker failure as `event=click_publish_failed`, with the event id, short code, and exception class. In-process counters (`queued`, `published`, `dropped`, `publishFailed`) increase with those outcomes and reset when the API process restarts. The log line does not include the exception message. Consumer acknowledgements, the retry limit, idempotent event ids, and dead-letter routing are unchanged.

API error bodies stay `status`, `message`, and `fieldErrors`. Database, Redis, and broker failures do not copy exception text into that body. `server.error.include-message`, `include-stacktrace`, `include-binding-errors`, and `include-exception` are off.

The API publishes to the durable direct exchange `scaleurl.clicks` with routing key `click.recorded`. That key is bound to the durable queue `scaleurl.clicks`. The value is the original URL's short code and the request metadata, not a second copy of the URL mapping. Messages are persistent. The queue dead-letters to the durable exchange `scaleurl.clicks.dlx` and queue `scaleurl.clicks.dlq` with routing key `click.dead`.

The worker is the consumer. It acknowledges a message after the event is inserted. A repeated delivery of the same event id is acknowledged and not inserted again (`click_events.event_id` is unique). Other persistence failures are retried up to `scaleurl.analytics.retry-max-attempts` (default 3) and then rejected without requeue, so RabbitMQ routes them to the dead-letter queue. Incomplete events are dead-lettered without those retries.

PostgreSQL remains the source of truth for both URL mappings and stored clicks. Flyway migration `V2__create_click_events_table.sql` adds `click_events` and does not change `urls`.

`GET /api/v1/urls/{shortCode}/analytics` reads `click_events` for an existing short code. `clickCount` is the all-time total. `days` defaults to 30 and must be from 1 to 90. Daily buckets use `Asia/Kolkata`. The response also includes the top 10 referrers, browser and device totals derived from the stored user agent, and the 20 most recent clicks. Blank referrers and user agents that do not match a known browser are `Unknown`. An existing URL with no clicks returns `clickCount` 0 and empty lists. An unknown short code returns 404. The body does not include client addresses.

This response was read from the local API for `UTFq55` on 31 October 2026. Another redirect changes the counts.

```json
{"shortCode":"UTFq55","clickCount":2,"dayRange":30,"timeZone":"Asia/Kolkata","clicksByDay":[{"day":"2026-10-30","clicks":2}],"topReferrers":[{"name":"Unknown","count":2}],"browsers":[{"name":"Chrome","count":1},{"name":"Unknown","count":1}],"devices":[{"name":"Desktop","count":2}],"recentClicks":[{"occurredAt":"2026-10-30T18:18:32.831418Z","referrer":"Unknown","browser":"Unknown","device":"Desktop"},{"occurredAt":"2026-10-30T18:18:26.970388Z","referrer":"Unknown","browser":"Chrome","device":"Desktop"}]}
```

Flyway `V3__index_click_events_by_short_code.sql` adds an index on `(short_code, occurred_at)` so those lookups do not scan the whole table. It does not change existing rows.

Host processes use `localhost:5672` and the same `SPRING_RABBITMQ_USERNAME` and `SPRING_RABBITMQ_PASSWORD` as `.env`. The broker does not accept the default `guest` account from outside its container. Inside Compose, set `SPRING_RABBITMQ_HOST=rabbitmq`. Start the broker with:

```powershell
docker compose up -d rabbitmq
```

The management UI is `http://localhost:15672`. Start the API with `.\mvnw.cmd spring-boot:run`, then start the worker in another shell with the same datasource variables:

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.main-class=com.scaleurl.analytics.worker.AnalyticsWorkerApplication" "-Dspring-boot.run.jvmArguments=-Dspring.devtools.restart.enabled=false"
```

The worker does not open an HTTP port. `docker compose down -v` is still off limits: it would delete the PostgreSQL volume.

## Health check

```http
GET /api/v1/health
```

```json
{"status":"UP"}
```

Example:

```bash
curl http://localhost:8080/api/v1/health
```

## Layout

```text
docker-compose.yml
.env.example
pom.xml
mvnw
mvnw.cmd
.mvn/wrapper/maven-wrapper.properties
src/main/java/com/scaleurl/ScaleurlApplication.java
src/main/java/com/scaleurl/health/HealthController.java
src/main/java/com/scaleurl/health/HealthResponse.java
src/main/resources/application.properties
src/test/java/com/scaleurl/health/HealthControllerTest.java
```

`docker-compose.yml` starts PostgreSQL 16, Redis 7, RabbitMQ 4, the API, and the analytics worker. PostgreSQL data stays in the named volume `scaleurl_postgres_data`. RabbitMQ messages stay in `scaleurl_rabbitmq_data`. Redis is a cache and has no named volume. `docker-compose.dev.yml` publishes the database and broker on localhost for development.

`.env.example` lists the Compose variables. Copy it to `.env`, which is gitignored, and set the password there.

`pom.xml` declares the Maven build, Spring Boot 4.1.2, Java 21, and the dependencies for web, JPA, Redis, RabbitMQ, validation, Actuator, the PostgreSQL driver, Flyway, DevTools, and MVC tests. The packaged jar's main class remains `com.scaleurl.ScaleurlApplication`.

`mvnw`, `mvnw.cmd`, and `.mvn/wrapper/maven-wrapper.properties` are the Maven Wrapper. They download Maven 3.9.16 on first use so the build does not depend on a preinstalled `mvn`.

`ScaleurlApplication` is the process entry point.

`HealthController` serves `GET /api/v1/health`.

`HealthResponse` is the JSON body for that endpoint.

`application.properties` sets the application name, port, and JPA defaults, and binds the datasource to environment variables.

`HealthControllerTest` checks that the health endpoint returns HTTP 200 and `{"status":"UP"}`.

## Dashboard

The React app reads three read-only API routes. None of them starts a load test or returns credentials.

`GET /api/v1/observability/performance` is live for the current API process:

| Field | Meaning |
| --- | --- |
| `requestCount` | HTTP requests recorded by this process |
| `requestsPerSecond` | `requestCount` divided by process uptime. The basis is `since_process_start` |
| `averageResponseMillis`, `p95Millis`, `p99Millis` | Latency of those requests. Unavailable until at least one request is recorded |
| `errorRate` | Share of responses with status 500 or higher. Unavailable when no requests have been recorded. HTTP 4xx counts are listed separately and are not part of this rate |
| `statusCounts` | Response counts by status code |

`GET /api/v1/observability/infrastructure` mixes live gauges and explicit gaps:

| Field | Meaning |
| --- | --- |
| Cache hits, misses, errors, hit ratio | In-process redirect cache counters. The ratio is unavailable when there have been no lookups. Zero hits after real lookups is a real zero |
| `redisUsedBytes` | Redis `INFO memory` `used_memory`. Unavailable when Redis does not answer |
| `messagesPublished` | Click events this API process handed to RabbitMQ since it started |
| `messagesConsumed` | Unavailable. The worker does not publish a consumed counter |
| Click and dead-letter queue depth and consumer count | Current RabbitMQ queue properties. A missing queue is unavailable, not zero |
| Pool active, idle, waiting | HikariCP connections. Zero idle connections is a real zero |
| Database name and version | `current_database()` and `server_version`. The password and JDBC URL are not returned |
| Query timing | Unavailable. Statement timing is not collected |
| `eventsProcessed` | `COUNT(*)` of `click_events`. That is the durable stored result, not a worker loop counter |
| Processing failures | Unavailable as a lifetime total. Dead-letter depth is the current unread failed messages |
| Processing latency | Unavailable. The worker does not time each insert |

`GET /api/v1/observability/experiments` lists JSON summaries written by k6. An empty directory returns an empty list and a note. It does not invent runs.

`/actuator/health` stays the readiness check and does not show connection details. `/actuator/metrics` remains available for local debugging. The dashboard does not use it.

## Load testing

k6 scripts live in `load-tests/` and stay outside the Spring Boot process. Run them yourself from that directory. The API never starts them.

| Script | What it measures |
| --- | --- |
| `scripts/health.js`, `scripts/smoke.js` | Baseline health traffic |
| `scripts/ramp.js` | Increasing virtual users, a hold, then a ramp back to zero |
| `scripts/redirect-hit.js` | Concurrent redirects after the cache is warm |
| `scripts/redirect-miss.js` | Redirects on a cold cache |
| `scripts/stress.js` | Higher concurrency that aborts if the measured failure rate stays high |
| `scripts/create-urls.js` | Bounded URL creation |

Each script writes `load-tests/results/<scenario>-<timestamp>.json` with virtual users, duration, request count, requests per second, average, p95, p99, error rate, and successful and failed requests. Inside Compose the API reads that directory at `/experiments`. The Load Testing page shows those files. See `load-tests/README.md` for environment variables, thresholds, and cleanup. Those thresholds are tripwires for this machine. They are not a production SLA.

Historical experiment files survive an API restart. Performance and infrastructure numbers do not: they describe the current process and the current broker queues. Cache hit and miss counters also reset when the API process restarts.

## Architecture

The deployment is one API process and one worker process. They share PostgreSQL, Redis, and RabbitMQ. `POST /api/v1/urls` writes `urls`. `GET /{shortCode}` reads Redis key `url:{shortCode}`, loads PostgreSQL on a miss, returns 302, and publishes one `ClickEvent` without waiting for the broker. The worker inserts `click_events` and dead-letters messages it cannot store. Analytics and the dashboard read stored rows and meters from the API process. They do not publish events, and the dashboard cannot start a load test.

Spring Boot 4 does not auto-configure `RabbitAdmin`. The API defines one so the existing exchanges and queues are declared and so queue depth can be read. The management UI stays on the dev Compose override.

## Known limitations

- Browser and device are classified in the API from the stored user agent. Edge is matched before Chrome. Opera, Chrome, Firefox, and Safari are recognized. Other agents, including `curl` and the k6 agent `k6-scaleurl`, are browser `Unknown`. A blank user agent is `Unknown` for both. iPad is Tablet. An Android tablet is Mobile unless the agent contains `tablet`.
- Requests per second are the process request count divided by uptime. They are not a one-second sample. Latency and the 5xx error rate stay unavailable until this process has recorded a request. Micrometer percentiles can report the same p95 and p99 when the slow requests are few.
- Messages consumed, lifetime processing failures, per-event processing latency, and PostgreSQL statement timing are unavailable. Stored `click_events` rows and the current dead-letter depth are the measurements that exist. A cache hit ratio is unavailable until this process records a lookup. Zero after real lookups is a real zero.
- No load-test result is committed. The experiments page stays empty until you run k6 from `load-tests/`.
- `/actuator/health` and `/actuator/metrics` stay available for local checks. Environment, beans, and heap dump endpoints are not exposed. The dashboard does not call Actuator.

## Stack

- Java 21
- Spring Boot 4.1.2
- Spring Web MVC (`spring-boot-starter-webmvc`, the current Spring Web starter)
- Spring Data JPA
- Spring Data Redis
- Spring AMQP
- Flyway
- PostgreSQL driver
- Jakarta Bean Validation
- Spring Boot DevTools
- Spring Boot Actuator
- Maven
- k6 (load tests only; install it separately)
