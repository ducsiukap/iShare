import { AuthDivider } from '../components/AuthDivider'
import '../user.css'
import { GoogleAuthControl } from '../components/GoogleAuthControl'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { Button, Checkbox, InlineAlert, Link, StepIndicator, TextField } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { captureGeneration, invalidateGeneration, getSession, getToken } from '@/shared/auth'
import { rememberVerificationReceipt } from '../verificationReceipt'
import { getCurrentPolicy, registerEmail, installNewSession } from '../api'
import { isPolicyView, type PolicyView } from '../types'
import { authCoordinator } from '@/shared/authCoordinator'

type Draft = { email: string; password: string; acceptedPolicyId: number | null }
let policyDraft: Draft | null = null
authCoordinator.registerCleanup(() => { policyDraft = null })
export default function RegisterPage() {
  const { t } = useTranslation(), navigate = useNavigate()
  const [draft, setDraft] = useState<Draft>(() => policyDraft ?? { email: '', password: '', acceptedPolicyId: null })
  const [policy, setPolicy] = useState<PolicyView | null>(null), [accepted, setAccepted] = useState(false)
  const [googleBusy, setGoogleBusy] = useState(false)
  const [busy, setBusy] = useState(false), [error, setError] = useState(false)
  const [fields, setFields] = useState<Record<string, string>>({})
  const pending = useRef(false), preserve = useRef(false), mounted = useRef(false)
  const restoredPolicyId = useRef(draft.acceptedPolicyId)
  const requestGeneration = useRef<number | null>(null)
  useEffect(() => {
    mounted.current = true
    const controller = new AbortController()
    getCurrentPolicy(controller.signal).then((view) => {
      if (!controller.signal.aborted) { setPolicy(view); setAccepted(restoredPolicyId.current === view.id) }
    }).catch(() => { if (!controller.signal.aborted) setError(true) })
    return () => {
      mounted.current = false; controller.abort(); if (!preserve.current) policyDraft = null
      if (pending.current && requestGeneration.current !== null && captureGeneration() === requestGeneration.current) invalidateGeneration()
    }
  }, [])
  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (!policy || !accepted || pending.current || googleBusy) return
    const generation = captureGeneration()
    requestGeneration.current = generation
    pending.current = true; setBusy(true); setError(false); setFields({})
    try {
      const result = await registerEmail({ email: draft.email, password: draft.password, repeatPassword: draft.password,
        policyVersionId: policy.id, policyAccepted: true, device: navigator.userAgent })
      if (!mounted.current) return
      policyDraft = null
      if (mounted.current) setDraft((value) => ({ ...value, password: '' }))
      if (!(await installNewSession(result.auth, generation))) { if (mounted.current) setError(true); return }
      const epoch = getSession().epoch
      if (getToken() === result.auth.accessToken) rememberVerificationReceipt(epoch, result)
      if (mounted.current) navigate('/register/verify', { replace: true, state: { verification: {
        email: result.email, sentAt: result.sentAt, nextResendAt: result.nextResendAt, delivery: result.delivery,
      }, verificationEpoch: epoch } })
    } catch (failure) {
      if (!mounted.current) return
      if (failure instanceof ApiError) {
        const fieldErrors = Object.fromEntries(failure.errors.map((item) => [item.field === 'newPassword' ? 'password' : item.field, item.message]))
        setFields(fieldErrors)
        if (failure.status === 409 && failure.data && typeof failure.data === 'object' && 'currentPolicy' in failure.data) {
          const next = failure.data.currentPolicy
          if (isPolicyView(next)) { setAccepted(false); setDraft((value) => ({ ...value, acceptedPolicyId: null })); setPolicy(next) }
        } else if (failure.status === 409 && failure.errors.length === 0) {
          setFields({ email: t('user.onboarding.emailTaken') })
          return
        }
        if (fieldErrors.email || fieldErrors.password) return
      }
      setError(true)
    } finally { pending.current = false; if (mounted.current) setBusy(false) }
  }
  return <form className="is-card is-col user-auth-card" onSubmit={(event) => void submit(event)}>
    <StepIndicator steps={[t('user.onboarding.stepAccount'), t('user.onboarding.stepVerify'), t('user.onboarding.stepProfile')]} current={0} label={t('user.onboarding.stepsLabel')} />
    <div className="user-heading"><h1 className="is-h1">{t('user.titles.register')}</h1>
    <p className="is-muted">{t('user.onboarding.registerSubtitle')}</p></div>
    <GoogleAuthControl label={t('user.google.registerButton')} disabled={busy} onBusyChange={setGoogleBusy} />
    <AuthDivider />
    {error ? <InlineAlert tone="danger" title={t('ui.error.error.title')} /> : null}
    <TextField label={t('user.onboarding.email')} type="email" autoComplete="email" required disabled={busy} value={draft.email} error={fields.email} onChange={(event) => {
      setDraft({ ...draft, email: event.target.value }); setFields((value) => ({ ...value, email: '' }))
    }} />
    <TextField label={t('user.onboarding.password')} type="password" autoComplete="new-password" hint={t('user.onboarding.passwordHint')} required disabled={busy} value={draft.password} error={fields.password} onChange={(event) => {
      setDraft({ ...draft, password: event.target.value }); setFields((value) => ({ ...value, password: '' }))
    }} />
    <Link href="/policy?from=%2Fregister" onClick={() => { preserve.current = true; policyDraft = draft }}>{t('nav.policy')}</Link>
    <Checkbox label={t('user.onboarding.policyAccepted')} checked={accepted} disabled={!policy || busy} onChange={(event) => {
      setAccepted(event.target.checked); setDraft({ ...draft, acceptedPolicyId: event.target.checked ? policy?.id ?? null : null })
    }} />
    <Button fullWidth type="submit" variant="primary" busy={busy} disabled={!policy || !accepted || googleBusy}>{t('user.onboarding.createAccount')}</Button>
    <p className="is-small user-auth-footer">{t('user.onboarding.hasAccount')} <Link className="user-auth-back" href="/login">{t('ui.header.login')}</Link></p>
  </form>
}
