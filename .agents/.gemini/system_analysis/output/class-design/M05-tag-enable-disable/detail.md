<!-- [Vietnamese Doc] Tài liệu tiếng Việt; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# M05 — Vô hiệu hóa và kích hoạt lại Tag — Chi tiết triển khai

## Tóm tắt luồng và căn cứ

| Mục | Nội dung |
|---|---|
| Luồng đã xác nhận | **M05 — Vô hiệu hóa và kích hoạt lại Tag** (`M05-tag-enable-disable`), một luồng thống nhất gồm hai lệnh đối xứng (`disable` và `enable`) trên màn hình `SCR-M05-04` (`/mod/tags`). |
| Tác nhân | Chính: `ACT-003` (Mod / Admin — quyền điều phối chung); `ACT-007` (Admin kế thừa `ACT-003`, ghi thêm `AdminLog`). Tác nhân bị từ chối: `ACT-001` (Guest), `ACT-002` (User). |
| Kích hoạt | Mod hoặc Admin mở `/mod/tags`, tìm Tag cần xử lý và bấm **Vô hiệu hóa** (trên dòng `ACTIVE`) hoặc **Kích hoạt lại** (trên dòng `DISABLED`), nhập lý do tùy chọn rồi xác nhận. |
| Tiền điều kiện | Phiên đăng nhập hợp lệ (`sid` chưa bị thu hồi, chưa hết hạn) và vai trò hiện hành trong DB là `MODERATOR` hoặc `ADMIN`; tài khoản không ở trạng thái `BANNED`, chưa hoàn tất onboarding hay chưa đồng ý chính sách mới. Với lệnh `disable`, đường chuẩn Tag ở `ACTIVE`; với `enable`, đường chuẩn Tag ở `DISABLED` (cả hai đều xử lý lặp idempotent nếu đã ở trạng thái đích). |
| Kết quả nghiệp vụ | Tag chuyển sang `DISABLED` (`SC-M05-007/M2`) hoặc `ACTIVE` (`SC-M05-008/M2`); tên Tag không đổi và Tag không bị xóa (`BR-M05-25`); liên kết `post_tags` được giữ nguyên (`FR-M05-09.03`, `FR-M05-10.02`); không biến chữ nhập khi Tag vô hiệu thành Tag (`FR-M05-10.03`); không tính lại Trending tức thời (`NOTE-M05-02`). Khi trạng thái thực sự đổi, ghi `ModerationLog` cho Mod (`FR-M05-09.07`, `FR-M05-10.06`) hoặc ghi đồng thời cả `ModerationLog` và `AdminLog` cho Admin (`SC-M05-007/E6`, `SC-M05-008/E7`, `FR-M10-14.01/02/03/09`) trong cùng giao dịch. |
| Baseline yêu cầu | `FR-M05` v1.7 (Đã chốt), `US-M05` skill 2.3 (Chờ duyệt: `UC-M05-009`, `UC-M05-010`, `UC-M05-023`), `SC-M05` skill 1.5 (Đang soạn: `SC-M05-007`, `SC-M05-008`, `AUT-M05-003`, `RULE-M05-002`, `NOTE-M05-02/05`), `ARCH-001` v0.5, `downstream-changes.md`, `CD/DB-M05/M08/M10` v1.0, bàn giao UI `SCR-M05-04` (`DD-UI-48`). |
| Liên kết tài liệu | [Phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) · [Báo cáo tổng hợp (`report.md`)](report.md) |

---

## Yêu cầu và hợp đồng thiết kế

### Truy vết nhánh nghiệp vụ sang thao tác thiết kế

| Kịch bản / nhánh | Yêu cầu nguồn | Thao tác phân tích & thiết kế | Kết quả hệ thống và giao diện |
|---|---|---|---|
| Chuẩn bị danh mục + tìm kiếm | `SCR-M05-04`, `DD-UI-48`, `BR-M05-25` | `A01`: `ModTagController.listTags` → `TagServiceImpl.listForMod` → `TagRepository.searchForMod` + `TagPostCountQueryImpl.countNonDraftPostsByTagIds` | Trả `200 PageResponse<ModTagItemResponse>` gồm cả `ACTIVE`/`DISABLED` và `postCount` không tính bài nháp. Rỗng theo từ khóa → `EmptyState` (`no-result`). |
| `SC-M05-007/M1–M2`, `E2` (Mod vô hiệu hóa, có hoặc không lý do) | `FR-M05-09.01/02/03/07`, `BR-M05-26`, `FR-M08-16.02` | `A02` → `A03` → `A05`: `ModTagController.disable` → `TagServiceImpl.disable` → `TagRepository.findByIdForUpdate` → `Tag.changeStatus(DISABLED)` → `AuditService.moderation` | `tags.status = DISABLED`, giữ `post_tags`, ghi 1 `ModerationLog (DISABLE_TAG, reason nullable)`. Trả `200 TagResponse`; FE đổi dòng sang `Vô hiệu hóa` + nút `Kích hoạt lại`, giữ `postCount`, đóng dialog, hiện `Toast`. |
| `SC-M05-007/E6` (Admin vô hiệu hóa) | `FR-M05-09.01/07`, `FR-M10-14.01/02/03/09` | Như `M2`, nhưng `actor.isAdmin() == true` → `AuditService.both(modEntry, adminEntry)` | Ghi cả `ModerationLog (DISABLE_TAG)` và `AdminLog (DISABLE_TAG)` trong cùng giao dịch. Trả `200 TagResponse`. |
| `SC-M05-007/E1` (Tag đã `DISABLED`) | `FR-M05-09.05`, `NOTE-M05-05` | `Tag.changeStatus(DISABLED)` trả `false` | Giữ `DISABLED`, không ghi audit lặp (giả định `NOTE-M05-05`), trả `200 TagResponse` với trạng thái hiện tại. |
| `SC-M05-008/M1–M2`, `E2`, `E3` (Mod kích hoạt lại, có/không lý do, Trending giữ kỳ gần nhất) | `FR-M05-10.01/02/03/06`, `BR-M05-27`, `NOTE-M05-02` | `A02` → `A04` → `A05`: `ModTagController.enable` → `TagServiceImpl.enable` → `TagRepository.findByIdForUpdate` → `Tag.changeStatus(ACTIVE)` → `AuditService.moderation` | `tags.status = ACTIVE`, giữ `post_tags`, không đụng `posts.inactive_tag_text` hay `tag_trending_stats`, ghi 1 `ModerationLog (ENABLE_TAG)`. Trả `200 TagResponse`; FE đổi dòng sang `Hoạt động` + nút `Vô hiệu hóa`, giữ `postCount`. |
| `SC-M05-008/E7` (Admin kích hoạt lại) | `FR-M05-10.01/06`, `FR-M10-14.01/02/03/09` | Như `SC-M05-008/M2`, `actor.isAdmin() == true` → `AuditService.both` | Ghi cả `ModerationLog (ENABLE_TAG)` và `AdminLog (ENABLE_TAG)` trong cùng giao dịch. |
| `SC-M05-008/E1` (Tag đã `ACTIVE`) | `FR-M05-10.05`, `NOTE-M05-05` | `Tag.changeStatus(ACTIVE)` trả `false` | Giữ `ACTIVE`, không ghi audit lặp, trả `200 TagResponse`. |
| `SC-M05-007/E3–E5`, `SC-M05-008/E4–E6` (Không đủ quyền / mất vai trò / hết phiên) | `FR-M05-09.04`, `FR-M05-10.04`, `FR-M01-06.04`, `BR-M10-08` | `RequireAuth`, `SecurityConfig`, `RequestGateFilter` → `AccountGate.check` | Chặn trước controller: `401 UNAUTHENTICATED` (Guest / phiên thu hồi / refresh hết hạn) hoặc `403 FORBIDDEN` (User hoặc Mod vừa bị giáng vai trò trong DB). Không ghi DB. |

### Biểu đồ lớp phía client

Mọi thuộc tính hiển thị (visible controls/props) và trạng thái ẩn (hidden UI state) đều khai báo có kiểu bên trong lớp sở hữu tương ứng.

```mermaid
classDiagram
    direction TB

    class RequireAuth {
        +role: UserRole
        +render(children: ReactNode): ReactNode
    }

    class ConsoleLayout {
        +activeNav: string
        +breadcrumb: string[]
        +render(children: ReactNode): ReactNode
    }

    class ModTagsPage {
        <<page /mod/tags SCR-M05-04>>
        +searchField: SearchField
        +tagTable: DataTable~ModTagItem~
        +emptyState: EmptyState
        +pagination: Pagination
        -queryInput: string
        -debouncedQuery: string
        -page: number
        -size: number
        -dialogTarget: TagDialogTarget | null
        -submitError: DialogError | null
        +handleSearchChange(value: string): void
        +handleSearchSubmit(): void
        +handlePageChange(nextPage: number): void
        +handleOpenDialog(tag: ModTagItem, action: TagStateAction): void
        +handleCloseDialog(): void
        +handleConfirmStateChange(tagId: number, action: TagStateAction, reason: string): void
        -mergeTagRowInCache(updated: TagView): void
    }

    class TagStateDialog {
        <<component>>
        +target: TagDialogTarget | null
        +pending: boolean
        +error: DialogError | null
        +reasonField: TextArea
        +errorAlert: InlineAlert
        +cancelButton: Button
        +confirmButton: Button
        -reason: string
        +handleReasonChange(value: string): void
        +handleCancel(): void
        +handleSubmit(): void
    }

    class TagDialogTarget {
        <<type>>
        +tag: ModTagItem
        +action: TagStateAction
    }

    class DialogError {
        <<type>>
        +title: string
        +detail: string
        +fieldError: string | null
    }

    class ModTagItem {
        <<type>>
        +id: number
        +name: string
        +status: TagStatus
        +postCount: number
    }

    class TagView {
        <<type>>
        +id: number
        +name: string
        +status: TagStatus
    }

    class PagedResult~T~ {
        <<type>>
        +items: T[]
        +page: number
        +size: number
        +totalItems: number
        +totalPages: number
    }

    class TopicApi {
        <<module features/topic/api.ts>>
        +getModTags(filter: ModTagFilter, page: number, size: number): Promise~PagedResult~ModTagItem~~
        +disableTag(tagId: number, reason?: string): Promise~TagView~
        +enableTag(tagId: number, reason?: string): Promise~TagView~
        +useModTags(filter: ModTagFilter, page: number, size: number): UseQueryResult
        +useDisableTagMutation(): UseMutationResult
        +useEnableTagMutation(): UseMutationResult
    }

    class SharedApi {
        <<module shared/api.ts>>
        +API_BASE: string
        +apiFetch~T~(path: string, options?: RequestOptions): Promise~T~
        +onGlobalError(listener: GlobalErrorListener): Unsubscribe
    }

    class SharedAuth {
        <<module shared/auth.ts>>
        -accessToken: string | null
        +getToken(): string | null
        +refreshOnce(): Promise~boolean~
        +useSession(): SessionState
    }

    class ApiError {
        <<class>>
        +status: number
        +code: string
        +detail: string | null
        +errors: FieldError[]
    }

    class AppGate {
        <<app guard>>
        +handleGlobalError(error: ApiError): void
    }

    class ToastManager {
        <<shared/ui/toastManager>>
        +show(message: string, tone?: ToastTone): void
    }

    RequireAuth --> ConsoleLayout : allows MODERATOR/ADMIN
    RequireAuth ..> SharedAuth : useSession
    ConsoleLayout --> ModTagsPage : wraps SCR-M05-04
    ModTagsPage *-- TagStateDialog : renders when dialogTarget != null
    ModTagsPage o-- TagDialogTarget : holds selected row
    ModTagsPage o-- DialogError : holds inline error
    TagStateDialog ..> TagDialogTarget : reads target
    TagStateDialog ..> DialogError : renders errorAlert
    ModTagsPage ..> TopicApi : useModTags / useDisableTagMutation / useEnableTagMutation
    ModTagsPage ..> ToastManager : show success toast
    TopicApi ..> SharedApi : apiFetch
    TopicApi ..> ModTagItem : returns PagedResult
    TopicApi ..> TagView : returns mutation result
    TopicApi ..> PagedResult : decodes page
    SharedApi ..> SharedAuth : getToken / refreshOnce
    SharedApi ..> ApiError : throws on !res.ok or network error
    SharedApi ..> AppGate : emitGlobal(error)
```

![Biểu đồ lớp client — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-client-classes.svg)

### Biểu đồ lớp phía server hợp nhất

Hợp nhất đầy đủ các tầng `common` (bảo mật, cổng chặn, lỗi, audit), `topic` (controller, service, repository, entity, điểm đảo chiều `TagPostCountQuery`) và phần triển khai đọc đếm bài ở `post` (`TagPostCountQueryImpl`).

```mermaid
classDiagram
    direction TB

    class RequestGateFilter {
        <<common.controller>>
        -featureSwitchService: FeatureSwitchService
        -accountGate: AccountGate
        -problemWriter: ProblemWriter
        +doFilterInternal(req: HttpServletRequest, res: HttpServletResponse, chain: FilterChain): void
    }

    class AccountGate {
        <<interface common.service.interfaces>>
        +check(userId: long, sessionId: long, path: String): GateResult
    }

    class AccountGateImpl {
        <<user.service.impl>>
        +check(userId: long, sessionId: long, path: String): GateResult
    }

    class ApiExceptionHandler {
        <<common.controller>>
        +handleBusiness(ex: BusinessException): ResponseEntity~ProblemDetail~
        +handleAccessDenied(ex: AccessDeniedException): ResponseEntity~ProblemDetail~
        +handleMethodArgumentNotValid(ex: MethodArgumentNotValidException): ResponseEntity~ProblemDetail~
        +handleUnexpected(ex: Exception): ResponseEntity~ProblemDetail~
    }

    class ModTagController {
        <<topic.controller /api/v1/mod/tags>>
        -tagService: TagService
        +listTags(query: String, status: TagStatus, page: int, size: int): ResponseEntity~PageResponse~ModTagItemResponse~~
        +disable(tagId: long, request: TagStatusRequest): ResponseEntity~TagResponse~
        +enable(tagId: long, request: TagStatusRequest): ResponseEntity~TagResponse~
    }

    class TagStatusRequest {
        <<record topic.controller>>
        +reason: String
    }

    class ModTagItemResponse {
        <<record topic.controller>>
        +id: long
        +name: String
        +status: TagStatus
        +postCount: long
        +from(view: ModTagItemView): ModTagItemResponse
    }

    class TagResponse {
        <<record topic.controller>>
        +id: long
        +name: String
        +status: TagStatus
        +from(view: TagView): TagResponse
    }

    class TagService {
        <<interface topic.service.interfaces>>
        +listForMod(query: String, status: TagStatus, pageable: Pageable): Page~ModTagItemView~
        +disable(actor: CurrentUser, tagId: long, reason: String): TagView
        +enable(actor: CurrentUser, tagId: long, reason: String): TagView
    }

    class TagServiceImpl {
        <<topic.service.impl>>
        -tagRepository: TagRepository
        -tagPostCountQuery: TagPostCountQuery
        -auditService: AuditService
        +listForMod(query: String, status: TagStatus, pageable: Pageable): Page~ModTagItemView~
        +disable(actor: CurrentUser, tagId: long, reason: String): TagView
        +enable(actor: CurrentUser, tagId: long, reason: String): TagView
        -changeTagStatus(actor: CurrentUser, tagId: long, targetStatus: TagStatus, reason: String): TagView
        -normalizeQuery(raw: String): String
        -normalizeReason(raw: String): String
    }

    class TagPostCountQuery {
        <<interface topic.service.interfaces proposed>>
        +countNonDraftPostsByTagIds(tagIds: Collection~Long~): Map~Long, Long~
    }

    class TagPostCountQueryImpl {
        <<post.service.impl proposed>>
        -entityManager: EntityManager
        +countNonDraftPostsByTagIds(tagIds: Collection~Long~): Map~Long, Long~
    }

    class TagRepository {
        <<interface topic.repository>>
        +searchForMod(normalizedQuery: String, status: TagStatus, pageable: Pageable): Page~Tag~
        +findByIdForUpdate(tagId: Long): Optional~Tag~
    }

    class AuditService {
        <<interface common.service.interfaces>>
        +moderation(entry: ModerationEntry): void
        +admin(entry: AdminEntry): void
        +both(modEntry: ModerationEntry, adminEntry: AdminEntry): void
    }

    class AuditServiceImpl {
        <<common.service.impl>>
        -moderationLogRepository: ModerationLogRepository
        -adminLogRepository: AdminLogRepository
        -clock: Clock
        +moderation(entry: ModerationEntry): void
        +admin(entry: AdminEntry): void
        +both(modEntry: ModerationEntry, adminEntry: AdminEntry): void
    }

    class ModerationLogRepository {
        <<interface common.repository>>
        +save(log: ModerationLog): ModerationLog
    }

    class AdminLogRepository {
        <<interface common.repository>>
        +save(log: AdminLog): AdminLog
    }

    class CurrentUser {
        <<record common>>
        +id: long
        +sessionId: long
        +role: UserRole
        +require(): CurrentUser
        +isModerator(): boolean
        +isAdmin(): boolean
    }

    class Tag {
        <<entity topic.entity>>
        -id: Long
        -name: String
        -status: TagStatus
        -createdAt: Instant
        +changeStatus(targetStatus: TagStatus): boolean
        +getId(): Long
        +getName(): String
        +getStatus(): TagStatus
    }

    class PostTag {
        <<entity topic.entity>>
        -id: Long
        -postId: Long
        -tag: Tag
    }

    class TagStatus {
        <<enumeration topic.entity>>
        ACTIVE
        DISABLED
    }

    class ModerationLog {
        <<entity common.entity>>
        -id: Long
        -actorId: Long
        -tagId: Long
        -actionType: ModerationActionType
        -reason: String
        -isByAi: boolean
        -createdAt: Instant
        +from(entry: ModerationEntry, now: Instant): ModerationLog
    }

    class AdminLog {
        <<entity common.entity>>
        -id: Long
        -actorId: Long
        -tagId: Long
        -actionType: AdminActionType
        -reason: String
        -isBySystem: boolean
        -createdAt: Instant
        +from(entry: AdminEntry, now: Instant): AdminLog
    }

    class ModerationActionType {
        <<enumeration common>>
        DISABLE_TAG
        ENABLE_TAG
    }

    class AdminActionType {
        <<enumeration common>>
        DISABLE_TAG
        ENABLE_TAG
    }

    RequestGateFilter --> AccountGate : check(userId, sid, path)
    AccountGate <|.. AccountGateImpl
    RequestGateFilter ..> ModTagController : forwards authorized MOD/ADMIN
    ModTagController --> TagService : delegates
    ModTagController ..> CurrentUser : CurrentUser.require()
    ModTagController ..> TagStatusRequest : binds optional reason
    ModTagController ..> ModTagItemResponse : maps list page
    ModTagController ..> TagResponse : maps TagView
    ModTagController ..> ApiExceptionHandler : maps exceptions
    TagService <|.. TagServiceImpl
    TagServiceImpl --> TagRepository : searchForMod / findByIdForUpdate
    TagServiceImpl --> TagPostCountQuery : countNonDraftPostsByTagIds
    TagPostCountQuery <|.. TagPostCountQueryImpl
    TagServiceImpl --> AuditService : moderation / both
    TagServiceImpl ..> Tag : changeStatus(targetStatus)
    AuditService <|.. AuditServiceImpl
    AuditServiceImpl --> ModerationLogRepository : save(ModerationLog)
    AuditServiceImpl --> AdminLogRepository : save(AdminLog)
    TagRepository ..> Tag : manages
    TagPostCountQueryImpl ..> PostTag : reads non-draft count
    Tag "1" o-- "0..*" PostTag : R-M05-03
    Tag --> TagStatus : status
    ModerationLogRepository ..> ModerationLog : persists
    AdminLogRepository ..> AdminLog : persists
    ModerationLog --> ModerationActionType : actionType
    AdminLog --> AdminActionType : actionType
    Tag "0..1" o-- "0..*" ModerationLog : tagId (R-M08-24)
    Tag "0..1" o-- "0..*" AdminLog : tagId (R-M10-13)
```

![Biểu đồ lớp server hợp nhất — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-server-classes.svg)

### Hợp đồng HTTP payload và mã lỗi

#### 1. Đọc danh mục quản lý Tag

- **Endpoint:** `GET /api/v1/mod/tags?query=&status=&page=0&size=20` (yêu cầu `Authorization: Bearer <accessToken>`, vai trò DB `MODERATOR` hoặc `ADMIN`).
- **Response `200 OK`:**

```json
{
  "items": [
    { "id": 101, "name": "abc", "status": "ACTIVE", "postCount": 2 },
    { "id": 102, "name": "bayes", "status": "ACTIVE", "postCount": 3 },
    { "id": 103, "name": "xácsuất", "status": "DISABLED", "postCount": 4 }
  ],
  "page": 0,
  "size": 20,
  "totalItems": 3,
  "totalPages": 1
}
```

#### 2. Vô hiệu hóa / Kích hoạt lại Tag

- **Endpoint:**
  - `POST /api/v1/mod/tags/{tagId}/disable`
  - `POST /api/v1/mod/tags/{tagId}/enable`
- **Request body (tùy chọn — chấp nhận rỗng, `{}` hoặc `{ "reason": null }`):**

```json
{
  "reason": "Tag không có nghĩa, dễ gây nhiễu tìm kiếm."
}
```

- **Response `200 OK` (`TagResponse` — cả khi chuyển trạng thái và khi lặp idempotent):**

```json
{
  "id": 101,
  "name": "abc",
  "status": "DISABLED"
}
```

#### 3. Các mã lỗi `application/problem+json` (RFC 9457)

| HTTP | `code` | Khi nào xảy ra | Ví dụ body / hành vi FE |
|---|---|---|---|
| `400` | `VALIDATION_FAILED` | `reason.length > 500`, hoặc `page < 0` / `size` ngoài `1..100` | `{ "status": 400, "code": "VALIDATION_FAILED", "detail": "Dữ liệu gửi lên không hợp lệ", "errors": [{ "field": "reason", "message": "Lý do tối đa 500 ký tự" }] }`. FE hiện lỗi tại chỗ trong `TagStateDialog`, giữ nguyên nội dung đã nhập. |
| `401` | `TOKEN_EXPIRED` | Access token JWT hết hạn 1 giờ | `SharedApi.apiFetch` gọi `refreshOnce()` (khóa `navigator.locks("ishare-refresh")`) một lần rồi tự gửi lại request ban đầu. |
| `401` | `UNAUTHENTICATED` | Guest thiếu token, refresh token hết hạn 30 ngày, hoặc phiên `sid` đã bị thu hồi (`SC-M05-007/E3–E4`, `SC-M05-008/E4–E5`) | Query đọc: xóa phiên, chuyển `/login?next=/mod/tags`. Mutation: `AppGate` mở hộp đăng nhập, không xóa nháp `reason` đang mở. |
| `403` | `FORBIDDEN` | User thường hoặc Mod vừa bị giáng vai trò trong DB (`SC-M05-007/E3, E5`; `SC-M05-008/E4, E6`) | Không ghi dữ liệu. Nếu phiên hiện có là Mod vừa lệch vai trò, FE gọi `refreshOnce()` một lần để đồng bộ vai trò mới, đóng dialog và chuyển sang `ErrorPage` (`SCR-SHARED-04`). |
| `403` | `ACCOUNT_BANNED` / `POLICY_CONSENT_REQUIRED` / `ONBOARDING_REQUIRED` | Tài khoản bị khóa hoặc có chính sách mới giữa phiên | `AppGate` xử lý tập trung theo `ARCH-001` §6.5. |
| `404` | `NOT_FOUND` | `tagId` không tồn tại trong bảng `tags` | `{ "status": 404, "code": "NOT_FOUND", "detail": "Tag không tồn tại" }`. FE đóng dialog, hiện `Toast` thông báo và `invalidateQueries(['topic', 'mod-tags'])` để tải lại danh sách. |
| `503` | `MAINTENANCE` | `MAINTENANCE_MODE = ON` và actor là `MODERATOR` (Admin vẫn đi qua theo `ARCH-001` §5.7.3) | `AppGate` chuyển sang `MaintenancePage` (`SCR-SHARED-03`). |
| `500` / `0` | `INTERNAL_ERROR` / `NETWORK_ERROR` | Lỗi lưu DB / rollback khi ghi audit hoặc mất kết nối mạng (`SCR-M05-04--disable-error`) | FE giữ dialog mở, giữ nguyên `reason`, mở khóa nút và hiện `InlineAlert` (`tone="danger"`): `"Chưa vô hiệu hóa được Tag"` / `"Chưa kích hoạt lại được Tag"` kèm `"Kiểm tra kết nối rồi thử lại."`. |

---

## Trình tự thực thi theo thứ tự lời gọi

### Bảng thực thi chi tiết (FE → HTTP → BE → DB → FE)

| Bước & chủ sở hữu | Lời gọi, tham số và dữ liệu đọc | Điều kiện, gán trường và chủ sở hữu ghi | Kết quả hoặc lỗi |
|---|---|---|---|
| **A1** `ModTagsPage` / `RequireAuth` | Mount `/mod/tags`; `RequireAuth` đọc `useSession().role` | Nếu chưa đăng nhập → chuyển `/login?next=/mod/tags`; nếu `role === 'USER'` → render `ErrorPage` (`SCR-SHARED-04`). Nếu `MODERATOR` \| `ADMIN` → render `ModTagsPage` với `queryInput = ""`, `debouncedQuery = ""`, `page = 0`, `size = 20`. | Cho phép gọi `useModTags`. |
| **A2** `ModTagsPage` → `TopicApi` → `SharedApi` | `useModTags({ query: debouncedQuery }, page, size)` → `getModTags(...)` → `apiFetch('/mod/tags', { method: 'GET', query: { query, page, size } })` | Đọc `getToken()` gắn header `Authorization: Bearer ...`. Nếu actor gõ `SearchField`, debounce 300 ms cập nhật `debouncedQuery`, đặt `page = 0`. | Gửi `GET /api/v1/mod/tags?query=&page=0&size=20`. |
| **A3** `RequestGateFilter` → `AccountGateImpl` | Xác thực JWT (`sub`, `sid`) → kiểm `MAINTENANCE_MODE` → gọi `accountGate.check(userId, sessionId, path)` | Nếu bảo trì và `role != ADMIN` → `503 MAINTENANCE`; nếu `sid` thu hồi/hết hạn → `401 UNAUTHENTICATED`; gán `SecurityContext` bằng `dbRole`; nếu `dbRole` không thỏa `ROLE_MODERATOR` trên `/mod/**` → `403 FORBIDDEN`. | Cho phép đi tới `ModTagController.listTags`. |
| **A4** `ModTagController` → `TagServiceImpl` | `listTags(query, status, page, size)` → `tagService.listForMod(query, status, PageRequest.of(page, size, Sort.by("name").ascending()))` | Kiểm `page >= 0`, `1 <= size <= 100` (sai → `400 VALIDATION_FAILED`). Mở `@Transactional(readOnly = true)`. `normalizeQuery(raw)`: `trim()`, bỏ dấu `#` ở đầu nếu có, chuyển chữ thường theo `Locale.ROOT`; chuỗi rỗng → `null`. | Chuẩn bị truy vấn danh mục Tag. |
| **A5** `TagServiceImpl` → `TagRepository` & `TagPostCountQueryImpl` | `tagRepository.searchForMod(normalizedQuery, status, pageable)` → `Page<Tag>` (ORM tự hydrate `id, name, status, createdAt`). Nếu `!tagPage.isEmpty()`, gom `tagIds` gọi `tagPostCountQuery.countNonDraftPostsByTagIds(tagIds)` | `TagPostCountQueryImpl` chạy JPQL trên `PostTag` join `Post` với điều kiện `p.publishState <> DRAFT` (giữ đếm cả Tag `DISABLED` theo `DD-UI-48`, `BR-M05-26`). | Trả `Map<Long, Long>` số bài từng Tag; ghép thành `ModTagItemView(t.getId(), t.getName(), t.getStatus(), countMap.getOrDefault(t.getId(), 0L))`. |
| **A6** `ModTagController` → `ModTagsPage` | `PageResponse.from(viewPage.map(ModTagItemResponse::from))` → `200 OK` | `ModTagsPage` nhận `PagedResult<ModTagItem>`: nếu `items.length > 0` render `DataTable` (`#name`, `postCount`, `StatusLabel`, nút `Vô hiệu hóa` hoặc `Kích hoạt lại`); nếu rỗng theo `debouncedQuery` render `EmptyState` (`no-result`). | Bảng Tag sẵn sàng cho thao tác của Mod/Admin. |
| **B1** `ModTagsPage` → `TagStateDialog` | Actor bấm `Vô hiệu hóa` trên dòng `#abc` (`ACTIVE`, `postCount = 2`) hoặc `Kích hoạt lại` trên dòng `DISABLED` | `handleOpenDialog(row, action)`: đặt `dialogTarget = { tag: row, action }`, `submitError = null`; `TagStateDialog` khởi tạo `reason = ""` và mở `Dialog` (`disable-dialog` hoặc `enable-dialog`). Chưa gọi HTTP. Nếu bấm `Hủy`/`Đóng` → `dialogTarget = null`. | Hộp thoại xác nhận mở đúng thông tin Tag. |
| **B2** `TagStateDialog` → `ModTagsPage` → `TopicApi` | Actor nhập lý do (tùy chọn) và bấm nút xác nhận (`Vô hiệu hóa` hoặc `Kích hoạt lại`) | `handleSubmit()` → `onConfirm(tag.id, action, reason)`. `ModTagsPage` đặt `submitError = null`, gọi `disableMutation.mutate({ tagId, reason })` hoặc `enableMutation.mutate({ tagId, reason })` (`pending = true`, khóa nút `Hủy`, `Đóng`, `TextArea`, nút chính `aria-busy="true"`). `TopicApi` gửi `{ reason: trimmed || null }`. | Gọi `apiFetch('/mod/tags/' + tagId + '/disable' \| '/enable', { method: 'POST', body })`. |
| **B3** `SharedApi` → `Server` (nhánh `401 TOKEN_EXPIRED`) | `POST /api/v1/mod/tags/{tagId}/disable` (hoặc `/enable`) | Nếu server trả `401 TOKEN_EXPIRED`, `apiFetch` gọi `SharedAuth.refreshOnce()` (bọc `navigator.locks("ishare-refresh")`) một lần rồi gửi lại request với token mới. Nếu refresh thất bại → `emitGlobal(401 UNAUTHENTICATED)` (`AppGate` mở hộp đăng nhập, giữ nháp dialog). | Request mang access token hợp lệ tới server. |
| **B4** `RequestGateFilter` → `AccountGateImpl` | Kiểm bảo trì, phiên `sid` và vai trò DB hiện tại cho `/api/v1/mod/tags/{tagId}/...` | Chặn `503 MAINTENANCE` (Mod), `401 UNAUTHENTICATED` (Guest / phiên thu hồi / refresh hết hạn), `403 FORBIDDEN` (User hoặc Mod vừa mất vai trò — `SC-M05-007/E3–E5`, `SC-M05-008/E4–E6`) **trước** khi vào controller. | Chỉ `MODERATOR` / `ADMIN` hợp lệ đi tiếp với `CurrentUser(id, sid, dbRole)`. |
| **B5** `ModTagController` → `TagServiceImpl` | `disable(tagId, request)` / `enable(tagId, request)` lấy `actor = CurrentUser.require()`, xác thực `@Valid TagStatusRequest`, gọi `tagService.disable(actor, tagId, reason)` hoặc `tagService.enable(actor, tagId, reason)` | Nếu `reason` vượt 500 ký tự → `400 VALIDATION_FAILED` (không mở giao dịch). `TagServiceImpl` mở `@Transactional`, gọi `changeTagStatus(actor, tagId, targetStatus, reason)`, chuẩn hóa `normalizedReason = (reason == null \|\| reason.isBlank()) ? null : reason.trim()`. | Bắt đầu giao dịch ghi trong `TagServiceImpl`. |
| **B6** `TagServiceImpl` → `TagRepository` | `tagRepository.findByIdForUpdate(tagId)` (`SELECT ... FROM tags WHERE id = ? FOR UPDATE`) | Khóa hàng bi quan ngăn hai yêu cầu đồng thời ghi audit trùng. ORM tự hydrate `Tag` thành entity managed. Nếu `Optional.empty()` → ném `BusinessException.notFound("Tag")`. | Trả `Tag` managed hoặc rollback + `404 NOT_FOUND`. |
| **B7** `TagServiceImpl` → `Tag` | `boolean changed = tag.changeStatus(targetStatus)` (`DISABLED` hoặc `ACTIVE`) | **Nhánh không đổi (`changed == false` — `SC-M05-007/E1`, `SC-M05-008/E1`):** `this.status == targetStatus`, không sửa trường nào, bỏ qua `AuditService` (giả định `NOTE-M05-05`), dựng ngay `new TagView(tag.getId(), tag.getName(), tag.getStatus())` và kết thúc giao dịch. **Nhánh có đổi (`changed == true`):** `Tag` gán `this.status = targetStatus` (giữ nguyên `name`, `createdAt`, không đụng `post_tags`). | Trả `changed` (`true` hoặc `false`). |
| **B8** `TagServiceImpl` → `AuditServiceImpl` (khi `changed == true`) | Dựng `ModerationEntry.of(actor.id(), action, normalizedReason).tag(tag.getId())`. Nếu `actor.isAdmin()` dựng thêm `AdminEntry.of(actor.id(), adminAction, normalizedReason).tag(tag.getId())` và gọi `auditService.both(modEntry, adminEntry)`; ngược lại gọi `auditService.moderation(modEntry)`. | `AuditServiceImpl` lấy `now = clock.instant()`: dựng `ModerationLog.from(modEntry, now)` (`isByAi = false`) gọi `moderationLogRepository.save(...)`. Nếu `both(...)`, dựng `AdminLog.from(adminEntry, now)` (`isBySystem = false`) gọi `adminLogRepository.save(...)` trong **cùng giao dịch**. | Ghi 1 log (Mod) hoặc 2 log (Admin). |
| **B9 (Ca lỗi sau mutation)** `AdminLogRepository` → `TagServiceImpl` → `ApiExceptionHandler` → `TagStateDialog` | Giả sử `adminLogRepository.save(adminLog)` ném `DataAccessException` sau khi `tag.changeStatus(DISABLED)` và `moderationLogRepository.save(modLog)` đã chạy | Spring `@Transactional` bắt `RuntimeException` và **rollback toàn bộ giao dịch**: `tags.status` quay về `ACTIVE`, dòng `moderation_logs` vừa chèn bị hủy, `admin_logs` có 0 dòng mới. `ApiExceptionHandler.handleUnexpected` trả `500 application/problem+json` (`code: "INTERNAL_ERROR"`). `ModTagsPage` không đóng dialog, `pending = false`, giữ nguyên `reason` đã nhập, hiện `InlineAlert` lỗi tại chỗ để thử lại hoặc hủy. | Không lệch trạng thái Tag và nhật ký; FE giữ nguyên dữ liệu nhập. |
| **B10** `TagServiceImpl` → `ModTagController` → `ModTagsPage` | Dựng `new TagView(tag.getId(), tag.getName(), tag.getStatus())`; khi thoát `@Transactional`, Hibernate dirty-checking tự flush `UPDATE tags SET status = ? WHERE id = ?` và commit giao dịch cùng các dòng audit đã lưu. | Controller ánh xạ `TagResponse.from(view)` → `200 OK`. `TopicApi` trả `TagView` cho `ModTagsPage.onSuccess`. `mergeTagRowInCache(tagView)` cập nhật đúng dòng theo `id` (`{ ...row, status: tagView.status }`, **giữ nguyên `row.postCount`**), đặt `dialogTarget = null`, `pending = false`, và gọi `toastManager.show(...)`. | Dòng `#abc` đổi ngay nhãn trạng thái và nút hành động tương ứng; hộp thoại đóng. |

### Ranh giới lệnh, giao dịch, đồng thời và hiệu ứng ngoài giao dịch

- **Ranh giới giao dịch:** Mỗi lệnh `POST /disable` hoặc `POST /enable` là một giao dịch PostgreSQL duy nhất do `@Transactional` trên `TagServiceImpl.disable` / `TagServiceImpl.enable` sở hữu. Không dùng sự kiện bất đồng bộ hay `@Async` (`ARCH-001` §5.5).
- **Đồng thời (Concurrency):** `TagRepository.findByIdForUpdate(tagId)` giữ khóa hàng `FOR UPDATE` tới khi giao dịch commit hoặc rollback. Nếu hai Mod cùng gửi `disable` cho một Tag `ACTIVE`, yêu cầu thứ nhất đổi sang `DISABLED` và ghi 1 `ModerationLog`; yêu cầu thứ hai nhận khóa sau khi giao dịch 1 commit, đọc `status = DISABLED`, thấy `changeStatus(DISABLED) == false`, không ghi log lặp và trả `200 OK` với trạng thái `DISABLED`.
- **Không tác động ngược ngoài phạm vi:**
  - `post_tags` không bị xóa hoặc thêm dòng (`FR-M05-09.03`, `FR-M05-10.02`).
  - `posts.inactive_tag_text` (cột mới theo `downstream-changes.md` §1.1) không bị tự động chuyển thành `post_tags` khi kích hoạt lại Tag (`FR-M05-10.03`, `BR-M05-27`).
  - `tag_trending_stats` không bị tính lại tức thời (`NOTE-M05-02`, `SC-M05-008/E2.1`). Truy vấn đọc công khai của M05/M06/M14 lọc `tags.status = 'ACTIVE'` khi hiển thị, và kỳ chạy định kỳ 15–30 phút kế tiếp của `TrendingJob` sẽ đưa Tag vừa kích hoạt lại vào bảng xếp hạng chỉ khi điểm tương tác 7 ngày > 0.

---

## Biểu đồ tuần tự

### Biểu đồ tuần tự phía client

```mermaid
sequenceDiagram
    autonumber
    actor M as Mod/Admin
    participant P as ModTagsPage
    participant D as TagStateDialog
    participant A as TopicApi
    participant H as SharedApi.apiFetch
    participant Auth as SharedAuth
    participant G as AppGate
    participant S as Server

    M->>P: Mở /mod/tags (hoặc nhập ô Tìm Tag / chuyển trang)
    P->>A: useModTags(query, page, size) -> getModTags(filter, page, size)
    A->>H: apiFetch('/mod/tags', GET, query, page, size)
    H->>Auth: getToken()
    Auth-->>H: accessToken
    H->>S: GET /api/v1/mod/tags?query=&page=&size=
    alt 200 OK (items không rỗng)
        S-->>H: 200 PageResponse(ModTagItemResponse)
        H-->>A: PagedResult(ModTagItem)
        A-->>P: data(items, totalPages)
        Note over P: Render DataTable (#name, postCount, StatusLabel, nút hành động)
    else 200 OK (items rỗng theo từ khóa)
        S-->>H: 200 PageResponse(items=[])
        H-->>A: PagedResult(empty)
        A-->>P: empty data
        Note over P: Render EmptyState (SCR-M05-04--no-result)
    else 401 UNAUTHENTICATED hoặc 403 FORBIDDEN
        S-->>H: 401/403 problem+json
        H->>G: emitGlobal(ApiError)
        Note over G: 401 về /login?next=/mod/tags, 403 hiện ErrorPage
    end

    M->>P: Bấm Vô hiệu hóa (dòng ACTIVE) hoặc Kích hoạt lại (dòng DISABLED)
    P->>P: handleOpenDialog(row, action) -> setDialogTarget({ tag, action })
    P->>D: render(target, pending=false, error=null)
    Note over D: Hiển thị #name, postCount bài, TextArea Lý do rỗng
    M->>D: Nhập Lý do (tùy chọn) hoặc để trống
    alt Actor bấm Hủy hoặc Đóng trước khi gửi
        M->>D: Click Hủy / Đóng
        D->>P: onClose()
        P->>P: setDialogTarget(null)
    else Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)
        M->>D: Click confirmButton
        D->>P: onConfirm(tag.id, action, reason)
        P->>P: clearSubmitError(), mutate({ tagId, reason })
        Note over D: pending=true, khóa Hủy/Đóng/TextArea, confirm aria-busy
        P->>A: disableTag(tagId, reason?) hoặc enableTag(tagId, reason?)
        A->>H: apiFetch('/mod/tags/' + tagId + '/disable|enable', POST, { reason })
        H->>S: POST /api/v1/mod/tags/{tagId}/disable|enable
        opt 401 TOKEN_EXPIRED
            S-->>H: 401 problem+json (TOKEN_EXPIRED)
            H->>Auth: refreshOnce()
            Auth-->>H: refreshed = true
            H->>S: Retry POST /api/v1/mod/tags/{tagId}/disable|enable
        end
        alt 200 OK (đổi trạng thái hoặc giữ nguyên idempotent)
            S-->>H: 200 TagResponse(id, name, status)
            H-->>A: TagView
            A-->>P: TagView
            P->>P: mergeTagRowInCache(tagView) giữ nguyên postCount
            P->>P: setDialogTarget(null), toastManager.show(successMessage)
            Note over P: Dòng đổi StatusLabel và nút hành động, hộp thoại đóng
        else 401 UNAUTHENTICATED (phiên thu hồi hoặc refresh hết hạn)
            S-->>H: 401 problem+json (UNAUTHENTICATED)
            H->>G: emitGlobal(ApiError)
            H-->>A: throw ApiError(UNAUTHENTICATED)
            A-->>P: onError(ApiError)
            Note over G,D: AppGate mở hộp đăng nhập, giữ nguyên dialog và lý do
        else 403 FORBIDDEN (mất vai trò Mod/Admin giữa phiên)
            S-->>H: 403 problem+json (FORBIDDEN)
            H-->>A: throw ApiError(FORBIDDEN)
            A-->>P: onError(ApiError)
            P->>Auth: refreshOnce()
            P->>P: setDialogTarget(null), chuyển ErrorPage
        else 404 NOT_FOUND (Tag không tồn tại)
            S-->>H: 404 problem+json (NOT_FOUND)
            H-->>A: throw ApiError(NOT_FOUND)
            A-->>P: onError(ApiError)
            P->>P: setDialogTarget(null), invalidateQueries(['topic', 'mod-tags'])
        else 400 VALIDATION_FAILED, 500 INTERNAL_ERROR hoặc NETWORK_ERROR
            S-->>H: 400/500 problem+json hoặc lỗi kết nối
            H-->>A: throw ApiError(code)
            A-->>P: onError(ApiError)
            P->>D: setSubmitError(title, detail)
            Note over D: Giữ hộp thoại và lý do đã nhập, hiện InlineAlert danger để thử lại
        end
        P->>D: onSettled -> pending = false
    end
```

![Biểu đồ tuần tự phía client — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-client-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Mod/Admin` → `ModTagsPage` — `Mở /mod/tags (hoặc nhập ô Tìm Tag / chuyển trang)`
2. `ModTagsPage` → `TopicApi` — `useModTags(query, page, size) -> getModTags(filter, page, size)`
3. `TopicApi` → `SharedApi.apiFetch` — `apiFetch('/mod/tags', GET, query, page, size)`
4. `SharedApi.apiFetch` → `SharedAuth` — `getToken()`
5. `SharedAuth` → `SharedApi.apiFetch` — `accessToken`
6. `SharedApi.apiFetch` → `Server` — `GET /api/v1/mod/tags?query=&page=&size=`
7. `Server` → `SharedApi.apiFetch` — `200 PageResponse(ModTagItemResponse)` · Nhánh `200 OK (items không rỗng)`
8. `SharedApi.apiFetch` → `TopicApi` — `PagedResult(ModTagItem)`
9. `TopicApi` → `ModTagsPage` — `data(items, totalPages)`
   - Ngữ cảnh: `Render DataTable (#name, postCount, StatusLabel, nút hành động)`
10. `Server` → `SharedApi.apiFetch` — `200 PageResponse(items=[])` · Nhánh `200 OK (items rỗng theo từ khóa)`
11. `SharedApi.apiFetch` → `TopicApi` — `PagedResult(empty)`
12. `TopicApi` → `ModTagsPage` — `empty data`
   - Ngữ cảnh: `Render EmptyState (SCR-M05-04--no-result)`
13. `Server` → `SharedApi.apiFetch` — `401/403 problem+json` · Nhánh `401 UNAUTHENTICATED hoặc 403 FORBIDDEN`
14. `SharedApi.apiFetch` → `AppGate` — `emitGlobal(ApiError)`
   - Ngữ cảnh: `401 về /login?next=/mod/tags, 403 hiện ErrorPage`
15. `Mod/Admin` → `ModTagsPage` — `Bấm Vô hiệu hóa (dòng ACTIVE) hoặc Kích hoạt lại (dòng DISABLED)`
16. `ModTagsPage` → `ModTagsPage` — `handleOpenDialog(row, action) -> setDialogTarget({ tag, action })`
17. `ModTagsPage` → `TagStateDialog` — `render(target, pending=false, error=null)`
18. `Mod/Admin` → `TagStateDialog` — `Nhập Lý do (tùy chọn) hoặc để trống`
   - Ngữ cảnh: `Hiển thị #name, postCount bài, TextArea Lý do rỗng`
19. `Mod/Admin` → `TagStateDialog` — `Click Hủy / Đóng` · Nhánh `Actor bấm Hủy hoặc Đóng trước khi gửi`
20. `TagStateDialog` → `ModTagsPage` — `onClose()`
21. `ModTagsPage` → `ModTagsPage` — `setDialogTarget(null)`
22. `Mod/Admin` → `TagStateDialog` — `Click confirmButton` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)`
23. `TagStateDialog` → `ModTagsPage` — `onConfirm(tag.id, action, reason)`
24. `ModTagsPage` → `ModTagsPage` — `clearSubmitError(), mutate({ tagId, reason })`
25. `ModTagsPage` → `TopicApi` — `disableTag(tagId, reason?) hoặc enableTag(tagId, reason?)`
   - Ngữ cảnh: `pending=true, khóa Hủy/Đóng/TextArea, confirm aria-busy`
26. `TopicApi` → `SharedApi.apiFetch` — `apiFetch('/mod/tags/' + tagId + '/disable|enable', POST, { reason })`
27. `SharedApi.apiFetch` → `Server` — `POST /api/v1/mod/tags/{tagId}/disable|enable`
28. `Server` → `SharedApi.apiFetch` — `401 problem+json (TOKEN_EXPIRED)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `401 TOKEN_EXPIRED`
29. `SharedApi.apiFetch` → `SharedAuth` — `refreshOnce()`
30. `SharedAuth` → `SharedApi.apiFetch` — `refreshed = true`
31. `SharedApi.apiFetch` → `Server` — `Retry POST /api/v1/mod/tags/{tagId}/disable|enable`
32. `Server` → `SharedApi.apiFetch` — `200 TagResponse(id, name, status)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `200 OK (đổi trạng thái hoặc giữ nguyên idempotent)`
33. `SharedApi.apiFetch` → `TopicApi` — `TagView`
34. `TopicApi` → `ModTagsPage` — `TagView`
35. `ModTagsPage` → `ModTagsPage` — `mergeTagRowInCache(tagView) giữ nguyên postCount`
36. `ModTagsPage` → `ModTagsPage` — `setDialogTarget(null), toastManager.show(successMessage)`
   - Ngữ cảnh: `Dòng đổi StatusLabel và nút hành động, hộp thoại đóng`
37. `Server` → `SharedApi.apiFetch` — `401 problem+json (UNAUTHENTICATED)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `401 UNAUTHENTICATED (phiên thu hồi hoặc refresh hết hạn)`
38. `SharedApi.apiFetch` → `AppGate` — `emitGlobal(ApiError)`
39. `SharedApi.apiFetch` → `TopicApi` — `throw ApiError(UNAUTHENTICATED)`
40. `TopicApi` → `ModTagsPage` — `onError(ApiError)`
   - Ngữ cảnh: `AppGate mở hộp đăng nhập, giữ nguyên dialog và lý do`
41. `Server` → `SharedApi.apiFetch` — `403 problem+json (FORBIDDEN)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `403 FORBIDDEN (mất vai trò Mod/Admin giữa phiên)`
42. `SharedApi.apiFetch` → `TopicApi` — `throw ApiError(FORBIDDEN)`
43. `TopicApi` → `ModTagsPage` — `onError(ApiError)`
44. `ModTagsPage` → `SharedAuth` — `refreshOnce()`
45. `ModTagsPage` → `ModTagsPage` — `setDialogTarget(null), chuyển ErrorPage`
46. `Server` → `SharedApi.apiFetch` — `404 problem+json (NOT_FOUND)` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `404 NOT_FOUND (Tag không tồn tại)`
47. `SharedApi.apiFetch` → `TopicApi` — `throw ApiError(NOT_FOUND)`
48. `TopicApi` → `ModTagsPage` — `onError(ApiError)`
49. `ModTagsPage` → `ModTagsPage` — `setDialogTarget(null), invalidateQueries(['topic', 'mod-tags'])`
50. `Server` → `SharedApi.apiFetch` — `400/500 problem+json hoặc lỗi kết nối` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)` → `400 VALIDATION_FAILED, 500 INTERNAL_ERROR hoặc NETWORK_ERROR`
51. `SharedApi.apiFetch` → `TopicApi` — `throw ApiError(code)`
52. `TopicApi` → `ModTagsPage` — `onError(ApiError)`
53. `ModTagsPage` → `TagStateDialog` — `setSubmitError(title, detail)`
   - Ngữ cảnh: `Giữ hộp thoại và lý do đã nhập, hiện InlineAlert danger để thử lại`
54. `ModTagsPage` → `TagStateDialog` — `onSettled -> pending = false` · Nhánh `Actor bấm xác nhận (Vô hiệu hóa / Kích hoạt lại)`

<!-- sequence-steps:end -->

### Biểu đồ tuần tự phía server — Đọc danh mục quản lý Tag

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant F as RequestGateFilter
    participant AG as AccountGateImpl
    participant C as ModTagController
    participant S as TagServiceImpl
    participant TR as TagRepository
    participant PC as TagPostCountQueryImpl

    HTTP->>F: GET /api/v1/mod/tags?query=&status=&page=&size=
    F->>AG: check(userId, sessionId, path)
    AG-->>F: GateResult(decision, dbRole)
    break Bảo trì (Mod), phiên thu hồi/hết hạn hoặc thiếu quyền MODERATOR
        F-->>HTTP: 503 MAINTENANCE / 401 UNAUTHENTICATED / 403 FORBIDDEN
    end
    F->>C: listTags(query, status, page, size)
    C->>C: validate page>=0, 1<=size<=100
    break Tham số phân trang không hợp lệ
        C-->>HTTP: 400 ProblemDetail (VALIDATION_FAILED)
    end
    C->>S: listForMod(query, status, pageable)
    Note over S: Mở @Transactional(readOnly = true)
    S->>S: normalizeQuery(query)
    S->>TR: searchForMod(normalizedQuery, status, pageable)
    TR-->>S: Page(Tag) managed (ORM hydrate id, name, status, createdAt)
    opt !tagPage.isEmpty()
        S->>PC: countNonDraftPostsByTagIds(tagIds)
        Note over PC: JPQL PostTag join Post where publishState != DRAFT (DD-UI-48)
        PC-->>S: Map(tagId -> postCount)
    end
    S->>S: map từng Tag -> ModTagItemView(id, name, status, postCount)
    S-->>C: Page(ModTagItemView)
    C->>C: PageResponse.from(viewPage.map(ModTagItemResponse.from))
    C-->>HTTP: 200 OK PageResponse(ModTagItemResponse)
```

![Biểu đồ tuần tự phía server — đọc danh mục quản lý Tag](diagrams/M05-tag-server-list-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `RequestGateFilter` — `GET /api/v1/mod/tags?query=&status=&page=&size=`
2. `RequestGateFilter` → `AccountGateImpl` — `check(userId, sessionId, path)`
3. `AccountGateImpl` → `RequestGateFilter` — `GateResult(decision, dbRole)`
4. `RequestGateFilter` → `Client` — `503 MAINTENANCE / 401 UNAUTHENTICATED / 403 FORBIDDEN` · Nhánh `Bảo trì (Mod), phiên thu hồi/hết hạn hoặc thiếu quyền MODERATOR`
5. `RequestGateFilter` → `ModTagController` — `listTags(query, status, page, size)`
6. `ModTagController` → `ModTagController` — `validate page>=0, 1<=size<=100`
7. `ModTagController` → `Client` — `400 ProblemDetail (VALIDATION_FAILED)` · Nhánh `Tham số phân trang không hợp lệ`
8. `ModTagController` → `TagServiceImpl` — `listForMod(query, status, pageable)`
9. `TagServiceImpl` → `TagServiceImpl` — `normalizeQuery(query)`
   - Ngữ cảnh: `Mở @Transactional(readOnly = true)`
10. `TagServiceImpl` → `TagRepository` — `searchForMod(normalizedQuery, status, pageable)`
11. `TagRepository` → `TagServiceImpl` — `Page(Tag) managed (ORM hydrate id, name, status, createdAt)`
12. `TagServiceImpl` → `TagPostCountQueryImpl` — `countNonDraftPostsByTagIds(tagIds)` · Nhánh `!tagPage.isEmpty()`
13. `TagPostCountQueryImpl` → `TagServiceImpl` — `Map(tagId -> postCount)`
   - Ngữ cảnh: `JPQL PostTag join Post where publishState != DRAFT (DD-UI-48)`
14. `TagServiceImpl` → `TagServiceImpl` — `map từng Tag -> ModTagItemView(id, name, status, postCount)`
15. `TagServiceImpl` → `ModTagController` — `Page(ModTagItemView)`
16. `ModTagController` → `ModTagController` — `PageResponse.from(viewPage.map(ModTagItemResponse.from))`
17. `ModTagController` → `Client` — `200 OK PageResponse(ModTagItemResponse)`

<!-- sequence-steps:end -->

### Biểu đồ tuần tự phía server — Lệnh Vô hiệu hóa và Kích hoạt lại Tag

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant F as RequestGateFilter
    participant AG as AccountGateImpl
    participant C as ModTagController
    participant S as TagServiceImpl
    participant TR as TagRepository
    participant T as Tag
    participant AS as AuditServiceImpl
    participant MLR as ModerationLogRepository
    participant ALR as AdminLogRepository
    participant EH as ApiExceptionHandler

    HTTP->>F: POST /api/v1/mod/tags/{tagId}/disable hoặc /enable
    F->>AG: check(userId, sessionId, path)
    AG-->>F: GateResult(decision, dbRole)
    break Bảo trì (Mod), phiên thu hồi/hết hạn hoặc vai trò DB không phải MOD/ADMIN
        F-->>HTTP: 503 MAINTENANCE / 401 UNAUTHENTICATED / 403 FORBIDDEN
    end
    F->>C: disable(tagId, request) hoặc enable(tagId, request)
    C->>C: CurrentUser.require(), @Valid TagStatusRequest
    break Lý do vượt 500 ký tự
        C->>EH: MethodArgumentNotValidException
        EH-->>HTTP: 400 ProblemDetail (VALIDATION_FAILED)
    end
    C->>S: disable(actor, tagId, reason) hoặc enable(actor, tagId, reason)
    Note over S: Mở @Transactional và xác định targetStatus (DISABLED hoặc ACTIVE)
    S->>S: normalizeReason(reason) -> trimmed hoặc null
    S->>TR: findByIdForUpdate(tagId)
    Note over TR: SELECT ... FROM tags WHERE id = ? FOR UPDATE (ORM hydrate Tag)
    TR-->>S: Optional(Tag)
    break Tag không tồn tại
        S-->>C: rollback và BusinessException(NOT_FOUND)
        C->>EH: handleBusiness(ex)
        EH-->>HTTP: 404 ProblemDetail (NOT_FOUND)
    end
    S->>T: changeStatus(targetStatus)
    T-->>S: changed (boolean)
    alt changed == false (lặp trạng thái — SC-M05-007/E1, SC-M05-008/E1)
        Note over S: Giữ nguyên trạng thái, không ghi audit lặp (NOTE-M05-05)
        S->>S: new TagView(tag.id, tag.name, tag.status)
        S-->>C: TagView (không UPDATE)
        C->>C: TagResponse.from(view)
        C-->>HTTP: 200 OK TagResponse
    else changed == true (đã đổi trạng thái trên entity managed)
        S->>S: Tạo ModerationEntry(actor.id, DISABLE_TAG|ENABLE_TAG, reason).tag(tag.id)
        alt actor.isAdmin() == true (SC-M05-007/E6, SC-M05-008/E7)
            S->>S: Tạo AdminEntry(actor.id, DISABLE_TAG|ENABLE_TAG, reason).tag(tag.id)
            S->>AS: both(modEntry, adminEntry)
            AS->>MLR: save(ModerationLog.from(modEntry, clock.instant()))
            MLR-->>AS: ModerationLog đã lưu
            AS->>ALR: save(AdminLog.from(adminEntry, clock.instant()))
            alt Lỗi lưu AdminLog (DataAccessException)
                ALR-->>AS: DataAccessException
                AS-->>S: RuntimeException
                Note over S,T: Spring rollback giao dịch, hủy UPDATE tags.status và hủy ModerationLog
                S-->>C: DataAccessException
                C->>EH: handleUnexpected(ex)
                EH-->>HTTP: 500 ProblemDetail (INTERNAL_ERROR)
            else Lưu AdminLog thành công
                ALR-->>AS: AdminLog đã lưu
                AS-->>S: void
            end
        else actor là Mod (SC-M05-007/M2, SC-M05-008/M2)
            S->>AS: moderation(modEntry)
            AS->>MLR: save(ModerationLog.from(modEntry, clock.instant()))
            MLR-->>AS: ModerationLog đã lưu
            AS-->>S: void
        end
        S->>S: new TagView(tag.id, tag.name, tag.status)
        Note over S,T: Hibernate dirty-checking flush UPDATE tags SET status=? và commit giao dịch
        S-->>C: TagView
        C->>C: TagResponse.from(view)
        C-->>HTTP: 200 OK TagResponse
    end
```

![Biểu đồ tuần tự phía server — lệnh vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-server-command-sequence.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Client` → `RequestGateFilter` — `POST /api/v1/mod/tags/{tagId}/disable hoặc /enable`
2. `RequestGateFilter` → `AccountGateImpl` — `check(userId, sessionId, path)`
3. `AccountGateImpl` → `RequestGateFilter` — `GateResult(decision, dbRole)`
4. `RequestGateFilter` → `Client` — `503 MAINTENANCE / 401 UNAUTHENTICATED / 403 FORBIDDEN` · Nhánh `Bảo trì (Mod), phiên thu hồi/hết hạn hoặc vai trò DB không phải MOD/ADMIN`
5. `RequestGateFilter` → `ModTagController` — `disable(tagId, request) hoặc enable(tagId, request)`
6. `ModTagController` → `ModTagController` — `CurrentUser.require(), @Valid TagStatusRequest`
7. `ModTagController` → `ApiExceptionHandler` — `MethodArgumentNotValidException` · Nhánh `Lý do vượt 500 ký tự`
8. `ApiExceptionHandler` → `Client` — `400 ProblemDetail (VALIDATION_FAILED)`
9. `ModTagController` → `TagServiceImpl` — `disable(actor, tagId, reason) hoặc enable(actor, tagId, reason)`
10. `TagServiceImpl` → `TagServiceImpl` — `normalizeReason(reason) -> trimmed hoặc null`
   - Ngữ cảnh: `Mở @Transactional và xác định targetStatus (DISABLED hoặc ACTIVE)`
11. `TagServiceImpl` → `TagRepository` — `findByIdForUpdate(tagId)`
12. `TagRepository` → `TagServiceImpl` — `Optional(Tag)`
   - Ngữ cảnh: `SELECT ... FROM tags WHERE id = ? FOR UPDATE (ORM hydrate Tag)`
13. `TagServiceImpl` → `ModTagController` — `rollback và BusinessException(NOT_FOUND)` · Nhánh `Tag không tồn tại`
14. `ModTagController` → `ApiExceptionHandler` — `handleBusiness(ex)`
15. `ApiExceptionHandler` → `Client` — `404 ProblemDetail (NOT_FOUND)`
16. `TagServiceImpl` → `Tag` — `changeStatus(targetStatus)`
17. `Tag` → `TagServiceImpl` — `changed (boolean)`
18. `TagServiceImpl` → `TagServiceImpl` — `new TagView(tag.id, tag.name, tag.status)` · Nhánh `changed == false (lặp trạng thái — SC-M05-007/E1, SC-M05-008/E1)`
   - Ngữ cảnh: `Giữ nguyên trạng thái, không ghi audit lặp (NOTE-M05-05)`
19. `TagServiceImpl` → `ModTagController` — `TagView (không UPDATE)`
20. `ModTagController` → `ModTagController` — `TagResponse.from(view)`
21. `ModTagController` → `Client` — `200 OK TagResponse`
22. `TagServiceImpl` → `TagServiceImpl` — `Tạo ModerationEntry(actor.id, DISABLE_TAG|ENABLE_TAG, reason).tag(tag.id)` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)`
23. `TagServiceImpl` → `TagServiceImpl` — `Tạo AdminEntry(actor.id, DISABLE_TAG|ENABLE_TAG, reason).tag(tag.id)` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)` → `actor.isAdmin() == true (SC-M05-007/E6, SC-M05-008/E7)`
24. `TagServiceImpl` → `AuditServiceImpl` — `both(modEntry, adminEntry)`
25. `AuditServiceImpl` → `ModerationLogRepository` — `save(ModerationLog.from(modEntry, clock.instant()))`
26. `ModerationLogRepository` → `AuditServiceImpl` — `ModerationLog đã lưu`
27. `AuditServiceImpl` → `AdminLogRepository` — `save(AdminLog.from(adminEntry, clock.instant()))`
28. `AdminLogRepository` → `AuditServiceImpl` — `DataAccessException` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)` → `actor.isAdmin() == true (SC-M05-007/E6, SC-M05-008/E7)` → `Lỗi lưu AdminLog (DataAccessException)`
29. `AuditServiceImpl` → `TagServiceImpl` — `RuntimeException`
30. `TagServiceImpl` → `ModTagController` — `DataAccessException`
   - Ngữ cảnh: `Spring rollback giao dịch, hủy UPDATE tags.status và hủy ModerationLog`
31. `ModTagController` → `ApiExceptionHandler` — `handleUnexpected(ex)`
32. `ApiExceptionHandler` → `Client` — `500 ProblemDetail (INTERNAL_ERROR)`
33. `AdminLogRepository` → `AuditServiceImpl` — `AdminLog đã lưu` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)` → `actor.isAdmin() == true (SC-M05-007/E6, SC-M05-008/E7)` → `Lưu AdminLog thành công`
34. `AuditServiceImpl` → `TagServiceImpl` — `void`
35. `TagServiceImpl` → `AuditServiceImpl` — `moderation(modEntry)` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)` → `actor là Mod (SC-M05-007/M2, SC-M05-008/M2)`
36. `AuditServiceImpl` → `ModerationLogRepository` — `save(ModerationLog.from(modEntry, clock.instant()))`
37. `ModerationLogRepository` → `AuditServiceImpl` — `ModerationLog đã lưu`
38. `AuditServiceImpl` → `TagServiceImpl` — `void`
39. `TagServiceImpl` → `TagServiceImpl` — `new TagView(tag.id, tag.name, tag.status)` · Nhánh `changed == true (đã đổi trạng thái trên entity managed)`
40. `TagServiceImpl` → `ModTagController` — `TagView`
   - Ngữ cảnh: `Hibernate dirty-checking flush UPDATE tags SET status=? và commit giao dịch`
41. `ModTagController` → `ModTagController` — `TagResponse.from(view)`
42. `ModTagController` → `Client` — `200 OK TagResponse`

<!-- sequence-steps:end -->

---

## Kiểm chứng và quyết định còn mở

### Ma trận kiểm chứng kịch bản nghiệp vụ (SC-M05-007 & SC-M05-008)

| SC ID và sự kiện / ngoại lệ | Đầu vào | HTTP status & `code` | Lưu trữ, hiệu ứng và trạng thái UI kỳ vọng |
|---|---|---|---|
| `SC-M05-007/M1–M2` | Mod Mai gọi `POST /mod/tags/101/disable` (`#abc` đang `ACTIVE`, `P530` gắn `#abc`), `reason = "Ngừng hiển thị trong khủng hoảng"` | `200 OK` | `tags.status = DISABLED`; `post_tags` của `P530` giữ nguyên; 1 dòng `moderation_logs (actor=Mai, DISABLE_TAG, tag_id=101, reason="Ngừng hiển thị trong khủng hoảng", is_by_ai=false)`; 0 dòng `admin_logs`. FE cập nhật dòng `#abc` sang `Vô hiệu hóa`, nút đổi thành `Kích hoạt lại`, giữ `postCount`, đóng dialog, hiện `Toast`. |
| `SC-M05-007/E1` | Mod Mai gọi `POST /mod/tags/101/disable` khi `#abc` đã `DISABLED` | `200 OK` | `tags.status` giữ `DISABLED`; `post_tags` giữ nguyên; **0 dòng log mới** (giả định `NOTE-M05-05`); FE đồng bộ dòng ở trạng thái `Vô hiệu hóa` và đóng dialog. |
| `SC-M05-007/E2` | Mod Mai gọi `POST /mod/tags/101/disable` với `reason = ""` hoặc `{}` | `200 OK` | `tags.status = DISABLED`; 1 dòng `moderation_logs` với `reason = null` (chờ delta DB-M08 §1.4); 0 `admin_logs`. FE cập nhật dòng và đóng dialog. |
| `SC-M05-007/E3` | Mod Mai vừa bị giáng vai trò thành `USER` hoặc phiên làm mới hết hạn 30 ngày rồi bấm xác nhận | `403 FORBIDDEN` hoặc `401 UNAUTHENTICATED` | Không đổi `tags.status`, 0 dòng log. Nếu `403`, FE refresh vai trò một lần rồi hiện `ErrorPage`; nếu `401`, `AppGate` mở hộp đăng nhập và giữ nháp dialog. |
| `SC-M05-007/E4` | Guest (`ACT-001`) gọi `POST /mod/tags/101/disable` hoặc vào `/mod/tags` | `401 UNAUTHENTICATED` | Không đổi DB; FE `RequireAuth` chuyển `/login?next=/mod/tags`. |
| `SC-M05-007/E5` | User Lan (`ACT-002`) gọi `POST /mod/tags/101/disable` hoặc vào `/mod/tags` | `403 FORBIDDEN` | Không đổi DB; FE `RequireAuth` hiện `ErrorPage` (`SCR-SHARED-04`). |
| `SC-M05-007/E6` | Admin An (`ACT-007`) gọi `POST /mod/tags/101/disable` kèm lý do | `200 OK` | `tags.status = DISABLED`; ghi **đồng thời** 1 dòng `moderation_logs (actor=An, DISABLE_TAG)` và 1 dòng `admin_logs (actor=An, DISABLE_TAG, is_by_system=false)` trong cùng giao dịch. |
| `SC-M05-008/M1–M2` | Mod Mai gọi `POST /mod/tags/101/enable` (`#abc` đang `DISABLED`, `P530` giữ `post_tags`, `P531` chỉ có text `#abc`), `reason = "Khủng hoảng đã qua"` | `200 OK` | `tags.status = ACTIVE`; `post_tags` của `P530` hiện lại; `P531` không thêm dòng `post_tags`; 1 dòng `moderation_logs (actor=Mai, ENABLE_TAG, reason="Khủng hoảng đã qua")`; 0 `admin_logs`. FE đổi dòng sang `Hoạt động`, nút thành `Vô hiệu hóa`, giữ `postCount`. |
| `SC-M05-008/E1` | Mod Mai gọi `POST /mod/tags/101/enable` khi `#abc` đã `ACTIVE` | `200 OK` | `tags.status` giữ `ACTIVE`; không tạo liên kết `P531`; **0 dòng log mới** (giả định `NOTE-M05-05`); FE giữ dòng `Hoạt động` và đóng dialog. |
| `SC-M05-008/E2` | Mod Mai kích hoạt lại `#abc` khi điểm Trending kỳ 10:00 bằng 0 hoặc chưa đến kỳ tính kế tiếp | `200 OK` | `tags.status = ACTIVE`, 1 `moderation_logs`; bảng `tag_trending_stats` không đổi tức thời và không chèn hạng điểm 0 (`NOTE-M05-02`); chỉ vào Trending ở chu kỳ 15–30 phút kế tiếp nếu điểm > 0. |
| `SC-M05-008/E3` | Mod Mai gọi `POST /mod/tags/101/enable` để trống `reason` | `200 OK` | `tags.status = ACTIVE`; 1 `moderation_logs` với `reason = null` (chờ delta DB-M08 §1.4). |
| `SC-M05-008/E4` | Mod Mai mất vai trò hoặc hết hạn phiên khi gọi `enable` | `403 FORBIDDEN` hoặc `401 UNAUTHENTICATED` | Không đổi DB, 0 dòng log; xử lý FE như `SC-M05-007/E3`. |
| `SC-M05-008/E5` | Guest gọi `POST /mod/tags/101/enable` | `401 UNAUTHENTICATED` | Không đổi DB; chặn tại `RequestGateFilter` / `RequireAuth`. |
| `SC-M05-008/E6` | User gọi `POST /mod/tags/101/enable` | `403 FORBIDDEN` | Không đổi DB; chặn tại `RequestGateFilter` / `RequireAuth`. |
| `SC-M05-008/E7` | Admin An gọi `POST /mod/tags/101/enable` kèm lý do | `200 OK` | `tags.status = ACTIVE`; ghi **đồng thời** 1 dòng `moderation_logs (ENABLE_TAG)` và 1 dòng `admin_logs (ENABLE_TAG)` trong cùng giao dịch. |

### Kiểm tra chỉ ở mức triển khai (Implementation-only checks)

| Ca kiểm tra & nguồn thiết kế | Đầu vào | HTTP status & `code` | Hành vi và kiểm chứng kỳ vọng |
|---|---|---|---|
| **IMP-01** (`SCR-M05-04--no-result`) | Mod gõ `#hoahocc` vào `SearchField` | `200 OK` (`items: []`) | `normalizeQuery` thành `"hoahocc"`, trả trang rỗng; UI hiện `EmptyState` *"Không có Tag nào khớp “#hoahocc”"*. |
| **IMP-02** (`DD-UI-48`, `TagPostCountQueryImpl`) | Tag `#abc` (`DISABLED`) gắn với 2 bài `PUBLISHED` và 1 bài `DRAFT` | `200 OK` | `GET /mod/tags` trả `postCount = 2` (loại `DRAFT`, giữ đếm liên kết khi `DISABLED`). |
| **IMP-03** (`SCR-M05-04--disable-error`, `SharedApi`) | Mất mạng khi xác nhận vô hiệu hóa hoặc kích hoạt lại | Client `NETWORK_ERROR` (`status: 0`) | Dialog giữ mở, giữ nguyên `reason`, mở khóa nút, hiện `InlineAlert` danger *"Chưa vô hiệu hóa được Tag"* / *"Chưa kích hoạt lại được Tag"*. |
| **IMP-04** (`ARCH-001` §5.7.7 rollback nguyên tử) | Admin gửi `disable`, mô phỏng `AdminLogRepository.save` ném `DataAccessException` | `500 INTERNAL_ERROR` | Giao dịch rollback hoàn toàn: `tags.status` vẫn `ACTIVE`, 0 dòng `moderation_logs`, 0 dòng `admin_logs`; FE giữ dialog và `reason`, hiện `InlineAlert` lỗi. |
| **IMP-05** (`ARCH-001` §6.5 `NOT_FOUND`) | Gửi `POST /mod/tags/999999/disable` | `404 NOT_FOUND` | Không ghi DB; FE đóng dialog, hiện `Toast` và làm mới query danh sách Tag. |
| **IMP-06** (`ARCH-001` §6.5 `VALIDATION_FAILED`) | Gửi `reason` dài 501 ký tự | `400 VALIDATION_FAILED` | Không mở giao dịch; FE giữ dialog và hiện lỗi `errors[0].message` cạnh ô `Lý do`. |
| **IMP-07** (`ARCH-001` §6.6 `TOKEN_EXPIRED`) | Access token hết hạn 1 giờ nhưng refresh cookie 30 ngày còn hạn | `401 TOKEN_EXPIRED` → refresh → `200 OK` | `apiFetch` tự gọi `refreshOnce()` một lần rồi gửi lại `POST`, hoàn tất bình thường không mất `reason`. |
| **IMP-08** (Đồng thời `FOR UPDATE`) | Hai Mod cùng gửi `POST /mod/tags/101/disable` đồng thời trên `#abc` `ACTIVE` | Cả hai `200 OK` | Khóa hàng nối tuần tự hai giao dịch: giao dịch 1 chuyển `DISABLED` + ghi 1 `ModerationLog`; giao dịch 2 thấy `DISABLED` (`changed = false`), không ghi log thứ hai. |
| **IMP-09** (`ARCH-001` §5.7.3 `MAINTENANCE_MODE`) | `MAINTENANCE_MODE = ON`: Mod vs Admin gọi `POST /mod/tags/101/disable` | Mod: `503 MAINTENANCE`; Admin: `200 OK` | Mod bị chặn chuyển `MaintenancePage`; Admin vẫn thao tác bình thường. |

### Quyết định còn mở và phụ thuộc chờ cập nhật

1. **Chờ áp dụng delta DB-M08 / CD-M08 (`downstream-changes.md` §1.4):** sửa cột `moderation_logs.reason` từ `NOT NULL` sang cho phép `NULL` (và `CD-M08` `ModerationLog.reason` Bắt buộc = Không) trước khi viết migration/entity để hỗ trợ `SC-M05-007/E2` và `SC-M05-008/E3`.
2. **Chờ đồng bộ `DB-CODE-MODULES` (`downstream-changes.md` §1.5):** phản ánh `moderation_logs` và `admin_logs` thuộc module `common` theo `ARCH-001` v0.5 §5.7.7.
3. **Đề xuất bổ sung `ARCH-001` v0.5 §5.1 & §5.10 (không mâu thuẫn SC):** bổ sung điểm đảo chiều `TagPostCountQuery` (interface ở `topic`, triển khai ở `post`) để thỏa `DD-UI-48` (đếm bài không tính nháp) mà vẫn giữ chặt quy tắc ArchUnit tầng 3 không import tầng 4; tinh chỉnh chữ ký `TagService.disable/enable` nhận `CurrentUser actor` thay vì chỉ `long actorId`.
4. **Giả định `NOTE-M05-05` chờ xác nhận khi chốt SC-M05:** hiện thiết kế không ghi log kiểm duyệt/Admin cho yêu cầu lặp không làm thay đổi trạng thái Tag (`FR-M05-09.05`, `FR-M05-10.05`); nếu stakeholder muốn vẫn ghi log yêu cầu lặp, chỉ cần bỏ nhánh lọc `if (changed)` trước `AuditService`.
5. **Chưa có artboard riêng cho 3 trạng thái hộp thoại `Kích hoạt lại`:** hiện tái sử dụng `TagStateDialog` với bản sao chữ đối xứng đề xuất (`enable-dialog`, `enable-busy`, `enable-error`).
