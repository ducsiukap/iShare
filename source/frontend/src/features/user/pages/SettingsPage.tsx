import '../user.css'
import { UserPage } from '@/app/layouts/UserPage'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Button, InlineAlert, TextField, showToast } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { DeactivateAccountAction } from '../components/DeactivateAccountAction'
import { changePassword, getPasswordSettings, type SettingsPasswordView } from '../api'

function SettingsPageContent() {
  const { epoch } = useSession()
  return <PasswordSettings key={epoch} />
}
function PasswordSettings() {
  const { t } = useTranslation(), session = useSession()
  const [settings, setSettings] = useState<SettingsPasswordView | null>(null), [loadError, setLoadError] = useState(false)
  const [oldPassword, setOld] = useState(''), [newPassword, setNew] = useState(''), [repeatPassword, setRepeat] = useState('')
  const [busy, setBusy] = useState(false), [feedback, setFeedback] = useState<'success' | 'error' | 'unknown' | null>(null)
  const [fields, setFields] = useState<Record<string, string>>({})
  const active = useRef(false), pending = useRef(false)
  useEffect(() => {
    active.current = true
    const controller = new AbortController(), epoch = session.epoch
    void getPasswordSettings(controller.signal).then((view) => {
      if (active.current && !controller.signal.aborted && authCoordinator.getSession().epoch === epoch) setSettings(view)
    }).catch(() => { if (active.current && !controller.signal.aborted && authCoordinator.getSession().epoch === epoch) setLoadError(true) })
    return () => { active.current = false; controller.abort() }
  }, [session.epoch])
  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (pending.current || !settings?.hasPassword || !session.epoch) return
    const epoch = session.epoch, generation = authCoordinator.captureGeneration()
    const current = () => active.current && authCoordinator.getSession().status === 'ready' && authCoordinator.getSession().epoch === epoch && authCoordinator.captureGeneration() === generation
    pending.current = true; setBusy(true); setFeedback(null); setFields({})
    try {
      await changePassword({ oldPassword, newPassword, repeatPassword })
      if (!current()) return
      setOld(''); setNew(''); setRepeat(''); setFeedback(null)
      showToast({ tone: 'success', message: t('user.password.success') })
    } catch (failure) {
      if (!current()) return
      if (failure instanceof ApiError && failure.status < 500) {
        setFields(Object.fromEntries(failure.errors.filter((item) => ['oldPassword', 'newPassword', 'repeatPassword'].includes(item.field)).map((item) => [item.field, item.message])))
        setFeedback('error')
      } else setFeedback('unknown')
    } finally { pending.current = false; if (current()) setBusy(false) }
  }
  return <section className="is-col">
    <h1 className="is-h1">{t('user.titles.settings')}</h1>
    {loadError ? <InlineAlert tone="danger" title={t('user.password.loadError')} /> : !settings ? <p>{t('user.password.loading')}</p> : <>
      <section className="is-card is-col user-settings-section">
      <h2 className="is-label">{t('user.layout.settingsLogin')}</h2>
      <TextField label={t('user.password.email')} value={settings.email} readOnly />
      <p>{t('user.password.method')}: {t(settings.hasPassword ? settings.hasGoogle ? 'user.password.both' : 'user.password.local' : 'user.password.google')}</p>
      </section>
      {settings.hasPassword ? <form className="is-card is-col user-settings-section" onSubmit={(event) => void submit(event)}>
        <h2 className="is-label">{t('user.layout.changePassword')}</h2>
        {feedback ? <InlineAlert tone="danger" title={t(`user.password.${feedback}`)} /> : null}
        <TextField label={t('user.password.old')} type="password" autoComplete="current-password" required value={oldPassword} error={fields.oldPassword} onChange={(event) => setOld(event.target.value)} />
        <TextField label={t('user.password.new')} type="password" autoComplete="new-password" required value={newPassword} error={fields.newPassword} onChange={(event) => setNew(event.target.value)} />
        <TextField label={t('user.password.repeat')} type="password" autoComplete="new-password" required value={repeatPassword} error={fields.repeatPassword} onChange={(event) => setRepeat(event.target.value)} />
        <p className="is-small is-muted app-m-0">{t('user.layout.changeNotice')}</p>
        <Button type="submit" variant="primary" busy={busy}>{t('user.password.change')}</Button>
      </form> : null}
    </>}
    <section className="is-card is-col user-settings-section">
      <h2 className="is-label">{t('user.policy.deactivate')}</h2>
      <p className="app-m-0">{t('user.layout.deactivateIntro')}</p>
      <DeactivateAccountAction />
    </section>
  </section>
}

export default function SettingsPage() { return <UserPage><SettingsPageContent /></UserPage> }
