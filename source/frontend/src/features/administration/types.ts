/** Kiểu dữ liệu của feature `administration` — bám record DTO backend (ARCH-001 §6.11). */

/** Banner toàn trang đang hiện (SCR-SHARED-02, SCR-M10-05). Trường chốt theo `BannerView` của backend. */
export interface BannerView {
  id: number
  /** Văn bản thuần ≤200 ký tự. */
  content: string
}

/** Current-self ban only; submission remains the Administration appeal owner's responsibility. */
export interface BanAccessView { banId: number; reason: string; kind: 'TEMPORARY' | 'PERMANENT'; startedAt: string; endsAt: string | null; appealDeadline: string; appealable: boolean; appealStatus: 'NONE' | 'PENDING' | 'REJECTED'; appealReason: string | null; serverNow: string }

// ---- M08: xử lý báo cáo người dùng vi phạm (bám record DTO của `administration`) ----

export type ReportTargetType = 'POST' | 'COMMENT' | 'USER' | 'GROUP'
export type ReportStatus = 'OPEN' | 'RESOLVED'
export type ReportConclusion = 'ACTION_TAKEN' | 'DISMISSED'
export type ReportReason =
  | 'SPAM' | 'MISINFORMATION' | 'PLAGIARISM' | 'HARASSMENT' | 'HATE' | 'SEXUAL' | 'VIOLENCE'
  | 'SYSTEMATIC_HARASSMENT' | 'FAKE_GROUP' | 'OTHER'
export type WarningLevel = 'CLEAN' | 'LIGHT' | 'MEDIUM' | 'HEAVY'
export type BanCommandKind = 'ESCALATING' | 'PERMANENT'
export type HoldState = 'NONE' | 'ME' | 'OTHER'
export type AccountStatus = 'ACTIVE' | 'DEACTIVATED' | 'DELETED' | 'BANNED'
export type UserRole = 'USER' | 'MODERATOR' | 'ADMIN'

/** Người được nhắc trên màn hình kiểm duyệt: đủ để hiện avatar và liên kết sang trang cá nhân. */
export interface PersonRef {
  userId: number
  username: string | null
  displayName: string
  avatarUrl: string | null
  status: AccountStatus
  role: UserRole
}

export interface CaseRow {
  id: number
  targetType: ReportTargetType
  targetLabel: string
  priority: number
  reportCount: number
  openedAt: string
  banRequested: boolean
  hasMeasures: boolean
  heldByOther: boolean
  holdState: HoldState
  holderName: string | null
  person: PersonRef | null
  holder: PersonRef | null
}

export interface CaseTargetView {
  kind: ReportTargetType
  userId: number
  username: string
  displayName: string
  status: AccountStatus
  role: UserRole
  avatarUrl: string | null
  contentId?: number | null
  contentTitle?: string | null
  contentText?: string | null
}

export interface SubjectView {
  userId: number
  username: string
  displayName: string
  role: UserRole
  warningLevel: WarningLevel
  warningCount: number
  probationEndsAt: string | null
  hasActiveBan: boolean
}

export interface ReportView {
  id: number
  reporter: { userId: number; displayName: string; username: string | null; avatarUrl: string | null; status: AccountStatus; role: UserRole } | null
  isAiCreated: boolean
  reason: ReportReason
  description: string | null
  evidenceUrls: string[]
  scanScore: number | null
  concentrationIndex: number | null
  reportedAt: string
}

export interface ResolvedCaseRow {
  caseId: number
  conclusion: ReportConclusion
  conclusionReason: string | null
  concludedAt: string
  concludedByName: string | null
  concludedBy: PersonRef | null
}

export interface CaseActionRow {
  action: string
  actorId: number | null
  actorName: string | null
  actorRole: UserRole | null
  targetUserId: number | null
  targetUserName: string | null
  reason: string | null
  createdAt: string
  actor: PersonRef | null
  target: PersonRef | null
}

export interface PriorWarning { issuedByName: string | null; reason: string; issuedAt: string; levelAfter: WarningLevel }

export interface WarnSubject {
  userId: number
  displayName: string
  role: 'SUBJECT' | 'REPORTER'
  accountRole: UserRole
  warningLevel: WarningLevel
  warningCount: number
  atCeiling: boolean
  /** Mức sau lần cảnh cáo tới; `null` khi đã ở mức cao nhất. */
  nextLevel: WarningLevel | null
  /** Những lần đã cảnh cáo người này trong chính vụ này, cũ trước. */
  priorWarnings: PriorWarning[]
  person: PersonRef
}

export interface AllowedActions {
  canClaim: boolean
  canHideContent: boolean
  canReviewFlag: boolean
  warnSubjects: WarnSubject[]
  canBan: boolean
  groupActions: string[]
  canConclude: boolean
  canConcludeActionTaken: boolean
  /** Ban sẽ kéo dài bao lâu với tài khoản này; chỉ có khi được phép ban. `escalatingDays` null là vĩnh viễn. */
  banPreview: { previousBans: number; escalatingDays: number | null } | null
}

export interface CaseView {
  id: number
  targetType: ReportTargetType
  status: ReportStatus
  priority: number
  openedAt: string
  banRequested: boolean
  hold: { holderId: number | null; holderName: string | null; heldByMe: boolean; expiresAt: string | null; holder: PersonRef | null }
  target: CaseTargetView
  subject: SubjectView
  reports: ReportView[]
  history: ResolvedCaseRow[]
  actions: CaseActionRow[]
  allowedActions: AllowedActions
  conclusion: { conclusion: ReportConclusion; reason: string | null; concludedAt: string | null } | null
}

export interface ClaimResult { caseId: number; holderId: number; expiresAt: string }
export interface WarningResult { warningId: number; userId: number; level: WarningLevel; warningCount: number; probationEndsAt: string | null; expiresAt: string }
export interface BanResult { banId: number; userId: number; kind: 'TEMPORARY' | 'PERMANENT'; endsAt: string | null; expiresAt: string }
export interface ConclusionResult { caseId: number; conclusion: ReportConclusion; concludedAt: string }
export interface ReportReceipt { reportId: number; caseId: number }

/** Bộ lọc hàng chờ; `null` là mọi loại đối tượng. */
export interface QueueFilter { targetType: ReportTargetType | null }

/** Hộp thoại quyết định của vụ (SCR-M08-04). `userId` chỉ dùng cho WARN: người sẽ bị cảnh cáo. */
export type DialogMode = 'WARN' | 'BAN' | 'CONCLUDE'
export interface DialogRequest { mode: DialogMode; userId: number | null }
export interface DecisionDraft {
  mode: DialogMode
  /** WARN: không dùng; BAN: `ESCALATING` | `PERMANENT`; CONCLUDE: `ACTION_TAKEN` | `DISMISSED`. */
  choice: string | null
  userId: number | null
  reason: string
}

export type WarningStatus = 'ACTIVE' | 'REMOVED' | 'OVERTURNED'
export type BanStatus = 'ACTIVE' | 'EXPIRED' | 'LIFTED' | 'OVERTURNED'

export interface WarningItem {
  id: number
  issuedAt: string
  reason: string
  status: WarningStatus
  levelAfter: WarningLevel
  issuedByAi: boolean
  issuedBy: PersonRef | null
  caseId: number | null
}

export interface BanItem {
  id: number
  kind: 'TEMPORARY' | 'PERMANENT'
  durationDays: number | null
  startedAt: string
  endsAt: string | null
  status: BanStatus
  reason: string
  bannedBy: PersonRef | null
  caseId: number
}

/** Hồ sơ xử phạt của một tài khoản (SCR-M08-07). */
export interface UserSanctionsView {
  person: PersonRef
  standing: { level: WarningLevel; count: number; probationEndsAt: string | null }
  activeBan: BanItem | null
  warnings: WarningItem[]
  bans: BanItem[]
}
