export type GradeLevel = 'GRADE_10' | 'GRADE_11' | 'GRADE_12'
export type PublishState = 'DRAFT' | 'PENDING' | 'PUBLISHED' | 'REJECTED' | 'HIDDEN' | 'DELETED'
export type ModState = 'NORMAL' | 'FLAGGED' | 'REMOVED'
export type LockLevel = 'NONE' | 'COMMENT_LOCKED' | 'FULLY_LOCKED'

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
