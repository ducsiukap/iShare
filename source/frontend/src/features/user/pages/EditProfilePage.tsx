import '../user.css'
import { UserPage } from '@/app/layouts/UserPage'
import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Button, InlineAlert, Link, Select, TextArea, TextField } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { getEditProfile, updateProfile, type EditProfileView, type ProfilePatch } from '../api'
import { AvatarEditor } from '../components/AvatarEditor'
import { normalizeBio } from '../profileText'
import type { GradeLevel } from '../types'
function EditProfilePageContent() {
  const session = useSession()
  return <EditForm key={session.epoch} />
}
function EditForm() {
  const { t } = useTranslation(), navigate = useNavigate(), session = useSession()
  const [original, setOriginal] = useState<EditProfileView | null>(null), [draft, setDraft] = useState<EditProfileView | null>(null)
  const [error, setError] = useState<'load' | 'save' | 'unknown' | 'committed' | null>(null), [fields, setFields] = useState<Record<string, string>>({}), [busy, setBusy] = useState(false)
  const [avatarBusy, setAvatarBusy] = useState(false)
  const pending = useRef(false), active = useRef(false)
  useEffect(() => {
    active.current = true
    const controller = new AbortController(), epoch = session.epoch
    void getEditProfile(controller.signal).then((view) => {
      if (!controller.signal.aborted && authCoordinator.getSession().epoch === epoch) { setOriginal(view); setDraft(view) }
    }).catch(() => { if (!controller.signal.aborted && authCoordinator.getSession().epoch === epoch) setError('load') })
    return () => { active.current = false; controller.abort() }
  }, [session.epoch])
  async function submit(event: React.FormEvent) {
    event.preventDefault(); if (!draft || !original || pending.current || avatarBusy || !session.epoch) return
    const epoch = session.epoch, generation = authCoordinator.captureGeneration()
    const current = () => active.current && authCoordinator.getSession().epoch === epoch && authCoordinator.captureGeneration() === generation && authCoordinator.getSession().status === 'ready'
    const patch: ProfilePatch = {}
    for (const key of ['username', 'displayName', 'bio', 'gradeLevel'] as const) if (draft[key] !== original[key]) Object.assign(patch, { [key]: draft[key] })
    pending.current = true; setBusy(true); setError(null); setFields({})
    try {
      const result = await updateProfile(patch)
      if (!current()) return
      setOriginal(result.profile); setDraft(result.profile)
      const currentSession = authCoordinator.getSession()
      if (currentSession.user && currentSession.access) {
        let merged = false
        try { merged = await authCoordinator.mergeIfEpoch({ user: { ...currentSession.user, username: result.profile.username, displayName: result.profile.displayName }, access: currentSession.access }, epoch) } catch { /* Text save already committed; session update is separate. */ }
        if (!merged) { if (active.current) setError('committed'); return }
      }
      if (current()) navigate(result.canonicalProfilePath, { replace: true })
    } catch (failure) {
      if (!current()) return
      if (failure instanceof ApiError && failure.status < 500) {
        setFields(Object.fromEntries(failure.errors.filter((item) => ['username', 'displayName', 'bio', 'gradeLevel'].includes(item.field)).map((item) => [item.field, item.message]))); setError('save')
      } else setError('unknown')
    } finally { pending.current = false; if (active.current) setBusy(false) }
  }
  if (!draft || !original) return error ? <InlineAlert tone="danger" title={t('user.edit.load')} /> : <p role="status">{t('user.profile.loading')}</p>
  const change = (value: Partial<EditProfileView>) => setDraft({ ...draft, ...value })
  const count = normalizeBio(draft.bio).count
  return <form className="is-card is-col user-edit-card" onSubmit={(event) => void submit(event)}>
    <h1 className="is-h1">{t('user.profile.edit')}</h1>
    {error ? <InlineAlert tone="danger" title={t(`user.edit.${error}`)} /> : null}
    <AvatarEditor name={draft.displayName} src={draft.avatarUrl} onBusy={setAvatarBusy} onChanged={(url) => setDraft((current) => current ? { ...current, avatarUrl: url } : current)} />
    <TextField label={t('user.onboarding.displayName')} required value={draft.displayName} error={fields.displayName} onChange={(event) => change({ displayName: event.target.value })} />
    <TextField label={t('user.onboarding.username')} required value={draft.username} error={fields.username} onChange={(event) => change({ username: event.target.value })} />
    <TextArea label={t('user.onboarding.bio')} value={draft.bio} maxChars={155} characterCount={count} error={fields.bio ?? (count > 155 ? t('user.edit.bioLong') : undefined)} onChange={(event) => change({ bio: event.target.value })} />
    <Select label={t('user.onboarding.grade')} value={draft.gradeLevel ?? ''} error={fields.gradeLevel} onChange={(event) => change({ gradeLevel: event.target.value ? event.target.value as GradeLevel : null })} options={[{ value: '', label: t('user.onboarding.noGrade') }, ...(['GRADE_10', 'GRADE_11', 'GRADE_12'] as const).map((value) => ({ value, label: t(`enums.GradeLevel.${value}`) }))]} />
    <div className="is-row user-edit-actions"><Link href={`/u/${original.username}`}>{t('user.edit.cancel')}</Link><Button type="submit" variant="primary" busy={busy} disabled={count > 155 || avatarBusy}>{t('user.edit.saveButton')}</Button></div>
  </form>
}

export default function EditProfilePage() { return <UserPage><EditProfilePageContent /></UserPage> }
