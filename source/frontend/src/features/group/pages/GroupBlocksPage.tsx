import { useCallback, useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import {
  Anchor,
  Button,
  EmptyState,
  ErrorState,
  InlineAlert,
  List,
  LoadMore,
  Skeleton,
  UserRow,
  buttonClass,
} from '@/shared/ui'
import { getGroup, listGroupBlocks, unblockJoinUser } from '../api'
import { GroupSubpageHeader } from '../components/GroupSubpageHeader'
import type { GroupView, JoinBlockRow } from '../types'

export default function GroupBlocksPage() {
  const { t } = useTranslation()
  const { id } = useParams<{ id: string }>()
  const groupId = Number(id)

  const [group, setGroup] = useState<GroupView | null>(null)
  const [items, setItems] = useState<JoinBlockRow[]>([])
  const [nextCursor, setNextCursor] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [pendingUserId, setPendingUserId] = useState<number | null>(null)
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
        listGroupBlocks(groupId, null),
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
      const page = await listGroupBlocks(groupId, nextCursor)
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

  async function handleUnblock(row: JoinBlockRow) {
    if (pendingUserId !== null) return
    setPendingUserId(row.user.id)
    setActionError(null)
    try {
      await unblockJoinUser(groupId, row.user.id)
      setItems((prev) => prev.filter((item) => item.blockId !== row.blockId))
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        await load()
      } else {
        setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
      }
    } finally {
      setPendingUserId(null)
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
      <GroupSubpageHeader group={group} activeTab="blocked" />

      {actionError ? <InlineAlert tone="danger" title={actionError} /> : null}

      {items.length === 0 ? (
        <EmptyState icon="block" title={t('group.blocks.emptyTitle')} />
      ) : (
        <List>
          {items.map((row) => (
            <UserRow
              key={row.blockId}
              user={{
                displayName: row.user.displayName,
                username: row.user.username ?? '',
                avatarUrl: row.user.avatarUrl,
              }}
              actions={
                <Button
                  type="button"
                  size="sm"
                  disabled={locked || pendingUserId === row.user.id}
                  onClick={() => void handleUnblock(row)}
                >
                  {t('group.blocks.unblock')}
                </Button>
              }
            />
          ))}
        </List>
      )}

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
