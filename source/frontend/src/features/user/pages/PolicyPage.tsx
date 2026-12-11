import { useEffect, useState } from 'react'
import { useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { UserPage } from '@/app/layouts/UserPage'
import { Button, ErrorState, Link, PageHeader, SectionCard, TableOfContents } from '@/shared/ui'
import { formatDateTime } from '@/shared/format'
import { getCurrentPolicy } from '../api'
import type { PolicyView } from '../types'
import { policyReturnPath } from '../policyNavigation'
import { SafePolicyRenderer } from '../components/SafePolicyRenderer'
import { policyHeadings } from '../policyDocument'

export default function PolicyPage() {
  const { t } = useTranslation(), location = useLocation()
  const [view, setView] = useState<PolicyView | null>(null)
  const [loading, setLoading] = useState(true), [error, setError] = useState(false)
  const [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    getCurrentPolicy(controller.signal).then((data) => { if (!controller.signal.aborted) setView(data) })
      .catch(() => { if (!controller.signal.aborted) setError(true) })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])
  const back = policyReturnPath(new URLSearchParams(location.search).get('from'))
  return <UserPage variant="three" aside={view && !error && !loading ? <TableOfContents items={policyHeadings(view.content, view.id)} /> : undefined}>
    <div className="is-feed">
      <PageHeader title={t('user.titles.policy')} />
      <Link href={back}>{t('user.policy.back')}</Link>
      {loading ? <p role="status">{t('user.policy.loading')}</p> : error || !view ?
        <ErrorState kind="error" actions={<Button variant="text-primary" onClick={() => { setLoading(true); setError(false); setAttempt((n) => n + 1) }}>{t('ui.error.retry')}</Button>} /> :
        <SectionCard><p>{t('user.policy.version')} <span>{view.version}</span></p>
          <p>{t('user.policy.releasedAt')} {formatDateTime(view.releasedAt)}</p>
          <SafePolicyRenderer content={view.content} versionId={view.id} />
        </SectionCard>}
    </div>
  </UserPage>
}
