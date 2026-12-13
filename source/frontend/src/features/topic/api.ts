import { keepPreviousData, useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/react-query'
import { ApiError, apiFetch, type PagedResult } from '@/shared/api'
import type { ModTagFilter, ModTagItem, TagView } from './types'

export const MOD_TAG_PAGE_SIZE = 20

export const topicKeys = {
  all: ['topic'] as const,
  modTagsRoot: ['topic', 'mod-tags'] as const,
  modTags: (query: string, page: number, size: number) => ['topic', 'mod-tags', { query, page, size }] as const,
}

/** Chuẩn hóa từ khóa tìm Tag: bỏ khoảng trắng thừa và dấu `#` ở đầu. */
export function normalizeTagQuery(raw: string): string {
  let value = raw.trim()
  while (value.startsWith('#')) {
    value = value.slice(1).trim()
  }
  return value
}

/** Chuẩn hóa lý do tùy chọn trước khi gửi: rỗng hoặc toàn khoảng trắng → `null`. */
export function normalizeTagReason(raw?: string): string | null {
  if (!raw) return null
  const trimmed = raw.trim()
  return trimmed.length > 0 ? trimmed : null
}

/** Cập nhật đúng dòng Tag theo `id` trong một trang kết quả và giữ nguyên `postCount` (BR-M05-26). */
export function mergeTagRowInPage(page: PagedResult<ModTagItem> | undefined, updated: TagView): PagedResult<ModTagItem> | undefined {
  if (!page) return page
  let changed = false
  const items = page.items.map((row) => {
    if (row.id !== updated.id) return row
    changed = true
    return { ...row, name: updated.name, status: updated.status }
  })
  return changed ? { ...page, items } : page
}

/** Cập nhật dòng Tag trên mọi trang `mod-tags` đang lưu cache React Query. */
export function mergeTagRowInCache(queryClient: QueryClient, updated: TagView): void {
  queryClient.setQueriesData<PagedResult<ModTagItem>>({ queryKey: topicKeys.modTagsRoot }, (old) => mergeTagRowInPage(old, updated))
}

/** Hộp thoại tự xử lý lỗi 400/404/500/403 (không bắn toast chung trùng lặp); giữ 401/503 cho AppGate. */
const handlesMutationError = (error: ApiError) => error.status === 400 || error.status === 403 || error.status === 404 || error.status >= 500

export function getModTags(filter: ModTagFilter, page: number, size = MOD_TAG_PAGE_SIZE, signal?: AbortSignal) {
  const normalized = normalizeTagQuery(filter.query ?? '')
  return apiFetch<PagedResult<ModTagItem>>('/mod/tags', {
    method: 'GET',
    query: { query: normalized || undefined, page, size },
    signal,
  })
}

export function disableTag(tagId: number, reason?: string) {
  return apiFetch<TagView>(`/mod/tags/${tagId}/disable`, {
    method: 'POST',
    body: { reason: normalizeTagReason(reason) },
    handles: handlesMutationError,
  })
}

export function enableTag(tagId: number, reason?: string) {
  return apiFetch<TagView>(`/mod/tags/${tagId}/enable`, {
    method: 'POST',
    body: { reason: normalizeTagReason(reason) },
    handles: handlesMutationError,
  })
}

export function useModTags(filter: ModTagFilter, page: number, size = MOD_TAG_PAGE_SIZE) {
  const normalized = normalizeTagQuery(filter.query ?? '')
  return useQuery({
    queryKey: topicKeys.modTags(normalized, page, size),
    queryFn: ({ signal }) => getModTags({ query: normalized }, page, size, signal),
    // Gõ tìm hoặc chuyển trang thì giữ bảng cũ tới khi có kết quả mới, không nháy khung chờ.
    placeholderData: keepPreviousData,
  })
}

export function useDisableTagMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ tagId, reason }: { tagId: number; reason?: string }) => disableTag(tagId, reason),
    onSuccess: (updated) => {
      mergeTagRowInCache(queryClient, updated)
    },
  })
}

export function useEnableTagMutation() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ tagId, reason }: { tagId: number; reason?: string }) => enableTag(tagId, reason),
    onSuccess: (updated) => {
      mergeTagRowInCache(queryClient, updated)
    },
  })
}
