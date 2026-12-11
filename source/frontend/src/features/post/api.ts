import { apiFetch, apiUpload } from '@/shared/api'
import type {
  CreateDraftRequest,
  LockLevel,
  PollView,
  PostDetailView,
  PostDraftView,
  PostLifecycleView,
  PostLockView,
  RevisionPage,
  UpdatePostRequest,
  UploadView,
} from './types'

export const getPostDetail = (postId: number, signal?: AbortSignal) =>
  apiFetch<PostDetailView>(`/posts/${postId}`, { signal })

export const getPostRevisions = (
  postId: number,
  cursor?: string | null,
  limit?: number,
  signal?: AbortSignal,
) =>
  apiFetch<RevisionPage>(`/posts/${postId}/revisions`, {
    query: { cursor: cursor ?? undefined, limit },
    signal,
  })

export const votePoll = (postId: number, optionIds: number[]) =>
  apiFetch<PollView>(`/posts/${postId}/poll/vote`, {
    method: 'PUT',
    body: { optionIds },
    signal: AbortSignal.timeout(10_000),
  })

export const changePollDeadline = (postId: number, expiresAt: string) =>
  apiFetch<PollView>(`/posts/${postId}/poll/deadline`, {
    method: 'PATCH',
    body: { expiresAt },
    signal: AbortSignal.timeout(10_000),
  })

export const closePollNow = (postId: number) =>
  apiFetch<PollView>(`/posts/${postId}/poll/close`, {
    method: 'POST',
    signal: AbortSignal.timeout(10_000),
  })

export const appendPollOption = (postId: number, label: string) =>
  apiFetch<PollView>(`/posts/${postId}/poll/options`, {
    method: 'POST',
    body: { label },
    signal: AbortSignal.timeout(10_000),
  })

export const setPostLock = (postId: number, level: LockLevel) =>
  apiFetch<PostLockView>(`/posts/${postId}/lock`, {
    method: 'PUT',
    body: { level },
    signal: AbortSignal.timeout(10_000),
  })

export const softDeletePost = (postId: number) =>
  apiFetch<PostLifecycleView>(`/posts/${postId}`, {
    method: 'DELETE',
    signal: AbortSignal.timeout(10_000),
  })

export const restorePost = (postId: number) =>
  apiFetch<PostLifecycleView>(`/posts/${postId}/restore`, {
    method: 'POST',
    signal: AbortSignal.timeout(10_000),
  })

export const uploadTempAttachment = (file: File, signal?: AbortSignal) =>
  apiUpload<UploadView>('/attachments/temp', file, ['image', 'document'], { signal })

export const createPostDraft = (request: CreateDraftRequest) =>
  apiFetch<PostDraftView>('/posts', {
    method: 'POST',
    body: request,
    signal: AbortSignal.timeout(10_000),
  })

export const updatePost = (postId: number, request: UpdatePostRequest) =>
  apiFetch<PostDraftView>(`/posts/${postId}`, {
    method: 'PUT',
    body: request,
    signal: AbortSignal.timeout(10_000),
  })
