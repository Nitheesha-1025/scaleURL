import { useEffect, useState } from 'react'
import {
  fetchExperiments,
  fetchInfrastructure,
  fetchPerformance,
  type ExperimentSummary,
  type InfrastructureSnapshot,
  type PerformanceSnapshot,
} from '../api.ts'
import { formatMillis, formatNumber, formatRate, reading } from './format.tsx'

export function PerformanceSection() {
  const state = useLoad(fetchPerformance)
  return (
    <section>
      <p className="lead">Measurements since this API process started. Throughput is total requests divided by uptime, not a one-second sample.</p>
      <Refresh onClick={state.reload} />
      {state.loading ? <p className="note">Loading</p> : null}
      {state.error ? <p className="error" role="alert">{state.error}</p> : null}
      {state.data ? <PerformanceBody data={state.data} /> : null}
    </section>
  )
}

function PerformanceBody({ data }: { data: PerformanceSnapshot }) {
  return (
    <div className="table-wrap">
      <table>
        <tbody>
          <Row label="Request count" value={String(data.requestCount)} />
          <Row label="Requests/second" value={reading(data.requestsPerSecond, formatNumber)} />
          <Row label="Throughput basis" value={data.throughputBasis} />
          <Row label="Uptime" value={`${data.uptimeSeconds} s`} />
          <Row label="Average response" value={reading(data.averageResponseMillis, formatMillis)} />
          <Row label="p95" value={reading(data.p95Millis, formatMillis)} />
          <Row label="p99" value={reading(data.p99Millis, formatMillis)} />
          <Row label="Error rate (HTTP 5xx)" value={reading(data.errorRate, formatRate)} />
        </tbody>
      </table>
      <h2>Status codes</h2>
      {data.statusCounts.length === 0 ? <p className="note">No requests have been recorded.</p> : (
        <table>
          <thead>
            <tr><th scope="col">Status</th><th scope="col">Count</th></tr>
          </thead>
          <tbody>
            {data.statusCounts.map((status) => (
              <tr key={status.status}><td>{status.status}</td><td>{status.count}</td></tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}

export function InfrastructureSection() {
  const state = useLoad(fetchInfrastructure)
  return (
    <section>
      <p className="lead">Live readings from this API process, Redis, RabbitMQ, and PostgreSQL. Unavailable is not the same as zero.</p>
      <Refresh onClick={state.reload} />
      {state.loading ? <p className="note">Loading</p> : null}
      {state.error ? <p className="error" role="alert">{state.error}</p> : null}
      {state.data ? <InfrastructureBody data={state.data} /> : null}
    </section>
  )
}

function InfrastructureBody({ data }: { data: InfrastructureSnapshot }) {
  return (
    <div className="table-wrap">
      <h2>Redis</h2>
      <table>
        <tbody>
          <Row label="Cache hits" value={String(data.cacheHits)} />
          <Row label="Cache misses" value={String(data.cacheMisses)} />
          <Row label="Cache errors" value={String(data.cacheErrors)} />
          <Row label="Hit ratio" value={reading(data.cacheHitRatio, formatRate)} />
          <Row label="Used memory" value={reading(data.redisUsedBytes, (value) => `${formatNumber(value)} bytes`)} />
        </tbody>
      </table>
      <h2>RabbitMQ</h2>
      <table>
        <tbody>
          <Row label="Published" value={reading(data.messagesPublished, formatNumber)} />
          <Row label="Published basis" value={data.publishedBasis} />
          <Row label="Consumed" value={reading(data.messagesConsumed, formatNumber)} />
          <Row label="Click queue depth" value={reading(data.clickQueue.messageCount, formatNumber)} />
          <Row label="Click consumers" value={reading(data.clickQueue.consumerCount, formatNumber)} />
          <Row label="Dead-letter depth" value={reading(data.deadLetterQueue.messageCount, formatNumber)} />
          <Row label="Dead-letter consumers" value={reading(data.deadLetterQueue.consumerCount, formatNumber)} />
        </tbody>
      </table>
      <h2>PostgreSQL</h2>
      <table>
        <tbody>
          <Row label="Pool active" value={reading(data.poolActive, formatNumber)} />
          <Row label="Pool idle" value={reading(data.poolIdle, formatNumber)} />
          <Row label="Pool waiting" value={reading(data.poolWaiting, formatNumber)} />
          <Row label="Database" value={data.databaseAvailable ? (data.databaseName ?? '—') : (data.databaseDetail ?? 'Unavailable')} />
          <Row label="Version" value={data.databaseAvailable ? (data.databaseVersion ?? '—') : 'Unavailable'} />
          <Row label="Query timing" value="Unavailable. Statement timing is not collected." />
        </tbody>
      </table>
      <h2>Worker</h2>
      <table>
        <tbody>
          <Row label="Stored events" value={reading(data.eventsProcessed, formatNumber)} />
          <Row label="Stored events basis" value={data.eventsProcessedBasis} />
          <Row label="Processing failures" value={reading(data.processingFailures, formatNumber)} />
          <Row label="Processing latency" value={reading(data.processingLatencyMillis, formatMillis)} />
        </tbody>
      </table>
    </div>
  )
}

export function ExperimentsSection() {
  const state = useLoad(fetchExperiments)
  return (
    <section>
      <p className="lead">Completed k6 runs saved by the load-test scripts. This page does not start a test.</p>
      <Refresh onClick={state.reload} />
      {state.loading ? <p className="note">Loading</p> : null}
      {state.error ? <p className="error" role="alert">{state.error}</p> : null}
      {state.data && state.data.experiments.length === 0 ? <p className="note">{state.data.note ?? 'No completed experiments are stored.'}</p> : null}
      {state.data && state.data.experiments.length > 0 ? <ExperimentTable rows={state.data.experiments} /> : null}
    </section>
  )
}

function ExperimentTable({ rows }: { rows: ExperimentSummary[] }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th scope="col">Scenario</th>
            <th scope="col">Finished</th>
            <th scope="col">VUs</th>
            <th scope="col">Duration</th>
            <th scope="col">Requests</th>
            <th scope="col">Req/s</th>
            <th scope="col">Avg</th>
            <th scope="col">p95</th>
            <th scope="col">p99</th>
            <th scope="col">Error rate</th>
            <th scope="col">Success</th>
            <th scope="col">Failed</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={`${row.scenario}-${row.finishedAt}`}>
              <td>{row.scenario}</td>
              <td>{row.finishedAt}</td>
              <td>{cell(row.virtualUsers)}</td>
              <td>{row.durationMillis === null ? '—' : `${row.durationMillis} ms`}</td>
              <td>{cell(row.totalRequests)}</td>
              <td>{row.requestsPerSecond === null ? '—' : row.requestsPerSecond.toFixed(2)}</td>
              <td>{row.averageLatencyMillis === null ? '—' : formatMillis(row.averageLatencyMillis)}</td>
              <td>{row.p95LatencyMillis === null ? '—' : formatMillis(row.p95LatencyMillis)}</td>
              <td>{row.p99LatencyMillis === null ? '—' : formatMillis(row.p99LatencyMillis)}</td>
              <td>{row.errorRate === null ? '—' : formatRate(row.errorRate)}</td>
              <td>{cell(row.successfulRequests)}</td>
              <td>{cell(row.failedRequests)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export function ArchitectureSection() {
  return (
    <section>
      <p className="lead">What this deployment actually does.</p>
      <ol className="flow">
        <li><code>POST /api/v1/urls</code> stores the original URL and a 6-character code in PostgreSQL. Redis limits that route to 10 requests per client address per minute.</li>
        <li><code>GET /{'{shortCode}'}</code> reads Redis key <code>url:{'{shortCode}'}</code>. A miss loads PostgreSQL and fills the cache. The response is HTTP 302.</li>
        <li>A successful redirect publishes one <code>ClickEvent</code> on a bounded executor. Broker failure does not change the 302.</li>
        <li>RabbitMQ queue <code>scaleurl.clicks</code> delivers the event to the analytics worker. The worker inserts <code>click_events</code> once per event id. Failed deliveries go to <code>scaleurl.clicks.dlq</code>.</li>
        <li><code>GET /api/v1/urls/{'{shortCode}'}/analytics</code> counts those stored rows. It does not publish a new event and does not return client addresses.</li>
        <li>The performance page reads counters recorded by this API process. The infrastructure page reads the pool, Redis <code>INFO memory</code>, and RabbitMQ queue depth. Load-test numbers appear only after a developer runs k6 and the script writes a summary file.</li>
      </ol>
    </section>
  )
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <tr>
      <th scope="row">{label}</th>
      <td>{value}</td>
    </tr>
  )
}

function Refresh({ onClick }: { onClick: () => void }) {
  return (
    <div className="actions">
      <button type="button" onClick={onClick}>Refresh</button>
    </div>
  )
}

function cell(value: number | null): string {
  return value === null ? '—' : String(value)
}

function useLoad<T>(load: () => Promise<T>) {
  const [data, setData] = useState<T | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [token, setToken] = useState(0)

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    setError(null)
    void load()
      .then((body) => {
        if (!cancelled) {
          setData(body)
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setData(null)
          setError(err instanceof Error ? err.message : 'The dashboard could not be loaded.')
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false)
        }
      })
    return () => {
      cancelled = true
    }
  }, [load, token])

  return { data, loading, error, reload: () => setToken((value) => value + 1) }
}
