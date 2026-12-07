# Sửa thông tin và cài đặt nhóm — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC-M11-002: Owner mở settings→đổi/lưu→quyền/cấu hình mới. AUT-M11-001 autoaccept pending khi chuyển vào ngay; không duyệt bài chờ hoặc bỏ ẩn danh bài cũ.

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
| M1/M2 settings inputs | in/out | getSettings:GroupSettingsView→draft |
| M3/M4 Save | sub | GroupSettingsWorkflow.execute(GroupSettingsRequest) |
| E1/E2 acceptedCount | out | SettingsOutcome accepted transitions→Notification owner |

### SC-M11-002 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-011 | An mở chức năng sửa thông tin/cài đặt N11. | An Owner; cấu hình cũ Public/duyệt trước Bật/ẩn danh Bật; một câu hỏi | M2 | FR-M11-02.01, FR-M11-02.02 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Chỉ Owner được sửa, nhóm không Bị khóa; trả thông tin và cài đặt hiện tại để thay. | Tên=Ôn thi Toán; mô tả cũ; Public; câu hỏi cũ; P-old/P-wait/R1/R2 giữ nguyên | M3 | FR-M11-02.01, FR-M11-02.02, FR-M11-02.09, FR-M11-02.10, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| M3 | ACT-011 | An đổi tên/mô tả, Public→Private, tắt duyệt trước và ẩn danh, sửa câu hỏi rồi lưu. | Tên=CLB Toán 11; mô tả=Cùng giải bài; Private; duyệt trước=false; ẩn danh=false; câu hỏi=Mục tiêu học tập của bạn? | M4 | FR-M11-02.01, FR-M11-02.02, FR-M11-02.05, FR-M11-02.06, FR-M11-02.07, FR-M11-02.08, BR-M11-31 |
| M4 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner; tên không trống ≤100, mô tả ≤500, tối đa một câu hỏi, lưu đúng các giá trị tại T. Private áp yêu cầu mới: người ngoài đang đọc bản tải 09:55 chỉ đọc bản hiện sẵn, không bình luận/vote/báo cáo; tải feed/tìm sau T không trả bài, tải lại/link/bookmark/thông báo báo “Nội dung không tồn tại”. Duyệt trước mới chỉ áp bài gửi sau T, P-wait vẫn chờ. P-old vẫn ẩn danh, bài mới không chọn ẩn danh. Câu hỏi mới chỉ áp yêu cầu mới; R1/R2 vẫn chờ vì chưa thành vào ngay. Trả thông tin/cài đặt mới. | CLB Toán 11/Cùng giải bài/Private/false/false/Mục tiêu học tập của bạn?; P-old ẩn danh; P-wait/R1/R2 giữ trạng thái | END:SUCCESS | FR-M11-02.01, FR-M11-02.02, FR-M11-02.03, FR-M11-02.04, FR-M11-02.05, FR-M11-02.06, FR-M11-02.07, FR-M11-02.08, FR-M11-02.09, FR-M11-02.10, FR-M11-02.11, FR-M11-02.12, FR-M11-02.13, FR-M11-02.14, FR-M11-02.15, BR-M11-08, BR-M11-15, BR-M11-16, BR-M11-18, BR-M11-31, BR-M11-32, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id}/settings`**. SCR-M11-08 cùng controls với tạo nhóm nhưng load current values chỉ Owner. Tách original/draft để không mất dữ liệu khi400/409. Không form cho Group Mod hoặc ADMIN không Owner. UI hiển thị tác động Public→Private và nhóm vào ngay theo mô tả, không thêm bước xác nhận bắt buộc ngoài SC. Sau success cập nhật group header/privacy, invalidate list/feed caches của viewer hiện tại; không tự duyệt các bài đang chờ khi tắt preApproval. Bài ẩn danh cũ không đổi tên thật chỉ vì anonymous switch Tắt.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupSettingsPage {
        +nameField TextField
        +descriptionField TextArea
        +privacyRadio Radio
        +preApprovalSwitch Switch
        +anonymousSwitch Switch
        +questionField TextArea
        +saveButton Button
        -draft GroupSettingsRequest
        -dirty boolean
        -original GroupSettingsView
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view GroupSettingsView nullable
        +load() Promise~void~
        +updateSettings(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +getSettings(params) Promise~GroupSettingsView~
        +updateSettings(input) Promise~GroupSettingsView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class GroupSettingsView {
        +id number
        +name string
        +description string nullable
        +privacy GroupPrivacy
        +isPreApprovalOn boolean
        +isAnonymousOn boolean
        +joinQuestion string nullable
        +acceptedCount number
      }
    }
    GroupSettingsPage --> GroupApi
    GroupApi --> SharedApi
    GroupSettingsPage --> GroupSettingsView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-08--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-08--default--desktop--dark.dc.html): 9 button, 6 input/select/textarea.
- [SCR-M11-08--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-08--default--desktop.dc.html): 9 button, 6 input/select/textarea.
- [SCR-M11-08--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-08--locked--desktop.dc.html): 9 button, 6 input/select/textarea.
- [SCR-M11-08--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-08--validation--desktop.dc.html): 9 button, 6 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

Controller chuyển command qua GroupSettingsWorkflow; GroupSettingsTx là transaction phối hợp GroupService và NotificationService. GroupService đọc/lưu tất cả Group/Member/Request của mình. Planner lấy scalar pending IDs trước transaction để khóa User theo thứ tự trước Group; dưới Group lock kiểm lại plan, nếu thay đổi thì409/reload trước mutation. Read settings cũng kiểm quyền/cờ/LOCKED, không public GET tiết lộ joinQuestion quản trị.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupController {
        +getSettings(actor,id) ApiResponse~GroupSettingsView~
        +updateSettings(actor,id,input) ApiResponse~GroupSettingsView~
      }
    }
    namespace Service {
      class GroupService {
        <<interface>>
        +getSettings(actor,id) GroupSettingsView
        +planSettings(actor,id,input) SettingsPlan
        +updateSettings(actor,id,input,plan) SettingsOutcome
      }
      class GroupServiceImpl {
        +getSettings(actor,id) GroupSettingsView
        +planSettings(actor,id,input) SettingsPlan
        +updateSettings(actor,id,input,plan) SettingsOutcome
      }
    }
    namespace Workflow {
      class GroupSettingsWorkflow {
        +execute(actor,id,input) GroupSettingsView
      }
      class GroupSettingsTx {
        +apply(actor,id,input,plan) SettingsCommitted
      }
    }
    namespace OwnerPorts {
      class UserActionService {
        +lockActorAndTargets(actor,targetIds) UserRefMap
        }
      class GroupPermissions {
        +requireOwner(grant,group,member) void
      }
      class NotificationService {
        +recordGroupJoinsApproved(group,ids) NoticeReceiptList
        +pushAfterCommit(receipts) void
      }
      class GroupMapper {
        +settings(outcome) GroupSettingsView
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(id) Optional~Group~
        +findSettings(id) Optional~GroupSettingsRow~
        +flush() void
      }
      class GroupMemberRepository {
        +findRole(groupId,userId) Optional~GroupRole~
        +saveAll(members) GroupMemberList
      }
      class GroupJoinRequestRepository {
        +pendingKeys(groupId) RequestKeyList
        +findPendingForUpdate(groupId) GroupJoinRequestList
      }
    }
    namespace Entities {
      class Group {
        +id Long
        +name String
        +description String nullable
        +privacy GroupPrivacy
        +joinQuestion String nullable
        +isPreApprovalOn boolean
        +isAnonymousOn boolean
        +createdAt Instant
        +isDeleted boolean
        +modState GroupModState
        +inviteLink String
        +creator User
        +Group(name,description,privacy,question,pre,anonymous,createdAt,deleted,modState,inviteLink,creator)
        +updateSettings(input) SettingsChange
      }
      class GroupMember {
      +leftAt Instant nullable proposed
        +id Long
        +role GroupRole
        +joinedAt Instant
        +modAppointedAt Instant nullable
        +user User
        +group Group
        +GroupMember(role,joinedAt,modAppointedAt,user,group)
      }
      class GroupJoinRequest {
        +id Long
        +answer String nullable
        +status GroupJoinRequestStatus
        +requester User
        +group Group
        +GroupJoinRequest(answer,status,requester,group)
        +approve() void
      }
    }
    GroupServiceImpl ..|> GroupService
    GroupServiceImpl --> GroupRepository
    GroupServiceImpl --> GroupMemberRepository
    GroupServiceImpl --> GroupJoinRequestRepository
    GroupSettingsWorkflow --> GroupService
    GroupSettingsWorkflow --> GroupSettingsTx
    GroupSettingsTx --> UserActionService
    GroupSettingsTx --> GroupService
    GroupSettingsTx --> NotificationService
    GroupServiceImpl --> GroupPermissions
    GroupSettingsWorkflow --> GroupMapper
    GroupSettingsWorkflow --> NotificationService
    GroupRepository --> Group
    GroupMemberRepository --> GroupMember
    GroupJoinRequestRepository --> GroupJoinRequest
    GroupController --> GroupSettingsWorkflow
    GroupController --> GroupService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type GroupSettingsRequest={name:string;description:string|null;privacy:'PUBLIC'|'PRIVATE';isPreApprovalOn:boolean;isAnonymousOn:boolean;joinQuestion:string|null}
type GroupSettingsView=GroupSettingsRequest&{id:number;acceptedCount:number}
type SettingsPlan={groupId:number;requestIds:number[];requesterIds:number[]}
```
GET `/api/v1/groups/{id}/settings` Owner-only; PATCH same path200 updated view. Full settings DTO là snapshot form, field ngoài allowlist400; tên trống/>100/mô tả>500400;401Guest;403nonOwner;404missing/deleted/hidden;409LOCKED hoặcplan đổi;503GroupOFFnonADMIN. Không tạo `ownerId`/`isInstantJoin` writable.

GroupRepository.findByIdForUpdate lấy Group, member role query cùnggroup; pending query `WHERE group_id=:id AND status='PENDING' ORDER BY id FOR UPDATE`. Unique(group,user) vàpartialunique pending(group,requester) đề xuất cùngconstraints luồngthamgia. Group fields scalar map exact; acceptedCount=những requestsđãapprove ởtransition vào ngay. Creator/link không đổi. Không SQL/PostRepository ởGroup đểUPDATE hàngchờ: FR02.15 yêu cầu giữ bài chờ.

ChuyểnPublic→Private có hiệu lực với command/query mới quaGroupPostPolicy SPI; cache permission khôngTTL-vượtprivate. Không yêu cầu xóa nội dung đã tải trước trên client, nhưng read API mới/link/bookmark/notification phải404 theoquyền. Feed/search owner query phải lọc currentvisibility, không rebuildvector/eventual cache quyền. Tắt anonymous không đổi Post.isAnonymous cũ. Câu hỏi mới chỉrequest mới; version câu hỏi cònGAP002, sourceGroupJoinRequest khôngcóquestionsnapshot.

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

1. GET settings chỉ trả cho Owner hiện hành sau khi kiểm quyền/cờ/lifecycle; lấy GroupSettingsView, không public hóa câu hỏi quản trị qua endpoint này. UI giữ original và draft riêng.
2. Trước write, planner lấy scalar requester IDs. Transaction khóa tập User gồm actor và mọi requester theo thứ tự tăng một lần, rồi Group. Không khóa actor riêng trước một requester có ID nhỏ hơn.
3. Dưới Group lock kiểm lại Owner, flags/state, payload và toàn bộ tập PENDING. Plan lệch thì abort/reload trước mutation; không dùng snapshot để bỏ sót request vừa đến.
4. Cập nhật settings. Nếu trở thành PUBLIC không câu hỏi, tất cả PENDING phải APPROVED và có membership mới joinedAt=now; không chỉ xử lý trang đầu. Required notices cùng transaction; lỗi bất kỳ rollback settings/requests/members/notices.
5. Tắt duyệt trước không xả bài đang chờ. Tắt ẩn danh không đổi danh tính bài cũ; đổi Private áp các lần tải mới, không hứa thu hồi dữ liệu đã tải về trình duyệt.
6. Commit rồi gửi SSE, mapper trả settings/acceptedCount thực tế. Atomic toàn bộ dễ giữ invariant nhưng transaction có thể lớn; chia batch giảm lock nhưng cần hợp đồng partial completion chưa có trong nguồn, nên không tự thay bằng batch commit rời rạc. GAP002/007 còn cần review.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupSettingsPage
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id}/settings
    P->>P: capture route and auth epoch
    P->>A: getSettings(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/settings
    S-->>H:200 GroupSettingsView or typed rejection
    H-->>A: numeric envelope
    A-->>P: GroupSettingsView
    alt Lưu cài đặt
    U->>P: Lưu cài đặt
    P->>P: validate and capture GroupSettingsRequest
    P->>A: updateSettings(input)
    A->>H: apiFetch updateSettings
    H->>S: PATCH /api/v1/groups/id/settings
    S-->>H: GroupSettingsView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: GroupSettingsView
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

17. Nội dung/tên/câu hỏi render như text an toàn; lỗi403/404 xóa model bị cấm, cleanup pending không ghi đè request mới.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: read, constructor, mutation và commit

```mermaid
sequenceDiagram
    autonumber
    participant C as GroupController
    participant W as GroupSettingsWorkflow
    participant T as GroupSettingsTx
    participant U as UserActionService
    participant S as GroupServiceImpl
    participant R as GroupRepository
    participant Q as GroupJoinRequestRepository
    participant MR as GroupMemberRepository
    participant G as Group
    participant JR as GroupJoinRequest
    participant GM as GroupMember
    participant N as NotificationService
    participant MAP as GroupMapper
    C->>S: getSettings(actor,id)
    S->>R: findSettings(id)
    S->>MR: findRole(id,actorId)
    S-->>C:200 GroupSettingsView or typed rejection
    C->>W: execute(actor,id,input)
    W->>S: planSettings(actor,id,input)
    S->>Q: pendingKeys(groupId)
    Q-->>S: RequestKeyList
    S-->>W: SettingsPlan
    W->>T: apply(actor,id,input,plan)
    T->>U: lockActorAndTargets(actor,plan.requesterIds)
    T->>S: updateSettings(actor,id,input,plan)
    S->>R: findByIdForUpdate(id)
    S->>Q: findPendingForUpdate(groupId)
    Q-->>S: current pending requests
    S->>G: updateSettings(input)
    opt Change makes group instant join
    loop Every current PENDING request
    S->>JR: approve()
    S->>GM: new GroupMember(MEMBER,now,null,userRef,group)
    end
    S->>MR: saveAll(newMembers)
    end
    S-->>T: SettingsOutcome and accepted userIds
    opt accepted userIds not empty
    T->>N: recordGroupJoinsApproved(group,ids)
    N-->>T: NoticeReceiptList
    end
    T-->>W: SettingsCommitted after commit
    W->>MAP: settings(outcome)
    MAP-->>W: GroupSettingsView
    W->>N: pushAfterCommit(receipts)
    W-->>C:200 GroupSettingsView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Read transaction riêng trước khi edit, không nối vào write transaction.

2. Projection nhóm, current lifecycle/cờ và Owner được xác minh ở Group service.

3. Current Owner, predicate leftAt=NULL theo DR; system ADMIN không tự có GroupRole.

4. Chỉ trả cấu hình sau kiểm quyền/cờ/LOCKED; không ghi request/member/notice.

5. PATCH allowlist name/description/privacy/preApproval/anonymous/question, không nhận creator/owner/status.

6. Đọc scalar request/user IDs phục vụ lock order; plan không cấp quyền và không thay state.

7. Chỉ IDs nhóm đích, không load User qua association hoặc query foreign table.

8. Plan chứa pending IDs/requester IDs; chưa lọc bỏ account theo suy đoán ngoài nguồn.

9. Snapshot dùng kiểm lại khi write, không coi danh sách này là toàn bộ requests ở thời điểm commit.

10. Proxy transaction bao Group settings + toàn bộ autoaccept + notices.

11. Khóa cả actor và requester IDs trong một tập tăng dần, kiểm current actor; không khóa actor trước rồi lấy User ID nhỏ hơn.

12. Group owner recheck quyền/flags/state và payload dưới lock.

13. Deleted/HIDDEN404, LOCKED409 kể cảADMIN; nonOwner403 trước mutation.

14. So pending keys với plan nếu transition vào ngay. Plan stale409 trước update, tránh bỏ sót concurrent join.

15. Source tất cả pending phải nhận, không approve nhầm REJECTED/WITHDRAWN.

16. Validate name100/description500/1question; set exactfields, giữ creator/link/createdAt/mod/deleted.

17. PENDING→APPROVED, giữ answer, không xóa lịch sử request.

18. joinedAt tại settings commit transaction; một membership mỗi(group,user), không gán GroupMod.

19. Sau khi đã tạo toàn bộ membership mới, lưu batch đúng một lần trong cùng transaction; mọi partial-unique vi phạm rollback toàn bộ. Không gọi saveAll toàn bộ tập sau mỗi requester.

20. Chỉ danh sách thật sự được nhận; không chạm Post queue hoặc isAnonymous của bài cũ.

21. AUT001/FR06.04 một notice in-app mỗi người; required write join transaction, không email.

22. Failure rollback settings/requests/members/notices cùng nhau.

23. No partial batch; sourceGAP007 giữ đểreview quyết định atomic theoADR.

24. Response exactsettings+acceptedCount, không serialize applicantPII không cần thiết.

25. Reverse mapping fields lấy Group và countactualtransition.

26. SSE chỉ saucommit; transportfail không undo đổiPrivate hoặc autoaccept.

27. FE clear dirty và refresh quyền, stalepost từtrướcPrivate chỉ được đọc bản đã tải, không fetch thêm dữ liệu cấm.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-002 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M3 | Private→Public không câu hỏi khiến nhóm thành vào ngay | E1.1 | FR-M11-02.02, FR-M11-02.07, FR-M11-02.14, BR-M11-32, FR-M11-06.02, FR-M11-06.04, BR-M11-07, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | user-choice | M3 | Bỏ câu hỏi của Public khiến nhóm thành vào ngay | E2.1 | FR-M11-02.02, FR-M11-02.07, FR-M11-02.14, BR-M11-32, FR-M11-06.02, FR-M11-06.04, BR-M11-07, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E3 | user-choice | M3 | Owner chỉ đổi Câu hỏi=Bạn muốn ôn phần nào? | E3.1 | FR-M11-02.07, FR-M11-02.08, FR-M11-02.14, BR-M11-08, BR-M11-32, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E4 | user-choice | M3 | Owner chỉ đổi Duyệt trước=Bật | E4.1 | FR-M11-02.05, FR-M11-02.15, BR-M11-18, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E5 | user-choice | M3 | Owner chỉ đổi Ẩn danh=Bật | E5.1 | FR-M11-02.06, FR-M11-12.07, BR-M11-16, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M3 | Owner lưu tên trống rồi sửa | E6.1 | FR-M11-02.11, BR-M11-31, FR-M11-02.01, FR-M11-02.02 |
| E7 | system | M3 | Owner lưu tên101 chữ A rồi sửa | E7.1 | FR-M11-02.11, BR-M11-31, FR-M11-02.01, FR-M11-02.02 |
| E8 | system | M3 | Owner lưu mô tả501 chữ B rồi sửa | E8.1 | FR-M11-02.11, BR-M11-31, FR-M11-02.01, FR-M11-02.02 |
| E9 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E9.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E10 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E10.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E11 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E11.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E12 | system | M4 | Tại lúc lưu, nhóm đang Bị khóa (từ lúc đọc hoặc chuyển sau đó) hoặc cờ Group đã Tắt với người không ADMIN | E12.1 | FR-M11-16.07, FR-M11-17.01, FR-M11-17.08, BR-M11-28, BR-M11-29 |
| E13 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Owner; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M11-02.01, FR-M11-02.02, FR-M11-17.03, FR-M10-12.08, FR-M11-02.09, FR-M11-02.10, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M11-02.05, FR-M11-02.06, FR-M11-02.07, FR-M11-02.08, BR-M11-31, FR-M11-02.03, FR-M11-02.04, FR-M11-02.11, FR-M11-02.12, FR-M11-02.13, FR-M11-02.14, FR-M11-02.15, BR-M11-08, BR-M11-15, BR-M11-16, BR-M11-18, BR-M11-32 |
| E14 | system | M1 | ACT-010 — Bình Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-010; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M11-02.09, FR-M11-02.10, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E15 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E15.1 | FR-M11-02.09, FR-M11-02.10, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E16 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E16.1 | FR-M11-02.09, FR-M11-02.10, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E17 | system | M1 | ACT-007 — Hòa ADMIN không Owner yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E17.1 | FR-M11-02.09, FR-M11-02.10, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 | Settings thành vào ngay: tất cả pending→APPROVED+Member+notices atomic; bài chờ không đổi. |
| E2 | 200 | Settings thành vào ngay: tất cả pending→APPROVED+Member+notices atomic; bài chờ không đổi. |
| E3 | 200 | Chỉ cài đặt tương ứng đổi; question-only/preApproval/anonymous không tự nhận requests hoặc xả bài chờ. |
| E4 | 200 | Chỉ cài đặt tương ứng đổi; question-only/preApproval/anonymous không tự nhận requests hoặc xả bài chờ. |
| E5 | 200 | Chỉ cài đặt tương ứng đổi; question-only/preApproval/anonymous không tự nhận requests hoặc xả bài chờ. |
| E6 | 400 → sửa →200 | Field invalid no-write, giữ form; gửi lại recheck toàn bộ quyền/state, không partial settings. |
| E7 | 400 → sửa →200 | Field invalid no-write, giữ form; gửi lại recheck toàn bộ quyền/state, không partial settings. |
| E8 | 400 → sửa →200 | Field invalid no-write, giữ form; gửi lại recheck toàn bộ quyền/state, không partial settings. |
| E9 | 503 | GroupOFF nonADMIN chặn read/write, không làm bù. |
| E10 | 404 | Deleted/HIDDEN không settings hoặc nội dung leak. |
| E11 | 409 hoặc503 theo current guard | LOCKED hoặc cờOFF lúc lưu chặn trước mutation; UI giữ draft, reload quyền. |
| E12 | 409 hoặc503 theo current guard | LOCKED hoặc cờOFF lúc lưu chặn trước mutation; UI giữ draft, reload quyền. |
| E13 | 200 | ADMIN đúngOwner qua cờOFF, vẫn không quaLOCKED/hierarchy. |
| E14 | 403 | GroupMod/Member/outsider/ADMIN khôngOwner không sửa, no writes. |
| E15 | 403 | GroupMod/Member/outsider/ADMIN khôngOwner không sửa, no writes. |
| E16 | 403 | GroupMod/Member/outsider/ADMIN khôngOwner không sửa, no writes. |
| E17 | 403 | GroupMod/Member/outsider/ADMIN khôngOwner không sửa, no writes. |

### SC-M11-002 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner; tên không trống ≤100, mô tả ≤500, tối đa một câu hỏi, lưu đúng các giá trị tại T. Private áp yêu cầu mới: người ngoài đang đọc bản tải 09:55 chỉ đọc bản hiện sẵn, không bình luận/vote/báo cáo; tải feed/tìm sau T không trả bài, tải lại/link/bookmark/thông báo báo “Nội dung không tồn tại”. Duyệt trước mới chỉ áp bài gửi sau T, P-wait vẫn chờ. P-old vẫn ẩn danh, bài mới không chọn ẩn danh. Câu hỏi mới chỉ áp yêu cầu mới; R1/R2 vẫn chờ vì chưa thành vào ngay. Trả thông tin/cài đặt mới. Dữ liệu kết quả theo bước: CLB Toán 11/Cùng giải bài/Private/false/false/Mục tiêu học tập của bạn?; P-old ẩn danh; P-wait/R1/R2 giữ trạng thái |
| E1.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner/không Khóa, lưu Public không câu hỏi. AUT001 chấp nhận ngay mọi R1/R2 đang Chờ duyệt; Phúc/Xuân trở thành Member với joinAt=T, thông báo ứng dụng cho từng người gửi. Trả cấu hình mới và kết quả nhận yêu cầu; không duyệt từng R theo SC010 hoặc nhả P-wait. Dữ liệu kết quả theo bước: N11 Public/question trống; R1/R2→Đã chấp nhận; U-P/U-X→Member tại T; P-wait vẫn chờ; duyệt trước/ẩn danh giữ |
| E2.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner/không Khóa, lưu Public không câu hỏi. AUT001 chấp nhận ngay mọi R1/R2 đang Chờ duyệt; Phúc/Xuân trở thành Member với joinAt=T, thông báo ứng dụng cho từng người gửi. Trả cấu hình mới và kết quả nhận yêu cầu; không duyệt từng R theo SC010 hoặc nhả P-wait. Dữ liệu kết quả theo bước: N11 Public/question trống; R1/R2→Đã chấp nhận; U-P/U-X→Member tại T; P-wait vẫn chờ; duyệt trước/ẩn danh giữ |
| E3.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/không Khóa, lưu đúng trường Câu hỏi; chỉ áp yêu cầu mới; R1/R2 đang chờ không tự chấp nhận; không tự ghi phiên bản câu hỏi cũ (GAP002). Trả giá trị đã lưu. Dữ liệu kết quả theo bước: Câu hỏi=Bạn muốn ôn phần nào?; không đặt thêm câu hỏi thứ hai/cấu hình khác |
| E4.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/không Khóa, lưu đúng trường Duyệt trước; chỉ áp bài gửi sau T; P-wait đã chờ vẫn chờ, không xử lý lại bài cũ. Trả giá trị đã lưu. Dữ liệu kết quả theo bước: Duyệt trước=Bật; không đặt thêm câu hỏi thứ hai/cấu hình khác |
| E5.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/không Khóa, lưu đúng trường Ẩn danh; cho lựa chọn ẩn danh từng bài mới, bài cũ không bị đổi lựa chọn. Trả giá trị đã lưu. Dữ liệu kết quả theo bước: Ẩn danh=Bật; không đặt thêm câu hỏi thứ hai/cấu hình khác |
| E9.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E10.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E11.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E12.1 | REJECTED | Hệ thống kiểm lại điều kiện hiện tại; nếu cờ Tắt từ chối đúng thông báo “Hệ thống đang bận, vui lòng thử lại sau”, nếu Khóa từ chối hành vi đã bị chặn. Không dùng lần đọc trước để hoàn tất thay đổi. Dữ liệu kết quả theo bước: Không có thay đổi được yêu cầu của lần lưu này; trạng thái hiện tại giữ |
| E13.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner; tên không trống ≤100, mô tả ≤500, tối đa một câu hỏi, lưu đúng các giá trị tại T. Private áp yêu cầu mới: người ngoài đang đọc bản tải 09:55 chỉ đọc bản hiện sẵn, không bình luận/vote/báo cáo; tải feed/tìm sau T không trả bài, tải lại/link/bookmark/thông báo báo “Nội dung không tồn tại”. Duyệt trước mới chỉ áp bài gửi sau T, P-wait vẫn chờ. P-old vẫn ẩn danh, bài mới không chọn ẩn danh. Câu hỏi mới chỉ áp yêu cầu mới; R1/R2 vẫn chờ vì chưa thành vào ngay. Trả thông tin/cài đặt mới. Dữ liệu kết quả theo bước: CLB Toán 11/Cùng giải bài/Private/false/false/Mục tiêu học tập của bạn?; P-old ẩn danh; P-wait/R1/R2 giữ trạng thái |
| E14.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E15.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E16.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E17.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M11-001 | Owner lưu cấu hình làm Public không câu hỏi, yêu cầu R1/R2 còn Chờ duyệt | SC002 nhánh nhận ngay: mọi yêu cầu đang chờ→Đã chấp nhận, joinAt=T, thông báo từng người gửi; không tác động bài P-wait. Chỉ sửa câu hỏi hoặc tắt duyệt trước không kích hoạt. | FR-M11-02.14, BR-M11-07, BR-M11-32, BR-M11-37 |
| RULE-M11-001 | Quyền nhóm và tạo nhóm | Mỗi nhóm có một Owner; thứ bậc Owner > Group Mod > Member độc lập ADMIN/MODERATOR/USER hệ thống. Chỉ Owner sửa thông tin/cài đặt, xóa nhóm, bổ nhiệm/giáng Group Mod và kick Group Mod. Owner/Group Mod xét yêu cầu, quản lý chặn, duyệt/gỡ nội dung và kick Member. Tạo cần đăng nhập, tối đa 5 nhóm trong 24 giờ lăn, gồm nhóm đã xóa và cả Admin; đúng 24 giờ trước không còn tính. Không giới hạn tổng sở hữu/tham gia, không leaderboard/reputation riêng hoặc follow nhóm. Bổ nhiệm lại tính thâm niên từ lần mới; không tác động người ngang/cao hơn. | FR-M11-01.01, FR-M11-01.02, FR-M11-01.03, FR-M11-01.04, FR-M11-01.05, FR-M11-01.06, FR-M11-01.07, FR-M11-01.08, FR-M11-01.09, FR-M11-01.10, FR-M11-01.11, FR-M11-01.12, FR-M11-08.01, FR-M11-08.02, FR-M11-08.03, FR-M11-08.04, FR-M11-08.05, FR-M11-08.06, BR-M11-02, BR-M11-03, BR-M11-04, BR-M11-05, BR-M11-06, BR-M11-26, BR-M11-31, BR-M11-33 |
| RULE-M11-003 | Tham gia/yêu cầu/mời/chặn | Public không câu hỏi vào ngay và không thông báo; Public có câu hỏi hoặc Private gửi Chờ duyệt, có câu hỏi bắt buộc trả lời, tối đa một câu hỏi. Người gửi rút của mình→Đã rút. Không trùng Chờ duyệt, sau từ chối gửi mới ngay không hạn lần/cooldown. Chặn mọi cách vào, chặn chuyển yêu cầu Chờ duyệt→Đã từ chối; bỏ chặn chỉ mở cổng lại, không khôi phục yêu cầu/membership. Mọi thành viên mời, link chung không hạn/thu hồi/tạo lại, mời cụ thể chỉ thông báo kèm link, người được mời vẫn đi cổng. Xem danh sách chặn là mục tiêu đọc độc lập, không thay dữ liệu. | FR-M11-04.01, FR-M11-04.02, FR-M11-04.03, FR-M11-04.04, FR-M11-04.05, FR-M11-04.06, FR-M11-04.07, FR-M11-04.08, FR-M11-04.09, FR-M11-04.10, FR-M11-05.01, FR-M11-05.02, FR-M11-05.03, FR-M11-05.04, FR-M11-05.05, FR-M11-05.06, FR-M11-05.07, FR-M11-06.01, FR-M11-06.02, FR-M11-06.03, FR-M11-06.04, FR-M11-06.05, FR-M11-06.06, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-07.01, FR-M11-07.02, FR-M11-07.03, FR-M11-07.04, FR-M11-07.05, BR-M11-03, BR-M11-07, BR-M11-08, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-32, BR-M11-36, BR-M11-37 |
| RULE-M11-006 | Nhóm Khóa/Ẩn/Xóa và cờ Group | Khóa chặn với tất cả, kể cả ADMIN/Owner/Group Mod: đăng bài, bình luận, vote, poll, tham gia, mời; duyệt yêu cầu/bài, nhận/mở queue, gỡ, kick, chặn/bỏ chặn, bổ nhiệm/giáng, sửa thông tin/cài đặt, xóa nhóm, Owner rời. Vẫn đọc theo Public/Private, bookmark, báo cáo, Member/Group Mod tự rời và tự kế nhiệm. Rút yêu cầu và chỉ xem danh sách chặn khi Khóa chưa chốt (GAP004). Cờ Tắt chặn mở nhóm/bài/tương tác/thao tác khác của người không ADMIN với đúng thông báo bận; danh sách/lối vào vẫn hiện theo quyền. Giữ dữ liệu, việc tự làm và kiểm duyệt M08; bật lại không bù thao tác bị chặn. ADMIN chỉ miễn cờ, vẫn chịu quyền nhóm, Private, Khóa và hạn tạo, không tự có vai trò nhóm. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, FR-M11-17.01, FR-M11-17.02, FR-M11-17.03, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07, FR-M10-12.08 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | InstantjoinPublicnoquestion | ApproveallPENDING andnotify, noPostqueuechanges |
| IMP-02 | Onlyquestion/preApproval/anonymous | No unexpectedautoaccept/unmask/queueflush |
| IMP-03 | Public→Private concurrentoutsideraction | Commandchecksnewprivacy; no newprivatebodyfetch |
| IMP-04 | Ownerrole/GroupstatechangesafterGET | PATCHrecheck,403/409/503nowrites |
| IMP-05 | Autoacceptnotice/memberinsertfails | Rollbackwholebatchsettingsandmembers |
| IMP-06 | Concurrentjoinchangesplan | 409beforewrite, reload/replan no skippedpending |
| IMP-07 | ASCIIvalidation/defaults | 400nonpartial; keepform |
| IMP-08 | Creator/link/currentOwner | Creator/linkimmutable, ADMINnotOwnermust403 |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-002: Unicode/trim/questionversion; GAP-SC-M11-007: batch/concurrency/notificationcommit nguồn chưa chốt đầy đủ. Thiết kế chọn requiredwrites atomic theoADR003 và plan/recheck đểlockUser trướcGroup; không tựđóngGAP. Nhiềupending cóchi phílock/notificationbatch cầnđo, không đổi yêu cầu mọi pending thànhmộtbatchgiớihạn. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-002 | NOTE-M11-02; FR-M11-01.08, FR-M11-01.09, FR-M11-02.11, BR-M11-31, BR-M11-08 | SC001/002/007/010: đơn vị Unicode/trim, độ dài câu hỏi/câu trả lời và phiên bản câu hỏi sau sửa chưa chốt. Biên dùng ASCII100/101 và500/501, không tự trim/chặn dài câu hỏi/snapshot câu cũ. | SC-M11-001, SC-M11-002, SC-M11-007, SC-M11-010 | yes | open | - |

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-007 | NOTE-M11-07; FR-M11-10.04, FR-M11-02.14, FR-M11-15.01, BR-M11-37 | SC002/003/017 và các nhánh phát sự kiện: giao dịch/thất bại/thứ tự phát, chấp nhận hàng loạt/đồng thời chưa chốt. Giữ thứ tự chuyển Owner trước khi đưa người cũ ra theo nguồn, không bịa atomicity/rollback/retry/outbox/thông báo lỗi. | SC-M11-002, SC-M11-003, SC-M11-017 | yes | open | - |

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
- 37 link local hợp lệ, không source hash drift.
- 17 E / 15 terminal / 1 AUT; 8 ca IMP dự kiến. Chưa chạy runtime.
