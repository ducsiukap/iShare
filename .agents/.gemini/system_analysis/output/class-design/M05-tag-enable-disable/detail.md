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
        +listTags(query: String, page: int, size: int): ResponseEntity~PageResponse~ModTagItemResponse~~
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
        +listForMod(query: String, pageable: Pageable): Page~ModTagItemView~
        +disable(actor: CurrentUser, tagId: long, reason: String): TagView
        +enable(actor: CurrentUser, tagId: long, reason: String): TagView
    }

    class TagServiceImpl {
        <<topic.service.impl>>
        -tagRepository: TagRepository
        -tagPostCountQuery: TagPostCountQuery
        -auditService: AuditService
        +listForMod(query: String, pageable: Pageable): Page~ModTagItemView~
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
        +searchForMod(normalizedQuery: String, pageable: Pageable): Page~Tag~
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
    ApiExceptionHandler ..> ModTagController : intercepts exceptions via Advice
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

- **Endpoint:** `GET /api/v1/mod/tags?query=&page=0&size=20` (yêu cầu `Authorization: Bearer <accessToken>`, vai trò DB `MODERATOR` hoặc `ADMIN`).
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
- **Request body (tùy chọn — chấp nhận rỗng, `{}` hoặc `{ "reason": null }`; không áp giới hạn độ dài ngoài FR vì cột DB là `text`):**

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
| `400` | `VALIDATION_FAILED` | `page < 0` hoặc `size` ngoài `1..100` trên `GET /mod/tags`, hoặc JSON request hỏng cú pháp | `{ "status": 400, "code": "VALIDATION_FAILED", "detail": "Dữ liệu gửi lên không hợp lệ", "errors": [{ "field": "size", "message": "Kích thước trang phải trong 1..100" }] }`. |
| `401` | `TOKEN_EXPIRED` | Access token JWT hết hạn 1 giờ | `SharedApi.apiFetch` gọi `refreshOnce()` (khóa `navigator.locks("ishare-refresh")`) một lần rồi tự gửi lại request ban đầu. |
| `401` | `UNAUTHENTICATED` | Guest thiếu token, refresh token hết hạn 30 ngày, hoặc phiên `sid` đã bị thu hồi (`SC-M05-007/E3–E4`, `SC-M05-008/E4–E5`) | Query đọc: xóa phiên, chuyển `/login?next=/mod/tags`. Mutation: `AppGate` mở hộp đăng nhập, giữ nguyên nháp `reason` đang mở. |
| `403` | `FORBIDDEN` | User thường hoặc Mod vừa bị giáng vai trò trong DB (`SC-M05-007/E3, E5`; `SC-M05-008/E4, E6`) | Không ghi dữ liệu. Nếu phiên hiện có là Mod vừa lệch vai trò, FE gọi `refreshOnce()` một lần để đồng bộ vai trò mới, đóng dialog và chuyển sang `ErrorPage` (`SCR-SHARED-04`). |
| `403` | `ACCOUNT_BANNED` / `POLICY_CONSENT_REQUIRED` / `ONBOARDING_REQUIRED` | Tài khoản bị khóa hoặc có chính sách mới giữa phiên | `AppGate` xử lý tập trung theo `ARCH-001` §6.5. |
| `404` | `NOT_FOUND` | `tagId` không tồn tại trong bảng `tags` | `{ "status": 404, "code": "NOT_FOUND", "detail": "Tag không tồn tại" }`. FE đóng dialog, hiện `Toast` thông báo và `invalidateQueries(['topic', 'mod-tags'])` để tải lại danh sách. |
| `503` | `MAINTENANCE` | `MAINTENANCE_MODE = ON` và actor là `MODERATOR` (Admin vẫn đi qua theo `ARCH-001` §5.7.3) | `AppGate` chuyển sang `MaintenancePage` (`SCR-SHARED-03`). |
| `500` / `0` | `INTERNAL_ERROR` / `NETWORK_ERROR` | Lỗi lưu DB / rollback khi ghi audit hoặc mất kết nối mạng (`SCR-M05-04--disable-error`) | FE giữ dialog mở, giữ nguyên `reason`, mở khóa nút và hiện `InlineAlert` (`tone="danger"`): `"Chưa vô hiệu hóa được Tag"` / `"Chưa kích hoạt lại được Tag"` kèm `"Kiểm tra kết nối rồi thử lại."`. Lưu ý: lỗi mạng có thể xảy ra sau khi server đã commit; gửi lại cùng endpoint idempotent hoặc tải lại danh sách sẽ đồng bộ trạng thái thật. |

---

## Trình tự thực thi theo thứ tự lời gọi

### Bảng thực thi chi tiết (FE → HTTP → BE → DB → FE)

| Bước & chủ sở hữu | Lời gọi, tham số và dữ liệu đọc | Điều kiện, gán trường và chủ sở hữu ghi | Kết quả hoặc lỗi |
|---|---|---|---|
| **A1** `ModTagsPage` / `RequireAuth` | Mount `/mod/tags`; `RequireAuth` đọc `useSession().role` | Nếu chưa đăng nhập → chuyển `/login?next=/mod/tags`; nếu `role === 'USER'` → render `ErrorPage` (`SCR-SHARED-04`). Nếu `MODERATOR` \| `ADMIN` → render `ModTagsPage` với `queryInput = ""`, `debouncedQuery = ""`, `page = 0`, `size = 20`. | Cho phép gọi `useModTags`. |
| **A2** `ModTagsPage` → `TopicApi` → `SharedApi` | `useModTags({ query: debouncedQuery }, page, size)` → `getModTags(...)` → `apiFetch('/mod/tags', { method: 'GET', query: { query, page, size } })` | Đọc `getToken()` gắn header `Authorization: Bearer ...`. Nếu actor gõ `SearchField`, debounce 300 ms cập nhật `debouncedQuery`, đặt `page = 0`. | Gửi `GET /api/v1/mod/tags?query=&page=0&size=20`. |
| **A3** `RequestGateFilter` → `AccountGateImpl` | Xác thực JWT (`sub`, `sid`) → kiểm `MAINTENANCE_MODE` → gọi `accountGate.check(userId, sessionId, path)` | Nếu bảo trì và `role != ADMIN` → `503 MAINTENANCE`; nếu `sid` thu hồi/hết hạn → `401 UNAUTHENTICATED`; gán `SecurityContext` bằng `dbRole`; nếu `dbRole` không thỏa `ROLE_MODERATOR` trên `/mod/**` → `403 FORBIDDEN`. | Cho phép đi tới `ModTagController.listTags`. |
| **A4** `ModTagController` → `TagServiceImpl` | `listTags(query, page, size)` → `tagService.listForMod(query, PageRequest.of(page, size, Sort.by("name").ascending()))` | Kiểm `page >= 0`, `1 <= size <= 100` (sai → `400 VALIDATION_FAILED`). Mở `@Transactional(readOnly = true)`. `normalizeQuery(raw)`: `trim()`, bỏ dấu `#` ở đầu nếu có, chuyển chữ thường theo `Locale.ROOT`; chuỗi rỗng → `null`. | Chuẩn bị truy vấn danh mục Tag. |
| **A5** `TagServiceImpl` → `TagRepository` & `TagPostCountQueryImpl` | `tagRepository.searchForMod(normalizedQuery, pageable)` → `Page<Tag>` (ORM tự hydrate `id, name, status, createdAt`). Nếu `!tagPage.isEmpty()`, gom `tagIds` gọi `tagPostCountQuery.countNonDraftPostsByTagIds(tagIds)` | `TagPostCountQueryImpl` chạy JPQL trên `PostTag` join `Post` với `count(distinct pt.postId)` và điều kiện `p.publishState <> DRAFT` (giữ đếm cả Tag `DISABLED` theo `DD-UI-48`, `BR-M05-26`). | Trả `Map<Long, Long>` số bài từng Tag; ghép thành `ModTagItemView(t.getId(), t.getName(), t.getStatus(), countMap.getOrDefault(t.getId(), 0L))`. |
| **A6** `ModTagController` → `ModTagsPage` | `PageResponse.from(viewPage.map(ModTagItemResponse::from))` → `200 OK` | `ModTagsPage` nhận `PagedResult<ModTagItem>`: nếu `items.length > 0` render `DataTable` (`#name`, `postCount`, `StatusLabel`, nút `Vô hiệu hóa` hoặc `Kích hoạt lại`); nếu rỗng theo `debouncedQuery` render `EmptyState` (`no-result`). | Bảng Tag sẵn sàng cho thao tác của Mod/Admin. |
| **B1** `ModTagsPage` → `TagStateDialog` | Actor bấm `Vô hiệu hóa` trên dòng `#abc` (`ACTIVE`, `postCount = 2`) hoặc `Kích hoạt lại` trên dòng `DISABLED` | `handleOpenDialog(row, action)`: đặt `dialogTarget = { tag: row, action }`, `submitError = null`; `TagStateDialog` khởi tạo `reason = ""` và mở `Dialog` (`disable-dialog` hoặc `enable-dialog`). Chưa gọi HTTP. Nếu bấm `Hủy`/`Đóng` → `dialogTarget = null`. | Hộp thoại xác nhận mở đúng thông tin Tag. |
| **B2** `TagStateDialog` → `ModTagsPage` → `TopicApi` | Actor nhập lý do (tùy chọn) và bấm nút xác nhận (`Vô hiệu hóa` hoặc `Kích hoạt lại`) | `handleSubmit()` → `onConfirm(tag.id, action, reason)`. `ModTagsPage` đặt `submitError = null`, gọi `disableMutation.mutate({ tagId, reason })` hoặc `enableMutation.mutate({ tagId, reason })` (`pending = true`, khóa nút `Hủy`, `Đóng`, `TextArea`, nút chính `aria-busy="true"`). `TopicApi` gửi `{ reason: trimmed || null }`. | Gọi `apiFetch('/mod/tags/' + tagId + '/disable' \| '/enable', { method: 'POST', body })`. |
| **B3** `SharedApi` → `Server` (nhánh `401 TOKEN_EXPIRED`) | `POST /api/v1/mod/tags/{tagId}/disable` (hoặc `/enable`) | Nếu server trả `401 TOKEN_EXPIRED`, `apiFetch` gọi `SharedAuth.refreshOnce()` (bọc `navigator.locks("ishare-refresh")`) một lần rồi gửi lại request với token mới. Nếu refresh thất bại → `emitGlobal(401 UNAUTHENTICATED)` (`AppGate` mở hộp đăng nhập, giữ nháp dialog). | Request mang access token hợp lệ tới server. |
| **B4** `RequestGateFilter` → `AccountGateImpl` | Kiểm bảo trì, phiên `sid` và vai trò DB hiện tại cho `/api/v1/mod/tags/{tagId}/...` | Chặn `503 MAINTENANCE` (Mod), `401 UNAUTHENTICATED` (Guest / phiên thu hồi / refresh hết hạn), `403 FORBIDDEN` (User hoặc Mod vừa mất vai trò — `SC-M05-007/E3–E5`, `SC-M05-008/E4–E6`) **trước** khi vào controller. | Chỉ `MODERATOR` / `ADMIN` hợp lệ đi tiếp với `CurrentUser(id, sid, dbRole)`. |
| **B5** `ModTagController` → `TagServiceImpl` | `disable(tagId, request)` / `enable(tagId, request)` lấy `actor = CurrentUser.require()`, gọi `tagService.disable(actor, tagId, reason)` hoặc `tagService.enable(actor, tagId, reason)` | `TagServiceImpl` mở `@Transactional`, gọi `changeTagStatus(actor, tagId, targetStatus, reason)`, chuẩn hóa `normalizedReason = (reason == null \|\| reason.isBlank()) ? null : reason.trim()`. | Bắt đầu giao dịch ghi trong `TagServiceImpl`. |
| **B6** `TagServiceImpl` → `TagRepository` | `tagRepository.findByIdForUpdate(tagId)` (`SELECT ... FROM tags WHERE id = ? FOR UPDATE`) | Khóa hàng bi quan ngăn hai yêu cầu đồng thời ghi audit trùng. ORM tự hydrate `Tag` thành entity managed. Nếu `Optional.empty()` → ném `BusinessException.notFound("Tag")`. | Trả `Tag` managed hoặc rollback + `404 NOT_FOUND` qua `ApiExceptionHandler`. |
| **B7** `TagServiceImpl` → `Tag` | `boolean changed = tag.changeStatus(targetStatus)` (`DISABLED` hoặc `ACTIVE`) | **Nhánh không đổi (`changed == false` — `SC-M05-007/E1`, `SC-M05-008/E1`):** `this.status == targetStatus`, không sửa trường nào, bỏ qua `AuditService` (giả định `NOTE-M05-05`), dựng ngay `new TagView(tag.getId(), tag.getName(), tag.getStatus())` và kết thúc giao dịch. **Nhánh có đổi (`changed == true`):** `Tag` gán `this.status = targetStatus` (giữ nguyên `name`, `createdAt`, không đụng `post_tags`). | Trả `changed` (`true` hoặc `false`). |
| **B8** `TagServiceImpl` → `AuditServiceImpl` (khi `changed == true`) | Dựng `ModerationEntry.of(actor.id(), action, normalizedReason).tag(tag.getId())`. Nếu `actor.isAdmin()` dựng thêm `AdminEntry.of(actor.id(), adminAction, normalizedReason).tag(tag.getId())` và gọi `auditService.both(modEntry, adminEntry)`; ngược lại gọi `auditService.moderation(modEntry)`. | `AuditServiceImpl` lấy `now = clock.instant()`: dựng `ModerationLog.from(modEntry, now)` (`isByAi = false`) gọi `moderationLogRepository.save(...)`. Nếu `both(...)`, dựng `AdminLog.from(adminEntry, now)` (`isBySystem = false`) gọi `adminLogRepository.save(...)` trong **cùng giao dịch**. | Ghi 1 log (Mod) hoặc 2 log (Admin). |
| **B9 (Ca lỗi sau mutation)** `AdminLogRepository` → `TagServiceImpl` → `@RestControllerAdvice` → `TagStateDialog` | Giả sử `adminLogRepository.save(adminLog)` ném `DataAccessException` sau khi `tag.changeStatus(DISABLED)` và `moderationLogRepository.save(modLog)` đã chạy | Spring proxy `@Transactional` bắt `RuntimeException` và **rollback toàn bộ giao dịch**: `tags.status` quay về `ACTIVE`, dòng `moderation_logs` vừa chèn bị hủy, `admin_logs` có 0 dòng mới. `ApiExceptionHandler` trả `500 application/problem+json` (`code: "INTERNAL_ERROR"`). `ModTagsPage` không đóng dialog, `pending = false`, giữ nguyên `reason` đã nhập, hiện `InlineAlert` lỗi tại chỗ để thử lại hoặc hủy. | Không lệch trạng thái Tag và nhật ký; FE giữ nguyên dữ liệu nhập. |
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
        else 500 INTERNAL_ERROR hoặc NETWORK_ERROR
            S-->>H: 500 problem+json hoặc lỗi kết nối
            H-->>A: throw ApiError(code)
            A-->>P: onError(ApiError)
            P->>D: setSubmitError(title, detail)
            Note over D: Giữ hộp thoại và lý do đã nhập, hiện InlineAlert danger để thử lại
        end
        P->>D: onSettled -> pending = false
    end
```

![Biểu đồ tuần tự phía client — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở màn hình hoặc thay đổi bộ lọc/trang:** Mod hoặc Admin truy cập `/mod/tags` (đã qua guard `RequireAuth`), gõ từ khóa vào ô **Tìm Tag** (sau debounce 300 ms, tự đưa `page = 0`) hoặc bấm chuyển trang trên `Pagination`.
2. **Kích hoạt phép đọc danh mục:** `ModTagsPage` gọi hook `useModTags(query, page, size)` của `TopicApi`, hook này gọi hàm `getModTags(filter, page, size)` để nạp danh sách Tag quản trị (gồm cả Tag `ACTIVE` và `DISABLED`).
3. **Ủy thác lớp gọi HTTP dùng chung:** `TopicApi` chuyển yêu cầu `GET /mod/tags` cùng các tham số `query`, `page`, `size` xuống `SharedApi.apiFetch` (nơi duy nhất gửi `fetch` và chuẩn hóa lỗi theo `ARCH-001` §7.3).
4. **Lấy access token trong bộ nhớ:** `SharedApi.apiFetch` gọi `SharedAuth.getToken()` để đọc JWT đang lưu trên RAM của tab (không đọc `localStorage`).
5. **Trả access token:** `SharedAuth` trả về chuỗi `accessToken` hiện hành để gắn vào header `Authorization: Bearer ...`.
6. **Gửi request đọc danh mục lên máy chủ:** `SharedApi.apiFetch` gửi `GET /api/v1/mod/tags?query=&page=&size=` sang `Server`.
7. *(Nhánh `200 OK` — có dữ liệu)* `Server` trả JSON `PageResponse(ModTagItemResponse)` chứa danh sách dòng Tag (`id`, `name`, `status`, `postCount`) và siêu dữ liệu phân trang (`page`, `size`, `totalItems`, `totalPages`).
8. *(Nhánh `200 OK` — có dữ liệu)* `SharedApi.apiFetch` giải mã JSON thành đối tượng `PagedResult(ModTagItem)` trả về cho `TopicApi`.
9. *(Nhánh `200 OK` — có dữ liệu)* `TopicApi` lưu kết quả vào cache React Query theo khóa `['topic', 'mod-tags', { query, page, size }]` và trả `data` cho `ModTagsPage` để render bảng `DataTable` (`#name`, `postCount`, `StatusLabel` và nút hành động tương ứng từng dòng).
10. *(Nhánh `200 OK` — rỗng theo từ khóa)* Khi không có Tag nào khớp chuỗi tìm kiếm (ví dụ `#hoahocc`), `Server` vẫn trả `200 OK` với `items: []`.
11. *(Nhánh `200 OK` — rỗng)* `SharedApi.apiFetch` giải mã thành `PagedResult` rỗng trả cho `TopicApi`.
12. *(Nhánh `200 OK` — rỗng)* `TopicApi` trả danh sách rỗng cho `ModTagsPage` để ẩn bảng và hiển thị `EmptyState` (`SCR-M05-04--no-result`) giữ nguyên ô tìm kiếm cho người dùng sửa từ khóa.
13. *(Nhánh `401 UNAUTHENTICATED` hoặc `403 FORBIDDEN` khi đọc)* Nếu phiên đã bị thu hồi/hết hạn hoặc vai trò hiện tại không còn là Mod/Admin, `Server` trả `401`/`403` dạng `application/problem+json`.
14. *(Nhánh `401`/`403` khi đọc)* `SharedApi.apiFetch` phát sự kiện lỗi toàn cục `emitGlobal(ApiError)` sang `AppGate` để xóa phiên và chuyển về `/login?next=/mod/tags` (với `401`) hoặc hiển thị `ErrorPage` `SCR-SHARED-04` (với `403`).
15. **Chọn hành động trên một dòng Tag:** Trên bảng danh mục, Mod/Admin bấm nút **Vô hiệu hóa** (trên dòng `ACTIVE`) hoặc **Kích hoạt lại** (trên dòng `DISABLED`).
16. **Chụp ngữ cảnh dòng được chọn:** `ModTagsPage` gọi `handleOpenDialog(row, action)` để gán `dialogTarget = { tag: row, action }` và xóa lỗi cũ; bước này chỉ cập nhật state cục bộ trên FE, chưa gọi API.
17. **Mở hộp thoại xác nhận:** `ModTagsPage` truyền `target`, `pending = false`, `error = null` xuống `TagStateDialog` để hiển thị hộp thoại chứa tên `#name`, số bài liên kết `postCount`, mô tả hệ quả và ô `TextArea` lý do trống.
18. **Nhập lý do tùy chọn:** Mod/Admin gõ lý do vào ô **Lý do** (ví dụ lý do xử lý khủng hoảng) hoặc để trống hoàn toàn — cả hai đều hợp lệ theo `FR-M05-09.07` và `FR-M05-10.06`.
19. *(Nhánh hủy trước khi gửi)* Nếu đổi ý, người dùng bấm nút **Hủy** hoặc nút **Đóng** (hoặc nhấn `Esc`) trên `TagStateDialog`.
20. *(Nhánh hủy)* `TagStateDialog` gọi callback `onClose()` lên `ModTagsPage` mà không phát request HTTP nào.
21. *(Nhánh hủy)* `ModTagsPage` đặt `dialogTarget = null` để đóng hộp thoại và xóa nháp lý do.
22. *(Nhánh xác nhận gửi lệnh)* Người dùng bấm nút chính (**Vô hiệu hóa** hoặc **Kích hoạt lại**) trên `TagStateDialog`.
23. *(Nhánh xác nhận)* `TagStateDialog` gọi `onConfirm(tag.id, action, reason)` chuyển `tagId` (lấy từ dòng đã chụp lúc mở), hướng lệnh (`DISABLE`/`ENABLE`) và chuỗi `reason` hiện tại lên `ModTagsPage`.
24. *(Nhánh xác nhận)* `ModTagsPage` xóa `submitError` của lần thử trước và kích hoạt mutation (`disableMutation` hoặc `enableMutation`), làm `pending` chuyển sang `true` để khóa nút **Hủy**, **Đóng**, ô **Lý do** và bật trạng thái `aria-busy` (`Đang vô hiệu hóa…` / `Đang kích hoạt lại…`) chống gửi lặp.
25. *(Nhánh xác nhận)* Mutation gọi `TopicApi.disableTag(tagId, reason?)` hoặc `TopicApi.enableTag(tagId, reason?)` (chuẩn hóa chuỗi lý do toàn khoảng trắng thành `undefined`/`null`).
26. *(Nhánh xác nhận)* `TopicApi` gọi `SharedApi.apiFetch` với phương thức `POST`, đường dẫn `/mod/tags/{tagId}/disable` hoặc `/enable` và JSON body `{ reason }`.
27. *(Nhánh xác nhận)* `SharedApi.apiFetch` gắn `Authorization: Bearer ...` và gửi request `POST` sang `Server`.
28. *(Tùy chọn `401 TOKEN_EXPIRED`)* Nếu access token vừa hết hạn 1 giờ, `Server` trả `401` kèm `code: "TOKEN_EXPIRED"`.
29. *(Tùy chọn `401 TOKEN_EXPIRED`)* `SharedApi.apiFetch` tự động gọi `SharedAuth.refreshOnce()` (được khóa bằng `navigator.locks("ishare-refresh")` để nhiều tab không xoay vòng trùng refresh cookie) xin access token mới.
30. *(Tùy chọn `401 TOKEN_EXPIRED`)* `SharedAuth` làm mới phiên thành công và trả `refreshed = true`.
31. *(Tùy chọn `401 TOKEN_EXPIRED`)* `SharedApi.apiFetch` tự động gửi lại đúng request `POST /api/v1/mod/tags/{tagId}/disable|enable` kèm token mới mà không làm mất dữ liệu trong dialog.
32. *(Nhánh `200 OK`)* `Server` commit thành công (cả khi đổi trạng thái thật lẫn khi Tag đã ở trạng thái đích) và trả `200 OK` kèm JSON `TagResponse(id, name, status)`.
33. *(Nhánh `200 OK`)* `SharedApi.apiFetch` giải mã JSON thành đối tượng `TagView(id, name, status)` trả về cho `TopicApi`.
34. *(Nhánh `200 OK`)* `TopicApi` trả `TagView` cho callback `onSuccess` của `ModTagsPage`.
35. *(Nhánh `200 OK`)* `ModTagsPage` gọi `mergeTagRowInCache(tagView)` tìm đúng dòng có cùng `id` trong cache React Query để cập nhật `status` mới từ server **và giữ nguyên `postCount`** (vì lệnh bật/tắt không xóa hay thêm liên kết bài viết `post_tags`).
36. *(Nhánh `200 OK`)* `ModTagsPage` đặt `dialogTarget = null` để đóng hộp thoại và gọi `toastManager.show(...)` báo hoàn tất; dòng Tag trên bảng lập tức đổi `StatusLabel` (`Hoạt động` ↔ `Vô hiệu hóa`) và đảo nút hành động tương ứng.
37. *(Nhánh `401 UNAUTHENTICATED`)* Nếu phiên `sid` đã bị thu hồi hoặc refresh cookie 30 ngày hết hạn, `Server` trả `401` với `code: "UNAUTHENTICATED"`.
38. *(Nhánh `401 UNAUTHENTICATED`)* `SharedApi.apiFetch` báo `emitGlobal(ApiError)` sang `AppGate` để mở hộp thoại đăng nhập lại (không tự chuyển trang đối với mutation nhằm giữ nguyên nháp lý do đang mở).
39. *(Nhánh `401 UNAUTHENTICATED`)* `SharedApi.apiFetch` ném `ApiError(UNAUTHENTICATED)` lên `TopicApi`.
40. *(Nhánh `401 UNAUTHENTICATED`)* `TopicApi` chuyển lỗi về `onError` của `ModTagsPage`; hộp thoại vẫn giữ nguyên trạng thái và nội dung lý do chờ người dùng đăng nhập lại.
41. *(Nhánh `403 FORBIDDEN`)* Nếu người dùng vừa bị giáng vai trò khỏi Mod/Admin trong DB giữa phiên (`SC-M05-007/E3`, `SC-M05-008/E4`), `Server` từ chối bằng `403 FORBIDDEN`.
42. *(Nhánh `403 FORBIDDEN`)* `SharedApi.apiFetch` chuyển `problem+json` thành `ApiError(FORBIDDEN)` và ném lên `TopicApi`.
43. *(Nhánh `403 FORBIDDEN`)* `TopicApi` đẩy lỗi vào `onError` của `ModTagsPage`.
44. *(Nhánh `403 FORBIDDEN`)* `ModTagsPage` gọi `SharedAuth.refreshOnce()` một lần để đồng bộ lại vai trò mới nhất của phiên (theo `ARCH-001` §6.5).
45. *(Nhánh `403 FORBIDDEN`)* `ModTagsPage` đóng hộp thoại (`setDialogTarget(null)`) và điều hướng sang màn hình không đủ quyền `ErrorPage` (`SCR-SHARED-04`).
46. *(Nhánh `404 NOT_FOUND`)* Nếu `tagId` không còn tồn tại trong DB, `Server` trả `404 NOT_FOUND`.
47. *(Nhánh `404 NOT_FOUND`)* `SharedApi.apiFetch` ném `ApiError(NOT_FOUND)` lên `TopicApi`.
48. *(Nhánh `404 NOT_FOUND`)* `TopicApi` chuyển lỗi về `onError` của `ModTagsPage`.
49. *(Nhánh `404 NOT_FOUND`)* `ModTagsPage` đóng hộp thoại và gọi `invalidateQueries(['topic', 'mod-tags'])` để tải lại bảng mới nhất từ server.
50. *(Nhánh `500 INTERNAL_ERROR` hoặc `NETWORK_ERROR`)* Khi giao dịch bị rollback do lỗi lưu DB (ví dụ lỗi ghi `AdminLog`) hoặc trình duyệt rớt mạng (`SCR-M05-04--disable-error`), `Server` trả `500` hoặc `fetch` lỗi mạng.
51. *(Nhánh `500` / mạng)* `SharedApi.apiFetch` gói thành `ApiError(code)` và ném lên `TopicApi`.
52. *(Nhánh `500` / mạng)* `TopicApi` chuyển lỗi về `onError` của `ModTagsPage`.
53. *(Nhánh `500` / mạng)* `ModTagsPage` gán `submitError(title, detail)` xuống `TagStateDialog` để hiển thị `InlineAlert` màu đỏ ngay dưới ô **Lý do** mà **giữ nguyên hộp thoại cùng nội dung lý do đã gõ**, giúp người dùng thử gửi lại hoặc bấm **Hủy**.
54. **Kết thúc trạng thái bận:** Ở bước `onSettled` (dù thành công hay thất bại), `ModTagsPage` tắt `pending = false` để mở khóa lại các nút trên `TagStateDialog` (khi hộp thoại còn mở do lỗi).

<!-- sequence-steps:authored:end -->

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

    HTTP->>F: GET /api/v1/mod/tags?query=&page=&size=
    F->>AG: check(userId, sessionId, path)
    AG-->>F: GateResult(decision, dbRole)
    break Bảo trì (Mod), phiên thu hồi/hết hạn hoặc thiếu quyền MODERATOR
        F-->>HTTP: 503 MAINTENANCE / 401 UNAUTHENTICATED / 403 FORBIDDEN
    end
    F->>C: listTags(query, page, size)
    C->>C: validate page>=0, 1<=size<=100
    break Tham số phân trang không hợp lệ
        C-->>HTTP: 400 ProblemDetail (VALIDATION_FAILED)
    end
    C->>S: listForMod(query, pageable)
    Note over S: Mở @Transactional(readOnly = true)
    S->>S: normalizeQuery(query)
    S->>TR: searchForMod(normalizedQuery, pageable)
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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc danh mục:** `Client` gửi `GET /api/v1/mod/tags?query=&page=&size=` kèm Bearer JWT vào bộ lọc `RequestGateFilter` (chạy ngay sau bước giải mã JWT của Spring Security).
2. **Kiểm tra phiên và vai trò hiện hành từ CSDL:** `RequestGateFilter` gọi `AccountGateImpl.check(userId, sessionId, path)` để xác minh phiên `sid` chưa bị thu hồi, tài khoản không bị khóa/chặn và truy vấn vai trò hiện tại trong bảng `users` (không dùng claim cũ trong JWT theo `BR-M10-08`).
3. **Trả kết quả cổng chặn:** `AccountGateImpl` trả `GateResult(decision, dbRole)` về cho `RequestGateFilter` để thay thế `authorities` trong `SecurityContext`.
4. *(Nhánh chặn tại cổng)* Nếu hệ thống đang bật `MAINTENANCE_MODE` (chỉ cho `ADMIN`, chặn `MODERATOR`), phiên hết hiệu lực/thu hồi, hoặc `dbRole` không đủ `ROLE_MODERATOR`, `RequestGateFilter` dừng luồng trước khi vào controller và ghi thẳng `ProblemDetail` `503` / `401` / `403` về `Client`.
5. **Chuyển vào controller:** Khi cổng chặn cho đi tiếp, Spring chuyển request tới `ModTagController.listTags(query, page, size)`.
6. **Kiểm tra tham số phân trang:** `ModTagController` xác thực `page >= 0` và `1 <= size <= 100` nhằm tránh truy vấn trang âm hoặc quá lớn.
7. *(Nhánh tham số sai)* Nếu `page` hoặc `size` vi phạm, ngoại lệ validation được `@RestControllerAdvice` (`ApiExceptionHandler`) chuyển thành `400 VALIDATION_FAILED` trả về `Client` mà không mở giao dịch DB.
8. **Ủy thác tầng dịch vụ:** `ModTagController` dựng `PageRequest.of(page, size, Sort.by("name").ascending())` và gọi `TagServiceImpl.listForMod(query, pageable)`.
9. **Chuẩn hóa từ khóa tìm kiếm:** Trong giao dịch chỉ đọc `@Transactional(readOnly = true)`, `TagServiceImpl.normalizeQuery(query)` cắt khoảng trắng thừa, bỏ dấu `#` ở đầu nếu người dùng gõ (ví dụ `#hoahocc` → `hoahocc`) và chuyển chữ thường giữ dấu tiếng Việt để khớp định dạng lưu trong `tags.name`.
10. **Truy vấn phân trang bảng `tags`:** `TagServiceImpl` gọi `TagRepository.searchForMod(normalizedQuery, pageable)` để đọc cả Tag `ACTIVE` lẫn `DISABLED` khớp từ khóa (không khóa ghi).
11. **Nhận trang thực thể `Tag`:** `TagRepository` trả `Page<Tag>` đã được Hibernate ORM hydrate đầy đủ (`id`, `name`, `status`, `createdAt`) kèm tổng số bản ghi/trang.
12. *(Tùy chọn khi trang không rỗng)* `TagServiceImpl` gom danh sách `tagIds` của trang hiện tại và gọi một lần theo lô `TagPostCountQueryImpl.countNonDraftPostsByTagIds(tagIds)` (cổng đảo chiều ở tầng 4 `post` giúp tầng 3 `topic` không vi phạm ranh giới phụ thuộc) để đếm số bài không phải nháp (`publishState <> DRAFT` theo `DD-UI-48`), tránh lỗi truy vấn N+1.
13. *(Tùy chọn khi trang không rỗng)* `TagPostCountQueryImpl` thực thi JPQL `count(distinct pt.postId)` trên `PostTag` ghép `Post` (đếm cả liên kết của Tag đang `DISABLED` theo `BR-M05-26`) và trả `Map<Long, Long>` (`tagId → postCount`) về cho `TagServiceImpl`.
14. **Đóng gói view tầng service (`ModTagItemView`):** `TagServiceImpl` ánh xạ từng `Tag` kết hợp `postCount` (mặc định `0L` nếu Tag chưa gắn bài ngoài nháp) thành record bất biến `ModTagItemView(id, name, status, postCount)` để tách rời JPA entity trước khi đóng giao dịch.
15. **Trả trang kết quả về controller:** Giao dịch chỉ đọc kết thúc; `TagServiceImpl` trả `Page<ModTagItemView>` cho `ModTagController`.
16. **Ánh xạ DTO phản hồi HTTP (`PageResponse<ModTagItemResponse>`):** `ModTagController` chuyển đổi từng phần tử sang `ModTagItemResponse` và bọc bằng `PageResponse.from(...)` (`items`, `page`, `size`, `totalItems`, `totalPages`) đúng chuẩn phân trang bảng quản trị của `ARCH-001` §6.4.
17. **Phản hồi thành công:** `ModTagController` trả `200 OK` kèm JSON `PageResponse<ModTagItemResponse>` về cho `Client` hiển thị bảng (hoặc `EmptyState` nếu `items` rỗng).

<!-- sequence-steps:authored:end -->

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

    HTTP->>F: POST /api/v1/mod/tags/{tagId}/disable hoặc /enable
    F->>AG: check(userId, sessionId, path)
    AG-->>F: GateResult(decision, dbRole)
    break Bảo trì (Mod), phiên thu hồi/hết hạn hoặc vai trò DB không phải MOD/ADMIN
        F-->>HTTP: 503 MAINTENANCE / 401 UNAUTHENTICATED / 403 FORBIDDEN
    end
    F->>C: disable(tagId, request) hoặc enable(tagId, request)
    C->>C: CurrentUser.require(), đọc request.reason (tùy chọn)
    C->>S: disable(actor, tagId, reason) hoặc enable(actor, tagId, reason)
    Note over S: Mở @Transactional và xác định targetStatus (DISABLED hoặc ACTIVE)
    S->>S: normalizeReason(reason) -> trimmed hoặc null
    S->>TR: findByIdForUpdate(tagId)
    Note over TR: SELECT ... FROM tags WHERE id = ? FOR UPDATE (ORM hydrate Tag)
    TR-->>S: Optional(Tag)
    break Tag không tồn tại
        S-->>C: Rollback và ném BusinessException(NOT_FOUND)
        C-->>HTTP: 404 ProblemDetail (NOT_FOUND) qua ApiExceptionHandler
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
                Note over S,T: Spring proxy rollback giao dịch, hủy UPDATE tags.status và hủy ModerationLog
                S-->>C: Ném DataAccessException sau rollback
                C-->>HTTP: 500 ProblemDetail (INTERNAL_ERROR) qua ApiExceptionHandler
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

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh đổi trạng thái Tag:** `Client` gửi `POST /api/v1/mod/tags/{tagId}/disable` (vô hiệu hóa) hoặc `POST /api/v1/mod/tags/{tagId}/enable` (kích hoạt lại) kèm JSON body tùy chọn `{ "reason": "..." }` tới `RequestGateFilter`.
2. **Kiểm tra phiên và vai trò hiện hành trong CSDL:** `RequestGateFilter` gọi `AccountGateImpl.check(userId, sessionId, path)` để xác minh phiên `sid` còn sống, tài khoản không bị khóa và đọc vai trò thực tế hiện tại trong bảng `users` (bảo đảm Mod vừa bị giáng vai trò bị chặn ngay lập tức ở request kế tiếp theo `SC-M05-007/E3`, `SC-M05-008/E4`).
3. **Nhận kết quả kiểm tra từ cổng tài khoản:** `AccountGateImpl` trả `GateResult(decision, dbRole)` để `RequestGateFilter` cập nhật `CurrentUser(id, sessionId, dbRole)` vào `SecurityContext`.
4. *(Nhánh từ chối tại cổng chặn)* Nếu đang bật `MAINTENANCE_MODE` (chặn Mod, cho qua Admin), phiên không hợp lệ (`SC-M05-007/E3–E4`, `SC-M05-008/E4–E5`) hoặc vai trò không phải `MODERATOR`/`ADMIN` (`SC-M05-007/E5`, `SC-M05-008/E6`), `RequestGateFilter` kết thúc sớm và trả `503`/`401`/`403` `ProblemDetail` về `Client` (0 dòng DB bị ghi).
5. **Chuyển lệnh vào `ModTagController`:** Khi hợp lệ, Spring định tuyến sang phương thức `disable(tagId, request)` hoặc `enable(tagId, request)` trên `ModTagController`.
6. **Lấy thông tin người thao tác và lý do:** `ModTagController` gọi `CurrentUser.require()` để lấy đối tượng `actor` (chứa `id` và cờ `isAdmin()` đã qua cổng kiểm tra DB) và trích xuất chuỗi `reason` tùy chọn từ body (có thể `null`).
7. **Gọi tầng dịch vụ nghiệp vụ:** `ModTagController` gọi `TagServiceImpl.disable(actor, tagId, reason)` hoặc `TagServiceImpl.enable(actor, tagId, reason)`. Proxy Spring mở một giao dịch `@Transactional` duy nhất cho toàn bộ lệnh và ấn định trạng thái đích (`TagStatus.DISABLED` hoặc `TagStatus.ACTIVE`).
8. **Chuẩn hóa lý do đầu vào:** `TagServiceImpl.normalizeReason(reason)` cắt khoảng trắng đầu/cuối; nếu `reason` rỗng hoặc toàn khoảng trắng thì chuyển về `null` để lưu đồng nhất cho trường hợp để trống lý do (`SC-M05-007/E2`, `SC-M05-008/E3`).
9. **Khóa bi quan bản ghi `Tag` cần sửa:** `TagServiceImpl` gọi `TagRepository.findByIdForUpdate(tagId)` phát sinh câu lệnh `SELECT ... FROM tags WHERE id = ? FOR UPDATE` nhằm tuần tự hóa hai yêu cầu đồng thời trên cùng một Tag (tránh cả hai cùng đổi trạng thái và ghi trùng nhật ký).
10. **Trả thực thể `Tag` được JPA quản lý:** `TagRepository` trả `Optional<Tag>` (khi tồn tại, Hibernate ORM tự động hydrate các cột `id`, `name`, `status`, `createdAt` thành entity managed gắn với phiên giao dịch hiện tại).
11. *(Nhánh không tìm thấy Tag)* Nếu `Optional` rỗng, `TagServiceImpl` ném `BusinessException(NOT_FOUND)` và Spring rollback giao dịch (chưa ghi gì).
12. *(Nhánh không tìm thấy Tag)* `@RestControllerAdvice` (`ApiExceptionHandler`) chặn ngoại lệ thoát khỏi controller và chuyển thành phản hồi `404 ProblemDetail (code: "NOT_FOUND")` gửi về `Client`.
13. **Thực thi hàm miền đổi trạng thái trên thực thể `Tag`:** `TagServiceImpl` gọi `tag.changeStatus(targetStatus)` để thực thể tự bảo vệ bất biến hai trạng thái (chỉ cho đổi `status`, giữ nguyên `name`, `createdAt` và không đụng tới liên kết `post_tags`).
14. **Trả kết quả có thay đổi hay không:** `Tag` so sánh `this.status` với `targetStatus`: nếu đã trùng thì trả `changed = false` (không sửa trường nào); nếu khác thì gán `this.status = targetStatus` và trả `changed = true`.
15. *(Nhánh `changed == false` — lệnh lặp idempotent)* Khi Tag đã ở trạng thái đích từ trước (`SC-M05-007/E1`, `SC-M05-008/E1`), `TagServiceImpl` bỏ qua bước ghi audit (giả định theo `NOTE-M05-05`) và đóng gói ngay `TagView(tag.id, tag.name, tag.status)` đại diện trạng thái hiện tại để trả ra ngoài giao dịch.
16. *(Nhánh `changed == false`)* Giao dịch kết thúc sạch (không phát sinh `UPDATE tags`), `TagServiceImpl` trả `TagView` về cho `ModTagController`.
17. *(Nhánh `changed == false`)* `ModTagController` gọi `TagResponse.from(view)` chuyển `TagView` thành DTO HTTP JSON (`{ id, name, status }`).
18. *(Nhánh `changed == false`)* `ModTagController` trả `200 OK` kèm `TagResponse` về `Client` để bảng đồng bộ đúng trạng thái hiện tại.
19. *(Nhánh `changed == true` — có chuyển trạng thái)* `TagServiceImpl` tạo gói dữ liệu nhật ký kiểm duyệt `ModerationEntry` chứa `actor.id()`, loại thao tác (`DISABLE_TAG` hoặc `ENABLE_TAG`), `normalizedReason` và `tag.getId()` để chuẩn bị ghi log kiểm duyệt M08.
20. *(Nhánh `changed == true` → người làm là Admin — `SC-M05-007/E6`, `SC-M05-008/E7`)* Vì Admin phải ghi đồng thời nhật ký quản trị M10 độc lập (`FR-M10-14.01/02/03/09`), `TagServiceImpl` dựng thêm gói `AdminEntry` với cùng `actor.id()`, mã `DISABLE_TAG`/`ENABLE_TAG`, `normalizedReason` và `tag.getId()`.
21. *(Nhánh Admin)* `TagServiceImpl` gọi `AuditServiceImpl.both(modEntry, adminEntry)` trong **cùng giao dịch `@Transactional`** để ghi nguyên tử cả hai bảng nhật ký.
22. *(Nhánh Admin)* `AuditServiceImpl` dùng `clock.instant()` đóng dấu thời điểm UTC, tạo thực thể `ModerationLog` (`isByAi = false`) và gọi `ModerationLogRepository.save(...)` để ghi dòng nhật ký kiểm duyệt thứ nhất.
23. *(Nhánh Admin)* `ModerationLogRepository` xác nhận đã lưu `ModerationLog` trong giao dịch hiện hành.
24. *(Nhánh Admin)* `AuditServiceImpl` dùng cùng mốc thời điểm tạo thực thể `AdminLog` (`isBySystem = false`) và gọi `AdminLogRepository.save(...)` để ghi dòng nhật ký quản trị thứ hai.
25. *(Nhánh Admin → lỗi lưu `AdminLog`)* Giả sử lệnh ghi thứ hai vào `admin_logs` gặp sự cố CSDL, `AdminLogRepository` ném `DataAccessException` về `AuditServiceImpl`.
26. *(Nhánh Admin → lỗi lưu)* `AuditServiceImpl` truyền ngoại lệ `RuntimeException` lên `TagServiceImpl` để kích hoạt cơ chế rollback.
27. *(Nhánh Admin → lỗi lưu)* Spring proxy `@Transactional` **rollback toàn bộ giao dịch** (hủy thay đổi `tags.status` lẫn dòng `moderation_logs` vừa chèn ở bước 22, bảo đảm không bao giờ có trạng thái lệch log) rồi để ngoại lệ thoát ra khỏi tầng service.
28. *(Nhánh Admin → lỗi lưu)* `@RestControllerAdvice` (`ApiExceptionHandler`) bắt ngoại lệ chưa lường trước và trả `500 ProblemDetail (code: "INTERNAL_ERROR")` về `Client` (FE giữ nguyên hộp thoại và lý do để thử lại).
29. *(Nhánh Admin → lưu thành công)* `AdminLogRepository` xác nhận lưu thành công `AdminLog`.
30. *(Nhánh Admin → lưu thành công)* `AuditServiceImpl.both(...)` hoàn tất trả về cho `TagServiceImpl`.
31. *(Nhánh `changed == true` → người làm là Mod — `SC-M05-007/M2`, `SC-M05-008/M2`)* Với vai trò Mod, `TagServiceImpl` chỉ gọi `AuditServiceImpl.moderation(modEntry)` để ghi nhật ký kiểm duyệt M08 (không ghi `admin_logs`).
32. *(Nhánh Mod)* `AuditServiceImpl` dựng `ModerationLog` (`isByAi = false`, `createdAt = clock.instant()`) và gọi `ModerationLogRepository.save(...)` trong cùng giao dịch.
33. *(Nhánh Mod)* `ModerationLogRepository` xác nhận lưu `ModerationLog`.
34. *(Nhánh Mod)* `AuditServiceImpl.moderation(...)` hoàn tất trả về cho `TagServiceImpl`.
35. **Đóng gói `TagView` trả ra khỏi tầng service:** `TagServiceImpl` tạo record `TagView(tag.getId(), tag.getName(), tag.getStatus())` — đối tượng DTO tối giản giúp truyền đúng 3 trường đã chốt ra khỏi tầng giao dịch mà không để lộ JPA entity ra controller (tuân thủ `open-in-view = false` ở `ARCH-001` §5.4).
36. **Flush & commit giao dịch nguyên tử:** Khi thoát phương thức `@Transactional`, Hibernate dirty-checking tự động phát sinh `UPDATE tags SET status = ? WHERE id = ?`, commit đồng thời thay đổi của `Tag` và bản ghi audit vào PostgreSQL, rồi trả `TagView` đã commit về cho `ModTagController`.
37. **Chuyển đổi sang DTO HTTP (`TagResponse`):** `ModTagController` gọi `TagResponse.from(view)` tạo payload JSON phản hồi chỉ chứa `{ id, name, status }` (không cần truy vấn lại `postCount` vì lệnh không làm đổi liên kết `post_tags`).
38. **Phản hồi thành công về trình duyệt:** `ModTagController` trả `200 OK` kèm `TagResponse` về `Client` để trang `/mod/tags` cập nhật ngay nhãn trạng thái và nút thao tác trên đúng dòng Tag.

<!-- sequence-steps:authored:end -->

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
| **IMP-06** (`ARCH-001` §6.5 `VALIDATION_FAILED`) | Gửi `GET /mod/tags?page=-1&size=500` | `400 VALIDATION_FAILED` | Không mở giao dịch; trả `ProblemDetail` kèm `errors[]`. |
| **IMP-07** (`ARCH-001` §6.6 `TOKEN_EXPIRED`) | Access token hết hạn 1 giờ nhưng refresh cookie 30 ngày còn hạn | `401 TOKEN_EXPIRED` → refresh → `200 OK` | `apiFetch` tự gọi `refreshOnce()` một lần rồi gửi lại `POST`, hoàn tất bình thường không mất `reason`. |
| **IMP-08** (Đồng thời `FOR UPDATE`) | Hai Mod cùng gửi `POST /mod/tags/101/disable` đồng thời trên `#abc` `ACTIVE` | Cả hai `200 OK` | Khóa hàng nối tuần tự hai giao dịch: giao dịch 1 chuyển `DISABLED` + ghi 1 `ModerationLog`; giao dịch 2 thấy `DISABLED` (`changed = false`), không ghi log thứ hai. |
| **IMP-09** (`ARCH-001` §5.7.3 `MAINTENANCE_MODE`) | `MAINTENANCE_MODE = ON`: Mod vs Admin gọi `POST /mod/tags/101/disable` | Mod: `503 MAINTENANCE`; Admin: `200 OK` | Mod bị chặn chuyển `MaintenancePage`; Admin vẫn thao tác bình thường. |

### Quyết định còn mở và phụ thuộc chờ cập nhật

1. **Chờ áp dụng delta DB-M08 / CD-M08 (`downstream-changes.md` §1.4):** sửa cột `moderation_logs.reason` từ `NOT NULL` sang cho phép `NULL` (và `CD-M08` `ModerationLog.reason` Bắt buộc = Không) trước khi viết migration/entity để hỗ trợ `SC-M05-007/E2` và `SC-M05-008/E3`.
2. **Chờ áp dụng delta DB-M03 / CD-M03 (`downstream-changes.md` §1.1):** thêm `posts.inactive_tag_text` (`text[]`, nullable) ở luồng soạn bài M03 để giữ phần chữ `#abc` nhập trong thời gian Tag vô hiệu hóa (`P531`).
3. **Chờ đồng bộ `DB-CODE-MODULES` (`downstream-changes.md` §1.5):** phản ánh `moderation_logs` và `admin_logs` thuộc module `common` theo `ARCH-001` v0.5 §5.7.7.
4. **Đề xuất bổ sung `ARCH-001` v0.5 §5.1 & §5.10 (không mâu thuẫn SC):** bổ sung điểm đảo chiều `TagPostCountQuery` (interface ở `topic`, triển khai ở `post`) để thỏa `DD-UI-48` (đếm bài không tính nháp) mà vẫn giữ chặt quy tắc ArchUnit tầng 3 không import tầng 4; tinh chỉnh chữ ký `TagService.disable/enable` nhận `CurrentUser actor` thay vì chỉ `long actorId`.
5. **Giả định `NOTE-M05-05` chờ xác nhận khi chốt SC-M05:** hiện thiết kế không ghi log kiểm duyệt/Admin cho yêu cầu lặp không làm thay đổi trạng thái Tag (`FR-M05-09.05`, `FR-M05-10.05`); nếu stakeholder muốn vẫn ghi log yêu cầu lặp, chỉ cần bỏ nhánh lọc `if (changed)` trước `AuditService`.
6. **Chưa có artboard riêng cho 3 trạng thái hộp thoại `Kích hoạt lại`:** hiện tái sử dụng `TagStateDialog` với bản sao chữ đối xứng đề xuất (`enable-dialog`, `enable-busy`, `enable-error`).
