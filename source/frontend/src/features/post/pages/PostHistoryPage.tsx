import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { UserPage } from '@/app/layouts/UserPage'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import {
  EmptyState,
  ErrorState,
  Icon,
  InlineAlert,
  Link,
  LoadMore,
  PostMeta,
  RichText,
} from '@/shared/ui'
import { getPostRevisions } from '../api'
import { parseRichText } from '../richText'
import type { RevisionView } from '../types'

function parsePostId(raw: string | undefined): number | null {
  if (!raw) return null
  const num = Number(raw)
  return Number.isInteger(num) && num > 0 ? num : null
}

function mergeRevisions(existing: RevisionView[], incoming: RevisionView[]): RevisionView[] {
  const seen = new Set(existing.map((item) => item.id))
  const next = [...existing]
  for (const item of incoming) {
    if (!seen.has(item.id)) {
      seen.add(item.id)
      next.push(item)
    }
  }
  return next
}

export default function PostHistoryPage() {
  const { id } = useParams<{ id: string }>()
  const session = useSession()
  const postId = parsePostId(id)

  if (postId === null) {
    return (
      <UserPage variant="two">
        <ErrorState kind="not-found" fullPage />
      </UserPage>
    )
  }

  return (
    <PostHistoryContent
      key={`${session.epoch ?? ''}:${postId}`}
      postId={postId}
      epoch={session.epoch ?? ''}
    />
  )
}

function PostHistoryContent({ postId, epoch }: { postId: number; epoch: string }) {
  const { t } = useTranslation()
  const [items, setItems] = useState<RevisionView[]>([])
  const [nextCursor, setNextCursor] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadingMore, setLoadingMore] = useState(false)
  const [errorKind, setErrorKind] = useState<'not-found' | 'error' | null>(null)
  const [moreError, setMoreError] = useState<string | null>(null)

  const active = useRef(true)
  const pendingMore = useRef(false)

  useEffect(() => {
    active.current = true
    const controller = new AbortController()
    const generation = authCoordinator.captureGeneration()

    void getPostRevisions(postId, null, undefined, controller.signal)
      .then((page) => {
        if (
          !active.current ||
          controller.signal.aborted ||
          (authCoordinator.getSession().epoch ?? '') !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setItems(page.items)
        setNextCursor(page.nextCursor)
        setLoading(false)
      })
      .catch((failure: unknown) => {
        if (
          !active.current ||
          controller.signal.aborted ||
          (authCoordinator.getSession().epoch ?? '') !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setErrorKind(failure instanceof ApiError && failure.status === 404 ? 'not-found' : 'error')
        setLoading(false)
      })

    return () => {
      active.current = false
      controller.abort()
    }
  }, [postId, epoch])

  async function handleLoadMore() {
    if (!nextCursor || pendingMore.current) return
    const generation = authCoordinator.captureGeneration()
    pendingMore.current = true
    setLoadingMore(true)
    setMoreError(null)
    try {
      const page = await getPostRevisions(postId, nextCursor)
      if (
        !active.current ||
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setItems((prev) => mergeRevisions(prev, page.items))
      setNextCursor(page.nextCursor)
    } catch (failure) {
      if (!active.current) return
      if (failure instanceof ApiError && failure.status === 404) {
        setErrorKind('not-found')
      } else {
        setMoreError(t('post.history.loadMoreError'))
      }
    } finally {
      pendingMore.current = false
      if (active.current) setLoadingMore(false)
    }
  }

  if (errorKind) {
    return (
      <UserPage variant="two">
        <ErrorState kind={errorKind} fullPage />
      </UserPage>
    )
  }

  return (
    <UserPage variant="two">
      <Link href={`/p/${postId}`} className="is-row app-gap-2 app-self-start">
        <Icon name="arrow_back" size="sm" />
        {t('post.history.backToPost')}
      </Link>
      <div className="is-col">
        <h1 className="is-h1">{t('post.history.title')}</h1>
      </div>

      {loading ? (
        <p role="status">{t('post.history.loading')}</p>
      ) : items.length === 0 ? (
        <EmptyState
          icon="history"
          title={t('post.history.emptyTitle')}
          description={t('post.history.emptyBody')}
        />
      ) : (
        <div className="is-feed">
          {items.map((rev) => (
            <article key={rev.id} className="is-postcard">
              <PostMeta
                author={
                  rev.editor.anonymous && rev.editor.id === null
                    ? null
                    : {
                        displayName: rev.editor.displayName,
                        username: rev.editor.username ?? '',
                        avatarUrl: rev.editor.avatarUrl,
                      }
                }
                time={rev.editedAt}
              />
              <h2 className="is-postcard__title">{rev.title}</h2>
              <RichText content={parseRichText(rev.content)} kind="post" className="is-prose is-prose--sm" />
            </article>
          ))}
          {moreError ? <InlineAlert tone="danger" title={moreError} /> : null}
          <LoadMore
            label={t('post.history.loadMore')}
            loading={loadingMore}
            done={nextCursor === null}
            onLoadMore={() => void handleLoadMore()}
          />
        </div>
      )}
    </UserPage>
  )
}
