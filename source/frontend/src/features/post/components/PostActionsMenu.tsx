import { useCallback, useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { hasRole, useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { IconButton, InlineAlert, Menu, type MenuEntry } from '@/shared/ui'
import { setPostLock } from '../api'
import type { LockLevel, LockedBy, PostLockView } from '../types'

export interface PostActionsMenuProps {
  postId: number
  lockLevel: LockLevel
  lockedBy?: LockedBy | null
  isAuthor: boolean
  onLockChange?: (view: PostLockView) => void
}

/** Menu thao tác bài viết theo quyền tác giả / điều hành viên (UI-KIT 4.8). */
export function PostActionsMenu({
  postId,
  lockLevel,
  lockedBy = null,
  isAuthor,
  onLockChange,
}: PostActionsMenuProps) {
  const { t } = useTranslation()
  const session = useSession()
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

  const handleLockChange = useCallback(
    async (nextLevel: LockLevel) => {
      if (pending.current || busy || nextLevel === lockLevel) return
      const targetPostId = postId
      const epoch = session.epoch
      const generation = authCoordinator.captureGeneration()

      pending.current = true
      setBusy(true)
      setError(null)
      try {
        const view = await setPostLock(targetPostId, nextLevel)
        if (
          !active.current ||
          latestPostId.current !== targetPostId ||
          authCoordinator.getSession().epoch !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        onLockChange?.(view)
      } catch (failure) {
        if (
          !active.current ||
          latestPostId.current !== targetPostId ||
          authCoordinator.getSession().epoch !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setError(failure instanceof ApiError ? failure.message : t('post.lock.error'))
      } finally {
        pending.current = false
        if (active.current) setBusy(false)
      }
    },
    [busy, lockLevel, onLockChange, postId, session.epoch, t],
  )

  if (session.status !== 'ready' || !session.user) {
    return null
  }

  const isStaff = hasRole(session.user.role, 'MODERATOR')
  const canAuthorLock = isAuthor && !(lockedBy === 'MOD' && lockLevel !== 'NONE')

  const allowedLevels: LockLevel[] = isStaff
    ? ['NONE', 'COMMENT_LOCKED', 'FULLY_LOCKED']
    : canAuthorLock
      ? ['NONE', 'COMMENT_LOCKED']
      : []

  if (allowedLevels.length === 0 && !isAuthor) {
    return null
  }

  const labelFor = (level: LockLevel) => {
    switch (level) {
      case 'NONE':
        return t('post.lock.none')
      case 'COMMENT_LOCKED':
        return t('post.lock.commentLocked')
      case 'FULLY_LOCKED':
        return t('post.lock.fullyLocked')
    }
  }

  const items: MenuEntry[] = []
  if (isAuthor && lockLevel !== 'FULLY_LOCKED') {
    items.push({
      type: 'link',
      label: t('post.lock.editLink'),
      icon: 'edit',
      href: `/p/${postId}/edit`,
    })
  }
  if (allowedLevels.length > 0) {
    if (items.length > 0) items.push({ type: 'separator' })
    items.push({
      type: 'radio',
      label: t('post.lock.levelLabel'),
      value: lockLevel,
      options: allowedLevels.map((lvl) => ({ value: lvl, label: labelFor(lvl) })),
      onValueChange: (val) => void handleLockChange(val as LockLevel),
    })
  }

  return (
    <div className="is-col app-gap-1">
      <Menu
        label={t('post.lock.menuLabel')}
        trigger={
          <IconButton
            icon="more_horiz"
            label={t('post.lock.triggerLabel')}
            disabled={busy}
          />
        }
        items={items}
      />
      {error ? <InlineAlert tone="danger" title={error} /> : null}
    </div>
  )
}
