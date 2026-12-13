import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { hasRole, useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { IconButton, InlineAlert, Menu, type MenuEntry } from '@/shared/ui'
import { GroupContentRemovalAction } from '@/features/group/components/GroupContentRemovalAction'
import { usePostMuteMenuEntry } from '@/features/notification/components/usePostMuteMenuEntry'
import { restorePost, setPostLock, setPostSelfVisibility, softDeletePost } from '../api'
import type {
  LockLevel,
  LockedBy,
  ModState,
  PostLifecycleView,
  PostLockView,
  PostVisibilityView,
  PublishState,
} from '../types'

export interface PostActionsMenuProps {
  postId: number
  lockLevel: LockLevel
  lockedBy?: LockedBy | null
  publishState?: PublishState
  modState?: ModState
  isAuthor: boolean
  groupId?: number | null
  canRemoveFromGroup?: boolean
  onLockChange?: (view: PostLockView) => void
  onLifecycleChange?: (view: PostLifecycleView) => void
  onVisibilityChange?: (view: PostVisibilityView) => void
  onRemovedFromGroup?: () => void
}

/** Menu thao tác bài viết theo quyền tác giả / điều hành viên (UI-KIT 4.8). */
export function PostActionsMenu({
  postId,
  lockLevel,
  lockedBy = null,
  publishState = 'PUBLISHED',
  modState = 'NORMAL',
  isAuthor,
  groupId = null,
  canRemoveFromGroup = false,
  onLockChange,
  onLifecycleChange,
  onVisibilityChange,
  onRemovedFromGroup,
}: PostActionsMenuProps) {
  const { t } = useTranslation()
  const session = useSession()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [removeDialogOpen, setRemoveDialogOpen] = useState(false)
  const { entry: muteEntry, error: muteError } = usePostMuteMenuEntry(
    postId,
    publishState !== 'DELETED',
  )

  if (session.status !== 'ready' || !session.user) {
    return null
  }

  const isStaff = hasRole(session.user.role, 'MODERATOR')
  const canAuthorLock = isAuthor && !(lockedBy === 'MOD' && lockLevel !== 'NONE')

  const allowedLevels: LockLevel[] =
    publishState === 'DELETED'
      ? []
      : isStaff
        ? ['NONE', 'COMMENT_LOCKED', 'FULLY_LOCKED']
        : canAuthorLock
          ? ['NONE', 'COMMENT_LOCKED']
          : []

  const showGroupRemoval = groupId !== null && canRemoveFromGroup && publishState !== 'DELETED'
  if (allowedLevels.length === 0 && !isAuthor && !muteEntry && !showGroupRemoval) {
    return null
  }

  async function handleLockChange(nextLevel: LockLevel) {
    if (busy || nextLevel === lockLevel) return
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()

    setBusy(true)
    setError(null)
    try {
      const view = await setPostLock(postId, nextLevel)
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      onLockChange?.(view)
    } catch (failure) {
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('post.lock.error'))
    } finally {
      setBusy(false)
    }
  }

  async function handleLifecycle(action: () => Promise<PostLifecycleView>) {
    if (busy) return
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()

    setBusy(true)
    setError(null)
    try {
      const view = await action()
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      onLifecycleChange?.(view)
    } catch (failure) {
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('post.lifecycle.error'))
    } finally {
      setBusy(false)
    }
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
  if (muteEntry) {
    items.push(muteEntry)
  }
  if (isAuthor && publishState !== 'DELETED' && lockLevel !== 'FULLY_LOCKED') {
    if (items.length > 0) items.push({ type: 'separator' })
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
  if (isAuthor) {
    if (publishState === 'PUBLISHED' || publishState === 'HIDDEN') {
      if (items.length > 0) items.push({ type: 'separator' })
      const isHidden = publishState === 'HIDDEN'
      items.push({
        type: 'item',
        label: isHidden ? t('post.visibility.unhide') : t('post.visibility.hide'),
        icon: isHidden ? 'visibility' : 'visibility_off',
        disabled: isHidden && modState === 'HIDDEN',
        onSelect: () => {
          if (busy || !session.epoch) return
          const epoch = session.epoch
          const generation = authCoordinator.captureGeneration()
          setBusy(true)
          setError(null)
          void setPostSelfVisibility(postId, !isHidden)
            .then((view) => {
              if (
                authCoordinator.getSession().epoch !== epoch ||
                authCoordinator.captureGeneration() !== generation
              ) {
                return
              }
              onVisibilityChange?.(view)
            })
            .catch((failure: unknown) => {
              if (
                authCoordinator.getSession().epoch !== epoch ||
                authCoordinator.captureGeneration() !== generation
              ) {
                return
              }
              setError(failure instanceof ApiError ? failure.message : t('post.visibility.error'))
            })
            .finally(() => setBusy(false))
        },
      })
    }
    if (items.length > 0) items.push({ type: 'separator' })
    if (publishState === 'DELETED') {
      items.push({
        type: 'item',
        label: t('post.lifecycle.restore'),
        icon: 'refresh',
        onSelect: () => void handleLifecycle(() => restorePost(postId)),
      })
    } else {
      items.push({
        type: 'item',
        label: t('post.lifecycle.delete'),
        icon: 'delete',
        danger: true,
        onSelect: () => void handleLifecycle(() => softDeletePost(postId)),
      })
    }
  }

  if (showGroupRemoval) {
    if (items.length > 0) items.push({ type: 'separator' })
    items.push({
      type: 'item',
      label: t('group.removal.menuLabel'),
      icon: 'delete',
      danger: true,
      onSelect: () => setRemoveDialogOpen(true),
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
      {error || muteError ? <InlineAlert tone="danger" title={error ?? muteError ?? ''} /> : null}
      {showGroupRemoval && groupId !== null ? (
        <GroupContentRemovalAction
          open={removeDialogOpen}
          groupId={groupId}
          targetType="POST"
          targetId={postId}
          onClose={() => setRemoveDialogOpen(false)}
          onRemoved={() => {
            setRemoveDialogOpen(false)
            onRemovedFromGroup?.()
          }}
        />
      ) : null}
    </div>
  )
}
