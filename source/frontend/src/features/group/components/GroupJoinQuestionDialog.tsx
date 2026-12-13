import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { Button, Dialog, InlineAlert, TextArea } from '@/shared/ui'
import { joinGroup } from '../api'
import type { JoinOutcome } from '../types'

export interface GroupJoinQuestionDialogProps {
  open: boolean
  groupId: number
  groupName: string
  joinQuestion: string | null
  onClose: () => void
  onSuccess: (outcome: JoinOutcome) => void
}

export function GroupJoinQuestionDialog({
  open,
  groupId,
  groupName,
  joinQuestion,
  onClose,
  onSuccess,
}: GroupJoinQuestionDialogProps) {
  const { t } = useTranslation()
  const [answer, setAnswer] = useState('')
  const [fieldError, setFieldError] = useState<string | null>(null)
  const [submitError, setSubmitError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (open) {
      setAnswer('')
      setFieldError(null)
      setSubmitError(null)
    }
  }, [open, groupId])

  async function handleSubmit() {
    const trimmed = answer.trim()
    if (!trimmed) {
      setFieldError(t('group.dialogs.joinAnswerRequired'))
      return
    }
    setFieldError(null)
    setSubmitError(null)
    setBusy(true)
    try {
      const outcome = await joinGroup(groupId, { answer: trimmed })
      onSuccess(outcome)
    } catch (err) {
      if (err instanceof ApiError) {
        const answerErr = err.errors.find((e) => e.field === 'answer')
        if (answerErr) setFieldError(answerErr.message)
        else setSubmitError(err.message)
      } else {
        setSubmitError(t('group.common.genericError'))
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={t('group.dialogs.joinTitle', { name: groupName })}
      footer={
        <>
          <Button type="button" variant="ghost" onClick={onClose} disabled={busy}>
            {t('group.common.cancel')}
          </Button>
          <Button type="button" variant="primary" onClick={() => void handleSubmit()} busy={busy}>
            {t('group.dialogs.joinSubmit')}
          </Button>
        </>
      }
    >
      <div className="is-col app-gap-4">
        {submitError ? <InlineAlert tone="danger" title={submitError} /> : null}
        <TextArea
          label={joinQuestion?.trim() || t('group.dialogs.joinDefaultQuestion')}
          rows={3}
          value={answer}
          onChange={(e) => {
            setAnswer(e.target.value)
            if (fieldError) setFieldError(null)
          }}
          error={fieldError ?? undefined}
          hint={t('group.dialogs.joinHint')}
        />
      </div>
    </Dialog>
  )
}
