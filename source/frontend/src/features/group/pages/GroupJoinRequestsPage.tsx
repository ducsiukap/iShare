import { useCallback, useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import {
  Anchor,
  Avatar,
  Button,
  EmptyState,
  ErrorState,
  InlineAlert,
  Link,
  LoadMore,
  Skeleton,
  buttonClass,
} from '@/shared/ui'
import {
  approveJoinRequest,
  blockJoinUser,
  getGroup,
  listJoinRequests,
  rejectJoinRequest,
} from '../api'
import { GroupSubpageHeader } from '../components/GroupSubpageHeader'
import type { GroupView, JoinRequestView } from '../types'

export default function GroupJoinRequestsPage() {
  const { t } = useTranslation()
  const { id } = useParams<{ id: string }>()
  const groupId = Number(id)

  const [group, setGroup] = useState<GroupView | null>(null)
  const [items, setItems] = useState<JoinRequestView[]>([])
  const [nextCursor, setNextCursor] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [pendingRowId, setPendingRowId] = useState<number | null>(null)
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
        listJoinRequests(groupId, null),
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
      const page = await listJoinRequests(groupId, nextCursor)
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

  async function runRowAction(requestId: number, action: () => Promise<unknown>) {
    if (pendingRowId !== null) return
    setPendingRowId(requestId)
    setActionError(null)
    try {
      await action()
      setItems((prev) => prev.filter((row) => row.requestId !== requestId))
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        await load()
      } else {
        setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
      }
    } finally {
      setPendingRowId(null)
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
      <GroupSubpageHeader group={group} activeTab="requests" />

      {actionError ? <InlineAlert tone="danger" title={actionError} /> : null}

      <div className="is-feed">
        {items.length === 0 ? (
          <EmptyState icon="group" title={t('group.requests.emptyTitle')} />
        ) : (
          items.map((req) => {
            const busy = pendingRowId === req.requestId
            return (
              <article key={req.requestId} className="is-postcard is-col app-gap-3">
                <div className="is-meta">
                  <Avatar name={req.requester.displayName} src={req.requester.avatarUrl} size="sm" />
                  <Link
                    className="is-meta__name"
                    href={req.requester.profileUrl ?? `/u/${req.requester.username ?? req.requester.id}`}
                  >
                    {req.requester.displayName}
                  </Link>
                  {req.requester.username ? <span>@{req.requester.username}</span> : null}
                </div>
                {req.answer ? <p>{req.answer}</p> : null}
                <div className="is-row app-gap-2">
                  <Button
                    type="button"
                    variant="primary"
                    size="sm"
                    disabled={locked || busy}
                    onClick={() =>
                      void runRowAction(req.requestId, () =>
                        approveJoinRequest(groupId, req.requestId),
                      )
                    }
                  >
                    {t('group.requests.accept')}
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    disabled={locked || busy}
                    onClick={() =>
                      void runRowAction(req.requestId, () =>
                        rejectJoinRequest(groupId, req.requestId),
                      )
                    }
                  >
                    {t('group.requests.reject')}
                  </Button>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    disabled={locked || busy}
                    onClick={() =>
                      void runRowAction(req.requestId, () =>
                        blockJoinUser(groupId, req.requester.id),
                      )
                    }
                  >
                    {t('group.requests.blockSender')}
                  </Button>
                </div>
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
