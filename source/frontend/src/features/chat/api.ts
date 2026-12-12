import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError, apiFetch, type CursorPage } from '@/shared/api'
import { markConversationRead, upsertMessage, type InboxPages, type MessagePages } from './model'
import type { ConversationDetail, ConversationRef, ConversationSummary, MessageView, SuggestResult } from './types'

export const chatKeys = {
  all: ['chat'] as const,
  inbox: ['chat', 'inbox'] as const,
  detail: (id: number) => ['chat', 'detail', id] as const,
  messages: (id: number) => ['chat', 'messages', id] as const,
  suggest: (q: string) => ['chat', 'suggest', q] as const,
}

/** 403 do công tắc Chat tắt: backend gắn `featureDisabled` để phân biệt với lỗi quyền (ARCH-001 §6.5). */
export function isFeatureDisabled(error: unknown): boolean {
  if (!(error instanceof ApiError) || error.status !== 403) return false
  const data = error.data
  return data !== null && typeof data === 'object' && (data as Record<string, unknown>).featureDisabled === true
}

/** Màn hình Chat tự hiện hai lỗi này (hệ thống bận, gửi quá nhanh), nên toast chung của app bỏ qua. */
const handlesLocally = (error: ApiError) => error.status === 429 || isFeatureDisabled(error)

export const getInbox = (cursor?: string) =>
  apiFetch<CursorPage<ConversationSummary>>('/conversations', { query: { cursor }, handles: handlesLocally })
export const getConversation = (id: number) => apiFetch<ConversationDetail>(`/conversations/${id}`, { handles: handlesLocally })
export const getMessages = (id: number, cursor?: string) =>
  apiFetch<CursorPage<MessageView>>(`/conversations/${id}/messages`, { query: { cursor }, handles: handlesLocally })
export const markRead = (id: number, lastMessageId: number) =>
  apiFetch<void>(`/conversations/${id}/read`, { method: 'POST', body: { lastMessageId }, handles: handlesLocally })
export const sendMessage = (id: number, content: string) =>
  apiFetch<MessageView>(`/conversations/${id}/messages`, { method: 'POST', body: { content }, handles: handlesLocally })
export const openDirect = (userId: number) =>
  apiFetch<ConversationRef>('/conversations/direct', { method: 'POST', body: { userId }, handles: handlesLocally })
export const suggestUsers = (q: string, signal?: AbortSignal) =>
  apiFetch<SuggestResult>('/search/suggest', { query: { q }, signal })

const nextCursor = (page: CursorPage<unknown>) => page.nextCursor ?? undefined

/** Hộp thư: 20 cuộc mỗi trang, cuộn xuống tải tiếp (FR-M16-03.08). */
export function useInbox() {
  return useInfiniteQuery({
    queryKey: chatKeys.inbox,
    queryFn: ({ pageParam }) => getInbox(pageParam),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: nextCursor,
  })
}

export function useConversation(id: number) {
  return useQuery({ queryKey: chatKeys.detail(id), queryFn: () => getConversation(id), enabled: Number.isSafeInteger(id) && id > 0 })
}

/** Lịch sử: trang đầu là 20 tin mới nhất, cuộn lên tải trang cũ hơn (FR-M16-04.01–.03). */
export function useMessages(id: number) {
  return useInfiniteQuery({
    queryKey: chatKeys.messages(id),
    queryFn: ({ pageParam }) => getMessages(id, pageParam),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: nextCursor,
    enabled: Number.isSafeInteger(id) && id > 0,
  })
}

/** Gửi tin: thành công thì chèn tin vào cache (khử trùng với sự kiện SSE đến trước). Lỗi để trang xử lý. */
export function useSendMessageMutation(id: number) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (content: string) => sendMessage(id, content),
    onSuccess: (message) => {
      qc.setQueryData<MessagePages>(chatKeys.messages(id), (data) => upsertMessage(data, message))
    },
  })
}

/** Ghi mốc đã đọc rồi bỏ dấu chưa đọc của cuộc ở hộp thư. */
export function useMarkReadMutation(id: number) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (lastMessageId: number) => markRead(id, lastMessageId),
    onSuccess: () => {
      qc.setQueryData<InboxPages>(chatKeys.inbox, (data) => markConversationRead(data, id))
    },
  })
}

/** Mở (hoặc tạo) cuộc 1-1 với một người (FR-M16-01). */
export function useOpenDirectMutation() {
  return useMutation({ mutationFn: (userId: number) => openDirect(userId) })
}

/** Gợi ý người để nhắn khi gõ tên; chỉ gọi khi có chữ. */
export function useUserSuggestions(q: string) {
  const text = q.trim()
  return useQuery({
    queryKey: chatKeys.suggest(text),
    queryFn: ({ signal }) => suggestUsers(text, signal),
    enabled: text.length > 0,
    staleTime: 15_000,
  })
}
