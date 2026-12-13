import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { Button, Dialog, InlineAlert, TextField, showToast } from '@/shared/ui'
import { getGroupInviteLink, inviteToGroup } from '../api'

export interface GroupInviteDialogProps {
  open: boolean
  groupId: number
  groupName: string
  onClose: () => void
}

export function GroupInviteDialog({ open, groupId, groupName, onClose }: GroupInviteDialogProps) {
  const { t } = useTranslation()
  const [inviteUrl, setInviteUrl] = useState('')
  const [userIdInput, setUserIdInput] = useState('')
  const [copied, setCopied] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!open) return
    let active = true
    setError(null)
    setCopied(false)
    void getGroupInviteLink(groupId)
      .then((res) => {
        if (active) setInviteUrl(res.inviteUrl)
      })
      .catch((err) => {
        if (active) {
          setError(err instanceof ApiError ? err.message : t('group.common.genericError'))
        }
      })
    return () => {
      active = false
    }
  }, [open, groupId, t])

  async function handleCopy() {
    if (!inviteUrl) return
    try {
      await navigator.clipboard?.writeText(inviteUrl)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  async function handleInviteUser() {
    const parsed = Number(userIdInput.trim())
    if (!Number.isInteger(parsed) || parsed <= 0) return
    setBusy(true)
    setError(null)
    try {
      await inviteToGroup(groupId, { userId: parsed })
      setUserIdInput('')
      showToast({ tone: 'success', message: t('group.dialogs.inviteSentToast') })
    } catch (err) {
      setError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog
      open={open}
      onClose={onClose}
      title={t('group.dialogs.inviteTitle', { name: groupName })}
      footer={
        <Button type="button" variant="primary" onClick={onClose}>
          {t('group.common.done')}
        </Button>
      }
    >
      <div className="is-col app-gap-4">
        {error ? <InlineAlert tone="danger" title={error} /> : null}
        <div className="is-row app-gap-2 app-items-end">
          <div className="app-grow">
            <TextField
              label={t('group.dialogs.inviteUserLabel')}
              placeholder={t('group.dialogs.inviteUserPlaceholder')}
              value={userIdInput}
              onChange={(e) => setUserIdInput(e.target.value)}
            />
          </div>
          <Button
            type="button"
            variant="primary"
            size="sm"
            busy={busy}
            disabled={!userIdInput.trim()}
            onClick={() => void handleInviteUser()}
          >
            {t('group.dialogs.inviteUserButton')}
          </Button>
        </div>

        <div className="is-field">
          <label className="is-field__label" htmlFor={`invite-link-${groupId}`}>
            {t('group.dialogs.inviteLinkLabel')}
          </label>
          <div className="is-row app-gap-2">
            <input
              id={`invite-link-${groupId}`}
              className="is-input app-grow"
              value={inviteUrl}
              readOnly
              onFocus={(e) => e.currentTarget.select()}
            />
            <Button type="button" icon="content_copy" onClick={() => void handleCopy()}>
              {copied ? t('group.dialogs.copied') : t('group.dialogs.copy')}
            </Button>
          </div>
          <p className="is-field__hint">{t('group.dialogs.inviteLinkHint')}</p>
        </div>
      </div>
    </Dialog>
  )
}
