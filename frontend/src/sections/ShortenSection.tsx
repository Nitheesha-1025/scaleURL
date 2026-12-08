import { useEffect, useState, type FormEvent } from 'react'
import { createShortUrl, fetchClickCount, validateOriginalUrl, type CreatedUrl } from '../api.ts'

const STORAGE_KEY = 'scaleurl.recent'
const RECENT_LIMIT = 20

type RecentLink = {
  originalUrl: string
  shortCode: string
  shortUrl: string
}

type ClickCountState =
  | { status: 'loading' }
  | { status: 'ready'; count: number }
  | { status: 'unavailable' }

function loadRecent(): RecentLink[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (!raw) {
      return []
    }
    const parsed: unknown = JSON.parse(raw)
    if (!Array.isArray(parsed)) {
      return []
    }
    return parsed.filter(isRecentLink).slice(0, RECENT_LIMIT)
  } catch {
    return []
  }
}

function isRecentLink(value: unknown): value is RecentLink {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  const link = value as Record<string, unknown>
  return typeof link.originalUrl === 'string'
    && typeof link.shortCode === 'string'
    && typeof link.shortUrl === 'string'
}

export function ShortenSection() {
  const [originalUrl, setOriginalUrl] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [created, setCreated] = useState<CreatedUrl | null>(null)
  const [copied, setCopied] = useState(false)
  const [links, setLinks] = useState<RecentLink[]>(loadRecent)
  const [counts, setCounts] = useState<Record<string, ClickCountState>>({})

  useEffect(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(links))
  }, [links])

  useEffect(() => {
    if (links.length === 0) {
      return
    }
    let cancelled = false
    const initial: Record<string, ClickCountState> = {}
    for (const link of links) {
      initial[link.shortCode] = { status: 'loading' }
    }
    setCounts(initial)
    void Promise.all(
      links.map(async (link) => {
        try {
          const count = await fetchClickCount(link.shortCode)
          return [link.shortCode, { status: 'ready', count } as ClickCountState] as const
        } catch {
          return [link.shortCode, { status: 'unavailable' } as ClickCountState] as const
        }
      }),
    ).then((entries) => {
      if (!cancelled) {
        setCounts(Object.fromEntries(entries))
      }
    })
    return () => {
      cancelled = true
    }
  }, [links])

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const validationError = validateOriginalUrl(originalUrl)
    if (validationError) {
      setError(validationError)
      return
    }
    setError(null)
    setLoading(true)
    try {
      const result = await createShortUrl(originalUrl.trim())
      setCreated(result)
      setCopied(false)
      setLinks((current) => {
        const rest = current.filter((link) => link.shortCode !== result.shortCode)
        return [
          { originalUrl: originalUrl.trim(), shortCode: result.shortCode, shortUrl: result.shortUrl },
          ...rest,
        ].slice(0, RECENT_LIMIT)
      })
    } catch (err) {
      setError(err instanceof Error ? err.message : 'The request could not be completed.')
    } finally {
      setLoading(false)
    }
  }

  async function onCopy() {
    if (!created) {
      return
    }
    try {
      if (navigator.clipboard) {
        await navigator.clipboard.writeText(created.shortUrl)
      } else if (!copyWithTextarea(created.shortUrl)) {
        throw new Error('copy failed')
      }
      setCopied(true)
      setError(null)
    } catch {
      if (copyWithTextarea(created.shortUrl)) {
        setCopied(true)
        setError(null)
        return
      }
      setError('The short URL could not be copied.')
    }
  }

  const analyticsFailed = Object.values(counts).some((count) => count.status === 'unavailable')

  return (
    <>
      <p className="lead">Shorten a URL.</p>
      <form onSubmit={onSubmit}>
        <label htmlFor="original-url">Original URL</label>
        <input
          id="original-url"
          name="originalUrl"
          type="text"
          value={originalUrl}
          onChange={(event) => setOriginalUrl(event.target.value)}
          placeholder="https://example.com/page"
          autoComplete="off"
          disabled={loading}
        />
        <div className="actions">
          <button type="submit" disabled={loading}>{loading ? 'Shortening...' : 'Shorten'}</button>
        </div>
        {error ? <p className="error" role="alert">{error}</p> : null}
      </form>
      {created ? (
        <section className="result">
          <h2>Short URL</h2>
          <p><a href={created.shortUrl} target="_blank" rel="noreferrer">{created.shortUrl}</a></p>
          <div className="actions">
            <button type="button" onClick={() => void onCopy()}>{copied ? 'Copied' : 'Copy'}</button>
          </div>
        </section>
      ) : null}
      <section>
        <h2>Recent links</h2>
        {links.length === 0 ? <p className="note">No links yet.</p> : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th scope="col">Original URL</th>
                  <th scope="col">Short code</th>
                  <th scope="col">Clicks</th>
                </tr>
              </thead>
              <tbody>
                {links.map((link) => (
                  <tr key={link.shortCode}>
                    <td className="original">{link.originalUrl}</td>
                    <td><a href={link.shortUrl} target="_blank" rel="noreferrer">{link.shortCode}</a></td>
                    <td>{clickLabel(counts[link.shortCode])}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {analyticsFailed ? <p className="note">Click counts could not be loaded.</p> : null}
      </section>
    </>
  )
}

function copyWithTextarea(value: string): boolean {
  const area = document.createElement('textarea')
  area.value = value
  area.setAttribute('readonly', '')
  area.style.position = 'fixed'
  area.style.left = '-9999px'
  document.body.appendChild(area)
  area.select()
  let copied = false
  try {
    copied = document.execCommand('copy')
  } catch {
    copied = false
  }
  document.body.removeChild(area)
  return copied
}

function clickLabel(count: ClickCountState | undefined): string {
  if (!count || count.status === 'loading') {
    return 'Loading'
  }
  if (count.status === 'ready') {
    return String(count.count)
  }
  return '—'
}
