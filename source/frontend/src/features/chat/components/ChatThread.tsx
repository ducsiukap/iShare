import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError, TransportError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { dayKey, formatDate, formatDateTime } from '@/shared/format'
import { useSseEvent } from '@/shared/sse'
import { Button, ChatComposer, DateSeparator, EmptyState, ErrorState, JumpToLatest, MessageBubble, MessageList, Skeleton, showToast } from '@/shared/ui'
import { chatKeys, isFeatureDisabled, useConversation, useMarkReadMutation, useMessages, useSendMessageMutation } from '../api'
import {
  DEFAULT_RETRY_SECONDS,
  MAX_WORDS,
  applyIncoming,
  applyRead,
  buildTimeline,
  countWords,
  draftProblem,
  givenName,
  listMessages,
  newestMessage,
  upsertMessage,
  type InboxPages,
  type MessagePages,
} from '../model'
import type { ChatReadEvent, MessageView, ReaderView } from '../types'

/** Còn cách đáy ít hơn ngần này thì coi là đang xem tin mới nhất (px). */
const BOTTOM_SLACK = 24
/** Cuộn gần đỉnh thì tải thêm tin cũ (px). */
const TOP_SLACK = 40

/** Nội dung cuộc trò chuyện (SCR-M16-02): đầu cuộc, lịch sử, tin mới qua SSE, đã xem, ô soạn. */
export function ChatThread({ id }: { id: number }) {
  const { t } = useTranslation()
  const qc = useQueryClient()
  const viewerId = useSession().user?.id ?? 0
  const detail = useConversation(id)
  const history = useMessages(id)
  const send = useSendMessageMutation(id)
  const markRead = useMarkReadMutation(id)

  const messages = useMemo(() => listMessages(history.data?.pages), [history.data])
  const newest = newestMessage(messages)
  const isMember = detail.data?.memberStatus === 'ACTIVE'

  const scroller = useRef<HTMLDivElement>(null)
  const atBottomRef = useRef(true)
  const olderAnchor = useRef<{ height: number; top: number } | null>(null)
  const lastMarked = useRef(0)
  const draft = useRef('')
  const [atBottom, setAtBottom] = useState(true)
  const [unreadBelow, setUnreadBelow] = useState(false)
  const [visible, setVisible] = useState(() => document.visibilityState === 'visible')
  const [error, setError] = useState<string | null>(null)
  const [counter, setCounter] = useState<string | null>(null)
  const [lockedSeconds, setLockedSeconds] = useState(0)
  const [composerKey, setComposerKey] = useState(0)

  // ---- cuộn ----
  const scrollToBottom = useCallback(() => {
    const el = scroller.current
    if (!el) return
    el.scrollTop = el.scrollHeight
    atBottomRef.current = true
    setAtBottom(true)
    setUnreadBelow(false)
  }, [])

  useLayoutEffect(() => {
    const el = scroller.current
    if (!el) return
    if (olderAnchor.current) {
      // Tin cũ vừa được chèn lên đầu: giữ nguyên vị trí đang đọc (FR-M16-04.02).
      el.scrollTop = el.scrollHeight - olderAnchor.current.height + olderAnchor.current.top
      olderAnchor.current = null
      return
    }
    if (atBottomRef.current) el.scrollTop = el.scrollHeight
  }, [messages.length, newest?.id])

  function loadOlder() {
    const el = scroller.current
    if (!el || !history.hasNextPage || history.isFetchingNextPage) return
    olderAnchor.current = { height: el.scrollHeight, top: el.scrollTop }
    void history.fetchNextPage()
  }

  function onScroll() {
    const el = scroller.current
    if (!el) return
    const near = el.scrollHeight - el.scrollTop - el.clientHeight < BOTTOM_SLACK
    atBottomRef.current = near
    setAtBottom(near)
    if (near) setUnreadBelow(false)
    if (el.scrollTop < TOP_SLACK) loadOlder()
  }

  // ---- mốc đã đọc (FR-M16-07.01–.04): tin mới nhất của người khác, đang ở đáy và cửa sổ đang hiện ----
  useEffect(() => {
    const onVisibility = () => setVisible(document.visibilityState === 'visible')
    document.addEventListener('visibilitychange', onVisibility)
    return () => document.removeEventListener('visibilitychange', onVisibility)
  }, [])

  const markReadMutate = markRead.mutate
  useEffect(() => {
    if (!newest || !isMember || !atBottom || !visible) return
    if (newest.senderId === viewerId || newest.id <= lastMarked.current) return
    lastMarked.current = newest.id
    markReadMutate(newest.id, { onError: () => { lastMarked.current = 0 } })
  }, [newest, isMember, atBottom, visible, viewerId, markReadMutate])

  // ---- thời gian thực ----
  useSseEvent<MessageView>('chat.message', (message) => {
    if (message.conversationId !== id) return
    qc.setQueryData<MessagePages>(chatKeys.messages(id), (data) => upsertMessage(data, message))
    if (message.senderId !== viewerId && !atBottomRef.current) setUnreadBelow(true)
  })
  useSseEvent<ChatReadEvent>('chat.read', (event) => {
    if (event.conversationId !== id) return
    const person = (userId: number): ReaderView | null => {
      const partner = detail.data
      if (partner?.partnerId === userId) return { userId, displayName: partner.name, avatarUrl: partner.avatarUrl }
      const known = messages.find((m) => m.senderId === userId)
      return known ? { userId, displayName: known.senderDisplayName, avatarUrl: known.senderAvatarUrl } : null
    }
    let refetch = false
    qc.setQueryData<MessagePages>(chatKeys.messages(id), (data) => {
      const result = applyRead(data, event, { viewerId, person })
      refetch = result.refetch
      return result.data
    })
    if (refetch) void qc.invalidateQueries({ queryKey: chatKeys.messages(id) })
  })

  // ---- gửi tin ----
  useEffect(() => {
    if (lockedSeconds <= 0) return
    const timer = setTimeout(() => {
      setLockedSeconds(0)
      setError(null)
    }, lockedSeconds * 1000)
    return () => clearTimeout(timer)
  }, [lockedSeconds])

  function onDraftChange(text: string) {
    draft.current = text
    if (lockedSeconds > 0) return
    const words = countWords(text)
    if (words > MAX_WORDS) {
      setError(t('chat.error.long'))
      setCounter(t('ui.field.wordCount', { count: words.toLocaleString('vi-VN'), max: MAX_WORDS.toLocaleString('vi-VN') }))
    } else {
      setError(null)
      setCounter(null)
    }
  }

  function reportSendFailure(failure: unknown, resend: () => void) {
    if (failure instanceof ApiError && failure.status === 400 && failure.errors.length > 0) {
      setError(failure.errors[0].message)
    } else if (failure instanceof ApiError && failure.status === 429) {
      const data = failure.data as { retryAfterSeconds?: unknown } | null
      const seconds = typeof data?.retryAfterSeconds === 'number' ? data.retryAfterSeconds : DEFAULT_RETRY_SECONDS
      setError(t('chat.error.fast'))
      setLockedSeconds(Math.max(1, Math.ceil(seconds)))
    } else if (isFeatureDisabled(failure)) {
      showToast({ message: t('chat.error.busy'), tone: 'danger', action: { label: t('chat.resend'), onClick: resend } })
    } else if (failure instanceof ApiError && (failure.status === 403 || failure.status === 404)) {
      // Không còn gửi được (đối phương đã xóa, đã rời nhóm) hoặc cuộc không còn: tải lại đầu cuộc để hiện đúng trạng thái.
      void qc.invalidateQueries({ queryKey: chatKeys.detail(id) })
    } else if (failure instanceof TransportError && failure.kind === 'NETWORK_ERROR') {
      showToast({ message: t('errors.NETWORK_ERROR'), tone: 'danger', action: { label: t('chat.resend'), onClick: resend } })
    } else {
      showToast({ message: t('chat.error.busy'), tone: 'danger', action: { label: t('chat.resend'), onClick: resend } })
    }
  }

  async function submit(text: string, viaToast = false): Promise<void> {
    const problem = draftProblem(text)
    if (problem) {
      setError(t(problem === 'empty' ? 'chat.error.empty' : 'chat.error.long'))
      throw new Error(problem)
    }
    setError(null)
    try {
      const message = await send.mutateAsync(text)
      setCounter(null)
      scrollToBottom()
      qc.setQueryData<InboxPages>(chatKeys.inbox, (data) => applyIncoming(data, message, { viewerId, activeId: id }).data)
      if (viaToast) setComposerKey((key) => key + 1)
    } catch (failure) {
      reportSendFailure(failure, () => { void submit(draft.current, true).catch(() => undefined) })
      throw failure
    }
  }

  // ---- hiển thị ----
  if (detail.isPending || (history.isPending && !history.isError)) {
    return (
      <section className="app-chat-thread" aria-busy="true" aria-label={t('chat.thread.label')}>
        <span className="is-sr">{t('chat.thread.loading')}</span>
        <div className="app-chat-pad is-col" aria-hidden="true">
          <Skeleton variant="title" width="40%" />
          <Skeleton width="70%" />
          <Skeleton width="55%" />
        </div>
      </section>
    )
  }
  if (detail.isError || history.isError) {
    const failure = detail.error ?? history.error
    const missing = failure instanceof ApiError && failure.status === 404
    return (
      <section className="app-chat-thread app-chat-pad" aria-label={t('chat.thread.label')}>
        {missing ? (
          <ErrorState kind="not-found" />
        ) : (
          <ErrorState
            kind="error"
            description={t('chat.thread.error')}
            actions={<Button variant="text-primary" onClick={() => { void detail.refetch(); void history.refetch() }}>{t('ui.error.retry')}</Button>}
          />
        )}
      </section>
    )
  }

  const info = detail.data
  const isGroup = info.type === 'GROUP'
  const masked = info.partnerStatus === 'DELETED' || info.partnerStatus === 'DEACTIVATED'
  let subtitle: string | null = null
  if (isGroup) {
    if (info.memberStatus === 'LEFT' && info.leftAt) subtitle = t('chat.thread.left', { time: formatDateTime(info.leftAt) })
    else if (info.memberStatus === 'REMOVED' && info.leftAt) subtitle = t('chat.thread.removed', { time: formatDateTime(info.leftAt) })
    else subtitle = t('chat.thread.group', { count: info.memberCount ?? 0 })
  } else if (info.username) {
    subtitle = `@${info.username}`
  }
  let blocked: string | null = null
  if (info.memberStatus === 'LEFT') blocked = t('chat.blocked.left')
  else if (info.memberStatus === 'REMOVED') blocked = t('chat.blocked.removed')
  else if (info.partnerStatus === 'DELETED') blocked = t('chat.blocked.deleted')

  const today = dayKey(new Date().toISOString())
  const timeline = buildTimeline(messages, viewerId, isGroup)

  return (
    <section className="app-chat-thread" aria-label={t('chat.thread.label')}>
      <div className="app-chat-head">
        <div>
          <h2 className="is-label">{info.name}</h2>
          {subtitle ? <span className="is-tiny is-muted">{subtitle}</span> : null}
        </div>
      </div>
      <div className="app-chat-scroll" ref={scroller} onScroll={onScroll}>
        {history.hasNextPage ? (
          <div className="is-more">
            <Button size="sm" busy={history.isFetchingNextPage} onClick={loadOlder}>
              {history.isFetchingNextPage ? t('ui.loading') : t('chat.thread.older')}
            </Button>
          </div>
        ) : null}
        {messages.length === 0 ? (
          <EmptyState
            icon="chat_bubble"
            title={t('chat.thread.emptyTitle', { name: givenName(info.name, masked) })}
            description={t('chat.thread.emptyText', { max: MAX_WORDS.toLocaleString('vi-VN') })}
          />
        ) : (
          <MessageList label={info.name}>
            {timeline.map((entry) =>
              entry.kind === 'date' ? (
                <DateSeparator key={entry.key}>{dayKey(entry.iso) === today ? t('chat.today') : formatDate(entry.iso)}</DateSeparator>
              ) : (
                <MessageBubble
                  key={entry.key}
                  text={entry.message.content ?? ''}
                  time={entry.message.sentAt}
                  mine={entry.mine}
                  sender={{ name: entry.message.senderDisplayName, avatarUrl: entry.message.senderAvatarUrl }}
                  senderState={entry.message.senderState}
                  showSender={entry.showSender}
                  recalled={entry.message.recalled}
                  receipt={
                    entry.message.receipt
                      ? entry.message.receipt.status === 'SENT'
                        ? 'sent'
                        : entry.message.receipt.readers.map((r) => ({ name: r.displayName, avatarUrl: r.avatarUrl }))
                      : null
                  }
                />
              ),
            )}
          </MessageList>
        )}
        {!atBottom && unreadBelow ? <JumpToLatest onClick={scrollToBottom} /> : null}
      </div>
      <div className="app-chat-compose">
        <ChatComposer
          key={composerKey}
          onSend={submit}
          onChange={onDraftChange}
          disabled={lockedSeconds > 0}
          blockedReason={blocked}
          error={error}
          counter={counter}
        />
      </div>
    </section>
  )
}
