export type CreatedUrl = {
  shortCode: string
  shortUrl: string
}

export class ApiRequestError extends Error {
  readonly status: number
  readonly retryAfterSeconds: number | null

  constructor(message: string, status: number, retryAfterSeconds: number | null) {
    super(message)
    this.name = 'ApiRequestError'
    this.status = status
    this.retryAfterSeconds = retryAfterSeconds
  }
}

function apiBaseUrl(): string {
  const configured = import.meta.env.VITE_API_BASE_URL
  if (typeof configured !== 'string') {
    return ''
  }
  return configured.trim().replace(/\/$/, '')
}

export function validateOriginalUrl(value: string): string | null {
  const trimmed = value.trim()
  if (!trimmed) {
    return 'originalUrl is required'
  }
  if (trimmed.length > 2048) {
    return 'originalUrl must be at most 2048 characters'
  }
  try {
    const url = new URL(trimmed)
    if ((url.protocol !== 'http:' && url.protocol !== 'https:') || !url.hostname) {
      return 'originalUrl must use http or https'
    }
  } catch {
    return 'originalUrl must use http or https'
  }
  return null
}

export async function createShortUrl(originalUrl: string): Promise<CreatedUrl> {
  const response = await fetch(`${apiBaseUrl()}/api/v1/urls`, {
    method: 'POST',
    headers: {
      Accept: 'application/json',
      'Content-Type': 'application/json',
    },
    body: JSON.stringify({ originalUrl }),
  })
  if (!response.ok) {
    throw await toApiError(response)
  }
  const body: unknown = await response.json()
  if (!isCreatedUrl(body)) {
    throw new ApiRequestError('The API response was invalid.', response.status, null)
  }
  return body
}

export async function fetchClickCount(shortCode: string): Promise<number> {
  const response = await fetch(
    `${apiBaseUrl()}/api/v1/urls/${encodeURIComponent(shortCode)}/analytics`,
    { headers: { Accept: 'application/json' } },
  )
  if (!response.ok) {
    throw await toApiError(response)
  }
  const body: unknown = await response.json()
  if (!isClickCount(body)) {
    throw new ApiRequestError('The analytics response was invalid.', response.status, null)
  }
  return body.clickCount
}

export type NamedCount = { name: string; count: number }

export type UrlAnalytics = {
  shortCode: string
  clickCount: number
  dayRange: number
  timeZone: string
  clicksByDay: { day: string; clicks: number }[]
  topReferrers: NamedCount[]
  browsers: NamedCount[]
  devices: NamedCount[]
  recentClicks: { occurredAt: string; referrer: string; browser: string; device: string }[]
}

export type GaugeReading = { value: number | null; available: boolean; detail: string | null }

export type PerformanceSnapshot = {
  requestCount: number
  requestsPerSecond: GaugeReading
  throughputBasis: string
  averageResponseMillis: GaugeReading
  p95Millis: GaugeReading
  p99Millis: GaugeReading
  errorRate: GaugeReading
  statusCounts: { status: string; count: number }[]
  uptimeSeconds: number
}

export type QueueSnapshot = { messageCount: GaugeReading; consumerCount: GaugeReading }

export type InfrastructureSnapshot = {
  cacheHits: number
  cacheMisses: number
  cacheErrors: number
  cacheHitRatio: GaugeReading
  redisUsedBytes: GaugeReading
  messagesPublished: GaugeReading
  publishedBasis: string
  messagesConsumed: GaugeReading
  clickQueue: QueueSnapshot
  deadLetterQueue: QueueSnapshot
  poolActive: GaugeReading
  poolIdle: GaugeReading
  poolWaiting: GaugeReading
  databaseName: string | null
  databaseVersion: string | null
  databaseAvailable: boolean
  databaseDetail: string | null
  eventsProcessed: GaugeReading
  eventsProcessedBasis: string
  processingFailures: GaugeReading
  processingLatencyMillis: GaugeReading
}

export type ExperimentSummary = {
  scenario: string
  finishedAt: string
  virtualUsers: number | null
  durationMillis: number | null
  totalRequests: number | null
  requestsPerSecond: number | null
  averageLatencyMillis: number | null
  p95LatencyMillis: number | null
  p99LatencyMillis: number | null
  errorRate: number | null
  successfulRequests: number | null
  failedRequests: number | null
}

export async function fetchUrlAnalytics(shortCode: string, days: number): Promise<UrlAnalytics> {
  const response = await fetch(
    `${apiBaseUrl()}/api/v1/urls/${encodeURIComponent(shortCode)}/analytics?days=${days}`,
    { headers: { Accept: 'application/json' } },
  )
  if (!response.ok) {
    throw await toApiError(response)
  }
  const body: unknown = await response.json()
  if (!isUrlAnalytics(body)) {
    throw new ApiRequestError('The analytics response was invalid.', response.status, null)
  }
  return body
}

export async function fetchPerformance(): Promise<PerformanceSnapshot> {
  return fetchJson('/api/v1/observability/performance')
}

export async function fetchInfrastructure(): Promise<InfrastructureSnapshot> {
  return fetchJson('/api/v1/observability/infrastructure')
}

export async function fetchExperiments(): Promise<{ experiments: ExperimentSummary[]; note: string | null }> {
  return fetchJson('/api/v1/observability/experiments')
}

async function fetchJson<T>(path: string): Promise<T> {
  const response = await fetch(`${apiBaseUrl()}${path}`, { headers: { Accept: 'application/json' } })
  if (!response.ok) {
    throw await toApiError(response)
  }
  return response.json() as Promise<T>
}

function isUrlAnalytics(value: unknown): value is UrlAnalytics {
  if (!isClickCount(value) || typeof value !== 'object' || value === null) {
    return false
  }
  const body = value as Record<string, unknown>
  return typeof body.shortCode === 'string'
    && typeof body.dayRange === 'number'
    && typeof body.timeZone === 'string'
    && Array.isArray(body.clicksByDay)
    && Array.isArray(body.recentClicks)
}

function isCreatedUrl(value: unknown): value is CreatedUrl {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  const body = value as Record<string, unknown>
  return typeof body.shortCode === 'string' && typeof body.shortUrl === 'string'
}

function isClickCount(value: unknown): value is { clickCount: number } {
  if (typeof value !== 'object' || value === null) {
    return false
  }
  return typeof (value as { clickCount?: unknown }).clickCount === 'number'
}

async function toApiError(response: Response): Promise<ApiRequestError> {
  const retryHeader = response.headers.get('Retry-After')
  const retryAfterSeconds = retryHeader !== null && /^\d+$/.test(retryHeader) ? Number(retryHeader) : null
  let message = `Request failed (${response.status}).`
  try {
    const body: unknown = await response.json()
    message = messageFromBody(body) ?? message
  } catch {
    // The body was not JSON.
  }
  if (response.status === 429 && retryAfterSeconds !== null) {
    message = `${message} Try again in ${retryAfterSeconds} seconds.`
  }
  return new ApiRequestError(message, response.status, retryAfterSeconds)
}

function messageFromBody(body: unknown): string | null {
  if (typeof body !== 'object' || body === null || !('message' in body) || typeof body.message !== 'string') {
    return null
  }
  if ('fieldErrors' in body && Array.isArray(body.fieldErrors)) {
    const details = body.fieldErrors
      .map((item) => {
        if (typeof item === 'object' && item !== null && 'message' in item && typeof item.message === 'string') {
          return item.message
        }
        return ''
      })
      .filter((item) => item.length > 0)
    if (details.length > 0) {
      return details.join(' ')
    }
  }
  return body.message
}
