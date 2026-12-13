import { apiFetch, apiUpload } from '@/shared/api'
import type {
  CommentSort,
  CommentReviewView,
  CommentThreadPage,
  CommentView,
  CreateDraftRequest,
  LockLevel,
  MentionSuggestionView,
  PollView,
  PostDetailView,
  PostDraftView,
  PostLifecycleView,
  PostLockView,
  PostReviewView,
  PostVisibilityView,
  RevisionPage,
  SubmitPostView,
  SummaryView,
  UpdatePostRequest,
  UploadView,
  UpvoteView,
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

export const getComments = (
  postId: number,
  sort: CommentSort = 'TOP',
  cursor?: string | null,
  limit?: number,
  signal?: AbortSignal,
) =>
  apiFetch<CommentThreadPage>(`/posts/${postId}/comments`, {
    query: { sort, cursor: cursor ?? undefined, limit },
    signal,
  })

export const createComment = (
  postId: number,
  content: string,
  replyToCommentId?: number | null,
) =>
  apiFetch<CommentView>(`/posts/${postId}/comments`, {
    method: 'POST',
    body: { content, replyToCommentId: replyToCommentId ?? null },
    signal: AbortSignal.timeout(10_000),
  })

export const editComment = (commentId: number, content: string) =>
  apiFetch<CommentView>(`/comments/${commentId}`, {
    method: 'PATCH',
    body: { content },
    signal: AbortSignal.timeout(10_000),
  })

export const deleteComment = (commentId: number) =>
  apiFetch<CommentView>(`/comments/${commentId}`, {
    method: 'DELETE',
    signal: AbortSignal.timeout(10_000),
  })

export const getMentionSuggestions = (
  q: string,
  contextKind: 'POST' | 'COMMENT',
  options?: { postId?: number | null; groupId?: number | null; signal?: AbortSignal },
) =>
  apiFetch<MentionSuggestionView[]>('/discovery/mention-suggestions', {
    query: {
      q,
      contextKind,
      postId: options?.postId ?? undefined,
      groupId: options?.groupId ?? undefined,
    },
    signal: options?.signal,
  })

export const submitPost = (postId: number) =>
  apiFetch<SubmitPostView>(`/posts/${postId}/submit`, {
    method: 'POST',
    signal: AbortSignal.timeout(10_000),
  })

export const setPostSelfVisibility = (postId: number, hidden: boolean) =>
  apiFetch<PostVisibilityView>(`/posts/${postId}/self-visibility`, {
    method: 'PUT',
    body: { hidden },
    signal: AbortSignal.timeout(10_000),
  })

export const setPostUpvote = (postId: number, active: boolean) =>
  apiFetch<UpvoteView>(`/posts/${postId}/upvote`, {
    method: 'PUT',
    body: { active },
    signal: AbortSignal.timeout(10_000),
  })

export const setCommentUpvote = (commentId: number, active: boolean) =>
  apiFetch<UpvoteView>(`/comments/${commentId}/upvote`, {
    method: 'PUT',
    body: { active },
    signal: AbortSignal.timeout(10_000),
  })

export const requestPostSummary = (postId: number, signal?: AbortSignal) => {
  const timeoutSignal = AbortSignal.timeout(26_000)
  return apiFetch<SummaryView>(`/posts/${postId}/summary`, {
    method: 'POST',
    signal: signal ? AbortSignal.any([signal, timeoutSignal]) : timeoutSignal,
  })
}

export const getPostReview = (
  postId: number,
  contextType: string,
  contextId: number,
  signal?: AbortSignal,
) =>
  apiFetch<PostReviewView>(`/posts/${postId}/review`, {
    query: { contextType, contextId },
    signal,
  })

export const getCommentReview = (
  commentId: number,
  contextType: string,
  contextId: number,
  signal?: AbortSignal,
) =>
  apiFetch<CommentReviewView>(`/comments/${commentId}/review`, {
    query: { contextType, contextId },
    signal,
  })

export const submitContentReport = (
  targetType: 'POST' | 'COMMENT',
  targetId: number,
  reason: string,
  description: string | null,
  evidences: File[] = [],
) => {
  const form = new FormData()
  form.set('targetType', targetType)
  form.set('targetId', String(targetId))
  form.set('reason', reason)
  if (description) form.set('description', description)
  for (const file of evidences) form.append('evidences', file)
  return apiFetch<{ reportId: number; targetType: string; targetId: number; createdAt: string }>(
    '/reports',
    {
      method: 'POST',
      body: form,
      signal: AbortSignal.timeout(15_000),
    },
  )
}
