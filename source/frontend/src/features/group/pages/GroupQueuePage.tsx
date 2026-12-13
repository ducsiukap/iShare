import { useCallback, useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import { formatDateTime } from '@/shared/format'
import {
  Anchor,
  Button,
  EmptyState,
  ErrorState,
  InlineAlert,
  LoadMore,
  Skeleton,
  StatusLabel,
  TextArea,
  buttonClass,
} from '@/shared/ui'
import {
  approveGroupPost,
  claimGroupPost,
  getGroup,
  listGroupQueue,
  openGroupQueuePost,
  rejectGroupPost,
} from '../api'
import { GroupSubpageHeader } from '../components/GroupSubpageHeader'
import type { GroupView, QueuePostView } from '../types'

export default function GroupQueuePage() {
  const { t } = useTranslation()
  const { id } = useParams<{ id: string }>()
  const groupId = Number(id)

  const [group, setGroup] = useState<GroupView | null>(null)
  const [items, setItems] = useState<QueuePostView[]>([])
  const [nextCursor, setNextCursor] = useState<string | null>(null)
  const [reasons, setReasons] = useState<Record<number, string>>({})
  const [reasonErrors, setReasonErrors] = useState<Record<number, string>>({})
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [pendingPostId, setPendingPostId] = useState<number | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const reqSeq = useRef(0)

  const load = useCallback(async () => {
    if (!Number.isInteger(groupId) || groupId <= 0) {
      setError(new ApiError(404, t('group.view.notFoundTitle'), null))
      setLoading(false)
      return
    }
    const seq = ++reqSeq.current
    setLoading(true)
    setError(null)
    setActionError(null)
    try {
      const [grp, page] = await Promise.all([
        getGroup(groupId),
        listGroupQueue(groupId, null),
      ])
      if (seq !== reqSeq.current) return
      setGroup(grp)
      setItems(page.items)
      setNextCursor(page.nextCursor)
    } catch (err) {
      if (seq !== reqSeq.current) return
      setError(err)
    } finally {
      if (seq === reqSeq.current) setLoading(false)
    }
  }, [groupId, t])

  useEffect(() => {
    void load()
  }, [load])

  async function handleLoadMore() {
    if (!nextCursor || loadingMore) return
    const seq = reqSeq.current
    setLoadingMore(true)
    try {
      const page = await listGroupQueue(groupId, nextCursor)
      if (seq !== reqSeq.current) return
      setItems((prev) => [...prev, ...page.items])
      setNextCursor(page.nextCursor)
    } catch (err) {
      if (seq === reqSeq.current) {
        setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
      }
    } finally {
      if (seq === reqSeq.current) setLoadingMore(false)
    }
  }

  async function handleOpenDetail(post: QueuePostView) {
    if (pendingPostId !== null) return
    setPendingPostId(post.postId)
    setActionError(null)
    try {
      const refreshed = await openGroupQueuePost(groupId, post.postId, {
        reviewVersion: post.reviewVersion,
      })
      setItems((prev) => prev.map((p) => (p.postId === post.postId ? refreshed : p)))
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) await load()
      else setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setPendingPostId(null)
    }
  }

  async function handleClaim(post: QueuePostView) {
    if (pendingPostId !== null) return
    setPendingPostId(post.postId)
    setActionError(null)
    try {
      const res = await claimGroupPost(groupId, post.postId, {
        reviewVersion: post.reviewVersion,
      })
      setItems((prev) =>
        prev.map((p) =>
          p.postId === post.postId
            ? {
                ...p,
                holder: res.holder,
                reviewVersion: res.reviewVersion,
                holdVersion: res.holdVersion,
              }
            : p,
        ),
      )
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) await load()
      else setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setPendingPostId(null)
    }
  }

  async function handleApprove(post: QueuePostView) {
    if (pendingPostId !== null) return
    setPendingPostId(post.postId)
    setActionError(null)
    try {
      await approveGroupPost(groupId, post.postId, {
        reviewVersion: post.reviewVersion,
        holdVersion: post.holdVersion,
      })
      setItems((prev) => prev.filter((p) => p.postId !== post.postId))
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) await load()
      else setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setPendingPostId(null)
    }
  }

  async function handleReject(post: QueuePostView) {
    const reason = (reasons[post.postId] ?? '').trim()
    if (!reason) {
      setReasonErrors((prev) => ({
        ...prev,
        [post.postId]: t('group.queue.rejectReasonRequired'),
      }))
      return
    }
    if (pendingPostId !== null) return
    setPendingPostId(post.postId)
    setActionError(null)
    try {
      await rejectGroupPost(groupId, post.postId, {
        reviewVersion: post.reviewVersion,
        holdVersion: post.holdVersion,
        reason,
      })
      setItems((prev) => prev.filter((p) => p.postId !== post.postId))
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) await load()
      else setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setPendingPostId(null)
    }
  }

  if (loading) {
    return (
      <UserPage variant="two">
        <Skeleton variant="line" />
      </UserPage>
    )
  }

  if (error || !group) {
    const apiErr = error instanceof ApiError ? error : null
    return (
      <UserPage variant="two">
        <ErrorState
          kind={apiErr?.status === 403 ? 'forbidden' : apiErr?.status === 404 ? 'not-found' : 'error'}
          title={apiErr?.message ?? t('group.view.notFoundTitle')}
          actions={
            <Anchor className={buttonClass('primary')} href="/groups">
              {t('group.directory.title')}
            </Anchor>
          }
        />
      </UserPage>
    )
  }

  const locked = group.modState === 'LOCKED'

  return (
    <UserPage variant="two">
      <GroupSubpageHeader group={group} activeTab="queue" />

      {actionError ? <InlineAlert tone="danger" title={actionError} /> : null}

      <div className="is-feed">
        {items.length === 0 ? (
          <EmptyState icon="group" title={t('group.queue.emptyTitle')} />
        ) : (
          items.map((post) => {
            const busy = pendingPostId === post.postId
            return (
              <article key={post.postId} className="is-postcard is-col app-gap-3">
                <div className="is-meta">
                  <span>{formatDateTime(post.createdAt)}</span>
                  {post.isAnonymous ? (
                    <StatusLabel icon="visibility_off" tone="info">
                      {t('group.queue.anonymousPost')}
                    </StatusLabel>
                  ) : null}
                  {post.holder ? (
                    <StatusLabel tone="info">
                      {t('group.queue.heldBy', { name: post.holder.displayName })}
                    </StatusLabel>
                  ) : null}
                </div>

                {post.title ? <h2 className="is-h2">{post.title}</h2> : null}
                {post.content ? <p>{post.content}</p> : null}

                {post.canDecide ? (
                  post.holder ? (
                    <>
                      <TextArea
                        label={t('group.queue.rejectReasonLabel')}
                        rows={2}
                        disabled={locked || busy}
                        value={reasons[post.postId] ?? ''}
                        onChange={(e) => {
                          const val = e.target.value
                          setReasons((prev) => ({ ...prev, [post.postId]: val }))
                          if (reasonErrors[post.postId]) {
                            setReasonErrors((prev) => ({ ...prev, [post.postId]: '' }))
                          }
                        }}
                        error={reasonErrors[post.postId] || undefined}
                        hint={t('group.queue.rejectReasonHint')}
                      />
                      <div className="is-row app-gap-2">
                        <Button
                          type="button"
                          variant="primary"
                          disabled={locked || busy}
                          onClick={() => void handleApprove(post)}
                        >
                          {t('group.queue.approve')}
                        </Button>
                        <Button
                          type="button"
                          disabled={locked || busy}
                          onClick={() => void handleReject(post)}
                        >
                          {t('group.queue.reject')}
                        </Button>
                        <Button
                          type="button"
                          variant="ghost"
                          disabled={locked || busy}
                          onClick={() => void handleOpenDetail(post)}
                        >
                          {t('group.queue.openDetail')}
                        </Button>
                      </div>
                    </>
                  ) : (
                    <div className="is-row app-gap-2">
                      <Button
                        type="button"
                        variant="primary"
                        disabled={locked || busy}
                        onClick={() => void handleClaim(post)}
                      >
                        {t('group.queue.claim')}
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        disabled={locked || busy}
                        onClick={() => void handleOpenDetail(post)}
                      >
                        {t('group.queue.openDetail')}
                      </Button>
                      <span className="is-small is-muted">{t('group.queue.claimHint')}</span>
                    </div>
                  )
                ) : null}
              </article>
            )
          })
        )}
      </div>

      {nextCursor ? (
        <LoadMore
          loading={loadingMore}
          done={false}
          onLoadMore={() => void handleLoadMore()}
          label={t('group.common.loadMore')}
        />
      ) : null}
    </UserPage>
  )
}
