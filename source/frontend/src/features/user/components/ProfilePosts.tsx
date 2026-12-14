import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { restorePost } from '@/features/post/api'
import { apiFetch } from '@/shared/api'
import { Anchor, Button, InlineAlert } from '@/shared/ui'
import { formatDate } from '@/shared/format'
import { authCoordinator } from '@/shared/authCoordinator'
type Item = { id: number; title: string; publishState: string; createdAt: string }
type Page = { items: Item[]; nextCursor: string | null }
export function ProfilePosts({ userId, tab }: { userId: number; tab: string }) {
 const { t } = useTranslation()
 const [page, setPage] = useState<Page | null>(null), [error, setError] = useState(false), [busy, setBusy] = useState(true)
 const [cursor, setCursor] = useState<string | null>(null)
 useEffect(() => {
  const abort = new AbortController(), generation = authCoordinator.captureGeneration()
  void apiFetch<Page>(`/users/${userId}/posts`, { query: { tab, cursor }, signal: abort.signal })
   .then(result => { if (!abort.signal.aborted && generation === authCoordinator.captureGeneration()) setPage(previous => ({ items: cursor ? [...(previous?.items ?? []), ...result.items] : result.items, nextCursor: result.nextCursor })) })
   .catch(() => { if (!abort.signal.aborted) setError(true) })
   .finally(() => { if (!abort.signal.aborted) setBusy(false) })
  return () => abort.abort()
 }, [userId, tab, cursor])
 return <section className="is-col" aria-busy={busy}>
  {error ? <InlineAlert tone="danger" title={t('user.profile.loadError')} /> : null}
  {busy && !page ? <p role="status">{t('user.profile.loading')}</p> : null}
  {page && !page.items.length ? <p>{t('user.profile.postsEmpty')}</p> : null}
  {page?.items.length ? <div className="is-feed">{page.items.map(item => <article className="is-postcard" key={item.id}>
   <div className="is-meta">
    {tab === 'deleted' || item.publishState !== 'PUBLISHED' ? <span>{t(`user.profile.state.${item.publishState}`)} · </span> : null}
    <time dateTime={item.createdAt}>{formatDate(item.createdAt)}</time>
   </div>
   <h2 className="is-postcard__title">{tab === 'deleted' ? item.title : <Anchor href={`/p/${item.id}`}>{item.title}</Anchor>}</h2>
   {tab === 'deleted' ? <Button disabled={busy} onClick={() => {
    setBusy(true); void restorePost(item.id).then(() => setPage(p => p ? { ...p, items: p.items.filter(row => row.id !== item.id) } : p)).catch(() => setError(true)).finally(() => setBusy(false))
   }}>{t('user.profile.restore')}</Button> : null}
  </article>)}</div> : null}
  {page?.nextCursor ? <Button busy={busy} onClick={() => { setBusy(true); setError(false); setCursor(page.nextCursor) }}>{t('user.profile.loadMore')}</Button> : null}
 </section>
}
