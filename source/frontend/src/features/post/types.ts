export type GradeLevel = 'GRADE_10' | 'GRADE_11' | 'GRADE_12'
export type PublishState = 'DRAFT' | 'PENDING' | 'PUBLISHED' | 'REJECTED' | 'HIDDEN' | 'DELETED'
export type ModState = 'NORMAL' | 'FLAGGED' | 'HIDDEN' | 'REMOVED'
export type LockLevel = 'NONE' | 'COMMENT_LOCKED' | 'FULLY_LOCKED'
export type LockedBy = 'AUTHOR' | 'MOD'

export interface PostLockView {
  id: number
  lockLevel: LockLevel
  lockedBy: LockedBy | null
  allowedActions: LockLevel[]
}

export interface PostLifecycleView {
  id: number
  publishState: PublishState
  restoreEndsAt: string | null
  isPermanentlyDeleted: boolean
}

export interface UploadView {
  tempId: number
  kind: 'IMAGE' | 'DOCUMENT'
  fileFormat: string
  fileSize: number
  fileUrl: string
  fileName: string
}

export interface PollDraftInput {
  options: string[]
  allowMultiple: boolean
  showResultBeforeVote: boolean
  expiresAt: string
}

export interface CreateDraftRequest {
  title: string | null
  content: string | null
  gradeLevel: GradeLevel | null
  isAnonymous: boolean
  groupId: number | null
  attachmentTempIds: number[]
  poll: PollDraftInput | null
}

export interface UpdatePostRequest {
  title: string | null
  content: string | null
  gradeLevel: GradeLevel | null
  isAnonymous: boolean
  attachmentTempIds: number[]
  poll: PollDraftInput | null
}

export interface PostDraftView {
  id: number
  title: string | null
  content: string | null
  gradeLevel: GradeLevel | null
  isAnonymous: boolean
  groupId: number | null
  publishState: PublishState
  modState: ModState
  lockLevel: LockLevel
  textVersion: number
  scanVersion: number
  isEditedWhileHidden: boolean
  attachments: UploadView[]
  updatedAt: string
}

export interface AuthorView {
  id: number | null
  username: string | null
  displayName: string
  avatarUrl: string | null
  anonymous: boolean
}

export interface AttachmentView {
  id: number
  kind: 'IMAGE' | 'DOCUMENT'
  fileFormat: string
  fileSize: number
  fileUrl: string
  fileName: string
}

export interface PollOptionView {
  id: number
  label: string
}

export interface PollResultView {
  optionId: number
  count: number
  percentage: number
}

export interface PollView {
  id: number
  allowMultiple: boolean
  showResultBeforeVote: boolean
  expiresAt: string
  closed: boolean
  options: PollOptionView[]
  ownOptionIds: number[]
  canViewResults: boolean
  results: PollResultView[] | null
  totalSelections: number | null
}

export interface TopicRef {
  id: number
  name: string
}

export interface TagRef {
  id: number
  name: string
}

export interface PostDetailView {
  id: number
  title: string | null
  content: string | null
  gradeLevel: GradeLevel | null
  isAnonymous: boolean
  groupId: number | null
  publishState: PublishState
  modState: ModState
  lockLevel: LockLevel
  isAuthor: boolean
  isInReviewQueue?: boolean
  isAwaitingGroupReview?: boolean
  hasRevisions: boolean
  wordCount: number
  textVersion: number
  upvotes: number
  upvoted: boolean
  commentCount: number
  author: AuthorView
  attachments: AttachmentView[]
  topics: TopicRef[]
  tags: TagRef[]
  poll: PollView | null
  createdAt: string
  updatedAt: string
  publishedAt: string | null
}

export interface RevisionView {
  id: number
  title: string
  content: string
  editedAt: string
  editor: AuthorView
}

export interface RevisionPage {
  items: RevisionView[]
  nextCursor: string | null
}

export type CommentSort = 'TOP' | 'NEWEST' | 'OLDEST'

export interface CommentView {
  id: number
  postId: number
  parentCommentId: number | null
  repliedToId: number | null
  repliedToAuthorName: string | null
  content: string | null
  deleted: boolean
  removed: boolean
  own: boolean
  isPostAuthor: boolean
  edited: boolean
  author: AuthorView
  upvotes: number
  upvoted: boolean
  publishedAt: string
  editedAt: string | null
  replies: CommentView[]
}

export interface CommentThreadPage {
  items: CommentView[]
  nextCursor: string | null
}

export interface MentionSuggestionView {
  userId: number
  username: string
  displayName: string
  avatarUrl: string | null
}

export interface SubmitPostView {
  id: number
  publishState: PublishState
  outcome: 'PENDING_SCAN' | 'QUEUED_GROUP_REVIEW' | 'PUBLISHED'
  isInReviewQueue: boolean
  isAwaitingGroupReview: boolean
  publishedAt: string | null
}

export interface PostVisibilityView {
  id: number
  publishState: PublishState
  isEditedWhileHidden: boolean
  rescanEnqueued: boolean
}

export interface UpvoteView {
  target: string
  active: boolean
  count: number
  effectiveAt: string
}

export interface SummaryView {
  postId: number
  summary: string
  createdAt: string
  expiresAt: string
  textVersion: number
  disclaimer: string
}

export interface PostReviewView {
  id: number
  title: string | null
  content: string | null
  gradeLevel: GradeLevel | null
  isAnonymous: boolean
  groupId: number | null
  publishState: PublishState
  modState: ModState
  lockLevel: LockLevel
  isPermanentlyDeleted: boolean
  readOnly: boolean
  author: AuthorView
  attachments: AttachmentView[]
  topics: TopicRef[]
  tags: TagRef[]
  poll: PollView | null
  createdAt: string
  updatedAt: string
  publishedAt: string | null
}

export interface CommentReviewView {
  id: number
  postId: number
  parentCommentId: number | null
  content: string | null
  deleted: boolean
  removed: boolean
  modState: 'NORMAL' | 'HIDDEN'
  readOnly: boolean
  author: AuthorView
  publishedAt: string
  editedAt: string | null
}
