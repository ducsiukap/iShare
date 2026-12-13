import { useCallback, useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams, useSearchParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { formatDateTime } from '@/shared/format'
import {
  Anchor,
  Button,
  DescriptionList,
  EmptyState,
  ErrorState,
  IconButton,
  InlineAlert,
  LoadMore,
  Menu,
  PostCard,
  SectionCard,
  SkeletonPostList,
  StatusLabel,
  Tabs,
  buttonClass,
  type MenuEntry,
  type TabItem,
} from '@/shared/ui'
import type { GradeLevel, PostDetailView } from '@/features/post/types'
import {
  getGroup,
  getInvitePreview,
  getJoinOptions,
  joinGroup,
  withdrawJoinRequest,
} from '../api'
import { GroupInviteDialog } from '../components/GroupInviteDialog'
import { GroupJoinQuestionDialog } from '../components/GroupJoinQuestionDialog'
import { GroupLeaveDialog } from '../components/GroupLeaveDialog'
import type { GroupView, InvitePreview, JoinOptions } from '../types'

function gradeNumber(grade: GradeLevel | null): 10 | 11 | 12 | null {
  if (grade === 'GRADE_10') return 10
  if (grade === 'GRADE_11') return 11
  if (grade === 'GRADE_12') return 12
  return null
}

function renderPostCard(post: PostDetailView) {
  return (
    <PostCard
      key={post.id}
      title={post.title ?? ''}
      href={`/p/${post.id}`}
      author={
        post.isAnonymous || post.author.anonymous
          ? null
          : {
              displayName: post.author.displayName,
              username: post.author.username ?? '',
              avatarUrl: post.author.avatarUrl,
            }
      }
      time={formatDateTime(post.publishedAt ?? post.createdAt)}
      grade={gradeNumber(post.gradeLevel)}
      topics={post.topics.map((tp) => ({ name: tp.name, href: `/t/${tp.slug}` }))}
      tags={post.tags.map((tg) => tg.name)}
      upvotes={post.upvotes}
      comments={post.commentCount}
    />
  )
}

export default function GroupPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { id } = useParams<{ id: string }>()
  const [searchParams] = useSearchParams()
  const session = useSession()
  const isAuth = session.status === 'ready' && session.user !== null

  const groupId = Number(id)
  const inviteCode = searchParams.get('invite')

  const [group, setGroup] = useState<GroupView | null>(null)
  const [invitePreview, setInvitePreview] = useState<InvitePreview | null>(null)
  const [joinOptions, setJoinOptions] = useState<JoinOptions | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const [joinBusy, setJoinBusy] = useState(false)
  const [joinDialogOpen, setJoinDialogOpen] = useState(false)
  const [inviteDialogOpen, setInviteDialogOpen] = useState(false)
  const [leaveDialogOpen, setLeaveDialogOpen] = useState(false)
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
    setGroup(null)
    setInvitePreview(null)
    setJoinOptions(null)
    setActionError(null)

    try {
      const data = await getGroup(groupId, null)
      if (seq !== reqSeq.current) return
      setGroup(data)
      if (isAuth && data.viewerRole === null) {
        try {
          const opts = await getJoinOptions(groupId)
          if (seq === reqSeq.current) setJoinOptions(opts)
        } catch {
          // non-fatal
        }
      }
    } catch (err) {
      if (seq !== reqSeq.current) return
      if (err instanceof ApiError && err.status === 404 && inviteCode) {
        try {
          const preview = await getInvitePreview(inviteCode)
          if (seq === reqSeq.current) {
            setInvitePreview(preview)
            setLoading(false)
            return
          }
        } catch {
          // fall through to error
        }
      }
      setError(err)
    } finally {
      if (seq === reqSeq.current) setLoading(false)
    }
  }, [groupId, inviteCode, isAuth, t])

  useEffect(() => {
    void load()
  }, [load, session.epoch])

  async function handleLoadMore() {
    if (!group?.nextCursor || loadingMore) return
    const seq = reqSeq.current
    setLoadingMore(true)
    try {
      const next = await getGroup(groupId, group.nextCursor)
      if (seq !== reqSeq.current) return
      setGroup((prev) =>
        prev
          ? {
              ...prev,
              posts: [...prev.posts, ...next.posts],
              nextCursor: next.nextCursor,
            }
          : prev,
      )
    } catch (err) {
      if (seq === reqSeq.current) {
        setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
      }
    } finally {
      if (seq === reqSeq.current) setLoadingMore(false)
    }
  }

  async function handleJoinClick() {
    if (!group || joinBusy) return
    setActionError(null)
    setJoinBusy(true)
    try {
      const opts = joinOptions ?? (await getJoinOptions(groupId))
      setJoinOptions(opts)
      if (opts.joinQuestion || group.privacy === 'PRIVATE') {
        setJoinDialogOpen(true)
      } else {
        await joinGroup(groupId, {})
        await load()
      }
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setJoinBusy(false)
    }
  }

  async function handleWithdrawClick() {
    if (!joinOptions?.myRequestId || joinBusy) return
    setActionError(null)
    setJoinBusy(true)
    try {
      await withdrawJoinRequest(groupId, joinOptions.myRequestId)
      await load()
    } catch (err) {
      setActionError(err instanceof ApiError ? err.message : t('group.common.genericError'))
    } finally {
      setJoinBusy(false)
    }
  }

  if (loading) {
    return (
      <UserPage variant="two">
        <SkeletonPostList />
      </UserPage>
    )
  }

  if (invitePreview) {
    return (
      <UserPage variant="two">
        <SectionCard>
          <div className="is-pagehead app-items-start">
            <div className="is-col app-gap-2">
              <div className="is-row app-gap-2">
                <StatusLabel icon="lock">{t('ui.group.private')}</StatusLabel>
              </div>
              <h1 className="is-h1">{invitePreview.name}</h1>
              {invitePreview.description ? (
                <p className="is-muted">{invitePreview.description}</p>
              ) : null}
            </div>
            {isAuth ? (
              <Button type="button" variant="primary" onClick={() => setJoinDialogOpen(true)}>
                {t('group.view.requestJoin')}
              </Button>
            ) : (
              <Anchor className={buttonClass('primary')} href="/login">
                {t('group.view.loginToJoin')}
              </Anchor>
            )}
          </div>
        </SectionCard>

        <div className="is-feed">
          <EmptyState
            icon="lock"
            title={t('group.view.privateEmptyTitle')}
            description={t('group.view.invitePreviewHint')}
          />
        </div>

        <GroupJoinQuestionDialog
          open={joinDialogOpen}
          groupId={groupId}
          groupName={invitePreview.name}
          joinQuestion={null}
          onClose={() => setJoinDialogOpen(false)}
          onSuccess={() => {
            setJoinDialogOpen(false)
            void load()
          }}
        />
      </UserPage>
    )
  }

  if (error || !group) {
    const apiErr = error instanceof ApiError ? error : null
    return (
      <UserPage variant="two">
        <ErrorState
          kind={
            apiErr?.status === 404
              ? 'not-found'
              : apiErr?.status === 503
                ? 'maintenance'
                : 'error'
          }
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
  const can = (action: GroupView['allowedActions'][number]) =>
    group.allowedActions.includes(action)

  const tabs: TabItem[] = [
    { id: 'posts', label: t('group.view.tabPosts') },
    { id: 'members', label: t('group.view.tabMembers') },
  ]
  if (can('MANAGE_REQUESTS')) {
    tabs.push({ id: 'requests', label: t('group.view.tabRequests') })
  }
  if (can('MANAGE_QUEUE')) {
    tabs.push({ id: 'queue', label: t('group.view.tabQueue') })
  }
  if (can('MANAGE_BLOCKS')) {
    tabs.push({ id: 'blocked', label: t('group.view.tabBlocks') })
  }

  const menuItems: MenuEntry[] = []
  if (can('LEAVE') && !locked) {
    menuItems.push({
      type: 'item',
      label: t('group.view.leaveGroup'),
      icon: 'logout',
      danger: true,
      onSelect: () => setLeaveDialogOpen(true),
    })
  }

  const aside = (
    <SectionCard compact>
      <h2 className="is-label">{t('group.view.aboutTitle')}</h2>
      <DescriptionList
        items={[
          {
            term: t('group.view.preApproval'),
            detail: group.isPreApprovalOn ? t('group.common.on') : t('group.common.off'),
          },
          {
            term: t('group.view.anonymous'),
            detail: group.isAnonymousOn ? t('group.common.on') : t('group.common.off'),
          },
        ]}
      />
    </SectionCard>
  )

  return (
    <UserPage variant="three" aside={aside}>
      <SectionCard>
        <div className="is-pagehead app-items-start">
          <div className="is-col app-gap-2">
            <div className="is-row app-gap-2">
              <StatusLabel icon={group.privacy === 'PUBLIC' ? 'group' : 'lock'}>
                {group.privacy === 'PUBLIC' ? t('ui.group.public') : t('ui.group.private')}
              </StatusLabel>
              {locked ? (
                <StatusLabel icon="lock" tone="danger">
                  {t('ui.group.locked')}
                </StatusLabel>
              ) : null}
            </div>
            <h1 className="is-h1">{group.name}</h1>
            {group.description ? <p className="is-muted">{group.description}</p> : null}
          </div>

          <div className="is-row app-gap-2">
            {can('POST') && !locked ? (
              <Anchor className={buttonClass('primary')} href={`/write?group=${group.id}`}>
                {t('group.view.writeInGroup')}
              </Anchor>
            ) : null}
            {can('INVITE') && !locked ? (
              <Button type="button" onClick={() => setInviteDialogOpen(true)}>
                {t('group.view.invite')}
              </Button>
            ) : null}
            {can('EDIT_SETTINGS') ? (
              <Anchor className={buttonClass()} href={`/g/${group.id}/settings`}>
                {t('group.view.settings')}
              </Anchor>
            ) : null}
            {!isAuth && can('JOIN') ? (
              <Anchor className={buttonClass('primary')} href="/login">
                {t('group.view.loginToJoin')}
              </Anchor>
            ) : null}
            {isAuth && can('JOIN') && !locked ? (
              <Button
                type="button"
                variant="primary"
                busy={joinBusy}
                onClick={() => void handleJoinClick()}
              >
                {group.privacy === 'PUBLIC' ? t('group.view.join') : t('group.view.requestJoin')}
              </Button>
            ) : null}
            {isAuth && can('WITHDRAW_JOIN') ? (
              <Button
                type="button"
                variant="ghost"
                busy={joinBusy}
                onClick={() => void handleWithdrawClick()}
              >
                {t('group.view.withdrawRequest')}
              </Button>
            ) : null}
            {menuItems.length > 0 ? (
              <Menu
                label={t('group.view.moreActions')}
                trigger={<IconButton icon="more_horiz" label={t('group.view.moreActions')} />}
                items={menuItems}
              />
            ) : null}
          </div>
        </div>
      </SectionCard>

      {locked ? (
        <InlineAlert tone="warning" title={t('group.view.lockedTitle')}>
          {t('group.view.lockedText')}
        </InlineAlert>
      ) : null}

      {actionError ? <InlineAlert tone="danger" title={actionError} /> : null}

      {isAuth && can('WITHDRAW_JOIN') ? (
        <InlineAlert tone="info" title={t('group.view.pendingBadge')} />
      ) : null}

      <Tabs
        label={t('group.view.tabsAria')}
        tabs={tabs}
        value="posts"
        onChange={(nextTab) => {
          if (nextTab === 'members') navigate(`/g/${group.id}/members`)
          else if (nextTab === 'requests') navigate(`/g/${group.id}/requests`)
          else if (nextTab === 'queue') navigate(`/g/${group.id}/queue`)
          else if (nextTab === 'blocked') navigate(`/g/${group.id}/blocked`)
        }}
      />

      <div className="is-feed">
        {group.posts.length === 0 ? (
          <EmptyState
            icon={group.privacy === 'PRIVATE' && group.viewerRole === null ? 'lock' : 'group'}
            title={
              group.privacy === 'PRIVATE' && group.viewerRole === null
                ? t('group.view.privateEmptyTitle')
                : t('group.view.emptyPosts')
            }
          />
        ) : (
          group.posts.map(renderPostCard)
        )}
      </div>

      {group.nextCursor ? (
        <LoadMore
          loading={loadingMore}
          done={false}
          onLoadMore={() => void handleLoadMore()}
          label={t('group.common.loadMore')}
        />
      ) : null}

      <GroupJoinQuestionDialog
        open={joinDialogOpen}
        groupId={group.id}
        groupName={group.name}
        joinQuestion={joinOptions?.joinQuestion ?? null}
        onClose={() => setJoinDialogOpen(false)}
        onSuccess={() => {
          setJoinDialogOpen(false)
          void load()
        }}
      />

      <GroupInviteDialog
        open={inviteDialogOpen}
        groupId={group.id}
        groupName={group.name}
        onClose={() => setInviteDialogOpen(false)}
      />

      <GroupLeaveDialog
        open={leaveDialogOpen}
        groupId={group.id}
        groupName={group.name}
        locked={locked}
        onClose={() => setLeaveDialogOpen(false)}
        onLeft={(res) => {
          setLeaveDialogOpen(false)
          if (res.groupDeleted) navigate('/groups')
          else void load()
        }}
      />
    </UserPage>
  )
}
