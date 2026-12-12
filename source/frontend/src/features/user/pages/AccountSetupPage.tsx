import '../user.css'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { StepIndicator, Button, InlineAlert, Select, TextArea, TextField } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { completeAccountSetup } from '../api'
import { AvatarEditor } from '../components/AvatarEditor'
import type { GradeLevel } from '../types'

export default function AccountSetupPage() {
  const { epoch } = useSession()
  return <AccountSetupForm key={epoch} />
}
function AccountSetupForm() {
  const { t } = useTranslation(), navigate = useNavigate(), session = useSession()
  const [username, setUsername] = useState(''), [displayName, setDisplayName] = useState(''), [bio, setBio] = useState('')
  const [grade, setGrade] = useState(''), [busy, setBusy] = useState(false), [error, setError] = useState(false)
  const [fields, setFields] = useState<Record<string, string>>({})
  const [avatarBusy, setAvatarBusy] = useState(false)
  const active = useRef(false), pending = useRef(false)
  useEffect(() => { active.current = true; return () => { active.current = false } }, [])
  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (!session.epoch || pending.current || avatarBusy) return
    const epoch = session.epoch
    pending.current = true; setBusy(true); setError(false); setFields({})
    try {
      const snapshot = await completeAccountSetup({ username, displayName, bio, gradeLevel: grade ? grade as GradeLevel : null })
      if (!active.current || authCoordinator.getSession().epoch !== epoch) return
      const applied = await authCoordinator.mergeIfEpoch(snapshot, epoch)
      if (!active.current || authCoordinator.getSession().epoch !== epoch) return
      if (!applied) setError(true)
      else if (snapshot.access.destination === 'APP') navigate('/', { replace: true })
    } catch (failure) {
      if (!active.current || authCoordinator.getSession().epoch !== epoch) return
      if (failure instanceof ApiError) setFields(failure.status === 409 && failure.errors.length === 0
        ? { username: t('user.onboarding.usernameTaken') }
        : Object.fromEntries(failure.errors.map((item) => [item.field, item.message])))
      setError(true)
    } finally { pending.current = false; if (active.current) setBusy(false) }
  }
  return <form className="is-card is-col user-auth-card" onSubmit={(event) => void submit(event)}>
    <StepIndicator steps={[t('user.onboarding.stepAccount'), t('user.onboarding.stepVerify'), t('user.onboarding.stepProfile')]} current={2} label={t('user.onboarding.stepsLabel')} />
    <div className="user-heading"><h1 className="is-h1">{t('user.titles.setup')}</h1></div>
    <AvatarEditor name={displayName || username} src={session.user?.avatarUrl} onBusy={setAvatarBusy} />
    {error ? <InlineAlert tone="danger" title={t('ui.error.error.title')} /> : null}
    <TextField label={t('user.onboarding.username')} autoComplete="username" value={username} required error={fields.username} onChange={(event) => setUsername(event.target.value)} />
    <TextField label={t('user.onboarding.displayName')} autoComplete="nickname" value={displayName} required error={fields.displayName} onChange={(event) => setDisplayName(event.target.value)} />
    <TextArea label={t('user.onboarding.bio')} value={bio} optional maxChars={155} hint={t('user.onboarding.bioHint')} error={fields.bio} onChange={(event) => setBio(event.target.value)} />
    <Select label={t('user.onboarding.grade')} value={grade} optional error={fields.gradeLevel} onChange={(event) => setGrade(event.target.value)} options={[
      { value: '', label: t('user.onboarding.noGrade') }, ...(['GRADE_10', 'GRADE_11', 'GRADE_12'] as const).map((value) => ({ value, label: t(`enums.GradeLevel.${value}`) })),
    ]} />
    <Button fullWidth type="submit" variant="primary" busy={busy} disabled={avatarBusy}>{t('user.onboarding.complete')}</Button>
  </form>
}
