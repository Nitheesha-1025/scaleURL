import { useState } from 'react'
import { AnalyticsSection } from './sections/AnalyticsSection.tsx'
import { ArchitectureSection, ExperimentsSection, InfrastructureSection, PerformanceSection } from './sections/DashboardSections.tsx'
import { ShortenSection } from './sections/ShortenSection.tsx'

const pages = [
  ['shorten', 'Shorten'],
  ['analytics', 'URL Analytics'],
  ['performance', 'System Performance'],
  ['infrastructure', 'Infrastructure'],
  ['experiments', 'Load Testing & Scaling'],
  ['architecture', 'Architecture'],
] as const

type PageId = (typeof pages)[number][0]

export default function App() {
  const [page, setPage] = useState<PageId>('shorten')

  return (
    <main>
      <h1>ScaleURL</h1>
      <nav>
        {pages.map(([id, label]) => (
          <button key={id} type="button" className={page === id ? 'active' : undefined} onClick={() => setPage(id)}>
            {label}
          </button>
        ))}
      </nav>
      {page === 'shorten' ? <ShortenSection /> : null}
      {page === 'analytics' ? <AnalyticsSection /> : null}
      {page === 'performance' ? <PerformanceSection /> : null}
      {page === 'infrastructure' ? <InfrastructureSection /> : null}
      {page === 'experiments' ? <ExperimentsSection /> : null}
      {page === 'architecture' ? <ArchitectureSection /> : null}
    </main>
  )
}
