import { useEffect, useState } from 'react'
import { fetchUrlAnalytics, type UrlAnalytics } from '../api.ts'
import { Bars } from './format.tsx'

const STORAGE_KEY = 'scaleurl.recent'

function storedCodes(): string[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) {
      return []
    }
    const parsed: unknown = JSON.parse(raw)
    if (!Array.isArray(parsed)) {
      return []
    }
    return parsed
      .map((item) => (typeof item === 'object' && item !== null && 'shortCode' in item ? item.shortCode : ''))
      .filter((code): code is string => typeof code === 'string' && /^[0-9A-Za-z]{6}$/.test(code))
  } catch {
    return []
  }
}

export function AnalyticsSection() {
  const [code, setCode] = useState(storedCodes()[0] ?? '')
  const [days, setDays] = useState(30)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [analytics, setAnalytics] = useState<UrlAnalytics | null>(null)

  useEffect(() => {
    if (!/^[0-9A-Za-z]{6}$/.test(code)) {
      return
    }
    let cancelled = false
    setLoading(true)
    setError(null)
    void fetchUrlAnalytics(code, days)
      .then((body) => {
        if (!cancelled) {
          setAnalytics(body)
        }
      })
      .catch((err: unknown) => {
        if (!cancelled) {
          setAnalytics(null)
          setError(err instanceof Error ? err.message : 'Analytics could not be loaded.')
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
  }, [code, days])

  return (
    <section>
      <p className="lead">Clicks stored for one short code. Daily counts use {analytics?.timeZone ?? 'Asia/Kolkata'}.</p>
      <label htmlFor="analytics-code">Short code</label>
      <input id="analytics-code" value={code} onChange={(event) => setCode(event.target.value.trim())} />
      <div className="actions">
        {[7, 30, 90].map((range) => (
          <button key={range} type="button" className={days === range ? 'active' : undefined} onClick={() => setDays(range)}>
            {range} days
          </button>
        ))}
      </div>
      {loading ? <p className="note">Loading</p> : null}
      {error ? <p className="error" role="alert">{error}</p> : null}
      {analytics && !loading ? <AnalyticsBody analytics={analytics} /> : null}
      {!loading && !error && !analytics ? <p className="note">Enter a 6-character short code.</p> : null}
    </section>
  )
}

function AnalyticsBody({ analytics }: { analytics: UrlAnalytics }) {
  return (
    <>
      <h2>Total clicks</h2>
      <p>{analytics.clickCount} all-time clicks. The chart below is the last {analytics.dayRange} days ({analytics.timeZone}).</p>
      <h2>Clicks by day</h2>
      <Bars rows={analytics.clicksByDay.map((row) => ({ name: row.day, count: row.clicks }))} />
      <h2>Top referrers</h2>
      <Bars rows={analytics.topReferrers} />
      <h2>Browsers</h2>
      <Bars rows={analytics.browsers} />
      <h2>Devices</h2>
      <Bars rows={analytics.devices} />
      <h2>Recent clicks</h2>
      {analytics.recentClicks.length === 0 ? <p className="note">No clicks recorded.</p> : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th scope="col">Time</th>
                <th scope="col">Referrer</th>
                <th scope="col">Browser</th>
                <th scope="col">Device</th>
              </tr>
            </thead>
            <tbody>
              {analytics.recentClicks.map((click) => (
                <tr key={`${click.occurredAt}-${click.referrer}-${click.browser}`}>
                  <td>{click.occurredAt}</td>
                  <td className="original">{click.referrer}</td>
                  <td>{click.browser}</td>
                  <td>{click.device}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
