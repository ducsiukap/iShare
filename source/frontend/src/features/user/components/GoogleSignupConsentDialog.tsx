import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Button, Checkbox, Dialog, InlineAlert, Link } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { getCurrentPolicy, registerGoogle } from '../api'
import { isPolicyView, type AuthView, type PolicyView } from '../types'
export interface GoogleSignupContinuation { handle: string; browserProof: string; generation: number }
export function GoogleSignupConsentDialog({ continuation, onClose, onAuth }: { continuation: GoogleSignupContinuation; onClose: () => void; onAuth: (auth: AuthView, generation: number) => Promise<boolean> }) {
 const { t } = useTranslation(), active = useRef(false), pending = useRef(false)
 const [policyAttempt, setPolicyAttempt] = useState(0)
 const [policy, setPolicy] = useState<PolicyView | null>(null), [accepted, setAccepted] = useState(false), [busy, setBusy] = useState(false), [error, setError] = useState<string | null>(null), [expired, setExpired] = useState(false)
 useEffect(() => {
  active.current = true; const abort = new AbortController()
  getCurrentPolicy(abort.signal).then((view) => { if (!abort.signal.aborted) setPolicy(view) }).catch(() => { if (!abort.signal.aborted) setError('policyUnavailable') })
  return () => { active.current = false; abort.abort() }
 }, [policyAttempt])
 async function submit() {
  if (!policy || !accepted || pending.current || expired) return
  pending.current = true; setBusy(true); setError(null)
  try {
   const auth = await registerGoogle({ continuationHandle: continuation.handle, policyVersionId: policy.id, policyAccepted: true, device: navigator.userAgent }, continuation.browserProof)
   if (!active.current) return
   if (!(await onAuth(auth, continuation.generation)) && active.current) { setExpired(true); setError('failed') }
  } catch (failure) {
   if (!active.current) return
   setError('failed')
   if (failure instanceof ApiError && failure.status === 409 && failure.data && typeof failure.data === 'object' && 'currentPolicy' in failure.data && isPolicyView(failure.data.currentPolicy)) { setPolicy(failure.data.currentPolicy); setAccepted(false); setError('policyChanged') }
   if (failure instanceof ApiError && failure.status === 401) { setExpired(true); setError('expired') }
  } finally { pending.current = false; if (active.current) setBusy(false) }
 }
 return <Dialog open onClose={onClose} title={t('user.google.signupTitle')} footer={<>
  <Button onClick={onClose}>{t('user.google.cancel')}</Button>
  <Button variant="primary" busy={busy} disabled={!policy || !accepted || expired} onClick={() => void submit()}>{t('user.google.consent')}</Button>
 </>}>
  <p>{t('user.google.signupDescription')}</p>
  {error ? <InlineAlert tone="danger" title={t(`user.google.${error}`)} /> : null}
  {error === 'policyUnavailable' ? <Button onClick={() => { setError(null); setPolicyAttempt((attempt) => attempt + 1) }}>{t('user.google.retryPolicy')}</Button> : null}
  <Link href="/policy" target="_blank" rel="noopener noreferrer">{t('user.google.readPolicy')}</Link>
  <Checkbox label={t('user.onboarding.policyAccepted')} checked={accepted} disabled={!policy || busy || expired} onChange={(event) => setAccepted(event.target.checked)} />
 </Dialog>
}
