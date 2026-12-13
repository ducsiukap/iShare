import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { Button, Checkbox, Dialog, InlineAlert, Select } from '@/shared/ui'
import { getLeavePreview, leaveGroup } from '../api'
import type { GroupLeaveView, LeavePreview } from '../types'

export interface GroupLeaveDialogProps {
  open: boolean
  groupId: number
  groupName: string
  locked: boolean
  onClose: () => void
  onLeft: (result: GroupLeaveView) => void
}

export function GroupLeaveDialog({
  open,
  groupId,
  groupName,
  locked,
  onClose,
  onLeft,
}: GroupLeaveDialogProps) {
  const { t } = useTranslation()
  const [preview, setPreview] = useState<LeavePreview | null>(null)
  const [successorId, setSuccessorId] = useState<string>('')
  const [confirmDelete, setConfirmDelete] = useState(false)
  const [loading, setLoading] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!open || locked) return
    let active = true
    setLoading(true)
    setError(null)
    setConfirmDelete(false)
    void getLeavePreview(groupId)
      .then((res) => {
        if (!active) return
        setPreview(res)
        const first = res.candidates.find((c) => c.userId != null)
        setSuccessorId(first?.userId != null ? String(first.userId) : '')
      })
      .catch((err) => {
        if (!active) return
        setError(err instanceof ApiError ? err.message : t('group.common.genericError'))
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [open, groupId, locked, t])

  async function handleConfirm() {
    if (locked || !preview) return
    setBusy(true)
    setError(null)
    try {
      const body = preview.requiresSuccessor
        ? { newOwnerId: Number(successorId) }
        : preview.requiresDeleteConfirmation
          ? { confirmDelete: true }
          : {}
      const res = await leaveGroup(groupId, body)
      onLeft(res)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setBusy(false)
    }
  }

  let title = t('group.dialogs.leaveMemberTitle', { name: groupName })
  if (preview?.requiresSuccessor) {
    title = t('group.dialogs.leaveOwnerTitle')
  } else if (preview?.requiresDeleteConfirmation) {
    title = t('group.dialogs.leaveSoleTitle', { name: groupName })
  }

  const cancelLabel = preview?.requiresDeleteConfirmation
    ? t('group.dialogs.leaveSoleCancel')
    : preview?.requiresSuccessor
      ? t('group.common.cancel')
      : t('group.dialogs.leaveStay')

  const confirmLabel = preview?.requiresSuccessor
    ? t('group.dialogs.leaveOwnerConfirm')
    : preview?.requiresDeleteConfirmation
      ? t('group.dialogs.leaveSoleConfirm')
      : t('group.dialogs.leaveMemberConfirm')

  const confirmDisabled =
    locked ||
    loading ||
    !preview ||
    (preview.requiresSuccessor && !successorId) ||
    (preview.requiresDeleteConfirmation && !confirmDelete)

  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={title}
      footer={
        <>
          <Button type="button" variant="ghost" onClick={onClose} disabled={busy}>
            {cancelLabel}
          </Button>
          {!locked ? (
            <Button
              type="button"
              variant="danger"
              busy={busy}
              disabled={confirmDisabled}
              onClick={() => void handleConfirm()}
            >
              {confirmLabel}
            </Button>
          ) : null}
        </>
      }
    >
      <div className="is-col app-gap-4">
        {error ? <InlineAlert tone="danger" title={error} /> : null}
        {locked ? (
          <InlineAlert tone="warning" title={t('group.dialogs.leaveLockedText')} />
        ) : preview?.requiresSuccessor ? (
          <>
            <Select
              label={t('group.dialogs.leaveSuccessorLabel')}
              value={successorId}
              onChange={(e) => setSuccessorId(e.target.value)}
              options={preview.candidates
                .filter((c) => c.userId != null)
                .map((c) => ({
                  value: String(c.userId),
                  label:
                    c.role === 'GROUP_MOD'
                      ? `${c.displayName} (${t('group.common.groupMod')})`
                      : c.displayName,
                }))}
            />
            <p className="is-small is-muted">{t('group.dialogs.leaveSuccessorHint')}</p>
          </>
        ) : preview?.requiresDeleteConfirmation ? (
          <>
            <p>{t('group.dialogs.leaveSoleBody')}</p>
            <Checkbox
              label={t('group.dialogs.leaveSoleCheckbox')}
              checked={confirmDelete}
              onChange={(e) => setConfirmDelete(e.target.checked)}
            />
          </>
        ) : (
          <p>{t('group.dialogs.leaveMemberBody')}</p>
        )}
      </div>
    </Dialog>
  )
}
