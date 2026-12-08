export function Bars({ rows }: { rows: { name: string; count: number }[] }) {
  if (rows.length === 0) {
    return <p className="note">No data in this range.</p>
  }
  const max = Math.max(...rows.map((row) => row.count), 1)
  return (
    <div className="bars">
      {rows.map((row) => (
        <div className="bar-row" key={row.name}>
          <span className="bar-label">{row.name}</span>
          <span className="bar-track">
            <span className="bar-fill" style={{ width: `${(row.count / max) * 100}%` }} />
          </span>
          <span className="bar-count">{row.count}</span>
        </div>
      ))}
    </div>
  )
}

export function reading(value: { value: number | null; available: boolean; detail: string | null }, format: (value: number) => string): string {
  if (!value.available || value.value === null) {
    return value.detail ?? 'Unavailable'
  }
  return format(value.value)
}

export function formatMillis(value: number): string {
  return `${value.toFixed(1)} ms`
}

export function formatRate(value: number): string {
  return `${(value * 100).toFixed(1)}%`
}

export function formatNumber(value: number): string {
  return Number.isInteger(value) ? String(value) : value.toFixed(2)
}
