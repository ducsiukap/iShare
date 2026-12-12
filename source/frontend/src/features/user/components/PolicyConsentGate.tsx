import '../user.css'
import { logoutWithFeedback } from '@/features/user/logoutFeedback'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { ApiError } from '@/shared/api'
import { AppHeader, Button, ErrorState, InlineAlert, Link, PageLayout, SectionCard } from '@/shared/ui'
import { getCurrentPolicy, acceptCurrentPolicy } from '../api'
import { isPolicyView, type PolicyView } from '../types'
import { DeactivateAccountAction } from './DeactivateAccountAction'
import { policyReturnPath } from '../policyNavigation'

export interface PolicyConsentGateProps {
  onAccepted?: () => void
  /** Supplied only when the lifecycle owner has implemented the actual deactivate flow. */
  onDeactivate?: () => void
}
export function PolicyConsentGate(props: PolicyConsentGateProps) {
  const { epoch } = useSession()
  return <PolicyConsentBody key={epoch} {...props} />
}
function PolicyConsentBody({ onAccepted, onDeactivate }: PolicyConsentGateProps) {
  const { t } = useTranslation()
  const { epoch } = useSession()
  const location = useLocation(), navigate = useNavigate()
  const [policy, setPolicy] = useState<PolicyView | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(false)
  const [busy, setBusy] = useState(false)
  const [attempt, setAttempt] = useState(0)
  const active = useRef(false), submitting = useRef(false)
  useEffect(() => {
    active.current = true
    const controller = new AbortController()
    getCurrentPolicy(controller.signal).then((view) => {
      if (active.current && !controller.signal.aborted) setPolicy(view)
    }).catch(() => { if (active.current && !controller.signal.aborted) setError(true) })
      .finally(() => { if (active.current && !controller.signal.aborted) setLoading(false) })
    return () => { active.current = false; controller.abort() }
  }, [epoch, attempt])
  async function accept() {
    if (!policy || !epoch || submitting.current) return
    submitting.current = true; setBusy(true); setError(false)
    const capturedEpoch = epoch
    try {
      const access = await acceptCurrentPolicy(policy.id)
      const current = authCoordinator.getSession()
      if (!active.current || current.epoch !== capturedEpoch || !current.user) return
      const merged = await authCoordinator.mergeIfEpoch({ user: current.user, access }, capturedEpoch)
      if (!active.current || authCoordinator.getSession().epoch !== capturedEpoch) return
      if (merged) onAccepted?.()
      else setError(true)
    } catch (failure) {
      if (!active.current || authCoordinator.getSession().epoch !== capturedEpoch) return
      if (failure instanceof ApiError && failure.status === 409 && failure.data && typeof failure.data === 'object') {
        const next = (failure.data as Record<string, unknown>).currentPolicy
        if (isPolicyView(next)) setPolicy(next)
      }
      setError(true)
    } finally { submitting.current = false; if (active.current) setBusy(false) }
  }
  async function refuse() {
    if (submitting.current) return
    submitting.current = true; setBusy(true)
    const result = await logoutWithFeedback()
    if (result.local !== 'superseded') navigate('/', { replace: true })
    submitting.current = false; if (active.current) setBusy(false)
  }
  const back = policyReturnPath(location.pathname)
  return <><AppHeader minimal /><PageLayout variant="center"><SectionCard className="is-col user-auth-card">
    <h1 className="is-h1">{t('user.titles.policyUpdate')}</h1>
    {loading ? <p role="status">{t('user.policy.loading')}</p> : policy ? <>
      <p>{t('user.policy.version')} <span>{policy.version}</span></p>
      <Link href={`/policy?from=${encodeURIComponent(back)}`}>{t('user.policy.readNew')}</Link>
    </> : <ErrorState kind="error" actions={<Button variant="text-primary" onClick={() => { setLoading(true); setError(false); setAttempt((n) => n + 1) }}>{t('ui.error.retry')}</Button>} />}
    {error && policy ? <InlineAlert tone="danger" title={t('ui.error.error.title')} /> : null}
    <p className="app-m-0">{t('user.layout.policyIntro')}</p>
    <Button fullWidth variant="primary" busy={busy} disabled={!policy || loading || !epoch} onClick={() => void accept()}>{t('user.policy.accept')}</Button>
    <Button disabled={busy} onClick={() => void refuse()}>{t('account.logout')}</Button>
    {onDeactivate ? <Button disabled={busy} onClick={onDeactivate}>{t('user.policy.deactivate')}</Button> : <DeactivateAccountAction disabled={busy} onPending={setBusy} />}
  </SectionCard></PageLayout></>
}
