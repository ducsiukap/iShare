<!-- [Vietnamese Doc] Tài liệu báo cáo tổng hợp thiết kế lớp và tuần tự; định danh kỹ thuật giữ tiếng Anh theo quy ước dự án. -->

# 5. Thiết kế theo module

## 5.5. M05 — Vô hiệu hóa và kích hoạt lại Tag

- **Tác nhân:** `ACT-003` (Mod / Admin — quyền điều phối chung) và `ACT-007` (Admin kế thừa `ACT-003`, ghi thêm nhật ký quản trị `AdminLog`). `ACT-001` (Guest) và `ACT-002` (User) bị từ chối ở cả guard giao diện và cổng chặn API.
- **Kích hoạt và phạm vi:** Mod hoặc Admin mở màn hình **Quản lý Tag** (`SCR-M05-04`, `/mod/tags`), tìm Tag cần xử lý rồi thực hiện một trong hai lệnh đối xứng trên cùng luồng: **Vô hiệu hóa** Tag đang `ACTIVE` (`SC-M05-007`, `UC-M05-009`, `FR-M05-09`) hoặc **Kích hoạt lại** Tag đang `DISABLED` (`SC-M05-008`, `UC-M05-010`, `FR-M05-10`), kèm lý do tùy chọn.
- **Kết quả nghiệp vụ:** Trạng thái `Tag.status` chuyển đổi nguyên tử cùng bản ghi nhật ký kiểm duyệt (`ModerationLog`) và nhật ký Admin (`AdminLog` nếu actor là Admin); tên Tag không đổi và Tag không bị xóa (`BR-M05-25`); mọi liên kết bài viết–Tag (`post_tags`) được giữ nguyên (`FR-M05-09.03`, `FR-M05-10.02`); văn bản nhập trùng tên Tag lúc vô hiệu hóa không tự chuyển thành Tag khi kích hoạt lại (`FR-M05-10.03`); điểm Trending giữ theo kỳ tính gần nhất và điều kiện điểm dương (`NOTE-M05-02`).
- **Tài liệu căn cứ và chi tiết:** Yêu cầu đã chốt [FR-M05 v1.7](../../../../../../docs/specs/fr/FR-M05.md), đặc tả use case [US-M05 (Chờ duyệt)](../../../../../../docs/specs/us/US-M05.md), kịch bản [SC-M05 (Đang soạn)](../../../../../../docs/specs/scenarios/M05/SC-M05.md), [Kết quả phân tích và thiết kế tĩnh (`analysis-design.md`)](analysis-design.md) và [Chi tiết triển khai (`detail.md`)](detail.md).

### 5.5.2. Biểu đồ lớp

Các biểu đồ lớp trong mục này chỉ thể hiện **các thành phần cốt lõi của chức năng theo từng tầng** (phù hợp chuẩn trình bày báo cáo). Các lớp hạ tầng dùng chung toàn hệ thống (layout, guard định tuyến, xác thực token, bộ lọc bảo mật, trình xử lý lỗi tập trung, DTO request/response và enum) cùng bảng kiểm kê đầy đủ được đặc tả chi tiết trong [`analysis-design.md`](analysis-design.md#2-kết-quả-thiết-kế-tĩnh) và [`detail.md`](detail.md#yêu-cầu-và-hợp-đồng-thiết-kế).

#### Phía client

Ứng dụng phía Client (React + TypeScript) cho luồng M05 được tổ chức thành **3 tầng**:

- **Tầng giao diện (`View`):**
  - `ModTagsPage` (`/mod/tags`, `SCR-M05-04`): hiển thị thanh tìm kiếm, bảng danh mục Tag, phân trang; quản lý trạng thái hộp thoại (`dialogTarget`) và cập nhật cục bộ đúng dòng trong bảng sau khi nhận `TagView` (giữ nguyên `postCount`).
  - `TagStateDialog`: hộp thoại xác nhận dùng chung cho cả hai lệnh **Vô hiệu hóa** và **Kích hoạt lại**, quản lý ô nhập `reason` tùy chọn và trạng thái khóa nút khi `pending = true`.
- **Tầng gọi API (`API`):**
  - `TopicApi`: cung cấp các hàm nghiệp vụ `getModTags(query, page, size)`, `disableTag(tagId, reason?)` và `enableTag(tagId, reason?)`.
  - `SharedApi`: lớp gửi HTTP dùng chung (`apiFetch`) chịu trách nhiệm gọi backend, gắn xác thực và giải mã JSON.
- **Tầng thực thể / dữ liệu (`Entities`):**
  - `ModTagItem`: mô hình một dòng Tag trên bảng quản trị (`id`, `name`, `status`, `postCount`).
  - `TagView`: mô hình kết quả trả về sau khi đổi trạng thái Tag (`id`, `name`, `status`).

```mermaid
classDiagram
    direction TB

    namespace View {
        class ModTagsPage {
            +queryInput: string
            +tags: ModTagItem[]
            +page: number
            +size: number
            -dialogTarget: ModTagItem | null
            +handleSearchChange(value: string) void
            +handleOpenDialog(tag: ModTagItem, action: string) void
            +handleConfirmStateChange(tagId: number, action: string, reason: string) void
        }

        class TagStateDialog {
            +tag: ModTagItem
            +action: string
            +pending: boolean
            -reason: string
            +handleSubmit() void
            +handleCancel() void
        }
    }

    namespace API {
        class TopicApi {
            +getModTags(query: string, page: number, size: number) Promise~PagedResult~ModTagItem~~
            +disableTag(tagId: number, reason?: string) Promise~TagView~
            +enableTag(tagId: number, reason?: string) Promise~TagView~
        }

        class SharedApi {
            +API_BASE: string
            +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        }
    }

    namespace Entities {
        class ModTagItem {
            +id: number
            +name: string
            +status: TagStatus
            +postCount: number
        }

        class TagView {
            +id: number
            +name: string
            +status: TagStatus
        }
    }

    ModTagsPage *-- TagStateDialog : mở khi chọn thao tác
    ModTagsPage ..> TopicApi : đọc danh mục và gửi lệnh
    ModTagsPage o-- ModTagItem : hiển thị bảng Tag
    TagStateDialog ..> ModTagItem : hiển thị Tag đang chọn
    TopicApi ..> SharedApi : gửi request qua apiFetch
    TopicApi ..> ModTagItem : trả danh sách dòng Tag
    TopicApi ..> TagView : trả kết quả đổi trạng thái
```

[![Biểu đồ lớp phía client — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-report-client-classes.svg)](diagrams/M05-tag-report-client-classes.svg)

#### Phía server

Phía Server (Spring Boot + JPA theo `ARCH-001` v0.5) được tổ chức thành **4 tầng**:

- **Tầng giao tiếp API (`Controller`):**
  - `ModTagController` (`/api/v1/mod/tags`): tiếp nhận 3 endpoint `listTags(query, page, size)`, `disable(tagId, request)` và `enable(tagId, request)` (sau khi request đã qua bộ lọc bảo mật chung xác thực phiên và vai trò DB).
- **Tầng xử lý nghiệp vụ (`Service`):**
  - `TagService` / `TagServiceImpl`: điều phối đọc danh mục (`listForMod`) và lệnh đổi trạng thái có giao dịch (`disable`, `enable`) — khóa bi quan bản ghi `Tag`, gọi hàm miền `Tag.changeStatus` và ghi nhật ký khi trạng thái thực sự đổi.
  - `TagPostCountQuery` / `TagPostCountQueryImpl`: cổng truy vấn đảo chiều (interface đặt ở `topic`, triển khai ở `post`) để đếm số bài ngoài bản nháp theo lô (`DD-UI-48`) mà không vi phạm ranh giới phụ thuộc tầng `topic` → `post`.
  - `AuditService` / `AuditServiceImpl`: ghi nhật ký bất biến `ModerationLog` (`moderation`) cho Mod hoặc ghi đồng thời `ModerationLog` và `AdminLog` (`both`) cho Admin trong cùng giao dịch.
- **Tầng truy xuất dữ liệu (`Repository`):**
  - `TagRepository`: tìm danh mục phân trang (`searchForMod`) và khóa hàng bi quan (`findByIdForUpdate`).
  - `ModerationLogRepository` và `AdminLogRepository`: lưu bản ghi nhật ký kiểm duyệt và nhật ký quản trị.
- **Tầng thực thể (`Entities`):**
  - `Tag` (sở hữu bất biến chuyển trạng thái `changeStatus`), `PostTag` (liên kết bài viết–Tag được giữ nguyên), `ModerationLog` và `AdminLog`.

```mermaid
classDiagram
    direction TB

    namespace Controller {
        class ModTagController {
            -tagService: TagService
            +listTags(query: String, page: int, size: int) PageResponse~ModTagItemResponse~
            +disable(tagId: long, request: TagStatusRequest) TagResponse
            +enable(tagId: long, request: TagStatusRequest) TagResponse
        }
    }

    namespace Service {
        class TagService {
            <<interface>>
            +listForMod(query: String, pageable: Pageable) Page~ModTagItemView~
            +disable(actor: CurrentUser, tagId: long, reason: String) TagView
            +enable(actor: CurrentUser, tagId: long, reason: String) TagView
        }

        class TagServiceImpl {
            -tagRepository: TagRepository
            -tagPostCountQuery: TagPostCountQuery
            -auditService: AuditService
            +listForMod(query: String, pageable: Pageable) Page~ModTagItemView~
            +disable(actor: CurrentUser, tagId: long, reason: String) TagView
            +enable(actor: CurrentUser, tagId: long, reason: String) TagView
        }

        class TagPostCountQuery {
            <<interface>>
            +countNonDraftPostsByTagIds(tagIds: Collection~Long~) Map~Long, Long~
        }

        class TagPostCountQueryImpl {
            +countNonDraftPostsByTagIds(tagIds: Collection~Long~) Map~Long, Long~
        }

        class AuditService {
            <<interface>>
            +moderation(entry: ModerationEntry) void
            +both(modEntry: ModerationEntry, adminEntry: AdminEntry) void
        }

        class AuditServiceImpl {
            -moderationLogRepository: ModerationLogRepository
            -adminLogRepository: AdminLogRepository
            +moderation(entry: ModerationEntry) void
            +both(modEntry: ModerationEntry, adminEntry: AdminEntry) void
        }
    }

    namespace Repository {
        class TagRepository {
            <<interface>>
            +searchForMod(normalizedQuery: String, pageable: Pageable) Page~Tag~
            +findByIdForUpdate(tagId: Long) Optional~Tag~
        }

        class ModerationLogRepository {
            <<interface>>
            +save(log: ModerationLog) ModerationLog
        }

        class AdminLogRepository {
            <<interface>>
            +save(log: AdminLog) AdminLog
        }
    }

    namespace Entities {
        class Tag {
            -id: Long
            -name: String
            -status: TagStatus
            -createdAt: Instant
            +changeStatus(targetStatus: TagStatus) boolean
        }

        class PostTag {
            -id: Long
            -postId: Long
            -tag: Tag
        }

        class ModerationLog {
            -id: Long
            -actorId: Long
            -tagId: Long
            -actionType: ModerationActionType
            -reason: String
            -isByAi: boolean
            -createdAt: Instant
        }

        class AdminLog {
            -id: Long
            -actorId: Long
            -tagId: Long
            -actionType: AdminActionType
            -reason: String
            -isBySystem: boolean
            -createdAt: Instant
        }
    }

    ModTagController --> TagService : gọi nghiệp vụ
    TagService <|.. TagServiceImpl
    TagPostCountQuery <|.. TagPostCountQueryImpl
    AuditService <|.. AuditServiceImpl
    TagServiceImpl --> TagRepository : truy vấn và khóa Tag
    TagServiceImpl --> TagPostCountQuery : đếm bài ngoài nháp
    TagServiceImpl --> AuditService : ghi nhật ký
    TagServiceImpl ..> Tag : changeStatus
    AuditServiceImpl --> ModerationLogRepository : lưu log kiểm duyệt
    AuditServiceImpl --> AdminLogRepository : lưu log quản trị
    TagRepository ..> Tag : quản lý
    TagPostCountQueryImpl ..> PostTag : đếm liên kết bài viết
    ModerationLogRepository ..> ModerationLog : lưu trữ
    AdminLogRepository ..> AdminLog : lưu trữ
    Tag "1" o-- "0..*" PostTag : R-M05-03
    Tag "0..1" o-- "0..*" ModerationLog : tagId
    Tag "0..1" o-- "0..*" AdminLog : tagId
```

[![Biểu đồ lớp phía server — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-report-server-classes.svg)](diagrams/M05-tag-report-server-classes.svg)

#### Bất biến, đề xuất thiết kế và phụ thuộc chờ cập nhật

- **Bất biến miền:** `Tag` không hỗ trợ đổi tên, gộp hay xóa (`BR-M05-25`); `changeStatus` chỉ đổi `status` giữa `ACTIVE` và `DISABLED` và giữ nguyên `post_tags`. Lệnh lặp cùng trạng thái (`FR-M05-09.05`, `FR-M05-10.05`) trả `200 OK` giữ nguyên trạng thái và không ghi log trùng lặp (giả định theo `NOTE-M05-05`).
- **Đề xuất thiết kế đã ghi nhận:** bổ sung điểm đảo chiều `TagPostCountQuery` (`topic` / `post`) cho `DD-UI-48`; truyền `CurrentUser actor` vào `TagService.disable/enable` để dùng vai trò DB đã kiểm từ gate; tái sử dụng `TagStateDialog` với 3 trạng thái suy ra (`enable-dialog`, `enable-busy`, `enable-error`) cho lệnh đối xứng `Kích hoạt lại`.
- **Phụ thuộc DB/CD còn chờ áp dụng:** `DB-M08` / `CD-M08` cần cập nhật cột `moderation_logs.reason` sang cho phép `NULL` (`downstream-changes.md` §1.4), `DB-M03` bổ sung `posts.inactive_tag_text` (§1.1), và `DB-CODE-MODULES` cần đồng bộ bảng nhật ký thuộc `common` (§1.5).

### 5.5.3. Biểu đồ tuần tự

Các biểu đồ tuần tự trong mục này trình bày **luồng chuẩn (happy path)** trong điều kiện thuận lợi từ đầu đến cuối với đúng các lớp cốt lõi ở mục `5.5.2` (không vẽ bộ lọc bảo mật dùng chung hay các nhánh lỗi/ngoại lệ). Toàn bộ cổng bảo mật `RequestGateFilter` / `AccountGate`, các nhánh ngoại lệ (`400`/`401`/`403`/`404`/`500`, làm mới token hết hạn, gọi lặp idempotent, rollback khi lỗi lưu nhật ký và giữ nguyên lý do khi rớt mạng) cùng ma trận kiểm chứng `SC-M05-007` và `SC-M05-008` được đặc tả chi tiết trong [`detail.md`](detail.md#biểu-đồ-tuần-tự).

#### Phía client

Trình bày luồng chuẩn trên màn hình `SCR-M05-04`: mở trang `/mod/tags`, tải danh mục Tag quản trị, mở hộp thoại `TagStateDialog`, nhập lý do (tùy chọn), gửi lệnh **Vô hiệu hóa** hoặc **Kích hoạt lại** và cập nhật cục bộ dòng Tag trên giao diện.

```mermaid
sequenceDiagram
    autonumber
    actor M as Mod/Admin
    participant P as ModTagsPage
    participant D as TagStateDialog
    participant A as TopicApi
    participant H as SharedApi
    participant S as Server

    M->>P: Mở màn hình /mod/tags (hoặc nhập từ khóa Tìm Tag)
    P->>A: getModTags(query, page, size)
    A->>H: apiFetch('/mod/tags', GET, query, page, size)
    H->>S: GET /api/v1/mod/tags?query=&page=&size=
    S-->>H: 200 OK PageResponse(ModTagItemResponse)
    H-->>A: PagedResult(ModTagItem)
    A-->>P: data(items, totalPages)
    Note over P: Render bảng danh mục (#name, postCount, trạng thái, nút hành động)

    M->>P: Bấm nút Vô hiệu hóa (dòng ACTIVE) hoặc Kích hoạt lại (dòng DISABLED)
    P->>P: handleOpenDialog(row, action) -> lưu dialogTarget
    P->>D: Mở TagStateDialog(tag, action, pending=false)
    M->>D: Nhập Lý do (tùy chọn) và bấm nút xác nhận
    D->>P: onConfirm(tag.id, action, reason)
    P->>P: Bật pending=true, khóa nút Hủy/Đóng và ô Lý do
    P->>A: disableTag(tagId, reason?) hoặc enableTag(tagId, reason?)
    A->>H: apiFetch('/mod/tags/' + tagId + '/disable|enable', POST, { reason })
    H->>S: POST /api/v1/mod/tags/{tagId}/disable|enable
    S-->>H: 200 OK TagResponse(id, name, status)
    H-->>A: TagView(id, name, status)
    A-->>P: onSuccess(TagView)
    P->>P: Cập nhật đúng dòng trong cache (giữ postCount), đóng dialog và hiện Toast
```

[![Biểu đồ tuần tự phía client (luồng chuẩn) — M05 vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-report-client-sequence.svg)](diagrams/M05-tag-report-client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở màn hình quản lý Tag hoặc lọc danh mục:** Mod hoặc Admin truy cập `/mod/tags` (đã đăng nhập với quyền Mod/Admin), hoặc nhập từ khóa vào ô **Tìm Tag** (sau debounce 300 ms, đưa về `page = 0`) để tìm Tag cần xử lý.
2. **Yêu cầu tải danh mục Tag:** `ModTagsPage` gọi `TopicApi.getModTags(query, page, size)` (qua React Query) để lấy danh sách Tag quản trị gồm cả Tag `ACTIVE` và `DISABLED`.
3. **Ủy thác lớp gửi HTTP dùng chung:** `TopicApi` chuyển yêu cầu `GET /mod/tags` kèm tham số tìm kiếm và phân trang xuống `SharedApi.apiFetch`.
4. **Gửi request đọc danh mục sang máy chủ:** `SharedApi` gắn header xác thực hiện hành và gửi `GET /api/v1/mod/tags?query=&page=&size=` tới `Server`.
5. **Nhận phản hồi danh mục từ máy chủ:** `Server` trả `200 OK` kèm JSON `PageResponse(ModTagItemResponse)` gồm danh sách Tag (`id`, `name`, `status`, `postCount`) và thông tin phân trang.
6. **Giải mã danh sách `ModTagItem`:** `SharedApi` chuyển JSON phản hồi thành `PagedResult(ModTagItem)` trả về cho `TopicApi`.
7. **Hiển thị bảng danh mục Tag:** `TopicApi` lưu cache và trả dữ liệu cho `ModTagsPage` để render bảng gồm tên `#name`, `postCount` (số bài ngoài bản nháp), nhãn trạng thái (`Hoạt động` / `Vô hiệu hóa`) và nút hành động tương ứng.
8. **Chọn lệnh trên một dòng Tag:** Mod/Admin bấm nút **Vô hiệu hóa** (trên dòng đang `ACTIVE`) hoặc **Kích hoạt lại** (trên dòng đang `DISABLED`).
9. **Lưu ngữ cảnh dòng được chọn:** `ModTagsPage` gọi `handleOpenDialog(row, action)` lưu `dialogTarget` (chụp lại `id`, `name`, `postCount` của dòng vừa bấm mà chưa gọi API).
10. **Mở hộp thoại xác nhận:** `ModTagsPage` mở `TagStateDialog` với `tag`, `action` và `pending = false`, hiển thị tên `#name`, số bài liên kết, mô tả tác động và ô nhập **Lý do** rỗng.
11. **Nhập lý do và xác nhận:** Mod/Admin nhập lý do (tùy chọn — có thể để trống) rồi bấm nút xác nhận chính (**Vô hiệu hóa** hoặc **Kích hoạt lại**).
12. **Chuyển dữ liệu xác nhận về trang:** `TagStateDialog` gọi `onConfirm(tag.id, action, reason)` đưa mã Tag, hướng lệnh và nội dung lý do lên `ModTagsPage`.
13. **Khóa thao tác trong lúc chờ xử lý:** `ModTagsPage` bật `pending = true` để khóa nút **Hủy**, **Đóng**, ô **Lý do** và đặt trạng thái đang gửi trên nút chính nhằm ngăn bấm lặp.
14. **Gọi hàm nghiệp vụ đổi trạng thái:** `ModTagsPage` gọi `TopicApi.disableTag(tagId, reason?)` hoặc `TopicApi.enableTag(tagId, reason?)` (chuẩn hóa chuỗi lý do toàn khoảng trắng thành `null`).
15. **Chuẩn bị lệnh `POST`:** `TopicApi` gọi `SharedApi.apiFetch` với đường dẫn `/mod/tags/{tagId}/disable` hoặc `/enable`, phương thức `POST` và JSON body `{ reason }`.
16. **Gửi lệnh đổi trạng thái sang máy chủ:** `SharedApi` gửi yêu cầu `POST /api/v1/mod/tags/{tagId}/disable|enable` kèm token xác thực tới `Server`.
17. **Nhận kết quả cập nhật từ máy chủ:** `Server` hoàn tất đổi trạng thái cùng ghi nhật ký và trả `200 OK` kèm JSON `TagResponse(id, name, status)`.
18. **Giải mã đối tượng `TagView`:** `SharedApi` chuyển JSON thành `TagView(id, name, status)` trả về cho `TopicApi`.
19. **Báo hoàn tất về trang:** `TopicApi` gọi callback `onSuccess(TagView)` của `ModTagsPage`.
20. **Cập nhật cục bộ dòng Tag và đóng hộp thoại:** `ModTagsPage` cập nhật đúng dòng có cùng `id` trong cache sang trạng thái mới **nhưng giữ nguyên `postCount`** (do liên kết `post_tags` không đổi), đóng `TagStateDialog` (`pending = false`) và hiện thông báo thành công; dòng Tag lập tức đổi nhãn trạng thái và nút hành động tương ứng.

<!-- sequence-steps:authored:end -->

#### Phía server

##### 1. Đọc danh mục quản lý Tag (`GET /api/v1/mod/tags`)

Trình bày luồng chuẩn đọc danh sách Tag quản trị (giả định request đã vượt qua bộ lọc bảo mật chung với vai trò `MODERATOR` hoặc `ADMIN`): kiểm tra phân trang, truy vấn danh sách `Tag`, đếm số bài ngoài bản nháp theo lô qua `TagPostCountQueryImpl` (`DD-UI-48`), đóng gói `ModTagItemView` và trả `PageResponse`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModTagController
    participant S as TagServiceImpl
    participant TR as TagRepository
    participant PC as TagPostCountQueryImpl

    HTTP->>C: GET /api/v1/mod/tags?query=&page=&size=
    C->>C: Xác thực page>=0, 1<=size<=100 và tạo PageRequest
    C->>S: listForMod(query, pageable)
    Note over S: Mở @Transactional(readOnly = true)
    S->>S: normalizeQuery(query)
    S->>TR: searchForMod(normalizedQuery, pageable)
    TR-->>S: Page(Tag) managed (ORM hydrate id, name, status, createdAt)
    S->>PC: countNonDraftPostsByTagIds(tagIds)
    Note over PC: JPQL PostTag join Post where publishState != DRAFT (DD-UI-48)
    PC-->>S: Map(tagId -> postCount)
    S->>S: Đóng gói từng Tag thành ModTagItemView(id, name, status, postCount)
    S-->>C: Page(ModTagItemView)
    C->>C: PageResponse.from(viewPage.map(ModTagItemResponse.from))
    C-->>HTTP: 200 OK PageResponse(ModTagItemResponse)
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — đọc danh mục quản lý Tag](diagrams/M05-tag-report-server-list-sequence.svg)](diagrams/M05-tag-report-server-list-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc danh mục:** `Client` gửi `GET /api/v1/mod/tags?query=&page=&size=` tới `ModTagController` (đã qua bộ lọc bảo mật chung xác nhận phiên và vai trò DB `MODERATOR`/`ADMIN`).
2. **Kiểm tra phân trang và dựng `PageRequest`:** `ModTagController` xác thực `page >= 0`, `1 <= size <= 100` và tạo `PageRequest.of(page, size, Sort.by("name").ascending())` để sắp xếp danh mục theo tên Tag.
3. **Gọi tầng dịch vụ nghiệp vụ:** `ModTagController` gọi `TagServiceImpl.listForMod(query, pageable)`; proxy Spring mở giao dịch chỉ đọc `@Transactional(readOnly = true)`.
4. **Chuẩn hóa từ khóa tìm kiếm:** `TagServiceImpl.normalizeQuery(query)` cắt khoảng trắng thừa, bỏ dấu `#` ở đầu nếu người dùng gõ và chuyển về chữ thường giữ dấu tiếng Việt để khớp định dạng lưu trong `tags.name`.
5. **Truy vấn phân trang bảng `tags`:** `TagServiceImpl` gọi `TagRepository.searchForMod(normalizedQuery, pageable)` để lấy cả Tag `ACTIVE` lẫn `DISABLED` khớp từ khóa.
6. **Nhận trang thực thể `Tag`:** `TagRepository` trả về `Page<Tag>` đã được Hibernate ORM hydrate sẵn `id`, `name`, `status`, `createdAt` cùng tổng số bản ghi/trang.
7. **Đếm số bài ngoài bản nháp theo lô:** `TagServiceImpl` gom danh sách `tagIds` của trang hiện tại và gọi một lần `TagPostCountQueryImpl.countNonDraftPostsByTagIds(tagIds)` (cổng đảo chiều ở tầng `post` giúp tầng `topic` không phụ thuộc ngược, đồng thời tránh truy vấn N+1).
8. **Nhận bản đồ số lượng bài viết:** `TagPostCountQueryImpl` chạy JPQL `count(distinct pt.postId)` trên `PostTag` ghép `Post` với điều kiện `publishState != DRAFT` (`DD-UI-48`, giữ đếm cả Tag đang `DISABLED`) và trả `Map<Long, Long>` (`tagId → postCount`).
9. **Đóng gói `ModTagItemView` ở tầng service:** `TagServiceImpl` ghép từng `Tag` với `postCount` tương ứng (mặc định `0L` nếu chưa có bài) thành record bất biến `ModTagItemView(id, name, status, postCount)` để tách rời JPA entity trước khi đóng giao dịch.
10. **Trả trang dữ liệu về controller:** Giao dịch chỉ đọc kết thúc; `TagServiceImpl` trả `Page<ModTagItemView>` cho `ModTagController`.
11. **Ánh xạ sang DTO phản hồi HTTP (`PageResponse`):** `ModTagController` chuyển từng `ModTagItemView` sang `ModTagItemResponse` và bọc bằng `PageResponse.from(...)` (`items`, `page`, `size`, `totalItems`, `totalPages`).
12. **Phản hồi thành công:** `ModTagController` trả `200 OK` kèm JSON `PageResponse<ModTagItemResponse>` về cho `Client` hiển thị bảng quản lý Tag.

<!-- sequence-steps:authored:end -->

##### 2. Lệnh Vô hiệu hóa và Kích hoạt lại Tag (`POST /api/v1/mod/tags/{tagId}/disable|enable`)

Trình bày luồng chuẩn thực thi lệnh đổi trạng thái Tag (sau khi request đã qua bộ lọc bảo mật chung): khóa bi quan bản ghi `Tag`, gọi hàm miền `Tag.changeStatus(targetStatus)`, ghi nhật ký kiểm duyệt (và nhật ký quản trị nếu actor là Admin) trong cùng giao dịch, đóng gói `TagView`, flush + commit nguyên tử và trả `200 TagResponse`.

```mermaid
sequenceDiagram
    autonumber
    participant HTTP as Client
    participant C as ModTagController
    participant S as TagServiceImpl
    participant TR as TagRepository
    participant T as Tag
    participant AS as AuditServiceImpl

    HTTP->>C: POST /api/v1/mod/tags/{tagId}/disable hoặc /enable
    C->>C: Lấy actor từ phiên và đọc request.reason (tùy chọn)
    C->>S: disable(actor, tagId, reason) hoặc enable(actor, tagId, reason)
    Note over S: Mở @Transactional và xác định targetStatus (DISABLED hoặc ACTIVE)
    S->>S: normalizeReason(reason) -> trimmed hoặc null
    S->>TR: findByIdForUpdate(tagId)
    Note over TR: SELECT ... FROM tags WHERE id = ? FOR UPDATE (ORM hydrate Tag)
    TR-->>S: Tag (entity managed)
    S->>T: changeStatus(targetStatus)
    T-->>S: changed = true (this.status = targetStatus)
    S->>S: Tạo ModerationEntry (và AdminEntry nếu actor là Admin)
    S->>AS: moderation(modEntry) hoặc both(modEntry, adminEntry)
    Note over AS: Lưu ModerationLog (và AdminLog nếu Admin) trong cùng giao dịch
    AS-->>S: void
    S->>S: new TagView(tag.id, tag.name, tag.status)
    Note over S,T: Hibernate dirty-checking flush UPDATE tags SET status=? và commit giao dịch
    S-->>C: TagView
    C->>C: TagResponse.from(view)
    C-->>HTTP: 200 OK TagResponse(id, name, status)
```

[![Biểu đồ tuần tự phía server (luồng chuẩn) — lệnh vô hiệu hóa và kích hoạt lại Tag](diagrams/M05-tag-report-server-command-sequence.svg)](diagrams/M05-tag-report-server-command-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận lệnh đổi trạng thái Tag:** `Client` gửi `POST /api/v1/mod/tags/{tagId}/disable` (vô hiệu hóa) hoặc `/enable` (kích hoạt lại) kèm body tùy chọn `{ "reason": "..." }` tới `ModTagController` (đã qua bộ lọc bảo mật chung xác nhận phiên và vai trò DB `MODERATOR`/`ADMIN`).
2. **Trích xuất người thao tác và lý do:** `ModTagController` lấy thông tin `actor` (`id`, `isAdmin()`) từ ngữ cảnh phiên hiện tại và đọc trường `reason` tùy chọn từ request body (có thể `null`).
3. **Bắt đầu giao dịch nghiệp vụ tại `TagServiceImpl`:** Controller gọi `disable(actor, tagId, reason)` hoặc `enable(actor, tagId, reason)`. Proxy Spring `@Transactional` mở một giao dịch PostgreSQL duy nhất và xác định trạng thái đích `targetStatus` (`TagStatus.DISABLED` hoặc `TagStatus.ACTIVE`).
4. **Chuẩn hóa lý do đầu vào:** `TagServiceImpl.normalizeReason(reason)` cắt khoảng trắng đầu/cuối; nếu chuỗi rỗng hoặc toàn khoảng trắng thì chuyển về `null` để lưu đồng nhất cho trường hợp bỏ trống lý do.
5. **Khóa bi quan bản ghi `Tag` cần sửa:** `TagServiceImpl` gọi `TagRepository.findByIdForUpdate(tagId)` phát sinh `SELECT ... FROM tags WHERE id = ? FOR UPDATE` nhằm khóa dòng Tag trong suốt giao dịch, tuần tự hóa các lệnh gửi đồng thời và ngăn ghi trùng nhật ký.
6. **Nhận thực thể `Tag` được JPA quản lý:** `TagRepository` trả về entity `Tag` (Hibernate ORM tự hydrate `id`, `name`, `status`, `createdAt`) ở trạng thái managed trong persistence context hiện tại.
7. **Thực thi hàm miền đổi trạng thái:** `TagServiceImpl` gọi `tag.changeStatus(targetStatus)` để chính thực thể `Tag` chuyển `status` giữa `ACTIVE` và `DISABLED`, giữ nguyên `name`, `createdAt` và không thay đổi các liên kết `post_tags`.
8. **Xác nhận trạng thái đã thay đổi:** `Tag` gán `this.status = targetStatus` trên bộ nhớ managed và trả `changed = true` về cho `TagServiceImpl`.
9. **Chuẩn bị gói dữ liệu nhật ký:** `TagServiceImpl` tạo gói dữ liệu bất biến `ModerationEntry` (mang `actor.id`, mã thao tác `DISABLE_TAG` hoặc `ENABLE_TAG`, `normalizedReason`, `tag.id`); nếu `actor.isAdmin()` thì tạo thêm `AdminEntry` cùng ngữ cảnh để ghi nhật ký quản trị độc lập (`FR-M10-14`).
10. **Ghi nhật ký trong cùng giao dịch:** `TagServiceImpl` gọi `AuditServiceImpl.moderation(modEntry)` (cho Mod) hoặc `AuditServiceImpl.both(modEntry, adminEntry)` (cho Admin). `AuditServiceImpl` đóng dấu thời gian UTC và lưu `ModerationLog` (cùng `AdminLog` nếu là Admin) trong **cùng giao dịch `@Transactional`** để bảo đảm nguyên tử với cập nhật Tag.
11. **Hoàn tất ghi nhật ký:** `AuditServiceImpl` xác nhận đã lưu bản ghi nhật ký và trả `void` về cho `TagServiceImpl`.
12. **Đóng gói đối tượng `TagView`:** `TagServiceImpl` khởi tạo record tối giản `TagView(tag.id, tag.name, tag.status)` để truyền đúng 3 trường đã chốt ra khỏi tầng service mà không để lộ JPA entity ra controller (phù hợp `open-in-view = false` ở `ARCH-001` §5.4).
13. **Flush & commit giao dịch nguyên tử:** Khi thoát phương thức `@Transactional`, Hibernate dirty-checking tự chạy `UPDATE tags SET status = ? WHERE id = ?`, commit đồng thời thay đổi trạng thái của `Tag` cùng các bản ghi nhật ký vào PostgreSQL, rồi trả `TagView` đã chốt về `ModTagController`.
14. **Ánh xạ sang DTO HTTP (`TagResponse`):** `ModTagController` gọi `TagResponse.from(view)` tạo payload JSON `{ id, name, status }` (không cần truy vấn lại `postCount` vì lệnh không thêm/xóa liên kết `post_tags`).
15. **Phản hồi thành công về trình duyệt:** `ModTagController` trả `200 OK` kèm `TagResponse` về cho `Client` để trang `/mod/tags` cập nhật ngay trạng thái và nút hành động của dòng Tag.

<!-- sequence-steps:authored:end -->
