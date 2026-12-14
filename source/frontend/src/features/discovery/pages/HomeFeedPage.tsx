import { useEffect, useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import { useQueryClient } from '@tanstack/react-query'
import { UserPage } from '@/app/layouts/UserPage'
import { useSession } from '@/shared/auth'
import { Button, EmptyState, ErrorState, PostCard, SkeletonPostList, Tabs, TrendingRow } from '@/shared/ui'
import { trendingKey, useTrending, type TrendingKind, type TrendingPost, type TrendingTaxonomy } from '../api'
import { useTemporalFeed } from '../hooks/useTemporalFeed'
import type { FeedTab } from '../types'

export default function HomeFeedPage() {
  const { epoch, user } = useSession()
  const [params] = useSearchParams()
  const tab = ['following','group','newest'].includes(params.get('tab') ?? '') ? params.get('tab')! : 'trending'
  return tab === 'trending' ? <TrendingFeed key={epoch} epoch={epoch} /> : <TemporalFeed key={String(epoch)+tab} tab={tab as FeedTab} epoch={epoch} authenticated={Boolean(user)} />
}
function FeedTabs(){
 const { t } = useTranslation()
 const [params,setParams]=useSearchParams()
 return <>
 <h1 className="is-sr">{t('discovery.feedLabel')}</h1>
 <Tabs label={t('discovery.feedLabel')} value={params.get('tab')??'trending'} tabs={[{id:'trending',label:'Thịnh hành'},{id:'following',label:'Đang theo dõi'},{id:'group',label:'Nhóm'},{id:'newest',label:'Mới nhất'}]}
  onChange={id=>setParams(previous=>{
    const next = new URLSearchParams(previous)
    if (id === 'trending') {
      next.delete('tab')
    } else {
      next.set('tab', id)
      next.delete('sub')
    }
    return next
  })}/>
 </>
}
function TemporalFeed({tab,epoch,authenticated}:{tab:FeedTab;epoch:unknown;authenticated:boolean}) {
 const enabled=tab==='newest'||authenticated
 const feed=useTemporalFeed(tab,epoch,enabled)
 if(!enabled)return <UserPage variant="two"><FeedTabs/><EmptyState icon="forum" title="Đăng nhập để xem bảng tin" description={tab==='group'?'Xem bài viết từ các nhóm bạn tham gia.':'Xem bài viết từ người dùng và Chủ đề bạn theo dõi.'} actions={<a className="is-btn is-btn--text-primary" href={'/login?next='+encodeURIComponent('/?tab='+tab)}>Đăng nhập</a>} headingLevel={2}/></UserPage>
 return <UserPage variant="two"><FeedTabs/>
  {feed.hasNew?<Button variant="secondary" disabled={feed.busy} onClick={()=>void feed.prepend()}>Có bài mới</Button>:null}
  {feed.pending?<SkeletonPostList/>:null}
  {feed.items.length ? <div className="is-feed">{feed.items.map(post=><PostCard key={post.id} feedPostId={post.id} title={post.title} href={'/p/'+post.id} excerpt={post.excerpt} author={post.author} time={post.publishedAt}
   grade={post.gradeLevel?.replace('GRADE_','')==='10'?10:post.gradeLevel?.replace('GRADE_','')==='11'?11:post.gradeLevel?.replace('GRADE_','')==='12'?12:null}
   group={post.group?{name:post.group.name,href:'/g/'+post.group.id}:null} topics={post.topics.map(t=>({name:t.name,href:'/search?topic='+t.id}))} tags={post.tags} upvotes={post.upvoteCount} comments={post.commentCount}/>)}</div> : null}
  {feed.error?<ErrorState kind="error" title="Chưa tải được bảng tin" actions={<Button variant="text-primary" onClick={()=>void feed.load(true)}>Thử lại</Button>}/>:null}
  {!feed.pending&&!feed.error&&!feed.items.length?<EmptyState icon="category" title="Chưa có bài viết" description={tab==='group'&&feed.page?.emptyReason==='NO_RELATION'?'Bạn chưa tham gia nhóm nào.':tab==='following'?'Theo dõi người dùng hoặc Chủ đề để xem bài viết tại đây.':'Các bài viết mới sẽ xuất hiện tại đây.'}
    actions={tab!=='newest'?<a className="is-btn is-btn--text-primary" href={tab==='group'?'/groups':'/search'}>{tab==='group'?'Khám phá nhóm':'Tìm kiếm'}</a>:undefined} headingLevel={2}/>:null}
  {feed.page?.nextCursor&&!feed.error?<Button variant="secondary" disabled={feed.busy} onClick={()=>void feed.load()}>Tải thêm</Button>:null}
 </UserPage>
}
function TrendingFeed({ epoch }: { epoch: unknown }) {
  const { t } = useTranslation()
  const [params, setParams] = useSearchParams()
  const kind: TrendingKind = params.get('sub') === 'topic' ? 'topic' : params.get('sub') === 'tag' ? 'tag' : 'post'
  const query = useTrending(kind, epoch)
  const client = useQueryClient()
  const sentinel = useRef<HTMLDivElement>(null)
  const { fetchNextPage, hasNextPage, isFetchingNextPage, isError } = query
  useEffect(() => {
    if (!sentinel.current || !hasNextPage || isFetchingNextPage || isError || typeof IntersectionObserver === 'undefined') return
    const observer = new IntersectionObserver(([entry]) => { if (entry.isIntersecting) void fetchNextPage() })
    observer.observe(sentinel.current)
    return () => observer.disconnect()
  }, [fetchNextPage, hasNextPage, isFetchingNextPage, isError])
  const items = query.data?.pages.flatMap((page) => page.items) ?? []
  const retry = () => void client.resetQueries({ queryKey: trendingKey(kind, epoch), exact: true })
  return <UserPage variant="two"><FeedTabs/>
    <Tabs sub label={t('discovery.types')} value={kind} tabs={(['post', 'topic', 'tag'] as const).map((id) => ({ id, label: t(`discovery.${id}`) }))}
      onChange={(id) => setParams((previous) => { const next = new URLSearchParams(previous); next.delete('tab'); next.set('sub', id); return next })} />
    {query.isPending ? <SkeletonPostList /> : null}
    {kind === 'post' ? <div className="is-feed">{(items as TrendingPost[]).map((post) => <PostCard key={post.id}
      title={post.title} href={`/p/${post.id}`} excerpt={post.excerpt} author={post.author} time={post.publishedAt}
      grade={post.gradeLevel === '10' || post.gradeLevel === '11' || post.gradeLevel === '12' ? Number(post.gradeLevel) as 10 | 11 | 12 : null}
      group={post.group ? { name: post.group.name, href: `/g/${post.group.id}` } : null}
      topics={post.topics.map((topic) => ({ name: topic.name, href: `/search?topic=${topic.id}` }))} tags={post.tags}
      upvotes={post.upvoteCount} comments={post.commentCount} status={post.author?.isBanned ? <span>{t('discovery.banned')}</span> : null} />)}</div>
      : <ol className="is-list">{(items as TrendingTaxonomy[]).map((item) => <TrendingRow key={item.id} rank={item.rank} kind={kind}
        name={kind === 'tag' ? item.name.replace(/^#+/, '') : item.name} href={`/search?${kind}=${encodeURIComponent(kind === 'tag' ? item.name : String(item.id))}`} points={item.score} />)}</ol>}
    {query.isError ? <ErrorState kind="error" title={t('discovery.error')} description={t('discovery.errorDescription')}
      actions={<Button variant="text-primary" onClick={retry}>{t('discovery.retry')}</Button>} /> : null}
    {!query.isPending && !query.isError && !items.length ? <EmptyState icon="category" title={t('discovery.empty')} description={t('discovery.emptyDescription')} headingLevel={2} /> : null}
    <div ref={sentinel} aria-hidden="true" />
    {query.hasNextPage && !query.isError ? <Button variant="secondary" disabled={query.isFetchingNextPage} onClick={() => void query.fetchNextPage()}>{t(query.isFetchingNextPage ? 'discovery.loading' : 'discovery.more')}</Button> : null}
  </UserPage>
}
