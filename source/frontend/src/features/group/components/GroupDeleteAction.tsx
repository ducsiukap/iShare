import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { Button, Dialog, InlineAlert } from '@/shared/ui'
import { deleteGroup } from '../api'

export interface GroupDeleteActionProps {
  groupId: number
  disabled?: boolean
  onDeleted: () => void
}

export function GroupDeleteAction({ groupId, disabled = false, onDeleted }: GroupDeleteActionProps) {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleConfirm() {
    setBusy(true)
    setError(null)
    try {
      await deleteGroup(groupId)
      setOpen(false)
      onDeleted()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <Button
        type="button"
        variant="danger"
        disabled={disabled}
        onClick={() => {
          setError(null)
          setOpen(true)
        }}
      >
        {t('group.settings.deleteButton')}
      </Button>

      <Dialog
        open={open}
        onClose={() => !busy && setOpen(false)}
        title={t('group.settings.deleteTitle')}
        footer={
          <>
            <Button type="button" variant="ghost" onClick={() => setOpen(false)} disabled={busy}>
              {t('group.common.cancel')}
            </Button>
            <Button type="button" variant="danger" busy={busy} onClick={() => void handleConfirm()}>
              {t('group.settings.deleteConfirmButton')}
            </Button>
          </>
        }
      >
        <div className="is-col app-gap-3">
          {error ? <InlineAlert tone="danger" title={error} /> : null}
          <p>{t('group.settings.deleteConfirmBody')}</p>
        </div>
      </Dialog>
    </>
  )
}
