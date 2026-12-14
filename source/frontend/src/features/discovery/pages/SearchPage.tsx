import { useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useQueryClient } from '@tanstack/react-query'
import { ApiError } from '@/shared/api'
import { UserPage } from '@/app/layouts/UserPage'
import { useSession } from '@/shared/auth'
import { Button, Dialog, EmptyState, ErrorState, PostCard, SkeletonPostList } from '@/shared/ui'
import { useSearchPosts } from '../hooks/useSearchPosts'
import { SearchFilterPanel } from '../components/SearchFilterPanel'
import { SecondaryResultsSection } from '../components/SecondaryResultsSection'
import { TopicFollowHeader } from '../components/TopicFollowHeader'

export default function SearchPage() {
 const { t } = useTranslation(); const [params, setParams] = useSearchParams(); const { status } = useSession(); const authenticated = status === 'ready'
 const [prompt, setPrompt] = useState(false); const search = useSearchPosts(params); const sentinel = useRef<HTMLDivElement>(null); const client = useQueryClient()
 const first = search.data?.pages[0]; const last = search.data?.pages.at(-1)
 const items = [...new Map((search.data?.pages.flatMap(page => page.items) ?? []).map(post => [post.id, post])).values()]
 const { hasNextPage, isFetchingNextPage, fetchNextPage, isError } = search
 useEffect(() => {
  if (!sentinel.current || !hasNextPage || isFetchingNextPage || isError || typeof IntersectionObserver === 'undefined') return
  const observer = new IntersectionObserver(([entry]) => { if (entry.isIntersecting) void fetchNextPage() }); observer.observe(sentinel.current); return () => observer.disconnect()
 }, [hasNextPage, isFetchingNextPage, fetchNextPage, isError])
 const update = (key: string, value: string) => setParams(previous => {
  const next = new URLSearchParams(previous); next.delete('cursor')
  if (key === '*') for (const name of ['topic', 'topicId', 'tag', 'time', 'following', 'sort']) next.delete(name)
  else { if (key === 'topic') next.delete('topicId'); if (value) next.set(key, value); else next.delete(key) }
  return next
 })
 return <UserPage variant="three" aside={<SearchFilterPanel key={params.get('topic') ?? params.get('topicId') ?? ''} params={params} authenticated={authenticated} activeTopic={first?.activeTopic} update={update} prompt={() => setPrompt(true)} />}>
  <h1 className="is-h1">{search.input.q.trim() ? t('discovery.search.results', { query: search.input.q }) : t('discovery.search.title')}</h1>
  {first?.activeTopic ? <TopicFollowHeader topic={first.activeTopic} authenticated={authenticated} prompt={() => setPrompt(true)} /> : null}
  {!search.enabled ? <EmptyState icon="search" title={t('discovery.search.idle')} description={t('discovery.search.idleDescription')} headingLevel={2} /> : null}
  {search.enabled && search.isPending ? <SkeletonPostList /> : null}
  {search.input.q.trim() && first?.secondary ? <SecondaryResultsSection data={first.secondary} /> : null}
  <div className="is-feed">{items.map(post => <PostCard key={post.id} title={post.title} href={'/p/' + post.id} excerpt={post.excerpt} author={post.author} time={post.publishedAt}
   grade={['10', '11', '12'].includes(post.gradeLevel?.replace('GRADE_', '') ?? '') ? Number(post.gradeLevel?.replace('GRADE_', '')) as 10 | 11 | 12 : null}
   group={post.group ? { name: post.group.name, href: '/g/' + post.group.id } : null} topics={post.topics.map(topic => ({ name: topic.name, href: '/search?topic=' + topic.id }))}
   tags={post.tags} upvotes={post.upvoteCount} comments={post.commentCount} />)}</div>
  {search.enabled && !search.isPending && !search.isError && !items.length ? <EmptyState icon="search" title={t('discovery.search.empty')} description={t('discovery.search.emptyDescription')} headingLevel={2} /> : null}
  {search.isError ? <ErrorState kind="error" title={t('discovery.search.error')} actions={<Button variant="text-primary" onClick={() => {
   if (search.error instanceof ApiError && search.error.status === 409) void client.resetQueries({ queryKey: ['discovery', 'search'] })
   else void (items.length ? search.fetchNextPage() : search.refetch())
  }}>{t('discovery.search.retry')}</Button>} /> : null}
  {hasNextPage && !isError ? <div ref={sentinel}><Button disabled={isFetchingNextPage} onClick={() => void fetchNextPage()}>{t('discovery.search.more')}</Button></div> : null}
  {last?.capReached && items.length >= 120 && last.loadedCount >= 120 ? <EmptyState icon="search" title={t('discovery.search.endCap')} description={t('discovery.search.endCapDescription')} headingLevel={2} /> : null}
  <Dialog open={prompt} onClose={() => setPrompt(false)} title={t(authenticated ? 'discovery.search.smartUnavailable' : 'discovery.search.loginTitle')}
   footer={authenticated ? undefined : <Button href={'/login?next=' + encodeURIComponent('/search?' + params.toString())}>{t('discovery.search.login')}</Button>}><p>{t(authenticated ? 'discovery.search.smartUnavailable' : 'discovery.search.loginDescription')}</p></Dialog>
 </UserPage>
}
