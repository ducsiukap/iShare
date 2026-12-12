import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { GoogleButton, InlineAlert, Link } from '@/shared/ui'
import { captureGeneration, invalidateGeneration } from '@/shared/auth'
import { beginGooglePopup } from '../oauthPopup'
import { installNewSession } from '../api'
import type { AuthView } from '../types'
import { accessDestination } from '../accessRouter'
import { GoogleSignupConsentDialog, type GoogleSignupContinuation } from './GoogleSignupConsentDialog'
export function GoogleAuthControl({ disabled = false, onBusyChange, label }: { label?: string; disabled?: boolean; onBusyChange?: (busy: boolean) => void }) {
 const { t } = useTranslation(), navigate = useNavigate(), location = useLocation()
 const [busy, setBusy] = useState(false), [error, setError] = useState<string | null>(null), [signup, setSignup] = useState<GoogleSignupContinuation | null>(null)
 const mounted = useRef(false), pending = useRef(false), popup = useRef<ReturnType<typeof beginGooglePopup> | null>(null), generation = useRef<number | null>(null)
 useEffect(() => { mounted.current = true; return () => {
  mounted.current = false; popup.current?.cancel()
  if (generation.current !== null && captureGeneration() === generation.current) invalidateGeneration()
 } }, [])
 useEffect(() => { onBusyChange?.(busy || signup !== null) }, [busy, signup, onBusyChange])
 async function apply(auth: AuthView, captured: number) {
  if (!mounted.current || captureGeneration() !== captured) return false
  const installed = await installNewSession(auth, captured)
  if (installed && mounted.current) { generation.current = null; setSignup(null); navigate(accessDestination(auth.access.destination, new URLSearchParams(location.search).get('next')), { replace: true }) }
  return installed
 }
 function closeSignup() {
  if (generation.current !== null && captureGeneration() === generation.current) invalidateGeneration()
  generation.current = null; setSignup(null)
 }
 function start() {
  if (disabled || pending.current || signup) return
  const captured = captureGeneration(); generation.current = captured; pending.current = true; setBusy(true); setError(null)
  try {
   const attempt = beginGooglePopup(); popup.current = attempt
   void attempt.result.then(async ({ outcome, browserProof }) => {
    if (!mounted.current || captureGeneration() !== captured) return
    if (outcome.kind === 'AUTHENTICATED') { if (!(await apply(outcome.auth, captured)) && mounted.current) setError('failed') }
    else if (outcome.kind === 'SIGNUP_REQUIRED') setSignup({ handle: outcome.continuationHandle, browserProof, generation: captured })
    else if (outcome.kind === 'FAILED') setError(outcome.data?.accountStatus === 'DEACTIVATED' ? 'deactivated' : outcome.data?.maintenance ? 'maintenance' : outcome.data?.authenticationMethod === 'EMAIL' ? 'emailRequired' : 'failed')
    else if (outcome.kind !== 'CANCELLED') setError(outcome.kind === 'TIMEOUT' ? 'timeout' : 'blocked')
   }).catch(() => { if (mounted.current) setError('failed') }).finally(() => { popup.current = null; pending.current = false; if (mounted.current) setBusy(false) })
  } catch { pending.current = false; if (mounted.current) { setBusy(false); setError('failed') } }
 }
 return <>
  {error ? <InlineAlert tone="danger" title={t(`user.google.${error}`)} /> : null}
  {error === 'deactivated' ? <Link href="/reactivate">{t('user.login.reactivate')}</Link> : null}
  <GoogleButton fullWidth label={label} busy={busy} disabled={disabled || signup !== null} onClick={start} />
  {signup ? <GoogleSignupConsentDialog continuation={signup} onClose={closeSignup} onAuth={apply} /> : null}
 </>
}
