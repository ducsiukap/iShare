import { useCallback, useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { formatDate } from '@/shared/format'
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
import { getGroup, kickGroupMember, listGroupMembers, setGroupMemberRole } from '../api'
import { GroupSubpageHeader } from '../components/GroupSubpageHeader'
import { GroupAboutCard } from '../components/GroupAboutCard'
import type { GroupMemberView, GroupView } from '../types'

export default function GroupMembersPage() {
  const { t } = useTranslation()
  const { id } = useParams<{ id: string }>()
  const session = useSession()
  const groupId = Number(id)

  const [group, setGroup] = useState<GroupView | null>(null)
  const [members, setMembers] = useState<GroupMemberView[]>([])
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
    setMembers([])
    try {
      const [grp, page] = await Promise.all([
        getGroup(groupId),
        listGroupMembers(groupId, null),
      ])
      if (seq !== reqSeq.current) return
      setGroup(grp)
      setMembers(page.items)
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
  }, [load, session.epoch])

  async function handleLoadMore() {
    if (!nextCursor || loadingMore) return
    const seq = reqSeq.current
    setLoadingMore(true)
    try {
      const page = await listGroupMembers(groupId, nextCursor)
      if (seq !== reqSeq.current) return
      setMembers((prev) => [...prev, ...page.items])
      setNextCursor(page.nextCursor)
    } catch (err) {
      if (seq === reqSeq.current) {
        setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
      }
    } finally {
      if (seq === reqSeq.current) setLoadingMore(false)
    }
  }

  async function handleRoleChange(member: GroupMemberView, nextRole: 'GROUP_MOD' | 'MEMBER') {
    if (member.userId == null || pendingUserId !== null) return
    setPendingUserId(member.userId)
    setActionError(null)
    try {
      const updated = await setGroupMemberRole(groupId, member.userId, { role: nextRole })
      setMembers((prev) =>
        prev.map((m) =>
          m.memberId === member.memberId
            ? {
                ...m,
                role: updated.role,
                modAppointedAt: updated.modAppointedAt,
                allowedActions:
                  updated.role === 'GROUP_MOD' ? ['DEMOTE_MOD', 'KICK'] : ['APPOINT_MOD', 'KICK'],
              }
            : m,
        ),
      )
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

  async function handleKick(member: GroupMemberView) {
    if (member.userId == null || pendingUserId !== null) return
    setPendingUserId(member.userId)
    setActionError(null)
    try {
      await kickGroupMember(groupId, member.userId)
      setMembers((prev) => prev.filter((m) => m.memberId !== member.memberId))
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
    <UserPage variant="three" aside={<GroupAboutCard group={group} />}>
      <GroupSubpageHeader group={group} activeTab="members" />

      {actionError ? <InlineAlert tone="danger" title={actionError} /> : null}

      {members.length === 0 ? (
        <EmptyState icon="group" title={t('group.members.emptyTitle')} />
      ) : (
        <List>
          {members.map((m) => {
            const roleLabel =
              m.role === 'OWNER'
                ? t('group.common.owner')
                : m.role === 'GROUP_MOD'
                  ? t('group.common.groupMod')
                  : undefined
            const roleTone = m.role === 'GROUP_MOD' ? 'info' : 'neutral'
            const isBusy = pendingUserId === m.userId
            const statusText =
              m.role === 'GROUP_MOD' && m.modAppointedAt
                ? t('group.members.modSince', { date: formatDate(m.modAppointedAt) })
                : t('group.members.joinedAt', { date: formatDate(m.joinedAt) })

            return (
              <UserRow
                key={m.memberId}
                user={
                  m.userId == null
                    ? null
                    : {
                        displayName: m.displayName,
                        username: m.username ?? '',
                        avatarUrl: m.avatarUrl,
                      }
                }
                roleLabel={roleLabel}
                roleTone={roleTone}
                status={<span className="is-small is-muted">{statusText}</span>}
                actions={
                  <div className="is-row app-gap-2">
                    {m.allowedActions.includes('APPOINT_MOD') ? (
                      <Button
                        type="button"
                        size="sm"
                        disabled={locked || isBusy}
                        onClick={() => void handleRoleChange(m, 'GROUP_MOD')}
                      >
                        {t('group.members.appointMod')}
                      </Button>
                    ) : null}
                    {m.allowedActions.includes('DEMOTE_MOD') ? (
                      <Button
                        type="button"
                        size="sm"
                        disabled={locked || isBusy}
                        onClick={() => void handleRoleChange(m, 'MEMBER')}
                      >
                        {t('group.members.demoteMod')}
                      </Button>
                    ) : null}
                    {m.allowedActions.includes('KICK') ? (
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        disabled={locked || isBusy}
                        onClick={() => void handleKick(m)}
                      >
                        {t('group.members.kick')}
                      </Button>
                    ) : null}
                  </div>
                }
              />
            )
          })}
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
