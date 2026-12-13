import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import {
  Anchor,
  Button,
  EmptyState,
  ErrorState,
  GroupCard,
  InlineAlert,
  LoadMore,
  PageHeader,
  Skeleton,
  StatusLabel,
  buttonClass,
} from '@/shared/ui'
import { joinGroup } from '../api'
import { useGroupDirectoryQuery } from '../hooks/useGroupQueries'
import type { GroupCardView } from '../types'

export default function GroupsPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const session = useSession()
  const isAuth = session.status === 'ready' && session.user !== null
  const { items, setItems, nextCursor, loading, loadingMore, error, reload, loadMore } =
    useGroupDirectoryQuery()
  const [joiningId, setJoiningId] = useState<number | null>(null)
  const [joinError, setJoinError] = useState<string | null>(null)

  async function handleQuickJoin(group: GroupCardView) {
    if (!isAuth || joiningId !== null) return
    setJoiningId(group.id)
    setJoinError(null)
    try {
      const outcome = await joinGroup(group.id, {})
      if (outcome.state === 'JOINED') {
        setItems((prev) =>
          prev.map((item) => (item.id === group.id ? { ...item, viewerRole: 'MEMBER' } : item)),
        )
      } else {
        navigate(`/g/${group.id}`)
      }
    } catch (err) {
      if (err instanceof ApiError && err.status === 400) {
        navigate(`/g/${group.id}`)
      } else {
        setJoinError(err instanceof ApiError ? err.message : t('group.common.genericError'))
      }
    } finally {
      setJoiningId(null)
    }
  }

  return (
    <UserPage variant="two">
      <PageHeader
        title={t('group.directory.title')}
        subtitle={
          isAuth ? t('group.directory.memberSubtitle') : t('group.directory.guestSubtitle')
        }
        actions={
          isAuth ? (
            <Anchor className={buttonClass('primary')} href="/groups/new">
              {t('group.directory.createCta')}
            </Anchor>
          ) : (
            <Anchor className={buttonClass('primary')} href="/login">
              {t('group.directory.loginToJoin')}
            </Anchor>
          )
        }
      />

      {joinError ? <InlineAlert tone="danger" title={joinError} /> : null}

      {loading ? (
        <div className="is-grid3" aria-busy="true">
          <Skeleton variant="line" />
          <Skeleton variant="line" />
          <Skeleton variant="line" />
        </div>
      ) : error ? (
        <ErrorState
          kind={error instanceof ApiError && error.status === 503 ? 'maintenance' : 'error'}
          title={
            error instanceof ApiError && error.status === 503
              ? error.message
              : t('group.directory.errorTitle')
          }
          description={t('group.directory.errorText')}
          actions={
            <Button type="button" variant="primary" onClick={() => void reload()}>
              {t('group.common.retry')}
            </Button>
          }
        />
      ) : items.length === 0 ? (
        <EmptyState
          icon="group"
          title={t('group.directory.emptyTitle')}
          description={t('group.directory.emptyText')}
        />
      ) : (
        <>
          <div className="is-grid3">
            {items.map((group) => {
              const locked = group.modState === 'LOCKED'
              let action = null
              if (group.viewerRole !== null) {
                action = (
                  <StatusLabel icon="check" tone="success">
                    {t('group.directory.joined')}
                  </StatusLabel>
                )
              } else if (isAuth && !locked) {
                action = (
                  <Button
                    type="button"
                    size="sm"
                    variant="primary"
                    busy={joiningId === group.id}
                    onClick={() => void handleQuickJoin(group)}
                  >
                    {group.privacy === 'PUBLIC'
                      ? t('group.directory.join')
                      : t('group.directory.sendRequest')}
                  </Button>
                )
              }

              return (
                <GroupCard
                  key={group.id}
                  name={group.name}
                  href={`/g/${group.id}`}
                  description={group.description}
                  visibility={group.privacy}
                  locked={locked}
                  action={action}
                  headingLevel={2}
                />
              )
            })}
          </div>
          {nextCursor ? (
            <LoadMore
              loading={loadingMore}
              done={false}
              onLoadMore={() => void loadMore()}
              label={t('group.common.loadMore')}
            />
          ) : null}
        </>
      )}
    </UserPage>
  )
}
