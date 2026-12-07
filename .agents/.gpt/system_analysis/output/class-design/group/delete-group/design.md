# Xóa mềm nhóm — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC-M11-003: Owner chọn xóa→Group.isDeleted=true, mọi nội dung không hiển thị với bất kỳ ai; graph/điểm và quota creator vẫn giữ. Không phải Post soft-delete/restore window.

FR-M11 v1.3 **Đã chốt**; US-M11/SC-M11 **Chờ duyệt**, không tự coi được duyệt khi dùng làm đầu vào. ARCH v0.11 và ADR001/003 quyết định ownership/code hiện hành. Mẫu đại diện được dùng cho độ chi tiết, không copy các contract kỹ thuật cũ. Các endpoint/method/DTO và lựa chọn kỹ thuật dưới đây là đề xuất triển khai trừ phần có evidence source.

- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md)
- [US-M11.md](../../../../../../../docs/specs/us/US-M11.md)
- [FR-M12.md](../../../../../../../docs/specs/fr/FR-M12.md)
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
| SC003/M1 Owner menu Xóa | sub | GroupService.delete(actor,id) |
| SC003/M2 Deleted result | out | GroupDeletionView; /groups refresh |

### SC-M11-003 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-011 | An chọn xóa N11. | An Owner; N11 có nhiều thành viên và nội dung; Chi 20 điểm | M2 | FR-M11-15.01 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Chỉ Owner được xóa, không Bị khóa. Áp xóa mềm UC022: nhóm→Đã xóa, nhóm và mọi nội dung không hiện với bất kỳ ai kể cả thành viên cũ; giữ dữ liệu, giữ điểm từng người (Chi có 20 điểm từ bài vẫn 20). Từ chối mở/tham gia/đăng vào nhóm đã xóa; nhóm vẫn tính vào lịch sử tạo trong 24 giờ nếu còn trong khoảng. Trả kết quả Đã xóa. | N11 Hoạt động→Đã xóa; dữ liệu giữ; Chi20→20; không tạo chức năng khôi phục | END:SUCCESS | FR-M11-15.01, FR-M11-15.02, FR-M11-15.03, FR-M11-15.05, BR-M11-23, FR-M12-02.14, FR-M11-15.04, FR-M11-01.06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id} menu Owner`**. Dùng menu Owner ởSCR-M11-03; GroupSettings có thể dẫn về cùng action, không tạo màn hình xóa riêng. SC003 không mô tả xác nhận bằng password/reason nên không thêm input bắt buộc. Khác luồng Owner cuối cùng rời nhóm có cảnh báo/xác nhận riêng. Pending vô hiệu nút, lỗi giữ trang nếu còn quyền; success chuyển /groups và bỏ cached group/posts khỏi các list hiện tại. Không hiển thị “khôi phục nhóm”, thời hạn7ngày hoặc nút purge.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupDeleteAction {
        +deleteGroupButton Button
        +groupName Text
        +resultStatus StatusLabel
        -initialModel GroupView nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view GroupDeletionView nullable
        +load() Promise~void~
        +deleteGroup(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +getGroup(params) Promise~GroupView~
        +deleteGroup(input) Promise~GroupDeletionView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class GroupDeletionView {
        +id number
        +isDeleted boolean
      }
    }
    GroupDeleteAction --> GroupApi
    GroupApi --> SharedApi
    GroupDeleteAction --> GroupDeletionView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-03--menu--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--menu--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-08--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-08--default--desktop--dark.dc.html): 9 button, 6 input/select/textarea.
- [SCR-M11-08--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-08--default--desktop.dc.html): 9 button, 6 input/select/textarea.
- [SCR-M11-08--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-08--locked--desktop.dc.html): 9 button, 6 input/select/textarea.
- [SCR-M11-08--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-08--validation--desktop.dc.html): 9 button, 6 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

GroupService chỉ softDelete Group.isDeleted, không gọi PostRepository/Statistics/FileStorage hoặc Notification tạo sự kiện xóa nhóm chưa có nguồn. Group read policy của mọi caller phải lọc group deleted, kể cả staff/tác giả/thành viên cũ. creator/members/posts/points giữ nguyên; không cascade cross-module.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupController {
        +delete(actor,id) ApiResponse~GroupDeletionView~
      }
    }
    namespace Service {
      class GroupService {
        <<interface>>
        +delete(actor,id) GroupDeletionView
      }
      class GroupServiceImpl {
        +delete(actor,id) GroupDeletionView
      }
    }
    namespace Policy {
      class UserActionService {
        +lockAndRequire(actor,action) ActorGrant
      }
      class GroupPermissions {
        +requireOwnerWrite(actor,group,role) void
      }
      class GroupMapper {
        +deleted(group) GroupDeletionView
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(id) Optional~Group~
        +flush() void
      }
      class GroupMemberRepository {
        +findRole(groupId,userId) Optional~GroupRole~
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
        +softDelete() boolean
      }
    }
    GroupController --> GroupService
    GroupServiceImpl ..|> GroupService
    GroupServiceImpl --> GroupRepository
    GroupServiceImpl --> GroupMemberRepository
    GroupServiceImpl --> UserActionService
    GroupServiceImpl --> GroupPermissions
    GroupServiceImpl --> GroupMapper
    GroupRepository --> Group
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type GroupDeletionView={id:number;isDeleted:true}
```
DELETE `/api/v1/groups/{id}`:200 envelope withview (không204+JSON);401no proof;403nonOwner;404missing/deleted/HIDDEN;409LOCKED;503GroupOFFnonADMIN. Read prerequisite GETGroup đi theo view-group, không endpoint public cung cấp fullgraph để xóa.

Query currentrole từ group_members `(group_id,user_id)`; Grouprowlock cùngmọi membership/settingswrite. Mutation duy nhất `Group.isDeleted=true`; source khôngGroup.deletedAt/isPermanent/restoredAt. Không đổi creator nên quota countcreator24h vẫn tính. No `PostService.purgeExpiredSoftDeletes`, không bookmarkcleanup/Statisticsdeduct hoặc FileStorage.delete. Group deleted lọc cả Group/Post/Comment/attachment/context thường, không staff blanketbypass.

UI returnedid/isDeleted từGroup; không trả nội dung giữ lại hoặc inviteLink trongack. Source không cho khôi phục nhóm, không tự biến link mời thành đường restore.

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

1. Owner xác nhận xóa; hủy trên UI không gửi mutation. Không thêm mật khẩu/lý do bắt buộc ngoài SC. Actor lấy từ principal.
2. User owner kiểm phiên trước Group lock; Group owner recheck Owner hiện tại, cờ Group, deleted/HIDDEN/LOCKED. ADMIN không tự có quyền xóa nhóm hoặc vượt LOCKED.
3. Chỉ đặt Group.isDeleted=true. Giữ graph membership, requests, bài/bình luận, file, trạng thái đăng và điểm; không cascade delete hoặc chuyển bài thành DELETED.
4. Commit rồi trả acknowledgment. Các read/command sau phải áp lifecycle hiện tại; dữ liệu đã tải trước đó không thể thu hồi. Không bịa thông báo xóa nhóm nếu BR37 không đặt ra.
5. Soft delete bảo toàn nguồn và FK nhưng mọi query phải lọc lifecycle; hard delete đơn giản ở query nhưng vi phạm giữ graph/điểm. GAP007 giữ các tương tác concurrency/transaction cần chốt, không tự mở lại nhóm đã xóa.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupDeleteAction
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id} menu Owner
    P->>P: capture route and auth epoch
    P->>A: getGroup(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id
    S-->>H:200 GroupView or typed rejection
    H-->>A: numeric envelope
    A-->>P: GroupView
    alt Xóa nhóm
    U->>P: Xóa nhóm
    P->>P: validate and capture EmptyCommand
    P->>A: deleteGroup(input)
    A->>H: apiFetch deleteGroup
    H->>S: DELETE /api/v1/groups/id
    S-->>H: GroupDeletionView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: GroupDeletionView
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
    participant S as GroupServiceImpl
    participant U as UserActionService
    participant R as GroupRepository
    participant M as GroupMemberRepository
    participant P as GroupPermissions
    participant G as Group
    participant MAP as GroupMapper
    C->>S: delete(actor,id)
    S->>U: lockAndRequire(actor,DELETE_GROUP)
    S->>R: findByIdForUpdate(id)
    R-->>S: current Group
    S->>M: findRole(groupId,actorId)
    M-->>S: role or none
    S->>P: requireOwnerWrite(actor,group,role)
    break Authority or state denied
    S-->>C:401/403/404/409/503
    end
    S->>G: softDelete()
    S->>R: flush()
    S->>MAP: deleted(group)
    MAP-->>S: new GroupDeletionView
    S-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. DELETE không body role/state/reason; actor principalverified.

2. Current actor/cờ, ADMIN chỉ exemptionGroupOFF; User trướcGroup.

3. Deleted hoặcHIDDEN404; không trả alreadydeleted entity cho actor không có quyền.

4. Clock không dùng7day choGroup, không draftdeletedAt field nguồnkhôngcó.

5. CurrentOwner qua membership, không dùng creator equality đểchoOwnercũ xóa.

6. ADMIN/MODERATOR không thay role nhóm.

7. NonOwner403, LOCKED409 kểcảADMIN; trước mutate.

8. No-write, không cascade/note/points hoặc nửa transaction.

9. isDeleted=false→true, giữmodState/privacy/link/creator/members/graph; khôngtạo thờiđiểm purge.

10. One-rowwrite, failure rollback; không DELETE children hoặcđặtPost.publishStateDELETED.

11. Dựng DTO id/isDeleted, không expose graph đãẩn.

12. Không provider hoặc implicit User/points update.

13. Mọi subsequentread qua Grouppolicy bịchặn; cache/FE khôngtạo lạiGroup bằng response cũ.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-003 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E1.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E2 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E2.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E3 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E3.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E4 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Owner; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E4.1 | FR-M11-15.01, FR-M11-17.03, FR-M10-12.08, FR-M11-15.02, FR-M11-15.03, FR-M11-15.05, BR-M11-23, FR-M12-02.14, FR-M11-15.04, FR-M11-01.06, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-27, BR-M11-28, BR-M11-29 |
| E5 | system | M1 | ACT-010 — Bình Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-010; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M11-15.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M11-15.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E7 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-15.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M1 | ACT-007 — Hòa ADMIN không Owner yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-15.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 503 | GroupOFF nonADMIN giữnguyên, khônglàmbù. |
| E2 | 404 | Deleted/HIDDEN khôngmở/xóa lại, không nội dung leak. |
| E3 | 409 | LOCKED khôngxóa kểcảOwner/ADMIN. |
| E4 | 200 | ADMINđúngOwner qua cờ nhưng vẫnstate/hierarchyguards. |
| E5 | 403 | GroupMod khôngxóa. |
| E6 | 403 | Member khôngxóa. |
| E7 | 403 | Outsider khôngxóa. |
| E8 | 403 | ADMINkhôngOwner khôngxóa. |

### SC-M11-003 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Chỉ Owner được xóa, không Bị khóa. Áp xóa mềm UC022: nhóm→Đã xóa, nhóm và mọi nội dung không hiện với bất kỳ ai kể cả thành viên cũ; giữ dữ liệu, giữ điểm từng người (Chi có 20 điểm từ bài vẫn 20). Từ chối mở/tham gia/đăng vào nhóm đã xóa; nhóm vẫn tính vào lịch sử tạo trong 24 giờ nếu còn trong khoảng. Trả kết quả Đã xóa. Dữ liệu kết quả theo bước: N11 Hoạt động→Đã xóa; dữ liệu giữ; Chi20→20; không tạo chức năng khôi phục |
| E1.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E2.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E3.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E4.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Chỉ Owner được xóa, không Bị khóa. Áp xóa mềm UC022: nhóm→Đã xóa, nhóm và mọi nội dung không hiện với bất kỳ ai kể cả thành viên cũ; giữ dữ liệu, giữ điểm từng người (Chi có 20 điểm từ bài vẫn 20). Từ chối mở/tham gia/đăng vào nhóm đã xóa; nhóm vẫn tính vào lịch sử tạo trong 24 giờ nếu còn trong khoảng. Trả kết quả Đã xóa. Dữ liệu kết quả theo bước: N11 Hoạt động→Đã xóa; dữ liệu giữ; Chi20→20; không tạo chức năng khôi phục |
| E5.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E6.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E7.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E8.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| RULE-M11-006 | Nhóm Khóa/Ẩn/Xóa và cờ Group | Khóa chặn với tất cả, kể cả ADMIN/Owner/Group Mod: đăng bài, bình luận, vote, poll, tham gia, mời; duyệt yêu cầu/bài, nhận/mở queue, gỡ, kick, chặn/bỏ chặn, bổ nhiệm/giáng, sửa thông tin/cài đặt, xóa nhóm, Owner rời. Vẫn đọc theo Public/Private, bookmark, báo cáo, Member/Group Mod tự rời và tự kế nhiệm. Rút yêu cầu và chỉ xem danh sách chặn khi Khóa chưa chốt (GAP004). Cờ Tắt chặn mở nhóm/bài/tương tác/thao tác khác của người không ADMIN với đúng thông báo bận; danh sách/lối vào vẫn hiện theo quyền. Giữ dữ liệu, việc tự làm và kiểm duyệt M08; bật lại không bù thao tác bị chặn. ADMIN chỉ miễn cờ, vẫn chịu quyền nhóm, Private, Khóa và hạn tạo, không tự có vai trò nhóm. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, FR-M11-17.01, FR-M11-17.02, FR-M11-17.03, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07, FR-M10-12.08 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Owner normaldelete | isDeletedtrue, graphretained,no pointschange |
| IMP-02 | Creator quotaafterdelete | Stillcountwithin24h |
| IMP-03 | NonOwner/adminnotOwner | 403beforewrite |
| IMP-04 | LOCKED/adminOwner | 409, no flagexemptionforlock |
| IMP-05 | Everyreadpath | No group/post/comment/file leak evenoldmembers |
| IMP-06 | Failurecommit | Noack/no partialstate |
| IMP-07 | Noextraeffects | No purge/restoredeadline/notice/sourcepointsdeduct |

## 11. Quyết định, trade-off, dependency và source GAP

Giữ GAP-SC-M11-007 ởphạmvifailure và thứtựsideeffectliênmodule. Thiết kế xóaGroup không cócascade/notificationđểtựphátsinh. One-rowdeleteđúngretentionnhưngrequiresharedreadpolicyởmọipath; reviewinterface GroupPostPolicy vớiPost/discovery/notification khi code. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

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
| `docs/specs/fr/FR-M12.md` | 7aa660866cf625220db602509c93775b713fb26e568cc1d9df2d9aaa399f2430 |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java` | 7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java` | 19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |

<!-- group-qa:completed -->

### Tự review kỹ thuật07/12/2026

- 4 Mermaid/4 SVG render/check đạt; nền trắng, đã preview trên nền tối.
- 2 sequence authored check đạt, diễn giải1..N theo đúng message; operation/owner/constructor/transaction đã đối chiếu.
- 39 link local hợp lệ, không source hash drift.
- 8 E / 9 terminal / 0 AUT; 7 ca IMP dự kiến. Chưa chạy runtime.
