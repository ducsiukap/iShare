import '../user.css'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Button, InlineAlert, Link, TextField } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { requestPasswordReset, type ResetRequestView } from '../api'
export default function ForgotPasswordPage() {
  const { t } = useTranslation()
  const [email, setEmail] = useState(''), [view, setView] = useState<ResetRequestView | null>(null)
  const [busy, setBusy] = useState(false), [error, setError] = useState(false), [fieldError, setFieldError] = useState<string>()
  const active = useRef(false), pending = useRef(false)
  useEffect(() => { active.current = true; return () => { active.current = false } }, [])
  async function submit(event: React.FormEvent) {
    event.preventDefault(); if (pending.current) return
    pending.current = true; setBusy(true); setError(false); setFieldError(undefined); setView(null)
    try { const result = await requestPasswordReset(email); if (active.current) setView(result) }
    catch (failure) { if (active.current) { setError(true); if (failure instanceof ApiError) setFieldError(failure.errors.find((item) => item.field === 'email')?.message) } }
    finally { pending.current = false; if (active.current) setBusy(false) }
  }
  return <form className="is-card is-col user-auth-card" onSubmit={(event) => void submit(event)}>
    <div className="user-heading"><h1 className="is-h1">{t('user.titles.forgot')}</h1><p className="is-muted">{t('user.layout.forgotIntro')}</p></div>
    {error ? <InlineAlert tone="danger" title={t('user.reset.requestUnknown')} /> : null}
    {view ? <InlineAlert tone="info" title={t(`user.reset.${view.next}`)} /> : null}
    <TextField label={t('user.password.email')} type="email" autoComplete="email" required value={email} error={fieldError} onChange={(event) => { setEmail(event.target.value); setView(null) }} />
    <Button fullWidth type="submit" busy={busy}>{t('user.reset.send')}</Button>
    {view?.next === 'REACTIVATE' ? <Link href="/reactivate">{t('user.reset.reactivate')}</Link> : null}
    <Link className="user-auth-back" href="/login">{t('ui.header.login')}</Link>
  </form>
}
