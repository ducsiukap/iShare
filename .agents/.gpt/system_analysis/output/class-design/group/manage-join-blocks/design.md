# Chặn, xem và bỏ chặn yêu cầu gia nhập — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC011/012/013: chặn requester, đọc danh sách, bỏ chặn được gộp thành hành trình quản lý cùng association; mỗi command và read có kết quả riêng. Không Group ban/User ban hoặc kick.

FR-M11 v1.3 **Đã chốt**; US-M11/SC-M11 **Chờ duyệt**, không tự coi được duyệt khi dùng làm đầu vào. ARCH v0.11 và ADR001/003 quyết định ownership/code hiện hành. Mẫu đại diện được dùng cho độ chi tiết, không copy các contract kỹ thuật cũ. Các endpoint/method/DTO và lựa chọn kỹ thuật dưới đây là đề xuất triển khai trừ phần có evidence source.

- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md)
- [US-M11.md](../../../../../../../docs/specs/us/US-M11.md)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [routes.tsx](../../../../../../../source/frontend/src/features/group/routes.tsx)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java)
- [Group.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/Group.java)
- [GroupJoinBlock.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java)
- [GroupJoinRequest.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java)
- [GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_group-post/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

## 2. Suy dẫn từ kịch bản đến control và operation

| SC / boundary / control | in / out / sub | Operation, typed input/result và owner |
|---|---|---|
| Requester card Chặn | sub | JoinBlockService.setBlocked(...,true) |
| Block list UserRow | out | JoinBlockService.list |
| Bỏ chặn row | sub | setBlocked(...,false), no request/member restore |

### SC-M11-011 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-010 | Bình chọn chặn Phúc gửi yêu cầu tới N12. | Bình Group Mod N12; U-P; R11 Chờ duyệt | M2 | FR-M11-07.01 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm, không Khóa; ghi U-P vào danh sách chặn N12, R11 Chờ duyệt→Đã từ chối. Không gửi thông báo từ chối yêu cầu. Chặn mọi cách gia nhập N12: vào ngay/gửi yêu cầu/lời mời; nhóm khác không bị tác động, không cooldown. Trả kết quả đã chặn. | N12.blocked có U-P; R11 Đã từ chối; Phúc không Member | END:SUCCESS | FR-M11-07.01, FR-M11-07.03, FR-M11-04.06, FR-M11-06.09, BR-M11-06, BR-M11-10, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

### SC-M11-012 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-010 | Bình mở danh sách chặn N12. | Bình Group Mod; N12.blocked={U-P,U-X} | M2 | FR-M11-07.04 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm, trả những người đang bị nhóm chặn. Chỉ xem không bỏ chặn hoặc đổi yêu cầu/thành viên. | U-P/Phúc và U-X/Xuân đang bị chặn N12; dữ liệu trước=sau | END:SUCCESS | FR-M11-07.02, FR-M11-07.04, BR-M11-06, BR-M11-10, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

### SC-M11-013 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-010 | Bình mở danh sách chặn N12 để chọn người bỏ chặn. | Group Mod Bình; N12 Bình thường; blocked U-P | M2 | FR-M11-07.04, FR-M11-07.05 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod; trả danh sách chặn hiện tại đúng N12 để chọn. | U-P Phúc, U-X Xuân; R11 vẫn Đã từ chối | M3 | FR-M11-07.02, FR-M11-07.04, BR-M11-10, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| M3 | ACT-010 | Bình chọn bỏ chặn Phúc. | N12/U-P; thao tác=Bỏ chặn | M4 | FR-M11-07.05 |
| M4 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại vai trò và nhóm không Khóa; bỏ chặn U-P, cho Phúc gia nhập lại theo cổng hiện hành SC007 ngay. Không khôi phục yêu cầu Đã từ chối hoặc tự thành Member; trả đã bỏ chặn. | blocked N12 không còn U-P; R11 vẫn Đã từ chối; Phúc vẫn người ngoài, có thể gửi R12 mới | END:SUCCESS | FR-M11-07.05, BR-M11-10, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id}/blocked`**. SCR-M11-11 là danh sách đọc; nút Chặn xuất phát từ requester card SCR-M11-06 hoặc người gửi cũ, không tạo ô ban tài khoản toàn hệ thống. Khi nhóm LOCKED, Owner/Group Mod vẫn đọc được danh sách nhưng cả Chặn/Bỏ chặn bị vô hiệu; server vẫn kiểm lại nếu gọi trực tiếp. Empty là200[], không tự bỏ chặn. Sau success cập nhật row và số lượng; không chuyển người được bỏ chặn thành Member hoặc khôi phục request cũ. Không yêu cầu reason/password mới.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupBlocksPage {
        +blockedUsers UserRowList
        +blockRequesterButton Button
        +unblockButtons ButtonList
        +emptyState EmptyState
        -selectedUserId number nullable
        -rowPending IdSet
        -nextCursor string nullable
        -initialModel JoinBlockPage nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view JoinBlockView nullable
        +load() Promise~void~
        +blockRequester(input) Promise~void~
        +unblockRequester(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +listJoinBlocks(params) Promise~JoinBlockPage~
        +blockRequester(input) Promise~JoinBlockView~
        +unblockRequester(input) Promise~JoinBlockView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class JoinBlockView {
        +groupId number
        +userId number
        +blocked boolean
      }
    }
    GroupBlocksPage --> GroupApi
    GroupApi --> SharedApi
    GroupBlocksPage --> JoinBlockView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-11--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-11--default--desktop--dark.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-11--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-11--default--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-11--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-11--empty--desktop.dc.html): 10 button, 1 input/select/textarea.
- [SCR-M11-11--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-11--locked--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-06--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-06--default--desktop--dark.dc.html): 16 button, 1 input/select/textarea.
- [SCR-M11-06--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-06--default--desktop.dc.html): 16 button, 1 input/select/textarea.
- [SCR-M11-06--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-06--empty--desktop.dc.html): 10 button, 1 input/select/textarea.
- [SCR-M11-06--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-06--locked--desktop.dc.html): 16 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

JoinBlockService quản lý đúng bốn bảng thuộc Group. Read policy và write policy tách: LOCKED không chặn đọc có thẩm quyền nhưng chặn mutation. Block và PENDING→REJECTED cùng transaction; không Notification hoặc Membership side effect. Trạng thái đích true/false được đề xuất để gửi lặp không đảo block; mọi lần vẫn recheck authority.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupJoinController {
        +blocks(actor,gid,cursor) ApiResponse~JoinBlockPage~
        +block(actor,gid,uid) ApiResponse~JoinBlockView~
        +unblock(actor,gid,uid) ApiResponse~JoinBlockView~
      }
    }
    namespace Service {
      class JoinBlockService {
        <<interface>>
        +list(actor,gid,cursor) JoinBlockPage
        +setBlocked(actor,gid,uid,blocked) JoinBlockView
      }
      class JoinBlockServiceImpl {
        +list(actor,gid,cursor) JoinBlockPage
        +setBlocked(actor,gid,uid,blocked) JoinBlockView
      }
    }
    namespace Policy {
      class UserActionService {
        +lockActorAndTarget(actor,uid) UserReferenceMap
      }
      class GroupPermissions {
        +requireBlocksRead(actor,gid) GroupReadGrant
        +requireBlocksWrite(actor,group,role,target) void
      }
      class UserPresentationService {
        +blockedUsers(userIds,actor) UserPresentationMap
      }
      class JoinBlockMapper {
        +page(rows,users) JoinBlockPage
        +state(gid,uid,blocked) JoinBlockView
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(gid) Optional~Group~
      }
      class GroupMemberRepository {
        +findRole(gid,uid) Optional~GroupRole~
      }
      class GroupJoinBlockRepository {
        +page(gid,cursor,limitPlusOne) BlockRowList
        +findByGroupAndUser(gid,uid) Optional~GroupJoinBlock~
        +save(block) GroupJoinBlock
        +delete(block) void
      }
      class GroupJoinRequestRepository {
        +hasRequesterHistory(gid,uid) boolean
        +findPendingForUserForUpdate(gid,uid) Optional~GroupJoinRequest~
      }
    }
    namespace Entities {
      class GroupJoinBlock {
        +id Long
        +blockedUser User
        +group Group
        +GroupJoinBlock(blockedUser,group)
      }
      class GroupJoinRequest {
        +id Long
        +answer String nullable
        +status GroupJoinRequestStatus
        +requester User
        +group Group
        +GroupJoinRequest(answer,status,requester,group)
        +reject() void
      }
    }
    GroupJoinController --> JoinBlockService
    JoinBlockServiceImpl ..|> JoinBlockService
    JoinBlockServiceImpl --> GroupRepository
    JoinBlockServiceImpl --> GroupMemberRepository
    JoinBlockServiceImpl --> GroupJoinBlockRepository
    JoinBlockServiceImpl --> GroupJoinRequestRepository
    JoinBlockServiceImpl --> UserActionService
    JoinBlockServiceImpl --> GroupPermissions
    JoinBlockServiceImpl --> UserPresentationService
    JoinBlockServiceImpl --> JoinBlockMapper
    GroupJoinBlockRepository --> GroupJoinBlock
    GroupJoinRequestRepository --> GroupJoinRequest
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type JoinBlockView={groupId:number;userId:number;blocked:boolean}
type JoinBlockRow={blockId:number;user:UserPresentation}
type JoinBlockPage={items:JoinBlockRow[];nextCursor:string|null}
```
GET `/api/v1/groups/{gid}/blocks`:200page kể cả LOCKED nếu Owner/GroupMod; PUT `/blocks/{userId}` emptybody200blockedtrue; DELETE samepath200false.400shape/cursor,401proof,403role/targetscope,404group/targetmissing/deleted/HIDDEN,409LOCKEDwrite,503OFFnonADMIN. Target history được service kiểm, không đòi request đang PENDING. No-op desired state là lựa chọn kỹ thuật, không toggle.

Block source `(id,blockedUser,group)` và constructor `(userRef,group)`, unique(group,blockedUser) đề xuất. Request lookup `group_id/requester_id/status=PENDING FOR UPDATE`; block + PENDING→REJECTED cùngtx. Không Notice, MembershipDELETE hoặc restore history. Unblock chỉDELETE block, requestRejected/Withdrawn giữ nguyên; người dùng gửi request mới khôngcooldown.

Role/target scope kiểm dưới Group lock, không nhận GroupRole từbody. User presentation batch theo owner, không join foreigntable. Paging idASC20/max50 technical. Khi source yêu cầu không có currentPENDING vẫn block được, đừng dùng findPending như điều kiện duy nhất để chặn.

### Hợp đồng nền và ranh giới thực thi

`ApiResponse<T>={code:number,message:string,data:T}` theo source hiện tại; validation `data.errors:[{field,message}]`. Endpoint có JSON không dùng204. Không thêm businessCode chuỗi hoặc RFC9457 từ mẫu cũ. Actor/sid/role lấy từ principal và User owner kiểm current state; ADMIN chỉ qua cờ Group, không qua quyền nhóm, Private hoặc LOCKED. `FeatureSwitchService.isOn(GROUP_ENABLED)` là method thực; wrapper policy thực hiện exemption theo current role, không tự giả overload requireOn(name,actor) đã có.

Group sở hữu `groups/group_members/group_join_requests/group_join_blocks`. `posts/comments` thuộc post; notices thuộc notification; User thuộc user. Workflow gọi service owner, không đọc/ghi foreign repository hoặc đi xuyên JPA association để thay owner service. Post→Group không được tạo cycle service: Group gọi Post, Post khai báo SPI `GroupPostPolicy`, Group cài đặt SPI; các tên policy trong bộ Post cũ phải adapter về SPI này khi code.

Transaction ghi khóa User IDs tăng→Group IDs tăng→GroupMember/Request/Block→Post/Comment khi cần, nhất quán với workflow Account. Mọi caller dùng cùng protocol; tránh User lock được lấy sau Group/Post bằng cách đọc scalar IDs trước transaction và recheck tập dưới lock. Nếu tập đổi thì abort/reload ở một transaction mới; không retry vô hạn hoặc coi snapshot là authority. Điểm cần review về chọn ứng viên kế nhiệm không tự được giải bằng lock.

Required DB writes liên module chung một transaction qua bean proxy/TransactionTemplate; không REQUIRES_NEW nối tiếp, không @Async/broker/outbox cho ghi bắt buộc. Notification owner chọn recipient/payload theo quyền; SSE chỉ sau commit. SMTP/AI/storage ngoài write lock. Mỗi domain method/index/constraint ghi proposed cần triển khai, source hiện mới có entity/skeleton, không phải runtime đã chạy. ORM hydrate implicit, chỉ vẽ constructor khi tạo mới entity/DTO; helper association có thể initialize collection, phải đo SQL/N+1 thật.

Group.creator là người tạo bất biến để tính hạn5/24h, **không phải Owner hiện tại**. Owner lấy từ GroupMember(role=OWNER). `isInstantJoin` derive PUBLIC và joinQuestion trống, không thêm cột đã loại ở CODE/SYS. Không GroupChat/followGroup/Invitation entity/quota tổng số nhóm. Soft-delete/hidden giữ graph và điểm; không cascade/xóa file hoặc trừ points chỉ vì nhóm biến mất.

### Phụ thuộc schema và tích hợp chung cần review

`DR-GROUP-MEMBERSHIP-LIFECYCLE` đề xuất thêm `GroupMember.leftAt:Instant?`; **source chưa có trường này**. Đây là baseline thiết kế tích hợp của bộ Group, chưa phải migration đã được duyệt. Current membership luôn có `left_at IS NULL`: áp cho Owner/Group Mod/Member, count/list, quyền Private, join/auto-accept, notification recipients, hierarchy, GroupPostPolicy và kế nhiệm. Rời/kick chỉ đặt leftAt, giữ row lịch sử vì `Post.groupHolder` còn FK. Tham gia lại tạo row mới, joinedAt mới và không phục hồi thâm niên Mod cũ. Unique membership phải là partial unique `(group_id,user_id) WHERE left_at IS NULL`; partial unique Owner cũng chỉ áp row hiện hành. Không giữ unique vô điều kiện rồi đồng thời cho phép tạo row khi tham gia lại. Constructor source năm tham số của GroupMember vẫn được trích nguyên, domain factory mới khởi tạo leftAt=null. Nhãn query findByGroupAndUser/findRole trong sơ đồ là **query hiện hành** theo predicate trên, không đọc row lịch sử như membership đang hoạt động. Cần sửa đồng bộ tất cả consumer trước khi code; các flow chỉ đọc không tự thực hiện migration.

ARCH phân biệt gate tại user entry với SPI nội bộ: `GroupPostPolicyImpl`, `applyModeration`, `OwnerSuccessionService` **không kiểm feature Group**; system/M08 continuations vẫn chạy khi OFF. Controller/workflow user-entry mới áp exemption ADMIN và kiểm role nhóm/lifecycle. Không bỏ LOCKED/Private chỉ vì ADMIN hoặc vì đã có case. Không có broker/outbox chỉ để thay required transaction.

## 6. Thứ tự thực thi, invariant và transaction

1. Tách list block, block và unblock. List được đọc khi LOCKED theo bản US2.3/SC013E8; đó là continuation đọc, không phải unblock thành công.
2. Write luôn recheck Owner/GroupMod và current hierarchy, GroupOFF/deleted/HIDDEN/LOCKED. Không tự coi ADMIN là thành viên quản trị nhóm hoặc miễn khóa.
3. Block chỉ tạo GroupJoinBlock cho đúng user/group khi đủ quyền; không kick/ban/xóa content hoặc tạo lý do/thời điểm chưa có trong entity. Join sau này kiểm cùng block table trên mọi entry kể cả invite.
4. Unblock chỉ xóa block record đủ điều kiện; không auto-join hoặc phục hồi request. Typed result thể hiện hành vi thực, lỗi không giả thành danh sách rỗng.
5. Unique(group,user) cho block chống row trùng; owner query và khóa Group đồng bộ cạnh tranh với join/review. Set đơn giản hơn lịch sử block nhưng không có audit mới ngoài nguồn; không tự thêm cột reason/blockedAt.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupBlocksPage
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id}/blocked
    P->>P: capture route and auth epoch
    P->>A: listJoinBlocks(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/blocks
    S-->>H:200 JoinBlockPage or typed rejection
    H-->>A: numeric envelope
    A-->>P: JoinBlockPage
    alt Chặn người gửi yêu cầu
    U->>P: Chặn người gửi yêu cầu
    P->>P: validate and capture EmptyCommand
    P->>A: blockRequester(input)
    A->>H: apiFetch blockRequester
    H->>S: PUT /api/v1/groups/id/blocks/userId
    S-->>H: JoinBlockView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: JoinBlockView
    else Bỏ chặn
    U->>P: Bỏ chặn
    P->>P: validate and capture EmptyCommand
    P->>A: unblockRequester(input)
    A->>H: apiFetch unblockRequester
    H->>S: DELETE /api/v1/groups/id/blocks/userId
    S-->>H: JoinBlockView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: JoinBlockView
    end
    P->>P: render current model and restore focus
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Route/component thuộc bàn giao UI; khởi tạo state theo mục3, không lấy role nhóm từ role hệ thống trên client.

2. Xóa dữ liệu quyền cao của viewer/target trước; abort request cũ và chỉ apply response đúng generation/epoch.

3. Đọc model bằng endpoint riêng của luồng; tham số từ route/cursor/context, không tự đọc PostDetail như prerequisite giả.

4. URLSearchParams/cursor và credential policy của contract, không querystring chứa JWT.

5. Một Server tại HTTP boundary; authorization/query/mapper thuộc sequence server.

6. Dữ liệu được server lọc theo current quyền/cờ/state, lỗi không chứa body hoặc danh tính bị cấm.

7. code khớp HTTP số, data.errors giữ field/message, không branch bằng chuỗi message.

8. Chỉ apply đúng epoch; khi403/404 clear dữ liệu,503 giữ lối vào và hiển thị bận theo contract.

9. Actor chọn đúng command này; các nhánh không tự chạy nối tiếp vì vừa mở trang.

10. Validation từ controls, giữ input khi lỗi; pending một command, không optimistic quyền/thành viên hoặc tự submit sau login.

11. Typed input ở mục5; actor/role và các field trạng thái server quản lý không nhận từ client.

12. Chọn HTTP/body theo contract; mutation unknown không tự retry mù hoặc đảo trạng thái để hoàn tác.

13. Server kiểm lại quyền/state trong transaction, không tin allowedActions từ lần đọc trước.

14. HTTP cụ thể trong bảng nhánh; success chỉ sau required writes commit, validation/no-write được phân biệt với continuation.

15. Không ép lỗi thành success/empty collection, không thay business state bằng toast giả.

16. Apply cùng target/generation/epoch, refresh list/count/quyền liên quan; giữ input và focus cho lỗi có thể sửa.

17. Actor chọn đúng command này; các nhánh không tự chạy nối tiếp vì vừa mở trang.

18. Validation từ controls, giữ input khi lỗi; pending một command, không optimistic quyền/thành viên hoặc tự submit sau login.

19. Typed input ở mục5; actor/role và các field trạng thái server quản lý không nhận từ client.

20. Chọn HTTP/body theo contract; mutation unknown không tự retry mù hoặc đảo trạng thái để hoàn tác.

21. Server kiểm lại quyền/state trong transaction, không tin allowedActions từ lần đọc trước.

22. HTTP cụ thể trong bảng nhánh; success chỉ sau required writes commit, validation/no-write được phân biệt với continuation.

23. Không ép lỗi thành success/empty collection, không thay business state bằng toast giả.

24. Apply cùng target/generation/epoch, refresh list/count/quyền liên quan; giữ input và focus cho lỗi có thể sửa.

25. Nội dung/tên/câu hỏi render như text an toàn; lỗi403/404 xóa model bị cấm, cleanup pending không ghi đè request mới.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: read, constructor, mutation và commit

```mermaid
sequenceDiagram
    autonumber
    participant C as GroupJoinController
    participant S as JoinBlockServiceImpl
    participant P as GroupPermissions
    participant B as GroupJoinBlockRepository
    participant UP as UserPresentationService
    participant MAP as JoinBlockMapper
    participant U as UserActionService
    participant R as GroupRepository
    participant M as GroupMemberRepository
    participant Q as GroupJoinRequestRepository
    participant E as GroupJoinBlock
    participant JR as GroupJoinRequest
    C->>S: list(actor,gid,cursor)
    S->>P: requireBlocksRead(actor,gid)
    S->>B: page(gid,cursor,limitPlusOne)
    B-->>S: BlockRowList
    S->>UP: blockedUsers(userIds,actor)
    UP-->>S: UserPresentationMap
    S->>MAP: page(rows,users)
    MAP-->>S: JoinBlockPage
    S-->>C:200 block list
    C->>S: setBlocked(actor,gid,uid,blocked)
    S->>U: lockActorAndTarget(actor,uid)
    S->>R: findByIdForUpdate(gid)
    S->>M: findRole(gid,actorId)
    S->>P: requireBlocksWrite(actor,group,role,target)
    S->>B: findByGroupAndUser(gid,uid)
    alt blocked=true
    S->>Q: hasRequesterHistory(gid,uid)
    opt No current block row
    S->>E: new GroupJoinBlock(userRef,group)
    S->>B: save(block)
    end
    S->>Q: findPendingForUserForUpdate(gid,uid)
    opt Pending request exists
    S->>JR: reject()
    end
    else blocked=false
    opt Current block row exists
    S->>B: delete(block)
    end
    end
    S->>MAP: state(gid,uid,blocked)
    MAP-->>S: JoinBlockView
    S-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Read request riêng cho SC012 và phần đầu SC013; không ngầm bỏ chặn.

2. Current Owner/GroupMod, cờ/lifecycle; LOCKED cho đọc, không ADMIN-role bypass.

3. Own rows đúng group, keyset idASC, không global block list.

4. Empty vẫn200, không update request/member.

5. User owner batch identity/presentation, không email hoặc thông tin đã xóa.

6. Tên thay thế theo M01, không phục dựng PII từ request cũ.

7. Map read DTO, profile links theo quyền.

8. Không GroupJoinBlock entity/lazy graph.

9. Read tx kết thúc, command tiếp theo actor chủ động.

10. PUT true hoặc DELETE false, không toggle. Target chỉ tới một group.

11. User IDs tăng, require current actor; target reference từ owner trước Group lock.

12. Serialize với join/approve/autoaccept/lock/delete; missing/deleted/HIDDEN404.

13. Owner/GroupMod hiện tại của đúng nhóm, không role từ trang đã tải.

14. LOCKED409 kể cảADMIN, OFFnonADMIN503, wrongrole403 trước mutation.

15. Current block row dùng desired-state no-op, vẫn không bỏ qua guard.

16. Không đòi đang PENDING: người gửi cũ trong SC011E1 vẫn chặn được; không tự thành ban toàn hệ thống.

17. Constructor hai args source, không reason/blockedAt/blockedBy fields giả.

18. Unique(group_id,blocked_user_id) đề xuất, cùng transaction.

19. Nếu có PENDING thì đổi REJECTED; giữ các request terminal và mọi nhóm khác.

20. Không notification cho từ chối, không xóa history.

21. Chỉ xóa association block, không xóa requester/User hoặc phục hồi request/member.

22. Block/Request mutations commit chung; mapper trả desired actual state.

23. No-op true/false được200 sau authorization; không phát sự kiện khác.

24. Bỏ chặn cho phép người đó tự JOIN lại theo cổng hiện tại, không JOIN trong command này.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-011 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Phúc là người gửi cũ, hiện không có yêu cầu Chờ duyệt | E1.1 | FR-M11-07.01, FR-M11-07.03, BR-M11-10, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E2.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E3 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E3.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E4 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E4.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E5 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Group Mod; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M11-07.01, FR-M11-17.03, FR-M10-12.08, FR-M11-07.03, FR-M11-04.06, FR-M11-06.09, BR-M11-06, BR-M11-10, BR-M11-37, FR-M11-17.01, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M11-07.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E7 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-07.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M1 | ACT-007 — Hòa ADMIN không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-07.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-011 — An Owner thực hiện chức năng kiểm duyệt/quản lý nhóm, vẫn đúng đích và holder khi cần. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-07.01, FR-M11-07.03, FR-M11-04.06, FR-M11-06.09, BR-M11-06, BR-M11-10, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 | Người gửi cũ không có PENDING vẫn thêm block; không tạo request mới. |
| E2 | 503 | CờOFF nonADMIN không block. |
| E3 | 404 | Deleted/HIDDEN không mutation. |
| E4 | 409 | LOCKED không block. |
| E5 | 200 | ADMIN đúng GroupMod qua cờ, không qua LOCKED. |
| E6 | 403 | Member không block. |
| E7 | 403 | Outsider không block. |
| E8 | 403 | ADMIN không GroupMod không block. |
| E9 | 200 | Owner block đúng target, PENDING→REJECTED cùng tx. |

### SC-M11-011 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm, không Khóa; ghi U-P vào danh sách chặn N12, R11 Chờ duyệt→Đã từ chối. Không gửi thông báo từ chối yêu cầu. Chặn mọi cách gia nhập N12: vào ngay/gửi yêu cầu/lời mời; nhóm khác không bị tác động, không cooldown. Trả kết quả đã chặn. Dữ liệu kết quả theo bước: N12.blocked có U-P; R11 Đã từ chối; Phúc không Member |
| E1.1 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm/không Khóa, ghi Phúc vào blocked N12, giữ yêu cầu cũ Đã từ chối/Đã rút; chặn mọi lối gia nhập, trả đã chặn. Dữ liệu kết quả theo bước: blocked N12 thêmU-P; không có yêu cầu Chờ duyệt để chuyển; không kick/ban hệ thống |
| E2.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E3.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E4.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E5.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm, không Khóa; ghi U-P vào danh sách chặn N12, R11 Chờ duyệt→Đã từ chối. Không gửi thông báo từ chối yêu cầu. Chặn mọi cách gia nhập N12: vào ngay/gửi yêu cầu/lời mời; nhóm khác không bị tác động, không cooldown. Trả kết quả đã chặn. Dữ liệu kết quả theo bước: N12.blocked có U-P; R11 Đã từ chối; Phúc không Member |
| E6.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E7.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E8.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E9.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner đúng nhóm, không Khóa; ghi U-P vào danh sách chặn N12, R11 Chờ duyệt→Đã từ chối. Không gửi thông báo từ chối yêu cầu. Chặn mọi cách gia nhập N12: vào ngay/gửi yêu cầu/lời mời; nhóm khác không bị tác động, không cooldown. Trả kết quả đã chặn. Dữ liệu kết quả theo bước: N12.blocked có U-P; R11 Đã từ chối; Phúc không Member |

### SC-M11-012 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Danh sách chặn N12 hiện rỗng | E1.1 | FR-M11-07.02, FR-M11-07.04, BR-M11-10, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E2.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E3 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E3.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E4 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Group Mod; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E4.1 | FR-M11-07.04, FR-M11-17.03, FR-M10-12.08, FR-M11-07.02, BR-M11-06, BR-M11-10, FR-M11-17.01, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E5 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M11-07.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M11-07.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E7 | system | M1 | ACT-011 — An Owner thực hiện chức năng kiểm duyệt/quản lý nhóm, vẫn đúng đích và holder khi cần. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-07.04, FR-M11-07.02, BR-M11-06, BR-M11-10, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M2 | Nhóm Bị khóa, có quyền đọc danh sách của đúng nhóm và qua cổng cờ. | E8.1 | FR-M11-07.04, FR-M11-16.07, BR-M11-10, BR-M11-28 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 [] | Danh sách rỗng là read success, không side effect. |
| E2 | 503 | OFF nonADMIN không đọc danh sách quản trị. |
| E3 | 404 | Deleted/HIDDEN không dữ liệu. |
| E4 | 200 | ADMIN đúng GroupMod qua cờ để đọc. |
| E5 | 403 | Member không đọc block list. |
| E6 | 403 | Outsider không đọc block list. |
| E7 | 200 | Owner đọc đúng nhóm. |
| E8 | 200 read | LOCKED vẫn đọc, không thay dữ liệu. |

### SC-M11-012 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm, trả những người đang bị nhóm chặn. Chỉ xem không bỏ chặn hoặc đổi yêu cầu/thành viên. Dữ liệu kết quả theo bước: U-P/Phúc và U-X/Xuân đang bị chặn N12; dữ liệu trước=sau |
| E1.1 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod, trả danh sách chặn rỗng đúng N12, không tự tạo người bị chặn. Dữ liệu kết quả theo bước: blocked N12=[]; chỉ đọc |
| E2.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E3.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E4.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm, trả những người đang bị nhóm chặn. Chỉ xem không bỏ chặn hoặc đổi yêu cầu/thành viên. Dữ liệu kết quả theo bước: U-P/Phúc và U-X/Xuân đang bị chặn N12; dữ liệu trước=sau |
| E5.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E6.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E7.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner đúng nhóm, trả những người đang bị nhóm chặn. Chỉ xem không bỏ chặn hoặc đổi yêu cầu/thành viên. Dữ liệu kết quả theo bước: U-P/Phúc và U-X/Xuân đang bị chặn N12; dữ liệu trước=sau |
| E8.1 | SUCCESS | Kiểm quyền đọc và trả danh sách người bị chặn hiện tại. Quyền đọc vẫn áp dụng khi nhóm Bị khóa. Dữ liệu kết quả theo bước: Nhóm Bị khóa. Danh sách N12 cho Group Mod đúng nhóm. Việc đọc không thay đổi danh sách. |

### SC-M11-013 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E1.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E2 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E2.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E3 | system | M4 | Tại lúc lưu, nhóm đang Bị khóa (từ lúc đọc hoặc chuyển sau đó) hoặc cờ Group đã Tắt với người không ADMIN | E3.1 | FR-M11-16.07, FR-M11-17.01, FR-M11-17.08, BR-M11-28, BR-M11-29 |
| E4 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Group Mod; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E4.1 | FR-M11-07.04, FR-M11-07.05, FR-M11-17.03, FR-M10-12.08, FR-M11-07.02, BR-M11-10, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E5 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M11-07.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M11-07.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E7 | system | M1 | ACT-011 — An Owner thực hiện chức năng kiểm duyệt/quản lý nhóm, vẫn đúng đích và holder khi cần. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-07.04, FR-M11-07.05, FR-M11-07.02, BR-M11-10, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M2 | Nhóm Bị khóa, có quyền đọc danh sách của đúng nhóm và qua cổng cờ. | E8.1 | FR-M11-07.04, FR-M11-16.07, BR-M11-10, BR-M11-28 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 503 | OFF nonADMIN chặn. |
| E2 | 404 | Deleted/HIDDEN không mở. |
| E3 | 409/503 | Guard lúc lưu chặn trước DELETE; lần GET không cấp quyền mutation. |
| E4 | 200 | ADMIN đúng GroupMod bỏ chặn qua cờ, không tự JOIN target. |
| E5 | 403 | Member không bỏ chặn. |
| E6 | 403 | Outsider không bỏ chặn. |
| E7 | 200 | Owner bỏ chặn, request cũ vẫn REJECTED. |
| E8 | 200 read → M3 →409 if still LOCKED | E8 chỉ thay bước M2 rồi quay M3, không terminal bỏ chặn thành công; write phải áp guard E3. |

### SC-M11-013 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại vai trò và nhóm không Khóa; bỏ chặn U-P, cho Phúc gia nhập lại theo cổng hiện hành SC007 ngay. Không khôi phục yêu cầu Đã từ chối hoặc tự thành Member; trả đã bỏ chặn. Dữ liệu kết quả theo bước: blocked N12 không còn U-P; R11 vẫn Đã từ chối; Phúc vẫn người ngoài, có thể gửi R12 mới |
| E1.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E2.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E3.1 | REJECTED | Hệ thống kiểm lại điều kiện hiện tại; nếu cờ Tắt từ chối đúng thông báo “Hệ thống đang bận, vui lòng thử lại sau”, nếu Khóa từ chối hành vi đã bị chặn. Không dùng lần đọc trước để hoàn tất thay đổi. Dữ liệu kết quả theo bước: Không có thay đổi được yêu cầu của lần lưu này; trạng thái hiện tại giữ |
| E4.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại vai trò và nhóm không Khóa; bỏ chặn U-P, cho Phúc gia nhập lại theo cổng hiện hành SC007 ngay. Không khôi phục yêu cầu Đã từ chối hoặc tự thành Member; trả đã bỏ chặn. Dữ liệu kết quả theo bước: blocked N12 không còn U-P; R11 vẫn Đã từ chối; Phúc vẫn người ngoài, có thể gửi R12 mới |
| E5.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E6.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E7.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại vai trò và nhóm không Khóa; bỏ chặn U-P, cho Phúc gia nhập lại theo cổng hiện hành SC007 ngay. Không khôi phục yêu cầu Đã từ chối hoặc tự thành Member; trả đã bỏ chặn. Dữ liệu kết quả theo bước: blocked N12 không còn U-P; R11 vẫn Đã từ chối; Phúc vẫn người ngoài, có thể gửi R12 mới |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| RULE-M11-003 | Tham gia/yêu cầu/mời/chặn | Public không câu hỏi vào ngay và không thông báo; Public có câu hỏi hoặc Private gửi Chờ duyệt, có câu hỏi bắt buộc trả lời, tối đa một câu hỏi. Người gửi rút của mình→Đã rút. Không trùng Chờ duyệt, sau từ chối gửi mới ngay không hạn lần/cooldown. Chặn mọi cách vào, chặn chuyển yêu cầu Chờ duyệt→Đã từ chối; bỏ chặn chỉ mở cổng lại, không khôi phục yêu cầu/membership. Mọi thành viên mời, link chung không hạn/thu hồi/tạo lại, mời cụ thể chỉ thông báo kèm link, người được mời vẫn đi cổng. Xem danh sách chặn là mục tiêu đọc độc lập, không thay dữ liệu. | FR-M11-04.01, FR-M11-04.02, FR-M11-04.03, FR-M11-04.04, FR-M11-04.05, FR-M11-04.06, FR-M11-04.07, FR-M11-04.08, FR-M11-04.09, FR-M11-04.10, FR-M11-05.01, FR-M11-05.02, FR-M11-05.03, FR-M11-05.04, FR-M11-05.05, FR-M11-05.06, FR-M11-05.07, FR-M11-06.01, FR-M11-06.02, FR-M11-06.03, FR-M11-06.04, FR-M11-06.05, FR-M11-06.06, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-07.01, FR-M11-07.02, FR-M11-07.03, FR-M11-07.04, FR-M11-07.05, BR-M11-03, BR-M11-07, BR-M11-08, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-32, BR-M11-36, BR-M11-37 |
| RULE-M11-006 | Nhóm Khóa/Ẩn/Xóa và cờ Group | Khóa chặn với tất cả, kể cả ADMIN/Owner/Group Mod: đăng bài, bình luận, vote, poll, tham gia, mời; duyệt yêu cầu/bài, nhận/mở queue, gỡ, kick, chặn/bỏ chặn, bổ nhiệm/giáng, sửa thông tin/cài đặt, xóa nhóm, Owner rời. Vẫn đọc theo Public/Private, bookmark, báo cáo, Member/Group Mod tự rời và tự kế nhiệm. Rút yêu cầu và chỉ xem danh sách chặn khi Khóa chưa chốt (GAP004). Cờ Tắt chặn mở nhóm/bài/tương tác/thao tác khác của người không ADMIN với đúng thông báo bận; danh sách/lối vào vẫn hiện theo quyền. Giữ dữ liệu, việc tự làm và kiểm duyệt M08; bật lại không bù thao tác bị chặn. ADMIN chỉ miễn cờ, vẫn chịu quyền nhóm, Private, Khóa và hạn tạo, không tự có vai trò nhóm. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, FR-M11-17.01, FR-M11-17.02, FR-M11-17.03, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07, FR-M10-12.08 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Block requester pending/old | PendingREJECTED or history untouched, blockinsert |
| IMP-02 | Unblock terminalrequest | NoRequest/memberrestore, futurejoinallowed |
| IMP-03 | LOCKED list vscommands | GET200;PUT/DELETE409, E8continuationcorrect |
| IMP-04 | Approve/join/blockrace | OneGroupserialized outcome, no blockednewmember aftercommit |
| IMP-05 | Scope/role/admin | SamegroupcurrentGroupMod/Owneronly,ADMINonlyflag |
| IMP-06 | Desired repeated | No duplicateblock/no invertedstate |
| IMP-07 | Failuremidtx | Block/requestrollback together |
| IMP-08 | Notifications/points | No notice/kick/points sideeffects |
| IMP-09 | Lifecyclepresentation | Userowner masksPII, Groupdeleted/HIDDEN404 |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-004 đã resolved ở nguồn: quyền đọc danh sách và rút own request khi LOCKED được làm rõ; mutation block/unblock vẫn bị chặn. Không tạo GAP mới hoặc coi SC013/E8 là bỏ chặn thành công. Unique index và desired-state no-op là đề xuất kỹ thuật. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

Không tự sửa FR/US/SC/ARCH hoặc đóng GAP vì đã đề xuất kỹ thuật. Mọi dependency owner TV2 chỉ là contract caller cần, chưa khẳng định owner đã triển khai.

## 12. QA tài liệu và source snapshot

Trạng thái: đã render và tự review kỹ thuật; user review pending. Chưa gen code, chưa có runtime pass.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M11.md` | 1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307 |
| `docs/specs/scenarios/M11/SC-M11.md` | 9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b |
| `docs/specs/us/US-M11.md` | 3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76 |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java` | 7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java` | 19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |

<!-- group-qa:completed -->

### Tự review kỹ thuật07/12/2026

- 4 Mermaid/4 SVG render/check đạt; nền trắng, đã preview trên nền tối.
- 2 sequence authored check đạt, diễn giải1..N theo đúng message; operation/owner/constructor/transaction đã đối chiếu.
- 41 link local hợp lệ, không source hash drift.
- 25 E / 27 terminal / 0 AUT; 9 ca IMP dự kiến. Chưa chạy runtime.
