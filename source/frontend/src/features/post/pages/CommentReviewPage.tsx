import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams, useSearchParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { Comment, ErrorState, InlineAlert, RichText, SectionCard } from '@/shared/ui'
import { getCommentReview } from '../api'
import { parseRichText } from '../richText'
import type { CommentReviewView } from '../types'

function parsePositiveInt(raw: string | null | undefined): number | null {
  if (!raw || !/^\d+$/.test(raw)) return null
  const value = Number(raw)
  return Number.isSafeInteger(value) && value > 0 ? value : null
}

export default function CommentReviewPage() {
  const { id } = useParams()
  const [searchParams] = useSearchParams()
  const session = useSession()
  const commentId = parsePositiveInt(id)
  const contextType = searchParams.get('contextType')?.trim() ?? ''
  const contextId = parsePositiveInt(searchParams.get('contextId'))

  if (commentId === null || !contextType || contextId === null) {
    return (
      <UserPage variant="two">
        <ErrorState kind="forbidden" fullPage />
      </UserPage>
    )
  }

  return (
    <CommentReviewContent
      key={`${session.epoch ?? ''}:${commentId}:${contextType}:${contextId}`}
      commentId={commentId}
      contextType={contextType}
      contextId={contextId}
      epoch={session.epoch ?? ''}
    />
  )
}

function CommentReviewContent({
  commentId,
  contextType,
  contextId,
  epoch,
}: {
  commentId: number
  contextType: string
  contextId: number
  epoch: string
}) {
  const { t } = useTranslation()
  const [comment, setComment] = useState<CommentReviewView | null>(null)
  const [errorKind, setErrorKind] = useState<'forbidden' | 'not-found' | 'error' | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    const generation = authCoordinator.captureGeneration()

    void getCommentReview(commentId, contextType, contextId, controller.signal)
      .then((view) => {
        if (
          controller.signal.aborted ||
          (authCoordinator.getSession().epoch ?? '') !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setComment(view)
      })
      .catch((failure: unknown) => {
        if (
          controller.signal.aborted ||
          (authCoordinator.getSession().epoch ?? '') !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        if (failure instanceof ApiError && failure.status === 403) {
          setErrorKind('forbidden')
        } else if (failure instanceof ApiError && failure.status === 404) {
          setErrorKind('not-found')
        } else {
          setErrorKind('error')
        }
      })

    return () => {
      controller.abort()
    }
  }, [commentId, contextType, contextId, epoch])

  if (errorKind) {
    return (
      <UserPage variant="two">
        <ErrorState kind={errorKind} fullPage />
      </UserPage>
    )
  }

  if (!comment) {
    return (
      <UserPage variant="two">
        <p role="status">{t('post.review.loading')}</p>
      </UserPage>
    )
  }

  const parsedContent = parseRichText(comment.content)

  return (
    <UserPage variant="two">
      <div className="is-col app-gap-4">
        <InlineAlert tone="info" title={t('post.review.commentBanner')} />
        <SectionCard>
          <Comment
            id={comment.id}
            author={{
              displayName: comment.author.displayName,
              username: comment.author.username ?? '',
              avatarUrl: comment.author.avatarUrl,
            }}
            time={comment.publishedAt}
            edited={comment.editedAt !== null}
            deleted={comment.deleted}
            removed={comment.removed}
            canReply={false}
          >
            {parsedContent ? <RichText content={parsedContent} kind="comment" /> : null}
          </Comment>
        </SectionCard>
      </div>
    </UserPage>
  )
}
