import type { JSONContent } from '@tiptap/core'
import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { Button, CommentComposer as UiCommentComposer, InlineAlert } from '@/shared/ui'
import { createComment } from '../api'
import { serializeRichText } from '../richText'
import type { CommentView } from '../types'
import { createMentionSuggestion } from './mentionSuggestion'

interface CommentComposerProps {
  postId: number
  locked: boolean
  replyTo?: { id: number; name: string; excerpt: string } | null
  onCancelReply?: () => void
  onCreated: (comment: CommentView) => void
}

export function CommentComposer({
  postId,
  locked,
  replyTo = null,
  onCancelReply,
  onCreated,
}: CommentComposerProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const session = useSession()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [composerKey, setComposerKey] = useState(0)
  const mentionSuggestion = useMemo(
    () => createMentionSuggestion({ contextKind: 'COMMENT', postId }),
    [postId],
  )

  const blocked = !session.user
    ? {
        reason: t('post.comments.guestHint'),
        action: (
          <Button variant="ghost" size="sm" onClick={() => void navigate('/login')}>
            {t('post.comments.loginAction')}
          </Button>
        ),
      }
    : locked
      ? { reason: t('post.comments.lockedHint') }
      : null

  const viewer = session.user
    ? {
        displayName: session.user.displayName ?? '',
        avatarUrl: session.user.avatarUrl,
      }
    : undefined

  async function handleSubmit(content: JSONContent) {
    if (busy || blocked) return
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()
    setBusy(true)
    setError(null)
    try {
      const created = await createComment(postId, serializeRichText(content) ?? JSON.stringify(content), replyTo?.id ?? null)
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setComposerKey((k) => k + 1)
      onCreated(created)
    } catch (failure) {
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(
        failure instanceof ApiError ? failure.message : t('post.comments.submitError'),
      )
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="is-col app-gap-2">
      {error ? <InlineAlert tone="danger" title={error} /> : null}
      <UiCommentComposer
        key={composerKey}
        mode={replyTo ? 'reply' : 'comment'}
        viewer={viewer}
        replyTo={replyTo ? { name: replyTo.name, excerpt: replyTo.excerpt } : null}
        onCancel={onCancelReply}
        blocked={blocked}
        busy={busy}
        mentionSuggestion={mentionSuggestion}
        onSubmit={(content) => void handleSubmit(content)}
      />
    </div>
  )
}
