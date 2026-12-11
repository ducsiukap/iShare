import { apiFetch, apiUpload } from '@/shared/api'
import type { CreateDraftRequest, PostDraftView, UpdatePostRequest, UploadView } from './types'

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
