import '../user.css'
import { useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { StepIndicator, Button, InlineAlert, Link } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { getVerificationStatus, resendVerification } from '../api'
import { captureVerificationProof, verificationFlow } from '../verificationFlow'
import type { VerificationView } from '../types'
import { isVerificationView, rememberVerificationReceipt, verificationReceipt } from '../verificationReceipt'

export default function VerifyEmailPage() {
  const { t } = useTranslation(), location = useLocation(), navigate = useNavigate(), session = useSession()
  const [meta, setMeta] = useState<VerificationView | null>(() => {
    const state = location.state as { verification?: unknown; verificationEpoch?: unknown } | null
    return state?.verificationEpoch === session.epoch && isVerificationView(state.verification) ? state.verification : verificationReceipt(session.epoch)
  }), [error, setError] = useState<number | null>(null)
  const [busy, setBusy] = useState(false), [now, setNow] = useState(Date.now)
  const pending = useRef(false), active = useRef(false)
  useEffect(() => {
    active.current = true
    const controller = new AbortController()
    const timer = setInterval(() => setNow(Date.now()), 1000)
    const raw = captureVerificationProof(location.key, window.location.href, (path) => window.history.replaceState(window.history.state, '', path))
    const readStatus = async () => {
      const view = await getVerificationStatus(controller.signal)
      if (!active.current || controller.signal.aborted || authCoordinator.getSession().epoch !== session.epoch) return
      const known = verificationReceipt(session.epoch)
      setMeta((previous) => {
        const receipt = previous ?? known
        return receipt && receipt.email === view.email && receipt.sentAt === view.sentAt ? { ...view, delivery: receipt.delivery } : view
      })
    }
    ;(async () => {
      try {
        if (raw) {
          const applied = await verificationFlow.consume(raw)
          if (!active.current || controller.signal.aborted) return
          if (!applied) setError(0)
          else {
            const destination = authCoordinator.getSession().access?.destination
            const path = destination === 'SETUP' ? '/register/setup' : destination === 'VERIFY_EMAIL' ? '/register/verify' : destination === 'BANNED' ? '/banned' : '/'
            navigate(path, { replace: true })
          }
        } else if (session.epoch) {
          await readStatus()
        }
      } catch (failure) {
        if (!active.current || controller.signal.aborted) return
        setError(failure instanceof ApiError ? failure.status : 0)
        if (raw && session.epoch && authCoordinator.getSession().epoch === session.epoch && authCoordinator.getSession().access?.destination === 'VERIFY_EMAIL') {
          try { await readStatus() } catch { /* Preserve the proof error; no proof retry is performed. */ }
        }
      }
    })()
    return () => { active.current = false; controller.abort(); clearInterval(timer) }
  }, [location.key, session.epoch, navigate])
  async function resend() {
    if (!session.epoch || pending.current) return
    const epoch = session.epoch
    pending.current = true; setBusy(true); setError(null)
    try {
      const view = await resendVerification()
      if (active.current && authCoordinator.getSession().epoch === epoch) { rememberVerificationReceipt(epoch, view); setMeta(view) }
    } catch (failure) {
      if (active.current && authCoordinator.getSession().epoch === epoch) setError(failure instanceof ApiError ? failure.status : 0)
    } finally { pending.current = false; if (active.current) setBusy(false) }
  }
  const seconds = meta ? Math.max(0, Math.ceil((Date.parse(meta.nextResendAt) - now) / 1000)) : 0
  return <div className="is-card is-col user-auth-card">
    <StepIndicator steps={[t('user.onboarding.stepAccount'), t('user.onboarding.stepVerify'), t('user.onboarding.stepProfile')]} current={1} label={t('user.onboarding.stepsLabel')} />
    <div className="user-heading"><h1 className="is-h1">{t('user.titles.verify')}</h1></div>
    {meta ? <p>{meta.email}</p> : <p role="status">{t('user.onboarding.verificationInfo')}</p>}
    {meta?.delivery === 'UNCONFIRMED' ? <InlineAlert tone="warning" title={t('user.onboarding.deliveryUnknown')} /> : null}
    {error !== null ? <InlineAlert tone="danger" title={t(error === 410 ? 'user.onboarding.linkExpired' : error === 409 ? 'user.onboarding.linkUsed' : 'ui.error.error.title')} /> : null}
    <Button disabled={!meta || seconds > 0 || !session.epoch} busy={busy} onClick={() => void resend()}>
      {seconds > 0 ? t('user.onboarding.resendWait', { seconds }) : t('user.onboarding.resend')}
    </Button>
    <Link className="user-auth-back" href="/login">{t('ui.header.login')}</Link>
  </div>
}
