import type { JSONContent } from '@tiptap/core'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import {
  Button,
  Comment,
  CommentList,
  EmptyState,
  InlineAlert,
  LoadMore,
  Menu,
  RichText,
  SegmentedControl,
} from '@/shared/ui'
import { GroupContentRemovalAction } from '@/features/group/components/GroupContentRemovalAction'
import { deleteComment, editComment, getComments, setCommentUpvote } from '../api'
import { parseRichText, serializeRichText } from '../richText'
import type { CommentSort, CommentView, LockLevel } from '../types'
import { CommentComposer } from './CommentComposer'

interface CommentSectionProps {
  postId: number
  lockLevel: LockLevel
  groupId?: number | null
  canRemoveFromGroup?: boolean
}

interface ReplyTarget {
  id: number
  rootId: number
  name: string
  excerpt: string
}

function extractExcerpt(node: JSONContent | null): string {
  if (!node) return ''
  const chunks: string[] = []
  const walk = (item: JSONContent) => {
    if (typeof item.text === 'string' && item.text.trim()) {
      chunks.push(item.text.trim())
    }
    if (Array.isArray(item.content)) {
      for (const child of item.content) {
        walk(child)
      }
    }
  }
  walk(node)
  const joined = chunks.join(' ').trim()
  return joined.length > 80 ? `${joined.slice(0, 77)}...` : joined
}

function updateCommentInTree(
  items: CommentView[],
  updated: CommentView,
): CommentView[] {
  return items.map((root) => {
    if (root.id === updated.id) {
      return { ...updated, replies: root.replies }
    }
    if (root.replies.some((reply) => reply.id === updated.id)) {
      return {
        ...root,
        replies: root.replies.map((reply) => (reply.id === updated.id ? updated : reply)),
      }
    }
    return root
  })
}

function updateCommentUpvoteInTree(
  items: CommentView[],
  commentId: number,
  active: boolean,
  count: number,
): CommentView[] {
  return items.map((root) => {
    if (root.id === commentId) {
      return { ...root, upvoted: active, upvotes: count }
    }
    if (root.replies.some((reply) => reply.id === commentId)) {
      return {
        ...root,
        replies: root.replies.map((reply) =>
          reply.id === commentId ? { ...reply, upvoted: active, upvotes: count } : reply,
        ),
      }
    }
    return root
  })
}

function removeOrMarkDeleted(items: CommentView[], deleted: CommentView): CommentView[] {
  const next: CommentView[] = []
  for (const root of items) {
    if (root.id === deleted.id) {
      if (root.replies.length > 0) {
        next.push({ ...deleted, replies: root.replies })
      }
      continue
    }
    if (root.replies.some((reply) => reply.id === deleted.id)) {
      const remainingReplies = root.replies.filter((reply) => reply.id !== deleted.id)
      if (root.deleted && remainingReplies.length === 0) {
        continue
      }
      next.push({ ...root, replies: remainingReplies })
      continue
    }
    next.push(root)
  }
  return next
}

export function CommentSection({
  postId,
  lockLevel,
  groupId = null,
  canRemoveFromGroup = false,
}: CommentSectionProps) {
  const { t } = useTranslation()
  const [removeCommentId, setRemoveCommentId] = useState<number | null>(null)
  const navigate = useNavigate()
  const session = useSession()
  const epoch = session.epoch ?? ''

  const [sort, setSort] = useState<CommentSort>('TOP')
  const [items, setItems] = useState<CommentView[]>([])
  const [nextCursor, setNextCursor] = useState<string | null>(null)
  const [loadedKey, setLoadedKey] = useState<string | null>(null)
  const [loadingMore, setLoadingMore] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [replyTarget, setReplyTarget] = useState<ReplyTarget | null>(null)
  const [editingId, setEditingId] = useState<number | null>(null)
  const [mutatingId, setMutatingId] = useState<number | null>(null)

  const requestKey = `${epoch}:${postId}:${sort}`
  const loading = loadedKey !== requestKey

  const isCommentsLocked = lockLevel === 'COMMENT_LOCKED' || lockLevel === 'FULLY_LOCKED'
  const commentLockProp =
    lockLevel === 'FULLY_LOCKED'
      ? 'all'
      : lockLevel === 'COMMENT_LOCKED'
        ? 'comments'
        : null

  useEffect(() => {
    const controller = new AbortController()
    const generation = authCoordinator.captureGeneration()

    void getComments(postId, sort, null, 20, controller.signal)
      .then((page) => {
        if (
          controller.signal.aborted ||
          (authCoordinator.getSession().epoch ?? '') !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setError(null)
        setItems(page.items)
        setNextCursor(page.nextCursor)
        setLoadedKey(requestKey)
      })
      .catch((failure: unknown) => {
        if (
          controller.signal.aborted ||
          (authCoordinator.getSession().epoch ?? '') !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setError(failure instanceof ApiError ? failure.message : t('post.comments.loadError'))
        setLoadedKey(requestKey)
      })

    return () => {
      controller.abort()
    }
  }, [postId, sort, epoch, requestKey, t])

  async function handleLoadMore() {
    if (!nextCursor || loadingMore) return
    const generation = authCoordinator.captureGeneration()
    setLoadingMore(true)
    setError(null)
    try {
      const page = await getComments(postId, sort, nextCursor, 20)
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setItems((prev) => [...prev, ...page.items])
      setNextCursor(page.nextCursor)
    } catch (failure) {
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('post.comments.loadError'))
    } finally {
      setLoadingMore(false)
    }
  }

  function handleCreated(created: CommentView) {
    if (created.parentCommentId === null) {
      setItems((prev) => (sort === 'OLDEST' ? [...prev, created] : [created, ...prev]))
      return
    }
    setItems((prev) =>
      prev.map((root) =>
        root.id === created.parentCommentId
          ? { ...root, replies: [...root.replies, created] }
          : root,
      ),
    )
    setReplyTarget(null)
  }

  async function handleEdit(commentId: number, content: JSONContent) {
    if (mutatingId !== null) return
    const generation = authCoordinator.captureGeneration()
    setMutatingId(commentId)
    setError(null)
    try {
      const updated = await editComment(commentId, serializeRichText(content) ?? JSON.stringify(content))
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setItems((prev) => updateCommentInTree(prev, updated))
      setEditingId(null)
    } catch (failure) {
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('post.comments.submitError'))
    } finally {
      setMutatingId(null)
    }
  }

  async function handleUpvote(comment: CommentView) {
    if (!authCoordinator.getSession().epoch) {
      void navigate('/login')
      return
    }
    if (
      mutatingId !== null ||
      lockLevel === 'FULLY_LOCKED' ||
      comment.own ||
      comment.deleted ||
      comment.removed
    ) {
      return
    }
    const generation = authCoordinator.captureGeneration()
    setMutatingId(comment.id)
    setError(null)
    try {
      const updated = await setCommentUpvote(comment.id, !comment.upvoted)
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setItems((prev) =>
        updateCommentUpvoteInTree(prev, comment.id, updated.active, updated.count),
      )
    } catch (failure) {
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('post.upvote.error'))
    } finally {
      setMutatingId(null)
    }
  }

  async function handleDelete(commentId: number) {
    if (mutatingId !== null) return
    const generation = authCoordinator.captureGeneration()
    setMutatingId(commentId)
    setError(null)
    try {
      const deleted = await deleteComment(commentId)
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setItems((prev) => removeOrMarkDeleted(prev, deleted))
      if (editingId === commentId) {
        setEditingId(null)
      }
    } catch (failure) {
      if (
        (authCoordinator.getSession().epoch ?? '') !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('post.comments.submitError'))
    } finally {
      setMutatingId(null)
    }
  }

  function renderCommentNode(comment: CommentView, isRoot: boolean) {
    const parsedContent = parseRichText(comment.content)
    const menuEntries: Array<{
      type: 'item'
      label: string
      danger?: boolean
      onSelect: () => void
    }> = []
    if (comment.own && !comment.deleted && !comment.removed) {
      if (!isCommentsLocked) {
        menuEntries.push({
          type: 'item',
          label: t('post.comments.edit'),
          onSelect: () => setEditingId(comment.id),
        })
      }
      menuEntries.push({
        type: 'item',
        label: t('post.comments.delete'),
        danger: true,
        onSelect: () => void handleDelete(comment.id),
      })
    }

    if (groupId != null && canRemoveFromGroup && !comment.deleted && !comment.removed) {
      menuEntries.push({
        type: 'item',
        label: t('group.removal.menuLabel'),
        danger: true,
        onSelect: () => setRemoveCommentId(comment.id),
      })
    }

    const menuNode =
      menuEntries.length > 0 ? (
        <Menu
          label={t('post.comments.moreActions')}
          trigger={
            <Button variant="ghost" size="sm" aria-label={t('post.comments.moreActions')}>
              …
            </Button>
          }
          items={menuEntries}
        />
      ) : undefined

    const replyNodes = isRoot
      ? (
        <>
          {comment.replies.map((reply) => renderCommentNode(reply, false))}
          {replyTarget && replyTarget.rootId === comment.id ? (
            <CommentComposer
              postId={postId}
              locked={isCommentsLocked}
              replyTo={replyTarget}
              onCancelReply={() => setReplyTarget(null)}
              onCreated={handleCreated}
            />
          ) : null}
        </>
      )
      : undefined

    return (
      <Comment
        key={comment.id}
        id={comment.id}
        author={{
          displayName: comment.author.displayName,
          username: comment.author.username ?? '',
          avatarUrl: comment.author.avatarUrl,
        }}
        isPostAuthor={comment.isPostAuthor}
        time={comment.publishedAt}
        edited={comment.edited}
        quote={!isRoot ? comment.repliedToAuthorName : null}
        own={comment.own}
        upvoted={comment.upvoted}
        upvotes={comment.upvotes}
        onUpvote={() => void handleUpvote(comment)}
        canReply={Boolean(session.user) && !isCommentsLocked && !comment.deleted && !comment.removed}
        lock={commentLockProp}
        deleted={comment.deleted}
        removed={comment.removed}
        menu={menuNode}
        editing={
          editingId === comment.id && parsedContent
            ? {
                initialContent: parsedContent,
                busy: mutatingId === comment.id,
                onCancel: () => setEditingId(null),
                onSubmit: (nextContent) => void handleEdit(comment.id, nextContent),
              }
            : null
        }
        onReply={() =>
          setReplyTarget({
            id: comment.id,
            rootId: comment.parentCommentId ?? comment.id,
            name: comment.author.displayName,
            excerpt: extractExcerpt(parsedContent),
          })
        }
        replies={replyNodes}
      >
        {parsedContent ? <RichText content={parsedContent} kind="comment" /> : null}
      </Comment>
    )
  }

  return (
    <section className="is-card is-col app-gap-6">
      <div className="is-pagehead">
        <h2 className="is-h2">{t('post.comments.title')}</h2>
        <SegmentedControl
          label={t('post.comments.sortLabel')}
          value={sort}
          onChange={(next) => {
            setError(null)
            setSort(next as CommentSort)
          }}
          options={[
            { value: 'TOP', label: t('post.comments.sortTop') },
            { value: 'NEWEST', label: t('post.comments.sortNewest') },
            { value: 'OLDEST', label: t('post.comments.sortOldest') },
          ]}
        />
      </div>

      <CommentComposer
        postId={postId}
        locked={isCommentsLocked}
        onCreated={handleCreated}
      />

      {error ? <InlineAlert tone="danger" title={error} /> : null}

      {loading ? (
        <p role="status">{t('post.comments.loading')}</p>
      ) : items.length === 0 ? (
        <EmptyState
          icon="chat_bubble"
          title={t('post.comments.emptyTitle')}
          description={t('post.comments.emptyBody')}
        />
      ) : (
        <>
          <CommentList label={t('post.comments.title')}>
            {items.map((root) => renderCommentNode(root, true))}
          </CommentList>
          <LoadMore
            loading={loadingMore}
            done={nextCursor === null}
            label={t('post.comments.loadMore')}
            onLoadMore={() => void handleLoadMore()}
          />
        </>
      )}

      {groupId != null && removeCommentId !== null ? (
        <GroupContentRemovalAction
          open
          groupId={groupId}
          targetType="COMMENT"
          targetId={removeCommentId}
          onClose={() => setRemoveCommentId(null)}
          onRemoved={() => {
            const removedId = removeCommentId
            setRemoveCommentId(null)
            setItems((prev) =>
              prev
                .filter((root) => root.id !== removedId)
                .map((root) => ({
                  ...root,
                  replies: root.replies.filter((r) => r.id !== removedId),
                })),
            )
          }}
        />
      ) : null}
    </section>
  )
}
