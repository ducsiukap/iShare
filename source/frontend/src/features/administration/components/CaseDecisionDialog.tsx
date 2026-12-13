import { useState, type FormEvent, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Button, Dialog, InlineAlert, RadioGroup, TextArea, type RadioOption } from '@/shared/ui'
import { formatDateTime } from '@/shared/format'
import { tEnum } from '@/shared/i18n'
import { canConfirm, emptyDraft, isDirty, needsRepeatConfirm, type CaseErrorKey } from '../model'
import { DiscardConfirm } from './DiscardConfirm'
import { Person } from './Person'
import type { CaseView, DecisionDraft, DialogMode } from '../types'

export interface CaseDecisionDialogProps {
  mode: DialogMode
  /** Người bị cảnh cáo (chỉ với WARN). */
  userId?: number | null
  view: CaseView
  submitting: boolean
  /** Lỗi của lần gửi trước; hộp thoại giữ nguyên dữ liệu đã nhập. */
  error: CaseErrorKey | null
  onConfirm: (draft: DecisionDraft) => void
  onCancel: () => void
}

/** Lý do cho một biện pháp hoặc cho kết luận vụ (SCR-M08-04). Thiếu lý do thì không gửi được. */
export function CaseDecisionDialog({ mode, userId = null, view, submitting, error, onConfirm, onCancel }: CaseDecisionDialogProps) {
  const { t } = useTranslation()
  const [initial] = useState<DecisionDraft>(() => emptyDraft(mode, view, userId))
  const [draft, setDraft] = useState<DecisionDraft>(initial)
  const [askDiscard, setAskDiscard] = useState(false)
  const dirty = isDirty(draft, initial)
  const [touched, setTouched] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const reasonMissing = touched && draft.reason.trim() === ''

  /** Đóng bằng Esc, nút X, bấm nền hay Hủy: còn nội dung đã nhập thì hỏi lại trước khi bỏ. */
  function requestClose() {
    if (submitting) return
    if (dirty) setAskDiscard(true)
    else onCancel()
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    setTouched(true)
    if (!canConfirm(draft)) return
    // Cảnh cáo lại một người đã bị cảnh cáo trong vụ này: cho xem những lần trước và hỏi lại một lần (làm lại một hành động).
    if (mode === 'WARN' && !confirming && needsRepeatConfirm(chosen)) {
      setConfirming(true)
      return
    }
    onConfirm({ ...draft, reason: draft.reason.trim() })
  }

  const allowed = view.allowedActions
  const chosen = allowed.warnSubjects.find((w) => w.userId === draft.userId)
  let choices: ReactNode = null
  if (mode === 'WARN') {
    // Một người cho mỗi lần cảnh cáo: người bị báo cáo từ nút Cảnh cáo, người báo cáo từ menu "…" ở dòng báo cáo của họ.
    choices = chosen ? (
      <div className="is-col">
        <Person person={chosen.person} size="md" username />
        <p className="is-muted">
          {t('administration.dialog.warn.standing', {
            role: t(`administration.dialog.warn.role.${chosen.role}`),
            level: tEnum('WarningLevel', chosen.warningLevel),
            count: chosen.warningCount,
          })}
          {chosen.priorWarnings.length > 0 ? t('administration.dialog.warn.alreadyInCase', { count: chosen.priorWarnings.length }) : ''}
        </p>
      </div>
    ) : null
  } else if (mode === 'BAN') {
    // Hiện đúng kết quả của từng lựa chọn (ban bao lâu theo số lần đã bị ban), không giải thích luật leo thang.
    const preview = allowed.banPreview
    const previous = preview
      ? preview.previousBans > 0 ? t('administration.dialog.ban.previous', { count: preview.previousBans }) : t('administration.dialog.ban.never')
      : undefined
    const days = preview?.escalatingDays ?? null
    const options: RadioOption[] =
      preview && days === null
        ? [{ value: 'PERMANENT', label: t('administration.dialog.ban.permanent'), description: previous }]
        : [
            { value: 'ESCALATING', label: days === null ? t('administration.dialog.ban.plain') : t('administration.dialog.ban.days', { days }), description: previous },
            { value: 'PERMANENT', label: t('administration.dialog.ban.permanent') },
          ]
    choices = (
      <RadioGroup
        legend={t('administration.dialog.ban.kind')}
        name="ban-kind"
        options={options}
        value={draft.choice}
        onChange={(v) => setDraft({ ...draft, choice: v })}
        disabled={submitting}
      />
    )
  } else {
    choices = (
      <RadioGroup
        legend={t('administration.dialog.conclude.choice')}
        name="conclude-choice"
        options={[
          {
            value: 'ACTION_TAKEN',
            label: t('administration.dialog.conclude.actionTaken'),
            description: allowed.canConcludeActionTaken ? undefined : t('administration.dialog.conclude.banFirst'),
            disabled: !allowed.canConcludeActionTaken,
          },
          { value: 'DISMISSED', label: t('administration.dialog.conclude.dismissed') },
        ]}
        value={draft.choice}
        onChange={(v) => setDraft({ ...draft, choice: v })}
        disabled={submitting}
      />
    )
  }

  return (
    <>
    <Dialog
      open
      onClose={requestClose}
      title={mode === 'WARN' && chosen ? t('administration.dialog.WARN.titleFor', { name: chosen.displayName }) : t(`administration.dialog.${mode}.title`)}
      closeLabel={t('ui.close')}
      footer={
        <>
          {confirming ? (
            <>
              <Button onClick={() => setConfirming(false)} disabled={submitting}>{t('administration.dialog.warn.back')}</Button>
              <Button type="submit" form="case-decision-form" variant="primary" busy={submitting}>{t('administration.dialog.warn.again')}</Button>
            </>
          ) : (
            <>
              <Button onClick={requestClose} disabled={submitting}>{t('administration.dialog.cancel')}</Button>
              <Button type="submit" form="case-decision-form" variant={mode === 'BAN' ? 'danger' : 'primary'} busy={submitting}>
                {t('administration.dialog.confirm')}
              </Button>
            </>
          )}
        </>
      }
    >
      <form id="case-decision-form" className="is-col" onSubmit={submit} noValidate>
        {confirming && chosen ? (
          <div className="is-col" aria-live="polite">
            <InlineAlert tone="warning" title={t('administration.dialog.warn.repeatTitle', { name: chosen.displayName, count: chosen.priorWarnings.length })}>
              {chosen.atCeiling
                ? t('administration.dialog.warn.repeatCeiling', { level: tEnum('WarningLevel', chosen.warningLevel), count: chosen.warningCount })
                : t('administration.dialog.warn.repeatNext', {
                    level: tEnum('WarningLevel', chosen.warningLevel),
                    count: chosen.warningCount,
                    next: tEnum('WarningLevel', chosen.nextLevel ?? chosen.warningLevel),
                    nextCount: chosen.warningCount + 1,
                  })}
            </InlineAlert>
            <ul className="app-prior-list">
              {chosen.priorWarnings.map((p, i) => (
                <li key={i}>
                  <span className="is-strong">{formatDateTime(p.issuedAt)}</span>
                  {' · '}
                  {p.issuedByName ?? t('ui.avatar.deleted')}
                  {' · '}
                  {t('administration.dialog.warn.priorLevel', { level: tEnum('WarningLevel', p.levelAfter) })}
                  <br />
                  <span>{p.reason}</span>
                </li>
              ))}
            </ul>
            <p className="is-muted">{t('administration.dialog.warn.yourReason', { reason: draft.reason.trim() })}</p>
          </div>
        ) : null}
        {confirming ? null : (
        <div className="is-col">
        {choices}
        <TextArea
          label={t('administration.dialog.reason')}
          value={draft.reason}
          rows={4}
          onChange={(e) => setDraft({ ...draft, reason: e.target.value })}
          error={reasonMissing ? t('administration.dialog.reasonRequired') : undefined}
          disabled={submitting}
        />
        </div>
        )}
        {error ? <InlineAlert tone="danger" title={t(`administration.errors.${error}`)} /> : null}
      </form>
    </Dialog>
    {askDiscard ? <DiscardConfirm onStay={() => setAskDiscard(false)} onDiscard={onCancel} /> : null}
    </>
  )
}
