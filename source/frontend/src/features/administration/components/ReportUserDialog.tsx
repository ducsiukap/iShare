import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { LeaveGuard } from '@/shared/LeaveGuard'
import { Attachment, Button, Dialog, FileDrop, InlineAlert, RadioGroup, TextArea, showToast } from '@/shared/ui'
import { useSubmitReportMutation } from '../api'
import { DiscardConfirm } from './DiscardConfirm'
import { addEvidence, MAX_EVIDENCES, reportErrorKey, type EvidenceProblem } from '../model'
import type { ReportReason } from '../types'

/** Hai lý do dành cho báo cáo tài khoản (BR-M08-02). */
const REASONS: ReportReason[] = ['SYSTEMATIC_HARASSMENT', 'OTHER']

/** Hộp thoại báo cáo một tài khoản (SCR-M08-01, đối tượng người dùng). Người báo cáo chỉ nhận lời cảm ơn. */
export function ReportUserDialog({ userId, onClose }: { userId: number; onClose: () => void }) {
  const { t } = useTranslation()
  const submit = useSubmitReportMutation()
  const [reason, setReason] = useState<ReportReason>('SYSTEMATIC_HARASSMENT')
  const [description, setDescription] = useState('')
  const [evidences, setEvidences] = useState<File[]>([])
  const [problems, setProblems] = useState<EvidenceProblem[]>([])
  const [touched, setTouched] = useState(false)
  const [askDiscard, setAskDiscard] = useState(false)
  const dirty = reason !== 'SYSTEMATIC_HARASSMENT' || description.trim() !== '' || evidences.length > 0
  const [error, setError] = useState<ReturnType<typeof reportErrorKey> | null>(null)
  const missing = touched && reason === 'OTHER' && description.trim() === ''

  /** Đóng bằng Esc, nút X, bấm nền hay Hủy: còn nội dung đã nhập thì hỏi lại trước khi bỏ. */
  function requestClose() {
    if (submit.isPending) return
    if (dirty) setAskDiscard(true)
    else onClose()
  }

  function onFiles(incoming: File[]) {
    const next = addEvidence(evidences, incoming)
    setEvidences(next.files)
    setProblems(next.problems)
  }

  function onSubmit(event: FormEvent) {
    event.preventDefault()
    setTouched(true)
    if (reason === 'OTHER' && description.trim() === '') return
    setError(null)
    submit.mutate(
      { targetId: userId, reason, description: description.trim() === '' ? null : description.trim(), evidences },
      {
        onSuccess: () => {
          showToast({ message: t('administration.report.thanks') })
          onClose()
        },
        onError: (e) => setError(reportErrorKey(e)),
      },
    )
  }

  return (
    <>
    <Dialog
      open
      onClose={requestClose}
      title={t('administration.report.title')}
      closeLabel={t('ui.close')}
      footer={
        <>
          <Button onClick={requestClose} disabled={submit.isPending}>{t('administration.report.cancel')}</Button>
          <Button type="submit" form="report-user-form" variant="primary" busy={submit.isPending}>{t('administration.report.submit')}</Button>
        </>
      }
    >
      <form id="report-user-form" className="is-col" onSubmit={onSubmit} noValidate>
        <RadioGroup
          legend={t('administration.report.reason')}
          name="report-reason"
          options={REASONS.map((r) => ({ value: r, label: t(`enums.ReportReason.${r}`) }))}
          value={reason}
          onChange={(v) => setReason(v as ReportReason)}
          disabled={submit.isPending}
        />
        <TextArea
          label={t('administration.report.description')}
          hint={t('administration.report.descriptionHint')}
          value={description}
          rows={4}
          onChange={(e) => setDescription(e.target.value)}
          error={missing ? t('administration.report.descriptionRequired') : undefined}
          disabled={submit.isPending}
        />
        <div className="is-col">
          <span className="is-label">{t('administration.report.evidence.label')}</span>
          <FileDrop
            accept="image/jpeg,image/png,image/webp"
            hint={t('administration.report.evidence.hint', { max: MAX_EVIDENCES })}
            error={problems.map((p) => t(`administration.report.evidence.${p.code}`, { name: p.name, max: MAX_EVIDENCES }))}
            onFiles={onFiles}
            disabled={submit.isPending || evidences.length >= MAX_EVIDENCES}
          />
          {evidences.map((file, i) => (
            <Attachment
              key={`${file.name}-${i}`}
              file={{ id: String(i), name: file.name, kind: 'image', size: file.size }}
              editable
              onRemove={() => { setEvidences(evidences.filter((_, j) => j !== i)); setProblems([]) }}
            />
          ))}
        </div>
        {error ? <InlineAlert tone="danger" title={t(`administration.report.errors.${error}`)} /> : null}
      </form>
    </Dialog>
    {askDiscard ? <DiscardConfirm onStay={() => setAskDiscard(false)} onDiscard={onClose} /> : null}
    <LeaveGuard active={dirty && !submit.isPending} confirm={({ proceed, stay }) => <DiscardConfirm onStay={stay} onDiscard={proceed} />} />
    </>
  )
}
