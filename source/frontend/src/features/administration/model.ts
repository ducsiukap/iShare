import { ApiError, checkUpload } from '@/shared/api'
import type { CaseView, DecisionDraft, DialogMode, PersonRef, ReportConclusion, UserRole, WarnSubject } from './types'

/**
 * Mã lỗi nghiệp vụ của M08. Backend trả cùng HTTP 409 cho nhiều lỗi nên phân biệt bằng `data.error`;
 * 409 không kèm mã là `CONFLICT` (không còn giữ vụ, biện pháp không hợp lệ, ban chồng).
 */
export type CaseErrorKey =
  | 'CASE_ALREADY_CONCLUDED' | 'CASE_HELD_BY_OTHER' | 'BAN_REQUIRED' | 'BAN_REQUEST_PENDING'
  | 'CONFLICT' | 'ACCESS_DENIED' | 'RATE_LIMITED' | 'VALIDATION_FAILED' | 'UNKNOWN'

const KNOWN = new Set(['CASE_ALREADY_CONCLUDED', 'CASE_HELD_BY_OTHER', 'BAN_REQUIRED', 'BAN_REQUEST_PENDING'])

export function caseErrorKey(error: unknown): CaseErrorKey {
  if (!(error instanceof ApiError)) return 'UNKNOWN'
  const data = error.data
  const code = data !== null && typeof data === 'object' ? (data as Record<string, unknown>).error : undefined
  if (error.status === 409) return typeof code === 'string' && KNOWN.has(code) ? (code as CaseErrorKey) : 'CONFLICT'
  if (error.status === 403) return 'ACCESS_DENIED'
  if (error.status === 429) return 'RATE_LIMITED'
  if (error.status === 400) return 'VALIDATION_FAILED'
  return 'UNKNOWN'
}

/** Màn hình tự hiện các lỗi này; toast chung của app bỏ qua (409 là nghiệp vụ, 429 do màn hình báo). */
export const handlesCaseError = (error: ApiError) => error.status === 409 || error.status === 429

/** `banRequestMarked` của lỗi BAN_REQUIRED: vụ đã được đánh dấu yêu cầu ban hay chưa. */
export function banRequestMarked(error: unknown): boolean {
  if (!(error instanceof ApiError)) return false
  const data = error.data
  return data !== null && typeof data === 'object' && (data as Record<string, unknown>).banRequestMarked === true
}

export function emptyDraft(mode: DialogMode, view: CaseView, userId: number | null = null): DecisionDraft {
  const subject = view.allowedActions.warnSubjects.find((s) => s.role === 'SUBJECT')
  return {
    mode,
    choice: mode === 'BAN' ? defaultBanChoice(view) : mode === 'CONCLUDE' ? defaultConclusion(view) : null,
    userId: mode === 'WARN' ? (userId ?? subject?.userId ?? null) : null,
    reason: '',
  }
}

/** Tài khoản đã bị ban từ 2 lần thì "Ban" thường cũng là vĩnh viễn: chỉ còn một lựa chọn, "Ban vĩnh viễn". */
function defaultBanChoice(view: CaseView): 'ESCALATING' | 'PERMANENT' {
  return view.allowedActions.banPreview?.escalatingDays === null ? 'PERMANENT' : 'ESCALATING'
}

/** "Có xử lý" khi đã được phép; nếu không (đang chờ ban) thì mặc định "Bác bỏ" để hộp thoại không rơi vào lựa chọn bị khóa. */
function defaultConclusion(view: CaseView): ReportConclusion {
  return view.allowedActions.canConcludeActionTaken ? 'ACTION_TAKEN' : 'DISMISSED'
}

/** Xác nhận chỉ bấm được khi có lý do và đủ lựa chọn bắt buộc (thiết kế `CaseDecisionDialog`). */
export function canConfirm(draft: DecisionDraft): boolean {
  if (draft.reason.trim() === '') return false
  if (draft.mode === 'WARN') return draft.userId !== null
  return draft.choice !== null
}

export function warnSubjectLabel(subject: WarnSubject): 'SUBJECT' | 'REPORTER' {
  return subject.role
}

/** Một vụ còn thao tác được khi đang mở và chính mình giữ. */
export function canAct(view: CaseView): boolean {
  return view.status === 'OPEN' && view.hold.heldByMe
}

/** Hàng chờ tự làm mới: giữ vụ hết hạn thì dòng đổi sang "chưa ai giữ". */
export const QUEUE_REFRESH_MS = 60_000

/** Chỉ số tập trung, hai chữ số thập phân; `null` khi người báo cáo chưa có báo cáo nào đã xử lý (mẫu số 0). */
export function formatConcentration(value: number | null): string | null {
  if (value === null) return null
  return value.toLocaleString('vi-VN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

/** Lỗi của hộp thoại báo cáo tài khoản: 409 đã báo cáo trong vụ đang mở, 403 tự báo cáo, 404 không còn hiển thị. */
export function reportErrorKey(error: unknown): 'CONFLICT' | 'ACCESS_DENIED' | 'NOT_FOUND' | 'UNKNOWN' {
  if (!(error instanceof ApiError)) return 'UNKNOWN'
  if (error.status === 409) return 'CONFLICT'
  if (error.status === 403) return 'ACCESS_DENIED'
  if (error.status === 404) return 'NOT_FOUND'
  return 'UNKNOWN'
}

/** Bằng chứng của báo cáo: tối đa 3 ảnh, mỗi ảnh JPEG, PNG hoặc WebP và không quá 5 MB (BR-M08-03). */
export const MAX_EVIDENCES = 3

export interface EvidenceProblem { name: string; code: 'FILE_TYPE_NOT_ALLOWED' | 'FILE_TOO_LARGE' | 'TOO_MANY' }

/** Chọn thêm ảnh: giữ ảnh hợp lệ cho tới đủ 3, báo từng ảnh bị loại và vì sao (lỗi báo ngay tại vùng chọn tệp). */
export function addEvidence(current: File[], incoming: File[]): { files: File[]; problems: EvidenceProblem[] } {
  const files = [...current]
  const problems: EvidenceProblem[] = []
  for (const file of incoming) {
    const problem = checkUpload(file, ['image'])
    if (problem) problems.push({ name: file.name, code: problem })
    else if (files.length >= MAX_EVIDENCES) problems.push({ name: file.name, code: 'TOO_MANY' })
    else files.push(file)
  }
  return { files, problems }
}

/** Ảnh đã chọn → thân multipart của `POST /reports`. */
export function reportForm(targetId: number, reason: string, description: string | null, evidences: File[]): FormData {
  const form = new FormData()
  form.append('targetType', 'USER')
  form.append('targetId', String(targetId))
  form.append('reason', reason)
  if (description) form.append('description', description)
  for (const file of evidences) form.append('evidences', file)
  return form
}

/** Hộp thoại cảnh cáo hỏi xác nhận lần nữa khi người này đã bị cảnh cáo trong chính vụ (làm lại một hành động). */
export function needsRepeatConfirm(subject: WarnSubject | undefined): boolean {
  return !!subject && subject.priorWarnings.length > 0
}

/** Có gì đã nhập hoặc đã đổi so với lúc mở hộp thoại không; có thì đóng hộp thoại hay rời màn hình phải hỏi lại. */
export function isDirty(draft: DecisionDraft, initial: DecisionDraft): boolean {
  return draft.reason.trim() !== '' || draft.choice !== initial.choice || draft.userId !== initial.userId
}

/**
 * Tên người trên màn hình kiểm duyệt là liên kết tới hồ sơ xử phạt của họ khi người xem được mở: không phải chính mình,
 * không phải Admin, và tài khoản Mod chỉ Admin mở (cùng giới hạn với vụ báo cáo, BR-M08-46). Tài khoản đã xóa thì không.
 */
export function canOpenRecord(viewer: { id: number; role: UserRole } | null | undefined, person: PersonRef | null | undefined): person is PersonRef {
  if (!viewer || !person || person.status === 'DELETED') return false
  if (viewer.role !== 'MODERATOR' && viewer.role !== 'ADMIN') return false
  if (viewer.id === person.userId || person.role === 'ADMIN') return false
  return person.role !== 'MODERATOR' || viewer.role === 'ADMIN'
}

/** Số phút giữ vụ còn lại, tính tròn lên (còn 20 giây vẫn là 1 phút); `null` khi đã hết. */
export function remainingMinutes(expiresAt: string, now: number): number | null {
  const ms = Date.parse(expiresAt) - now
  return ms > 0 ? Math.ceil(ms / 60_000) : null
}
