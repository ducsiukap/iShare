import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import {
  Button,
  DateTimeField,
  InlineAlert,
  SectionCard,
  TextField,
} from '@/shared/ui'
import { appendPollOption, changePollDeadline, closePollNow } from '../api'
import type { PollView } from '../types'

const MAX_OPTIONS = 10

export interface PollManagementPanelProps {
  postId: number
  poll: PollView
  locked?: boolean
  onPollChange?: (next: PollView) => void
}

/** Khối quản lý bình chọn dành riêng cho tác giả khi bình chọn còn mở. */
export function PollManagementPanel({
  postId,
  poll,
  locked = false,
  onPollChange,
}: PollManagementPanelProps) {
  const { t } = useTranslation()
  const session = useSession()
  const [deadline, setDeadline] = useState<string | null>(poll.expiresAt)
  const [newLabel, setNewLabel] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const pending = useRef(false)
  const active = useRef(true)
  const latestPostId = useRef(postId)

  useEffect(() => {
    active.current = true
    latestPostId.current = postId
    return () => {
      active.current = false
    }
  }, [postId])

  if (poll.closed) return null

  async function runAction(action: () => Promise<PollView>, clearLabel = false) {
    if (pending.current || locked) return
    const targetPostId = postId
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()

    pending.current = true
    setBusy(true)
    setError(null)
    try {
      const next = await action()
      if (
        !active.current ||
        latestPostId.current !== targetPostId ||
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      if (clearLabel) setNewLabel('')
      setDeadline(next.expiresAt)
      onPollChange?.(next)
    } catch (failure) {
      if (
        !active.current ||
        latestPostId.current !== targetPostId ||
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('post.pollManage.error'))
    } finally {
      pending.current = false
      if (active.current) setBusy(false)
    }
  }

  return (
    <SectionCard title={t('post.pollManage.title')}>
      <div className="is-col app-gap-3">
        {error ? <InlineAlert tone="danger" title={error} /> : null}

        <div className="is-row app-gap-2">
          <DateTimeField
            label={t('post.pollManage.deadlineLabel')}
            value={deadline}
            onChange={setDeadline}
          />
          <Button
            size="sm"
            busy={busy}
            disabled={locked || !deadline}
            onClick={() => deadline && void runAction(() => changePollDeadline(postId, deadline))}
          >
            {t('post.pollManage.saveDeadline')}
          </Button>
          <Button
            variant="danger"
            size="sm"
            busy={busy}
            disabled={locked}
            onClick={() => void runAction(() => closePollNow(postId))}
          >
            {t('post.pollManage.closeNow')}
          </Button>
        </div>

        {poll.options.length < MAX_OPTIONS ? (
          <div className="is-row app-gap-2">
            <TextField
              label={t('post.pollManage.newOptionLabel')}
              value={newLabel}
              onChange={(event) => setNewLabel(event.target.value)}
            />
            <Button
              size="sm"
              busy={busy}
              disabled={locked || !newLabel.trim()}
              onClick={() => void runAction(() => appendPollOption(postId, newLabel.trim()), true)}
            >
              {t('post.pollManage.addOption')}
            </Button>
          </div>
        ) : null}
      </div>
    </SectionCard>
  )
}
