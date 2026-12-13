import { useEffect, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import {
  Anchor,
  Button,
  ErrorState,
  InlineAlert,
  PageHeader,
  RadioGroup,
  SectionCard,
  Skeleton,
  Switch,
  TextArea,
  TextField,
  buttonClass,
  showToast,
} from '@/shared/ui'
import { getGroup, getGroupSettings, updateGroupSettings } from '../api'
import { GroupDeleteAction } from '../components/GroupDeleteAction'
import type { GroupPrivacy } from '../types'

export default function GroupSettingsPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { id } = useParams<{ id: string }>()
  const groupId = Number(id)

  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<unknown>(null)
  const [locked, setLocked] = useState(false)
  const [canDelete, setCanDelete] = useState(false)

  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [privacy, setPrivacy] = useState<GroupPrivacy>('PUBLIC')
  const [isPreApprovalOn, setIsPreApprovalOn] = useState(false)
  const [isAnonymousOn, setIsAnonymousOn] = useState(false)
  const [joinQuestion, setJoinQuestion] = useState('')
  const [fields, setFields] = useState<Record<string, string>>({})
  const [submitError, setSubmitError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let active = true
    async function loadSettings() {
      if (!Number.isInteger(groupId) || groupId <= 0) {
        setLoadError(new ApiError(404, t('group.view.notFoundTitle'), null))
        setLoading(false)
        return
      }
      setLoading(true)
      setLoadError(null)
      try {
        const grp = await getGroup(groupId)
        if (!active) return
        setLocked(grp.modState === 'LOCKED')
        setCanDelete(grp.allowedActions.includes('DELETE_GROUP'))

        if (grp.modState !== 'LOCKED') {
          const settings = await getGroupSettings(groupId)
          if (!active) return
          setName(settings.name)
          setDescription(settings.description ?? '')
          setPrivacy(settings.privacy)
          setIsPreApprovalOn(settings.isPreApprovalOn)
          setIsAnonymousOn(settings.isAnonymousOn)
          setJoinQuestion(settings.joinQuestion ?? '')
        } else {
          setName(grp.name)
          setDescription(grp.description ?? '')
          setPrivacy(grp.privacy)
          setIsPreApprovalOn(grp.isPreApprovalOn)
          setIsAnonymousOn(grp.isAnonymousOn)
        }
      } catch (err) {
        if (active) setLoadError(err)
      } finally {
        if (active) setLoading(false)
      }
    }
    void loadSettings()
    return () => {
      active = false
    }
  }, [groupId, t])

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    if (busy || locked) return
    const next: Record<string, string> = {}
    if (!name.trim()) next.name = t('group.create.nameRequired')
    else if (name.trim().length > 100) next.name = t('group.create.nameMax')
    if (description.trim().length > 500) next.description = t('group.create.descMax')
    if (joinQuestion.trim().length > 300) next.joinQuestion = t('group.create.joinQuestionMax')
    setFields(next)
    if (Object.keys(next).length > 0) return

    setBusy(true)
    setSubmitError(null)
    try {
      const updated = await updateGroupSettings(groupId, {
        name: name.trim(),
        description: description.trim() || null,
        privacy,
        isPreApprovalOn,
        isAnonymousOn,
        joinQuestion: joinQuestion.trim() || null,
      })
      setName(updated.name)
      setDescription(updated.description ?? '')
      setPrivacy(updated.privacy)
      setIsPreApprovalOn(updated.isPreApprovalOn)
      setIsAnonymousOn(updated.isAnonymousOn)
      setJoinQuestion(updated.joinQuestion ?? '')
      showToast({ tone: 'success', message: t('group.settings.savedToast') })
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.errors.length > 0) {
          const errs: Record<string, string> = {}
          for (const f of err.errors) errs[f.field] = f.message
          setFields(errs)
        } else {
          setSubmitError(err.message)
        }
      } else {
        setSubmitError(t('group.common.genericError'))
      }
    } finally {
      setBusy(false)
    }
  }

  if (loading) {
    return (
      <UserPage variant="two">
        <Skeleton variant="line" />
      </UserPage>
    )
  }

  if (loadError) {
    const apiErr = loadError instanceof ApiError ? loadError : null
    return (
      <UserPage variant="two">
        <ErrorState
          kind={apiErr?.status === 403 ? 'forbidden' : apiErr?.status === 404 ? 'not-found' : 'error'}
          title={apiErr?.message ?? t('group.view.notFoundTitle')}
          actions={
            <Anchor className={buttonClass('primary')} href="/groups">
              {t('group.directory.title')}
            </Anchor>
          }
        />
      </UserPage>
    )
  }

  return (
    <UserPage variant="two">
      <PageHeader title={t('group.settings.title')} subtitle={name} />

      {locked ? (
        <InlineAlert tone="warning" title={t('group.view.lockedTitle')}>
          {t('group.view.lockedText')}
        </InlineAlert>
      ) : null}

      <SectionCard>
        <form className="is-col app-gap-5" onSubmit={(e) => void handleSubmit(e)} noValidate>
          {submitError ? <InlineAlert tone="danger" title={submitError} /> : null}

          <TextField
            label={t('group.create.nameLabel')}
            value={name}
            disabled={locked}
            showCount
            maxLength={100}
            onChange={(e) => {
              setName(e.target.value)
              if (fields.name) setFields((p) => ({ ...p, name: '' }))
            }}
            error={fields.name || undefined}
          />

          <TextArea
            label={t('group.create.descLabel')}
            optional
            rows={2}
            value={description}
            disabled={locked}
            maxLength={500}
            onChange={(e) => {
              setDescription(e.target.value)
              if (fields.description) setFields((p) => ({ ...p, description: '' }))
            }}
            error={fields.description || undefined}
          />

          <RadioGroup
            legend={t('group.create.privacyLegend')}
            name="settings-privacy"
            value={privacy}
            disabled={locked}
            onChange={(v) => setPrivacy(v as GroupPrivacy)}
            options={[
              { value: 'PUBLIC', label: t('ui.group.public') },
              { value: 'PRIVATE', label: t('ui.group.private') },
            ]}
          />

          <Switch
            label={t('group.create.preApprovalLabel')}
            checked={isPreApprovalOn}
            disabled={locked}
            onCheckedChange={setIsPreApprovalOn}
          />

          <Switch
            label={t('group.create.anonymousLabel')}
            description={t('group.settings.anonymousDesc')}
            checked={isAnonymousOn}
            disabled={locked}
            onCheckedChange={setIsAnonymousOn}
          />

          <TextArea
            label={t('group.create.joinQuestionLabel')}
            optional
            rows={2}
            value={joinQuestion}
            disabled={locked}
            onChange={(e) => {
              setJoinQuestion(e.target.value)
              if (fields.joinQuestion) setFields((p) => ({ ...p, joinQuestion: '' }))
            }}
            error={fields.joinQuestion || undefined}
          />

          <div className="is-row app-justify-between">
            <div>
              {canDelete ? (
                <GroupDeleteAction
                  groupId={groupId}
                  disabled={locked || busy}
                  onDeleted={() => navigate('/groups')}
                />
              ) : null}
            </div>
            <div className="is-row app-gap-2">
              <Button
                type="button"
                variant="ghost"
                disabled={busy}
                onClick={() => navigate(`/g/${groupId}`)}
              >
                {t('group.common.cancel')}
              </Button>
              <Button type="submit" variant="primary" busy={busy} disabled={locked}>
                {t('group.settings.save')}
              </Button>
            </div>
          </div>
        </form>
      </SectionCard>
    </UserPage>
  )
}
