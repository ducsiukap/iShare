import { useTranslation } from 'react-i18next'
import { Button, SectionCard } from '@/shared/ui'
import type { TopicHeader } from '../hooks/useSearchPosts'
/** Follow is owned by Interaction; no endpoint exists in the current backend. */
export function TopicFollowHeader({ topic, authenticated, prompt }: { topic: TopicHeader; authenticated: boolean; prompt: () => void }) {
 const { t } = useTranslation()
 return <SectionCard title={topic.name}><Button disabled={authenticated} onClick={prompt}>{t(topic.following ? 'discovery.search.unfollow' : 'discovery.search.follow')}</Button>
  {authenticated ? <p className="is-muted">{t('discovery.search.followUnavailable')}</p> : null}</SectionCard>
}
