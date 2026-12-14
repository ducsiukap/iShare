import '../user.css'
import { ProfilePosts } from '../components/ProfilePosts'
import { UserPage } from '@/app/layouts/UserPage'
import { useEffect, useState } from 'react'
import { useParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { Avatar, Badge, InlineAlert, Link, Tabs } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { formatDate } from '@/shared/format'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { StartChatButton } from '@/features/chat/components/StartChatButton'
import { ReportUserButton } from '@/features/administration/components/ReportUserButton'
import { getPublicProfile, type ProfileView } from '../api'

function ProfilePageContent() {
  const { username = '' } = useParams(), session = useSession()
  return <ProfileHeader key={`${username}:${session.epoch ?? 'guest'}`} username={username} />
}
function ProfileHeader({ username }: { username: string }) {
  const { t } = useTranslation()
  const [view, setView] = useState<ProfileView | null>(null), [error, setError] = useState<number | null>(null), [tab, setTab] = useState('posts')
  useEffect(() => {
    const controller = new AbortController(), generation = authCoordinator.captureGeneration()
    void getPublicProfile(username, controller.signal).then((result) => {
      if (!controller.signal.aborted && generation === authCoordinator.captureGeneration()) setView(result)
    }).catch((failure: unknown) => {
      if (!controller.signal.aborted && generation === authCoordinator.captureGeneration()) setError(failure instanceof ApiError ? failure.status : 0)
    })
    return () => controller.abort()
  }, [username])
  if (error !== null) return <InlineAlert tone="danger" title={t(error === 404 ? 'user.profile.notFound' : 'user.profile.loadError')} />
  if (!view) return <p role="status">{t('user.profile.loading')}</p>
  const next = `/login?next=${encodeURIComponent(`/u/${view.username}`)}`
  return <section className="is-col">
    <div className="is-card user-profile-header">
      <Avatar name={view.displayName ?? view.username} src={view.avatarUrl} size="lg" />
      <div className="is-col user-profile-content">
      <div className="user-profile-top"><div className="user-heading">
      <h1 className="is-h1">{view.displayName ?? view.username}</h1><p className="is-muted">@{view.username}</p></div>
      {view.isOwner ? <Link href="/profile/edit">{t('user.profile.edit')}</Link> : view.canMessage ? <span className="is-row"><StartChatButton userId={view.id} /><ReportUserButton userId={view.id} /></span> : <Link href={next}>{t('ui.header.login')}</Link>}
      </div>
      {view.isBanned ? <InlineAlert tone="warning" title={t('user.profile.banned')} /> : null}
      {view.bio ? <p>{view.bio}</p> : null}
      <p className="is-small is-muted">
        {view.gradeLevel ? <>{t(`enums.GradeLevel.${view.gradeLevel}`)} · </> : null}
        {t('user.profile.joined', { date: formatDate(view.joinedAt) })}
      </p>
      <div className="user-profile-stats">
        <span>{t('user.profile.points', { count: view.points })}</span>
        <span>{t('user.profile.followers', { count: view.followers })}</span><span>{t('user.profile.following', { count: view.following })}</span>
      </div>
      {view.badges.length || view.weeklyTitle ? (
        <div className="user-profile-rewards">{view.badges.map((badge) => <Badge key={badge.id} name={badge.name} achievedAt={badge.earnedAt} />)}{view.weeklyTitle ? <Badge name={view.weeklyTitle.name} /> : null}</div>
      ) : null}
      </div>
    </div>
    <Tabs label={t('user.profile.tabs')} value={tab} onChange={setTab} tabs={view.tabs.map((id) => ({ id, label: t(`user.profile.${id}`) }))} />
    {tab === 'bookmark' ? <InlineAlert tone="info" title={t('user.profile.contentUnavailable')} /> : <ProfilePosts key={`${view.id}:${tab}`} userId={view.id} tab={tab} />}
  </section>
}

export default function ProfilePage() { return <UserPage><ProfilePageContent /></UserPage> }
