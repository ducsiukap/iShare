import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams, useSearchParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { formatDateTime, formatFileSize } from '@/shared/format'
import { tEnum } from '@/shared/i18n'
import {
  DescriptionList,
  ErrorState,
  Icon,
  InlineAlert,
  PostBody,
  SectionCard,
  StatusLabel,
} from '@/shared/ui'
import { getPostReview } from '../api'
import { PollPanel } from '../components/PollPanel'
import { parseRichText } from '../richText'
import type { GradeLevel, PostReviewView } from '../types'

function parsePositiveInt(raw: string | null | undefined): number | null {
  if (!raw || !/^\d+$/.test(raw)) return null
  const value = Number(raw)
  return Number.isSafeInteger(value) && value > 0 ? value : null
}

function toGradeNumber(level: GradeLevel | null): 10 | 11 | 12 | null {
  if (level === 'GRADE_10') return 10
  if (level === 'GRADE_11') return 11
  if (level === 'GRADE_12') return 12
  return null
}

export default function PostReviewPage() {
  const { id } = useParams()
  const [searchParams] = useSearchParams()
  const session = useSession()
  const postId = parsePositiveInt(id)
  const contextType = searchParams.get('contextType')?.trim() ?? ''
  const contextId = parsePositiveInt(searchParams.get('contextId'))

  if (postId === null || !contextType || contextId === null) {
    return (
      <UserPage variant="three">
        <ErrorState kind="forbidden" fullPage />
      </UserPage>
    )
  }

  return (
    <PostReviewContent
      key={`${session.epoch ?? ''}:${postId}:${contextType}:${contextId}`}
      postId={postId}
      contextType={contextType}
      contextId={contextId}
      epoch={session.epoch ?? ''}
    />
  )
}

function PostReviewContent({
  postId,
  contextType,
  contextId,
  epoch,
}: {
  postId: number
  contextType: string
  contextId: number
  epoch: string
}) {
  const { t } = useTranslation()
  const [post, setPost] = useState<PostReviewView | null>(null)
  const [errorKind, setErrorKind] = useState<'forbidden' | 'not-found' | 'error' | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    const generation = authCoordinator.captureGeneration()

    void getPostReview(postId, contextType, contextId, controller.signal)
      .then((view) => {
        if (
          controller.signal.aborted ||
          (authCoordinator.getSession().epoch ?? '') !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setPost(view)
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
  }, [postId, contextType, contextId, epoch])

  if (errorKind) {
    return (
      <UserPage variant="three">
        <ErrorState kind={errorKind} fullPage />
      </UserPage>
    )
  }

  if (!post) {
    return (
      <UserPage variant="three">
        <p role="status">{t('post.review.loading')}</p>
      </UserPage>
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

  const infoItems = [
    {
      term: t('post.review.statusLabel'),
      detail: (
        <StatusLabel
          tone={post.isPermanentlyDeleted || post.modState === 'HIDDEN' ? 'danger' : 'warning'}
          icon={post.modState === 'HIDDEN' ? 'visibility_off' : 'info'}
        >
          {post.isPermanentlyDeleted
            ? t('post.review.permanentlyDeleted')
            : tEnum('PublishState', post.publishState)}
        </StatusLabel>
      ),
    },
    ...(post.topics.length > 0
      ? [{ term: t('post.detail.infoTopics'), detail: post.topics.map((topic) => topic.name).join(', ') }]
      : []),
    ...(post.gradeLevel
      ? [{ term: t('post.detail.infoGrade'), detail: tEnum('GradeLevel', post.gradeLevel) }]
      : []),
    {
      term: t('post.detail.infoPublishedAt'),
      detail: formatDateTime(post.publishedAt ?? post.createdAt),
    },
  ]

  const aside = (
    <SectionCard compact title={t('post.detail.infoTitle')}>
      <DescriptionList items={infoItems} stack />
    </SectionCard>
  )

  return (
    <UserPage variant="three" aside={aside}>
      <div className="app-mb-5">
        <InlineAlert
          tone={post.isPermanentlyDeleted ? 'warning' : 'info'}
          title={post.isPermanentlyDeleted ? t('post.review.deletedBanner') : t('post.review.banner')}
        />
      </div>
      <PostBody
        title={post.title ?? t('post.detail.untitled')}
        author={authorProp}
        time={post.publishedAt ?? post.createdAt}
        topics={post.topics.map((topic) => ({
          name: topic.name,
          href: `/search?topic=${topic.id}`,
        }))}
        grade={toGradeNumber(post.gradeLevel)}
        tags={post.tags.map((tag) => tag.name)}
        content={parseRichText(post.content)}
      >
        {post.attachments.length > 0 ? (
          <section aria-labelledby="tep-dinh-kem" className="is-col app-mt-6">
            <h2 className="is-label" id="tep-dinh-kem">
              {t('post.detail.attachments')} ({post.attachments.length})
            </h2>
            {post.attachments.map((att) => (
              <div key={att.id} className="is-att">
                <span className="is-att__thumb">
                  <Icon name={att.kind === 'IMAGE' ? 'image' : 'description'} />
                </span>
                <span className="is-att__main">
                  <span className="is-att__name">{att.fileName}</span>
                  <span className="is-att__meta">
                    {att.fileFormat} · {formatFileSize(att.fileSize)}
                  </span>
                </span>
              </div>
            ))}
          </section>
        ) : null}

        {post.poll ? (
          <div className="is-col app-gap-4 app-mt-6">
            <PollPanel postId={post.id} poll={post.poll} locked onPollChange={() => {}} />
          </div>
        ) : null}
      </PostBody>
    </UserPage>
  )
}
