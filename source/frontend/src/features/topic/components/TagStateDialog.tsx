import { useId, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Button, Dialog, InlineAlert, TextArea } from '@/shared/ui'
import type { DialogError, TagDialogTarget, TagStateAction } from '../types'

export interface TagStateDialogProps {
  target: TagDialogTarget | null
  pending: boolean
  error: DialogError | null
  onClose: () => void
  onConfirm: (tagId: number, action: TagStateAction, reason: string) => void
}

/** Hộp thoại xác nhận vô hiệu hóa hoặc kích hoạt lại Tag (SCR-M05-04). */
export function TagStateDialog({ target, pending, error, onClose, onConfirm }: TagStateDialogProps) {
  const { t } = useTranslation()
  const formId = useId()
  const [reason, setReason] = useState('')

  if (!target) {
    return null
  }

  const isDisable = target.action === 'DISABLE'
  const title = isDisable ? t('topic.modTags.dialog.disableTitle') : t('topic.modTags.dialog.enableTitle')
  const confirmLabel = isDisable ? t('topic.modTags.dialog.disableConfirm') : t('topic.modTags.dialog.enableConfirm')
  const busyLabel = isDisable ? t('topic.modTags.dialog.disableBusy') : t('topic.modTags.dialog.enableBusy')

  function handleClose() {
    if (!pending) {
      onClose()
    }
  }

  function handleSubmit(e: FormEvent) {
    e.preventDefault()
    if (!target || pending) return
    onConfirm(target.tag.id, target.action, reason)
  }

  return (
    <Dialog
      open
      onClose={handleClose}
      title={title}
      footer={
        <>
          <Button variant="ghost" disabled={pending} onClick={handleClose}>
            {t('topic.modTags.dialog.cancel')}
          </Button>
          <Button variant="primary" type="submit" form={formId} busy={pending}>
            {pending ? busyLabel : confirmLabel}
          </Button>
        </>
      }
    >
      <form id={formId} className="is-col app-topic-dialog-body" onSubmit={handleSubmit}>
        <p className="app-m-0">
          {isDisable ? t('topic.modTags.dialog.disableSummaryBefore') : t('topic.modTags.dialog.enableSummaryBefore')}
          <span className="is-strong">{`#${target.tag.name}`}</span>
          {isDisable
            ? t('topic.modTags.dialog.disableSummaryAfter', { count: target.tag.postCount })
            : t('topic.modTags.dialog.enableSummaryAfter', { count: target.tag.postCount })}
        </p>
        <p className="app-m-0 is-muted">
          <em>{isDisable ? t('topic.modTags.dialog.disableNote') : t('topic.modTags.dialog.enableNote')}</em>
        </p>

        <TextArea
          label={t('topic.modTags.dialog.reasonLabel')}
          hint={t('topic.modTags.dialog.reasonHint')}
          rows={3}
          value={reason}
          disabled={pending}
          error={error?.fieldError ?? undefined}
          onChange={(e) => setReason(e.target.value)}
        />

        {error ? (
          <InlineAlert tone="danger" title={error.title}>
            {error.detail}
          </InlineAlert>
        ) : null}
      </form>
    </Dialog>
  )
}
