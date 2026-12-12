import '../user.css'
import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Button, InlineAlert, Link, TextField } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { authCoordinator } from '@/shared/authCoordinator'
import { confirmReactivation, installNewSession, requestReactivationCode } from '../api'
import { accessDestination } from '../accessRouter'

export default function ReactivatePage() {
  const { t } = useTranslation(), navigate = useNavigate()
  const [email, setEmail] = useState(''), [code, setCode] = useState(''), [phase, setPhase] = useState<'request' | 'verify'>('request')
  const [busy, setBusy] = useState(false), [remaining, setRemaining] = useState<number | null>(null)
  const [error, setError] = useState<'unknown' | 'expired' | 'invalidated' | 'committed' | null>(null)
  const [seconds, setSeconds] = useState(0), [fields, setFields] = useState<Record<string, string>>({})
  const active = useRef(false), pending = useRef(false), deadline = useRef(0), generation = useRef(authCoordinator.captureGeneration())
  useEffect(() => {
    active.current = true
    const timer = setInterval(() => setSeconds(Math.max(0, Math.ceil((deadline.current - performance.now()) / 1000))), 1000)
    return () => { active.current = false; clearInterval(timer) }
  }, [])
  const current = () => active.current && authCoordinator.captureGeneration() === generation.current
  async function request() {
    if (pending.current || !current() || seconds > 0) return
    pending.current = true; setBusy(true); setError(null); setFields({})
    try {
      const view = await requestReactivationCode(email)
      if (!current()) return
      const delay = Math.max(0, Date.parse(view.nextResendAt) - Date.parse(view.serverNow))
      deadline.current = performance.now() + delay; setSeconds(Math.ceil(delay / 1000)); setPhase('verify'); setCode(''); setRemaining(null)
    } catch (failure) {
      if (!current()) return
      setError('unknown')
      if (failure instanceof ApiError) setFields(Object.fromEntries(failure.errors.filter((item) => item.field === 'email').map((item) => [item.field, item.message])))
    } finally { pending.current = false; if (active.current) setBusy(false) }
  }
  async function confirm() {
    if (pending.current || !current()) return
    pending.current = true; setBusy(true); setError(null); setFields({}); setRemaining(null)
    try {
      const auth = await confirmReactivation(email, code)
      if (!current()) return
      setCode('')
      let installed = false
      try { installed = await installNewSession(auth, generation.current) } catch { /* Account activation is already committed. */ }
      if (!installed) { if (active.current) setError('committed'); return }
      if (active.current) navigate(accessDestination(auth.access.destination), { replace: true })
    } catch (failure) {
      if (!current()) return
      if (failure instanceof ApiError) {
        const data = failure.data as { remainingAttempts?: unknown } | null
        if (Number.isInteger(data?.remainingAttempts) && Number(data?.remainingAttempts) >= 0 && Number(data?.remainingAttempts) <= 5) {
          setRemaining(Number(data?.remainingAttempts)); if (data?.remainingAttempts === 0) setError('invalidated')
        } else setError(failure.status === 410 ? 'expired' : 'unknown')
        setFields(Object.fromEntries(failure.errors.filter((item) => ['email', 'code'].includes(item.field)).map((item) => [item.field, item.message])))
      } else setError('unknown')
    } finally { pending.current = false; if (active.current) setBusy(false) }
  }
  return <form className="is-card is-col user-auth-card" onSubmit={(event) => { event.preventDefault(); void (phase === 'request' ? request() : confirm()) }}>
    <div className="user-heading"><h1 className="is-h1">{t('user.titles.reactivate')}</h1><p className="is-muted">{t('user.layout.reactivateIntro')}</p></div>
    {error ? <InlineAlert tone="danger" title={t(`user.reactivation.${error}`)} /> : null}
    {remaining !== null ? <InlineAlert tone="warning" title={t('user.reactivation.remaining', { count: remaining })} /> : null}
    {phase === 'verify' ? <p>{t('user.reactivation.checkEmail')}</p> : null}
    <TextField label={t('user.password.email')} type="email" autoComplete="email" required readOnly={phase === 'verify'} value={email} error={fields.email} onChange={(event) => setEmail(event.target.value)} />
    {phase === 'verify' ? <TextField label={t('user.reactivation.code')} inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6} required value={code} error={fields.code} onChange={(event) => setCode(event.target.value)} /> : null}
    <Button fullWidth type="submit" busy={busy} disabled={error === 'committed' || remaining === 0}>{t(phase === 'request' ? 'user.reactivation.send' : 'user.reactivation.confirm')}</Button>
    {phase === 'verify' ? <Button type="button" disabled={busy || seconds > 0 || error === 'committed'} onClick={() => void request()}>{seconds > 0 ? t('user.onboarding.resendWait', { seconds }) : t('user.onboarding.resend')}</Button> : null}
    <Link className="user-auth-back" href="/login">{t('ui.header.login')}</Link>
  </form>
}
