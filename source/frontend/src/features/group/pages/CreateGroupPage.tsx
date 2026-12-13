import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import {
  Button,
  InlineAlert,
  PageHeader,
  RadioGroup,
  SectionCard,
  Switch,
  TextArea,
  TextField,
} from '@/shared/ui'
import { createGroup } from '../api'
import type { GroupPrivacy } from '../types'

export default function CreateGroupPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()

  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [privacy, setPrivacy] = useState<GroupPrivacy>('PUBLIC')
  const [isPreApprovalOn, setIsPreApprovalOn] = useState(false)
  const [isAnonymousOn, setIsAnonymousOn] = useState(false)
  const [joinQuestion, setJoinQuestion] = useState('')
  const [fields, setFields] = useState<Record<string, string>>({})
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  function validate(): boolean {
    const next: Record<string, string> = {}
    const trimmedName = name.trim()
    if (!trimmedName) next.name = t('group.create.nameRequired')
    else if (trimmedName.length > 100) next.name = t('group.create.nameMax')

    if (description.trim().length > 500) next.description = t('group.create.descMax')
    if (joinQuestion.trim().length > 300) next.joinQuestion = t('group.create.joinQuestionMax')

    setFields(next)
    return Object.keys(next).length === 0
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    if (busy || !validate()) return
    setBusy(true)
    setError(null)
    try {
      const created = await createGroup({
        name: name.trim(),
        description: description.trim() || null,
        privacy,
        isPreApprovalOn,
        isAnonymousOn,
        joinQuestion: joinQuestion.trim() || null,
      })
      navigate(`/g/${created.id}`)
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.errors.length > 0) {
          const next: Record<string, string> = {}
          for (const f of err.errors) next[f.field] = f.message
          setFields(next)
        } else {
          setError(err.message)
        }
      } else {
        setError(t('group.common.genericError'))
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <UserPage variant="two">
      <PageHeader title={t('group.create.title')} />

      <SectionCard>
        <form className="is-col app-gap-5" onSubmit={(e) => void handleSubmit(e)} noValidate>
          {error ? <InlineAlert tone="danger" title={error} /> : null}

          <TextField
            label={t('group.create.nameLabel')}
            value={name}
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
            rows={3}
            value={description}
            maxLength={500}
            onChange={(e) => {
              setDescription(e.target.value)
              if (fields.description) setFields((p) => ({ ...p, description: '' }))
            }}
            error={fields.description || undefined}
          />

          <RadioGroup
            legend={t('group.create.privacyLegend')}
            name="group-privacy"
            value={privacy}
            onChange={(v) => setPrivacy(v as GroupPrivacy)}
            options={[
              { value: 'PUBLIC', label: t('group.create.publicOption') },
              { value: 'PRIVATE', label: t('group.create.privateOption') },
            ]}
          />

          <Switch
            label={t('group.create.preApprovalLabel')}
            description={t('group.create.preApprovalDesc')}
            checked={isPreApprovalOn}
            onCheckedChange={setIsPreApprovalOn}
          />

          <Switch
            label={t('group.create.anonymousLabel')}
            description={t('group.create.anonymousDesc')}
            checked={isAnonymousOn}
            onCheckedChange={setIsAnonymousOn}
          />

          <TextArea
            label={t('group.create.joinQuestionLabel')}
            optional
            rows={2}
            placeholder={t('group.create.joinQuestionPlaceholder')}
            value={joinQuestion}
            onChange={(e) => {
              setJoinQuestion(e.target.value)
              if (fields.joinQuestion) setFields((p) => ({ ...p, joinQuestion: '' }))
            }}
            error={fields.joinQuestion || undefined}
          />

          <div className="is-row app-gap-2 app-justify-end">
            <Button
              type="button"
              variant="ghost"
              disabled={busy}
              onClick={() => navigate('/groups')}
            >
              {t('group.common.cancel')}
            </Button>
            <Button type="submit" variant="primary" busy={busy}>
              {t('group.create.submit')}
            </Button>
          </div>
        </form>
      </SectionCard>
    </UserPage>
  )
}
