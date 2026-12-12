import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { tEnum } from '@/shared/i18n'
import {
  Anchor,
  ErrorState,
  PageLayout,
  PostBody,
  SectionCard,
  StatusLabel,
} from '@/shared/ui'
import { getPostDetail } from '../api'
import { CommentSection } from '../components/CommentSection'
import { PollManagementPanel } from '../components/PollManagementPanel'
import { PollPanel } from '../components/PollPanel'
import { PostActionsMenu } from '../components/PostActionsMenu'
import { parseRichText } from '../richText'
import type { GradeLevel, PostDetailView } from '../types'

function parsePostId(raw: string | undefined): number | null {
  if (!raw) return null
  const num = Number(raw)
  return Number.isInteger(num) && num > 0 ? num : null
}

function toGradeNumber(grade: GradeLevel | null): 10 | 11 | 12 | null {
  if (grade === 'GRADE_10') return 10
  if (grade === 'GRADE_11') return 11
  if (grade === 'GRADE_12') return 12
  return null
}

export default function PostDetailPage() {
  const { id } = useParams<{ id: string }>()
  const session = useSession()
  const postId = parsePostId(id)

  if (postId === null) {
    return (
      <PageLayout variant="three">
        <ErrorState kind="not-found" fullPage />
      </PageLayout>
    )
  }

  return <PostDetailContent key={`${session.epoch ?? ''}:${postId}`} postId={postId} epoch={session.epoch ?? ''} />
}

function PostDetailContent({ postId, epoch }: { postId: number; epoch: string }) {
  const { t } = useTranslation()
  const [post, setPost] = useState<PostDetailView | null>(null)
  const [errorKind, setErrorKind] = useState<'not-found' | 'error' | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    const generation = authCoordinator.captureGeneration()

    void getPostDetail(postId, controller.signal)
      .then((view) => {
        if (
          controller.signal.aborted ||
          authCoordinator.getSession().epoch !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setPost(view)
      })
      .catch((failure: unknown) => {
        if (
          controller.signal.aborted ||
          authCoordinator.getSession().epoch !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        if (failure instanceof ApiError && failure.status === 404) {
          setErrorKind('not-found')
        } else {
          setErrorKind('error')
        }
      })

    return () => {
      controller.abort()
    }
  }, [postId, epoch])

  if (errorKind) {
    return (
      <PageLayout variant="three">
        <ErrorState kind={errorKind} fullPage />
      </PageLayout>
    )
  }

  if (!post) {
    return (
      <PageLayout variant="three">
        <p role="status">{t('post.detail.loading')}</p>
      </PageLayout>
    )
  }

  const authorProp =
    post.author.anonymous && post.author.id === null
      ? null
      : {
          displayName: post.author.displayName,
          username: post.author.username ?? '',
          avatarUrl: post.author.avatarUrl,
        }

  return (
    <PageLayout variant="three">
      <div className="is-row">
        <PostActionsMenu
          postId={post.id}
          lockLevel={post.lockLevel}
          publishState={post.publishState}
          isAuthor={post.isAuthor}
          onLockChange={(view) =>
            setPost((prev) => (prev ? { ...prev, lockLevel: view.lockLevel } : prev))
          }
          onLifecycleChange={(view) =>
            setPost((prev) => (prev ? { ...prev, publishState: view.publishState } : prev))
          }
        />
      </div>
      <PostBody
        title={post.title ?? t('post.detail.untitled')}
        author={authorProp}
        time={post.publishedAt ?? post.createdAt}
        historyHref={post.hasRevisions ? `/p/${post.id}/history` : null}
        topics={post.topics.map((topic) => ({
          name: topic.name,
          href: `/topics/${topic.slug}`,
        }))}
        grade={toGradeNumber(post.gradeLevel)}
        tags={post.tags.map((tag) => tag.name)}
        content={parseRichText(post.content)}
        status={
          post.publishState !== 'PUBLISHED' ? (
            <StatusLabel tone="neutral">
              {tEnum('PublishState', post.publishState)}
            </StatusLabel>
          ) : undefined
        }
      >
        {post.attachments.length > 0 ? (
          <SectionCard title={t('post.detail.attachments')}>
            <ul className="is-col app-gap-1">
              {post.attachments.map((att) => (
                <li key={att.id}>
                  <Anchor href={att.fileUrl}>{att.fileName}</Anchor>
                </li>
              ))}
            </ul>
          </SectionCard>
        ) : null}

        {post.poll ? (
          <>
            <PollPanel
              postId={post.id}
              poll={post.poll}
              locked={post.lockLevel === 'FULLY_LOCKED'}
              onPollChange={(nextPoll) =>
                setPost((prev) => (prev ? { ...prev, poll: nextPoll } : prev))
              }
            />
            {post.isAuthor && !post.poll.closed ? (
              <PollManagementPanel
                postId={post.id}
                poll={post.poll}
                locked={post.lockLevel === 'FULLY_LOCKED'}
                onPollChange={(nextPoll) =>
                  setPost((prev) => (prev ? { ...prev, poll: nextPoll } : prev))
                }
              />
            ) : null}
          </>
        ) : null}
      </PostBody>
      <CommentSection postId={post.id} lockLevel={post.lockLevel} />
    </PageLayout>
  )
}
