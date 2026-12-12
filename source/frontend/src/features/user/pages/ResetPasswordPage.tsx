import '../user.css'
import { useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Button, InlineAlert, Link, TextField } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { authCoordinator } from '@/shared/authCoordinator'
import { installNewSession, resetPassword } from '../api'
import { accessDestination } from '../accessRouter'

export default function ResetPasswordPage() {
  const location = useLocation()
  return <ResetForm key={location.key} search={location.search} hash={location.hash} />
}
function ResetForm({ search, hash }: { search: string; hash: string }) {
  const { t } = useTranslation(), navigate = useNavigate()
  const [token, setToken] = useState<string | null>(() => {
    const values = [...new URLSearchParams(search).getAll('token'), ...new URLSearchParams(hash.slice(1)).getAll('token')]
    return values.length === 1 && /^[A-Za-z0-9_-]{43}$/.test(values[0]) ? values[0] : null
  })
  const [newPassword, setNew] = useState(''), [repeatPassword, setRepeat] = useState('')
  const [busy, setBusy] = useState(false), [error, setError] = useState<'invalid' | 'unknown' | 'committed' | null>(token ? null : 'invalid')
  const [fields, setFields] = useState<Record<string, string>>({})
  const active = useRef(false), pending = useRef(false), generation = useRef(authCoordinator.captureGeneration())
  useEffect(() => {
    active.current = true
    window.history.replaceState(window.history.state, '', '/reset-password')
    return () => { active.current = false }
  }, [])
  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (!token || pending.current || authCoordinator.captureGeneration() !== generation.current) return
    pending.current = true; setBusy(true); setError(null); setFields({})
    try {
      const auth = await resetPassword(token, newPassword, repeatPassword)
      if (!active.current || authCoordinator.captureGeneration() !== generation.current) return
      setToken(null); setNew(''); setRepeat('')
      let installed = false
      try { installed = await installNewSession(auth, generation.current) } catch { /* Reset committed; storage installation is a separate outcome. */ }
      if (!installed) { if (active.current) setError('committed'); return }
      if (active.current) navigate(accessDestination(auth.access.destination), { replace: true })
    } catch (failure) {
      if (!active.current || authCoordinator.captureGeneration() !== generation.current) return
      if (failure instanceof ApiError && failure.status < 500) {
        if ([400, 409, 410].includes(failure.status) && !failure.errors.length) { setToken(null); setError('invalid') }
        else { setFields(Object.fromEntries(failure.errors.filter((item) => ['newPassword', 'repeatPassword'].includes(item.field)).map((item) => [item.field, item.message]))); setError('unknown') }
      } else setError('unknown')
    } finally { pending.current = false; if (active.current) setBusy(false) }
  }
  return <form className="is-card is-col user-auth-card" onSubmit={(event) => void submit(event)}>
    <div className="user-heading"><h1 className="is-h1">{t('user.titles.reset')}</h1></div>
    {error ? <InlineAlert tone="danger" title={t(`user.reset.${error}`)} /> : null}
    {token ? <>
      <TextField label={t('user.password.new')} type="password" autoComplete="new-password" required value={newPassword} error={fields.newPassword} onChange={(event) => setNew(event.target.value)} />
      <TextField label={t('user.password.repeat')} type="password" autoComplete="new-password" required value={repeatPassword} error={fields.repeatPassword} onChange={(event) => setRepeat(event.target.value)} />
      <Button fullWidth type="submit" busy={busy}>{t('user.reset.complete')}</Button>
    </> : <Link href="/forgot-password">{t('user.reset.newLink')}</Link>}
    <Link className="user-auth-back" href="/login">{t('ui.header.login')}</Link>
  </form>
}
