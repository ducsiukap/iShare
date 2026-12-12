import { AuthDivider } from '../components/AuthDivider'
import '../user.css'
import { GoogleAuthControl } from '../components/GoogleAuthControl'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate } from 'react-router'
import { Button, InlineAlert, Link, TextField } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { captureGeneration, invalidateGeneration } from '@/shared/auth'
import { loginWithPassword } from '../api'
import { accessDestination } from '../accessRouter'

export default function LoginPage() {
 const { t } = useTranslation(), location = useLocation(), navigate = useNavigate()
 const [email, setEmail] = useState(''), [password, setPassword] = useState('')
 const [googleBusy, setGoogleBusy] = useState(false)
 const [busy, setBusy] = useState(false), [error, setError] = useState<string | null>(null), [reactivate, setReactivate] = useState(false)
 const active = useRef(false), pending = useRef(false), generation = useRef<number | null>(null)
 useEffect(() => { active.current = true; return () => {
  active.current = false
  if (pending.current && generation.current === captureGeneration()) invalidateGeneration()
 } }, [])
 async function submit(event: React.FormEvent) {
  event.preventDefault(); if (pending.current || googleBusy || !email.trim() || !password) return
  pending.current = true; generation.current = captureGeneration(); setBusy(true); setError(null); setReactivate(false)
  try {
   const auth = await loginWithPassword(email, password)
   if (active.current) { setPassword(''); navigate(accessDestination(auth.access.destination, new URLSearchParams(location.search).get('next')), { replace: true }) }
  } catch (failure) {
   if (!active.current) return
   const data = failure instanceof ApiError && failure.data && typeof failure.data === 'object' ? failure.data as Record<string, unknown> : {}
   if (data.authenticationMethod === 'GOOGLE') setError('googleOnly')
   else if (data.accountStatus === 'DEACTIVATED') { setError('deactivated'); setReactivate(true) }
   else if (data.maintenance === true) setError('maintenance')
   else setError(failure instanceof ApiError && failure.status === 401 ? 'credentials' : 'failed')
  } finally { pending.current = false; if (active.current) setBusy(false) }
 }
 return <form className="is-card is-col user-auth-card" onSubmit={(event) => void submit(event)}>
  <div className="user-heading"><h1 className="is-h1">{t('user.login.title')}</h1></div>
  <GoogleAuthControl label={t('user.google.loginButton')} disabled={busy} onBusyChange={setGoogleBusy} />
  <AuthDivider />
  {error ? <InlineAlert tone="danger" title={t(`user.login.${error}`)} /> : null}
  <TextField label={t('user.onboarding.email')} type="email" autoComplete="email" required value={email} onChange={(event) => setEmail(event.target.value)} />
  <TextField label={t('user.onboarding.password')} type="password" autoComplete="current-password" required value={password} onChange={(event) => setPassword(event.target.value)} />
  <Link href="/forgot-password">{t('user.login.forgot')}</Link>
  <Button fullWidth type="submit" variant="primary" busy={busy} disabled={googleBusy}>{t('user.login.title')}</Button>
  {reactivate ? <Link href="/reactivate">{t('user.login.reactivate')}</Link> : null}
  <p className="is-small user-auth-footer">{t('user.onboarding.noAccount')} <Link href="/register">{t('user.onboarding.register')}</Link></p>
 </form>
}
