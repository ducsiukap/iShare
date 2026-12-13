import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError, checkUpload } from '@/shared/api'
import {
  Attachment,
  Button,
  Dialog,
  FileDrop,
  InlineAlert,
  RadioGroup,
  TextArea,
  showToast,
} from '@/shared/ui'
import { submitContentReport } from '../api'

const CONTENT_REASONS = [
  'SPAM',
  'MISINFORMATION',
  'PLAGIARISM',
  'HARASSMENT',
  'HATE',
  'SEXUAL',
  'VIOLENCE',
  'OTHER',
] as const

const MAX_EVIDENCES = 3

export interface ReportContentDialogProps {
  targetType: 'POST' | 'COMMENT'
  targetId: number
  onClose: () => void
}

export function ReportContentDialog({ targetType, targetId, onClose }: ReportContentDialogProps) {
  const { t } = useTranslation()
  const [reason, setReason] = useState<string>('SPAM')
  const [description, setDescription] = useState('')
  const [evidences, setEvidences] = useState<File[]>([])
  const [evidenceError, setEvidenceError] = useState<string | null>(null)
  const [touched, setTouched] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const missingDescription = touched && reason === 'OTHER' && description.trim() === ''

  function handleFiles(incoming: File[]) {
    const next = [...evidences]
    let problem: string | null = null
    for (const file of incoming) {
      if (next.length >= MAX_EVIDENCES) {
        problem = t('administration.report.evidence.tooMany', { max: MAX_EVIDENCES })
        break
      }
      const check = checkUpload(file, ['image'])
      if (check !== null) {
        problem = t('administration.report.evidence.invalid')
        continue
      }
      next.push(file)
    }
    setEvidences(next)
    setEvidenceError(problem)
  }

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setTouched(true)
    if (reason === 'OTHER' && description.trim() === '') return
    if (busy) return
    setBusy(true)
    setError(null)
    try {
      await submitContentReport(
        targetType,
        targetId,
        reason,
        description.trim() === '' ? null : description.trim(),
        evidences,
      )
      showToast({ message: t('administration.report.thanks') })
      onClose()
    } catch (failure) {
      setError(
        failure instanceof ApiError
          ? failure.message
          : t('administration.report.error.UNKNOWN'),
      )
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog
      open
      onClose={() => !busy && onClose()}
      title={t('administration.report.title')}
      closeLabel={t('ui.close')}
      footer={
        <>
          <Button onClick={() => !busy && onClose()} disabled={busy}>
            {t('administration.report.cancel')}
          </Button>
          <Button type="submit" form="report-content-form" variant="primary" busy={busy}>
            {t('administration.report.submit')}
          </Button>
        </>
      }
    >
      <form
        id="report-content-form"
        className="is-col app-gap-4"
        onSubmit={(e) => void handleSubmit(e)}
        noValidate
      >
        <RadioGroup
          legend={t('administration.report.reason')}
          name="report-content-reason"
          options={CONTENT_REASONS.map((r) => ({
            value: r,
            label: t(`enums.ReportReason.${r}`),
          }))}
          value={reason}
          onChange={setReason}
          disabled={busy}
        />
        <TextArea
          label={t('administration.report.description')}
          hint={t('administration.report.descriptionHint')}
          value={description}
          rows={3}
          onChange={(e) => setDescription(e.target.value)}
          error={missingDescription ? t('administration.report.descriptionRequired') : undefined}
          disabled={busy}
        />
        <div className="is-col app-gap-2">
          <span className="is-label">{t('administration.report.evidence.label')}</span>
          {evidences.length < MAX_EVIDENCES ? (
            <FileDrop
              accept="image/*"
              multiple
              disabled={busy}
              onFiles={handleFiles}
            />
          ) : null}
          {evidenceError ? <InlineAlert tone="warning" title={evidenceError} /> : null}
          {evidences.map((file, idx) => (
            <Attachment
              key={`${file.name}-${idx}`}
              file={{ id: String(idx), name: file.name, kind: 'image', size: file.size }}
              editable
              onRemove={() => setEvidences((prev) => prev.filter((_, i) => i !== idx))}
            />
          ))}
        </div>
        {error ? <InlineAlert tone="danger" title={error} /> : null}
      </form>
    </Dialog>
  )
}
