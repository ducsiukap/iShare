import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { formatDateTime, formatFileSize } from '@/shared/format'
import { tEnum } from '@/shared/i18n'
import {
  ActionBar,
  Anchor,
  DescriptionList,
  ErrorState,
  Icon,
  InlineAlert,
  PostBody,
  SectionCard,
  StatusLabel,
  TableOfContents,
} from '@/shared/ui'
import { getPostDetail, setPostUpvote } from '../api'
import { CommentSection } from '../components/CommentSection'
import { PollManagementPanel } from '../components/PollManagementPanel'
import { PollPanel } from '../components/PollPanel'
import { PostActionsMenu } from '../components/PostActionsMenu'
import { PostSummaryPanel } from '../components/PostSummaryPanel'
import { ReportContentDialog } from '../components/ReportContentDialog'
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
      <UserPage variant="three">
        <ErrorState kind="not-found" fullPage />
      </UserPage>
    )
  }

  return <PostDetailContent key={`${session.epoch ?? ''}:${postId}`} postId={postId} epoch={session.epoch ?? ''} />
}

function PostDetailContent({ postId, epoch }: { postId: number; epoch: string }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [post, setPost] = useState<PostDetailView | null>(null)
  const [errorKind, setErrorKind] = useState<'not-found' | 'error' | null>(null)
  const [upvoteBusy, setUpvoteBusy] = useState(false)
  const [upvoteError, setUpvoteError] = useState<string | null>(null)
  const [summaryOpen, setSummaryOpen] = useState(false)
  const [reportOpen, setReportOpen] = useState(false)
  const waitingForAi = Boolean(post?.isAuthor && post.publishState === 'PENDING' &&
    post.isInReviewQueue === false && post.isAwaitingGroupReview === false)

  async function handlePostUpvote() {
    if (!authCoordinator.getSession().epoch) {
      void navigate('/login')
      return
    }
    if (!post || upvoteBusy || post.isAuthor || post.lockLevel === 'FULLY_LOCKED') return
    const generation = authCoordinator.captureGeneration()
    setUpvoteBusy(true)
    setUpvoteError(null)
    try {
      const updated = await setPostUpvote(post.id, !post.upvoted)
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setPost((prev) =>
        prev ? { ...prev, upvoted: updated.active, upvotes: updated.count } : prev,
      )
    } catch (failure) {
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setUpvoteError(failure instanceof ApiError ? failure.message : t('post.upvote.error'))
    } finally {
      setUpvoteBusy(false)
    }
  }

  useEffect(() => {
    const controller = new AbortController()
    const generation = authCoordinator.captureGeneration()

    void getPostDetail(postId, controller.signal)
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

  useEffect(() => {
    if (!waitingForAi) return
    const controller = new AbortController()
    const generation = authCoordinator.captureGeneration()
    const isCurrent = () => !controller.signal.aborted &&
      (authCoordinator.getSession().epoch ?? '') === epoch &&
      authCoordinator.captureGeneration() === generation
    let timer: ReturnType<typeof setTimeout>
    const refresh = async () => {
      if (!isCurrent()) return
      try {
        const view = await getPostDetail(postId, controller.signal)
        if (!isCurrent()) return
        setPost(view)
        if (view.publishState !== 'PENDING' || view.isInReviewQueue || view.isAwaitingGroupReview || !view.isAuthor) return
      } catch (failure) {
        if (!isCurrent()) return
        if (failure instanceof ApiError && [401, 403, 404].includes(failure.status)) {
          setErrorKind(failure.status === 404 ? 'not-found' : 'error')
          return
        }
      }
      timer = setTimeout(() => void refresh(), 5_000)
    }
    timer = setTimeout(() => void refresh(), 5_000)
    return () => { controller.abort(); clearTimeout(timer) }
  }, [postId, epoch, waitingForAi])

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
        <p role="status">{t('post.detail.loading')}</p>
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

  const tocItems = [
    { id: 'noi-dung-bai', label: t('post.detail.tocContent') },
    ...(post.attachments.length > 0
      ? [{ id: 'tep-dinh-kem', label: `${t('post.detail.attachments')} (${post.attachments.length})` }]
      : []),
    ...(post.poll ? [{ id: 'binh-chon', label: t('post.detail.tocPoll') }] : []),
    { id: 'binh-luan', label: t('post.detail.tocComments') },
  ]

  const infoItems = [
    ...(post.topics.length > 0
      ? [{ term: t('post.detail.infoTopics'), detail: post.topics.map((topic) => topic.name).join(', ') }]
      : []),
    ...(post.gradeLevel
      ? [{ term: t('post.detail.infoGrade'), detail: tEnum('GradeLevel', post.gradeLevel) }]
      : []),
    ...(post.tags.length > 0
      ? [{ term: t('post.detail.infoTags'), detail: post.tags.map((tag) => `#${tag.name}`).join(', ') }]
      : []),
    {
      term: t('post.detail.infoPublishedAt'),
      detail: formatDateTime(post.publishedAt ?? post.createdAt),
    },
  ]

  const aside = (
    <>
      <TableOfContents items={tocItems} current="noi-dung-bai" />
      <SectionCard compact title={t('post.detail.infoTitle')}>
        <DescriptionList items={infoItems} stack />
      </SectionCard>
    </>
  )

  return (
    <UserPage variant="three" aside={aside}>
      {post.isAuthor && post.publishState === 'PENDING' ? (
        <InlineAlert tone="info" title={t(post.isAwaitingGroupReview ? 'post.detail.pendingGroup' :
          post.isInReviewQueue ? 'post.detail.pendingStaff' :
            waitingForAi ? 'post.detail.pendingAi' : 'post.detail.pending')} />
      ) : null}
      {post.publishState === 'HIDDEN' ? (
        <InlineAlert tone="info" title={t('post.visibility.hiddenBanner')} />
      ) : null}
      <div id="noi-dung-bai">
        <PostBody
          title={post.title ?? t('post.detail.untitled')}
          actions={
            <PostActionsMenu
              postId={post.id}
              lockLevel={post.lockLevel}
              publishState={post.publishState}
              modState={post.modState}
              isAuthor={post.isAuthor}
              onLockChange={(view) =>
                setPost((prev) => (prev ? { ...prev, lockLevel: view.lockLevel } : prev))
              }
              onLifecycleChange={(view) =>
                setPost((prev) => (prev ? { ...prev, publishState: view.publishState } : prev))
              }
              onVisibilityChange={(view) =>
                setPost((prev) => (prev ? { ...prev, publishState: view.publishState } : prev))
              }
            />
          }
          author={authorProp}
          time={post.publishedAt ?? post.createdAt}
          historyHref={post.hasRevisions ? `/p/${post.id}/history` : null}
          topics={post.topics.map((topic) => ({
            name: topic.name,
            href: `/search?topic=${topic.id}`,
          }))}
          grade={toGradeNumber(post.gradeLevel)}
          tags={post.tags.map((tag) => tag.name)}
          content={parseRichText(post.content)}
          status={
            post.publishState !== 'PUBLISHED' ? (
              <StatusLabel tone="neutral">
                {t(`user.profile.state.${post.publishState}`)}
              </StatusLabel>
            ) : undefined
          }
        >
          {post.attachments.length > 0 ? (
            <section id="tep-dinh-kem" className="is-col app-mt-6">
              <h2 className="is-label">
                {t('post.detail.attachments')} ({post.attachments.length})
              </h2>
              {post.attachments.map((att) =>
                att.kind === 'IMAGE' ? (
                  <figure key={att.id} className="app-attimg">
                    <img src={att.fileUrl} alt={att.fileName} />
                    <figcaption className="is-tiny is-muted">
                      {att.fileName} · {formatFileSize(att.fileSize)}
                    </figcaption>
                  </figure>
                ) : (
                  <div key={att.id} className="is-att">
                    <span className="is-att__thumb" aria-hidden="true">
                      <Icon name="description" size="sm" />
                    </span>
                    <span className="is-att__main">
                      <Anchor href={att.fileUrl} className="is-att__name">
                        {att.fileName}
                      </Anchor>
                      <span className="is-att__meta">
                        {att.fileFormat} · {formatFileSize(att.fileSize)}
                      </span>
                    </span>
                  </div>
                ),
              )}
            </section>
          ) : null}

          {post.poll ? (
            <div id="binh-chon" className="is-col app-gap-4 app-mt-6">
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
            </div>
          ) : null}

          {upvoteError ? (
            <div className="app-mt-4">
              <InlineAlert tone="danger" title={upvoteError} />
            </div>
          ) : null}

          <div className="app-mt-6">
            <ActionBar
              upvoted={post.upvoted}
              upvotes={post.upvotes}
              own={post.isAuthor}
              comments={post.commentCount}
              commentsHref="#binh-luan"
              commentsLocked={post.lockLevel !== 'NONE'}
              canSummarize={post.wordCount >= 300}
              onSummarize={() => setSummaryOpen(true)}
              saved={false}
              onUpvote={() => void handlePostUpvote()}
              onSave={() => {}}
              onReport={() => {
                if (!authCoordinator.getSession().epoch) {
                  void navigate('/login')
                  return
                }
                setReportOpen(true)
              }}
            />
          </div>
          <PostSummaryPanel
            open={summaryOpen}
            postId={post.id}
            textVersion={post.textVersion}
            onClose={() => setSummaryOpen(false)}
          />
          {reportOpen ? (
            <ReportContentDialog
              targetType="POST"
              targetId={post.id}
              onClose={() => setReportOpen(false)}
            />
          ) : null}
        </PostBody>
      </div>
      <div id="binh-luan">
        <CommentSection postId={post.id} lockLevel={post.lockLevel} />
      </div>
    </UserPage>
  )
}
