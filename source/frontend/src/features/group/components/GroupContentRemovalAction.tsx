import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { Button, Dialog, InlineAlert, showToast } from '@/shared/ui'
import { removeGroupContent } from '../api'

export interface GroupContentRemovalActionProps {
  open: boolean
  groupId: number
  targetType: 'POST' | 'COMMENT'
  targetId: number
  onClose: () => void
  onRemoved?: () => void
}

export function GroupContentRemovalAction({
  open,
  groupId,
  targetType,
  targetId,
  onClose,
  onRemoved,
}: GroupContentRemovalActionProps) {
  const { t } = useTranslation()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleConfirm() {
    if (busy) return
    setBusy(true)
    setError(null)
    try {
      await removeGroupContent(groupId, { targetType, targetId })
      showToast({ tone: 'success', message: t('group.removal.removedToast') })
      onRemoved?.()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog
      open={open}
      onClose={() => !busy && onClose()}
      title={t('group.removal.dialogTitle')}
      footer={
        <>
          <Button type="button" variant="ghost" onClick={onClose} disabled={busy}>
            {t('group.common.cancel')}
          </Button>
          <Button
            type="button"
            variant="danger"
            busy={busy}
            onClick={() => void handleConfirm()}
          >
            {t('group.removal.confirmButton')}
          </Button>
        </>
      }
    >
      <div className="is-col app-gap-3">
        {error ? <InlineAlert tone="danger" title={error} /> : null}
        <p>{t('group.removal.dialogBody')}</p>
      </div>
    </Dialog>
  )
}
