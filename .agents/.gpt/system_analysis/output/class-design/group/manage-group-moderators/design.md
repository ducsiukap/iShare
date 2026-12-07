# Bổ nhiệm và giáng Group Mod — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC014/015: Owner chọn thành viên, bổ nhiệm hoặc giáng Group Mod. Giữ joinedAt và lịch thâm niên đúng lần gần nhất; không đổi vai trò hệ thống hoặc chuyển Owner.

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
| Member list/role | out | Tái sử dụng view-members |
| Bổ nhiệm/giáng row action | sub | GroupRoleWorkflow.setRole→MembershipService |
| role/modAppointedAt mới | out | MembershipMapper.role |

### SC-M11-014 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-011 | An mở chức năng bổ nhiệm Group Mod trong N11. | An Owner N11; hành vi=Bổ nhiệm | M2 | FR-M11-08.01 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner, không Khóa; mở UC006/023 trả thành viên kèm vai trò để Owner chọn. | An Owner, Bình Group Mod bổ nhiệm 01/09/2026 09:00+07, Dũng Group Mod bổ nhiệm lại 20/10/2026 09:00+07 (lần trước không tính), Chi Member vào 01/08/2026, Lan Member vào 01/07/2026. Đây là snapshot chuẩn, từng chức năng có thể thay dữ liệu đích ghi ngay tại bước. | M3 | FR-M11-08.05, FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| M3 | ACT-011 | An chọn Chi và yêu cầu bổ nhiệm. | Chi Member; N11; T | M4 | FR-M11-08.01 |
| M4 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/đích đúng Member thuộc nhóm, không Khóa. Chuyển Chi→Group Mod. Ghi thời điểm bổ nhiệm lần này=T để tính thâm niên, kể cả từng bị giáng; gửi thông báo trong ứng dụng cho Chi. Trả kết quả bổ nhiệm. | Chi Member→Group Mod; appointedAt=T; recipient=Chi | END:SUCCESS | FR-M11-08.01, FR-M11-08.03, FR-M11-11.06, BR-M11-05, BR-M11-06, BR-M11-26, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

### SC-M11-015 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-011 | An mở chức năng giáng Group Mod trong N11. | An Owner N11; hành vi=Giáng | M2 | FR-M11-08.02 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner, không Khóa; mở UC006/023 trả thành viên kèm vai trò để Owner chọn. | An Owner, Bình Group Mod bổ nhiệm 01/09/2026 09:00+07, Dũng Group Mod bổ nhiệm lại 20/10/2026 09:00+07 (lần trước không tính), Chi Member vào 01/08/2026, Lan Member vào 01/07/2026. Đây là snapshot chuẩn, từng chức năng có thể thay dữ liệu đích ghi ngay tại bước. | M3 | FR-M11-08.05, FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| M3 | ACT-011 | An chọn Bình và yêu cầu giáng. | Bình Group Mod; N11; T | M4 | FR-M11-08.02 |
| M4 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/đích đúng Group Mod thuộc nhóm, không Khóa. Chuyển Bình→Member. Không gửi thông báo cho người bị giáng; nếu bổ nhiệm lại thì thâm niên tính từ lần mới, không cộng lần cũ. Trả kết quả giáng. | Bình Group Mod→Member; không thông báo giáng | END:SUCCESS | FR-M11-08.02, FR-M11-08.06, FR-M11-11.06, BR-M11-05, BR-M11-06, BR-M11-26, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id}/members Owner menu`**. Dùng SCR-M11-05 Owner row menu, không nút đổi systemRole hay chuyển Owner trong cùng form. Người xem khác có thể đọc members theo luồng riêng nhưng không có controls này. Sau success cập nhật role rồi tải lại list/cursor; không tự tính modAppointedAt trên FE. Repeated promote của target đã là Mod bị409, không reset thâm niên. Không thêm lý do giáng hoặc thông báo giáng ngoài nguồn.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupMemberRoleAction {
        +memberRows UserRowList
        +appointButtons ButtonList
        +demoteButtons ButtonList
        +roleLabels StatusLabelList
        -targetUserId number nullable
        -rowPending IdSet
        -initialModel GroupMemberPage nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view GroupRoleView nullable
        +load() Promise~void~
        +appointGroupMod(input) Promise~void~
        +demoteGroupMod(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +listMembers(params) Promise~GroupMemberPage~
        +appointGroupMod(input) Promise~GroupRoleView~
        +demoteGroupMod(input) Promise~GroupRoleView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class GroupRoleView {
        +memberId number
        +userId number
        +role GroupRole
        +joinedAt string
        +modAppointedAt string nullable
      }
    }
    GroupMemberRoleAction --> GroupApi
    GroupApi --> SharedApi
    GroupMemberRoleAction --> GroupRoleView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-05--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--owner--desktop.dc.html): 17 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

GroupRoleWorkflow bao MembershipService và required notice trong transaction. Chỉ Member↔GroupMod; Owner transfer ở luồng leave/succession riêng. Source chỉ role/joinedAt/modAppointedAt, không User.role mutation. Target phải còn đúng source role, không dùng desired-state no-op để sửa timestamp. Không tự nhả holder bài chờ khi demote: quyền xử lý kiểm hiện tại và timeout theo queue, phần giao nhau còn GAP006.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupMemberController {
        +setRole(actor,gid,uid,request) ApiResponse~GroupRoleView~
      }
    }
    namespace Service {
      class MembershipService {
        <<interface>>
        +setGroupModerator(actor,gid,uid,desiredRole) RoleTransition
      }
      class MembershipServiceImpl {
        +setGroupModerator(actor,gid,uid,desiredRole) RoleTransition
      }
    }
    namespace Workflow {
      class GroupRoleWorkflow {
        +setRole(actor,gid,uid,desiredRole) GroupRoleView
      }
    }
    namespace Policy {
      class UserActionService {
        +lockActorAndTarget(actor,uid) UserReferenceMap
      }
      class GroupPermissions {
        +requireOwnerRoleChange(actor,group,actorMember,target) void
      }
      class NotificationService {
        +recordGroupModAppointed(context) NoticeReceipt
        +pushAfterCommit(receipts) void
      }
      class MembershipMapper {
        +role(transition) GroupRoleView
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(gid) Optional~Group~
      }
      class GroupMemberRepository {
        +findByGroupAndUserForUpdate(gid,uid) Optional~GroupMember~
        +flush() void
      }
    }
    namespace Entities {
      class GroupMember {
      +leftAt Instant nullable proposed
        +id Long
        +role GroupRole
        +joinedAt Instant
        +modAppointedAt Instant nullable
        +user User
        +group Group
        +GroupMember(role,joinedAt,modAppointedAt,user,group)
        +appointModerator(now) void
        +demoteModerator() void
      }
    }
    MembershipServiceImpl ..|> MembershipService
    MembershipServiceImpl --> GroupRepository
    MembershipServiceImpl --> GroupMemberRepository
    GroupMemberController --> GroupRoleWorkflow
    GroupRoleWorkflow --> UserActionService
    GroupRoleWorkflow --> MembershipService
    MembershipServiceImpl --> GroupPermissions
    GroupRoleWorkflow --> NotificationService
    GroupRoleWorkflow --> MembershipMapper
    GroupMemberRepository --> GroupMember
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type AppointGroupModRequest={role:'GROUP_MOD'}
type DemoteGroupModRequest={role:'MEMBER'}
type GroupRoleView={memberId:number;userId:number;role:'GROUP_MOD'|'MEMBER';joinedAt:string;modAppointedAt:string|null}
```
PUT `/api/v1/groups/{gid}/members/{userId}/role` body role:200view;400unsupportedrole;401;403nonOwner;404Group/targetmissing/deleted/HIDDEN;409LOCKED/wrong-source-role;503OFFnonADMIN. GET prerequisite members dùng luồng view-members, không nâng quyền mutation vì đọc được.

GroupMember source role/joinedAt/modAppointedAt/user/group. Promote chỉ MEMBER→GROUP_MOD và timestampnow; demote chỉ GROUP_MOD→MEMBER, clear timestamp. Không ghi creator/User.role/Group owner FK giả. Row lookup đúng(group,user), Group lock serialize kick/leave/succession/promotion. ModAppointedAt nhận giá trị mới ở mỗi appointment thực sự, không tái dùng lịch sử cũ hoặc joinedAt.

NotificationGROUP_MOD_APPOINTED chỉ cho target lúc promote. Demote không notification; User profile/badge/points không đổi. Không auto-release Post.groupHolder chỉ vì demote khi nguồn chưa chốt; quyền target sau demote không còn đủ để claim/approve/reject, vẫn theo queue lease/current-role policy.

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

1. Owner chọn MEMBER để bổ nhiệm hoặc GROUP_MOD để gỡ quyền. Desired role chỉ GROUP_MOD/MEMBER; endpoint này không chuyển Owner hoặc đổi User.role.
2. User locks rồi Group lock, kiểm lại Owner của actor và membership hiện hành của target. Sai source role trả409, không reset timestamp bằng desired-state retry.
3. Bổ nhiệm đặt role=GROUP_MOD, modAppointedAt=now và giữ joinedAt. Gỡ quyền đặt MEMBER, clear modAppointedAt; lần bổ nhiệm sau bắt đầu thâm niên mới.
4. Chỉ bổ nhiệm thật ghi GROUP_MOD_APPOINTED cho target, cùng transaction. Gỡ quyền không tự phát sinh notice. Notice persist lỗi rollback role/time; SSE sau commit.
5. Không tự nhả holder bài khi mất role; quyền tại quyết định phải recheck, giao nhau đang chờ giữ GAP006. Lưu appointment timestamp trực tiếp dễ chọn thâm niên hiện hành nhưng không có lịch sử bổ nhiệm đầy đủ; thêm history entity vượt source nên chưa làm.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupMemberRoleAction
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id}/members Owner menu
    P->>P: capture route and auth epoch
    P->>A: listMembers(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/members
    S-->>H:200 GroupMemberPage or typed rejection
    H-->>A: numeric envelope
    A-->>P: GroupMemberPage
    alt Bổ nhiệm Group Mod
    U->>P: Bổ nhiệm Group Mod
    P->>P: validate and capture AppointGroupModRequest
    P->>A: appointGroupMod(input)
    A->>H: apiFetch appointGroupMod
    H->>S: PUT /api/v1/groups/id/members/userId/role
    S-->>H: GroupRoleView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: GroupRoleView
    else Giáng về Member
    U->>P: Giáng về Member
    P->>P: validate and capture DemoteGroupModRequest
    P->>A: demoteGroupMod(input)
    A->>H: apiFetch demoteGroupMod
    H->>S: PUT /api/v1/groups/id/members/userId/role
    S-->>H: GroupRoleView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: GroupRoleView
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
    participant C as GroupMemberController
    participant W as GroupRoleWorkflow
    participant U as UserActionService
    participant S as MembershipServiceImpl
    participant R as GroupRepository
    participant M as GroupMemberRepository
    participant P as GroupPermissions
    participant E as GroupMember
    participant N as NotificationService
    participant MAP as MembershipMapper
    C->>W: setRole(actor,gid,uid,desiredRole)
    W->>U: lockActorAndTarget(actor,uid)
    W->>S: setGroupModerator(actor,gid,uid,desiredRole)
    S->>R: findByIdForUpdate(gid)
    S->>M: findByGroupAndUserForUpdate(gid,actorId)
    S->>M: findByGroupAndUserForUpdate(gid,targetId)
    S->>P: requireOwnerRoleChange(actor,group,actorMember,target)
    break Target not in required source role
    S-->>W:409 no transition
    W-->>C:409 typed rejection
    end
    alt Promote MEMBER to GROUP_MOD
    S->>E: appointModerator(now)
    else Demote GROUP_MOD to MEMBER
    S->>E: demoteModerator()
    end
    S->>M: flush()
    S-->>W: RoleTransition
    opt Actual appointment
    W->>N: recordGroupModAppointed(context)
    N-->>W: NoticeReceipt
    end
    W->>MAP: role(transition)
    MAP-->>W: GroupRoleView
    W->>N: pushAfterCommit(receipts)
    W-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. DTO chỉ GROUP_MOD hoặc MEMBER; OWNER/systemRole không hợp lệ400.

2. Sorted User IDs, current actor proof/cờ; không đổi User.role/status.

3. Jointx, Membership owner điều phối data của mình.

4. Deleted/HIDDEN404, LOCKED409, OFFnonADMIN503 trước mutation.

5. Current Owner của đúnggroup, creator không là authority.

6. Target membership hiện tại, missing404; source role phải khớp command.

7. NonOwner403 kể cả ADMIN, không tác động Owner/self hoặc đổi thành Owner qua endpoint này.

8. Promote đã là GROUP_MOD/demote đã là MEMBER không được reset timestamp hoặc notice lặp.

9. Không ghi role/time/notice; UI reload target hiện tại.

10. role=GROUP_MOD,modAppointedAt=Clock sau lock; joinedAt giữ nguyên.

11. role=MEMBER,modAppointedAt=null; thâm niên cũ không cộng ở lần bổ nhiệm sau.

12. Managed update cùngtx, không newGroupMember hoặc xóa target row.

13. Nêu before/after và actual appointment, scalar context cho notice/mapper.

14. GROUP_MOD_APPOINTED in-app cho target, required write cùng transaction.

15. Lỗi persist rollback role/timestamp; demote không gọi notice.

16. Map memberId/userId/role/joinedAt/modAppointedAt theo source fields.

17. Không trả system role thay group role hoặc fake appointment time.

18. SSE sau commit, không giữ Group lock khi transport.

19. FE refresh quyền/list; target giữ bài chờ phải kiểm currentrole trước action, không tự release ngoài source.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-014 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M4 | Đích đã không còn thuộc vai trò nguồn Member tại lúc xử lý | E1.1 | FR-M11-08.01, FR-M11-08.02, BR-M11-05, BR-M11-06 |
| E2 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E2.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E3 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E3.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E4 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E4.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E5 | system | M4 | Tại lúc lưu, nhóm đang Bị khóa (từ lúc đọc hoặc chuyển sau đó) hoặc cờ Group đã Tắt với người không ADMIN | E5.1 | FR-M11-16.07, FR-M11-17.01, FR-M11-17.08, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Owner; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M11-08.01, FR-M11-17.03, FR-M10-12.08, FR-M11-08.05, FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M11-08.03, FR-M11-11.06, BR-M11-05, BR-M11-26, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |
| E7 | system | M1 | ACT-010 — Bình Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-010; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-08.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M1 | ACT-009 — Lan Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-08.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-08.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-007 — Hòa ADMIN không Owner yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-08.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 409 | Source role đã đổi: không mutation/timestamp/notice. |
| E2 | 503 | OFF nonADMIN chặn chức năng. |
| E3 | 404 | Deleted/HIDDEN không thực hiện. |
| E4 | 409/503 current guard | LOCKED/cờ đổi lúc lưu, không dùng grant từ list. |
| E5 | 409/503 current guard | LOCKED/cờ đổi lúc lưu, không dùng grant từ list. |
| E6 | 200 | ADMIN đúng Owner qua cờ, vẫn đúng source role; notice chỉ bổ nhiệm. |
| E7 | 403 | GroupMod/Member/outsider/ADMIN không Owner không đổi role. |
| E8 | 403 | GroupMod/Member/outsider/ADMIN không Owner không đổi role. |
| E9 | 403 | GroupMod/Member/outsider/ADMIN không Owner không đổi role. |
| E10 | 403 | GroupMod/Member/outsider/ADMIN không Owner không đổi role. |

### SC-M11-014 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/đích đúng Member thuộc nhóm, không Khóa. Chuyển Chi→Group Mod. Ghi thời điểm bổ nhiệm lần này=T để tính thâm niên, kể cả từng bị giáng; gửi thông báo trong ứng dụng cho Chi. Trả kết quả bổ nhiệm. Dữ liệu kết quả theo bước: Chi Member→Group Mod; appointedAt=T; recipient=Chi |
| E1.1 | REJECTED | Hệ thống kiểm lại loại đích và không áp chuyển role ngoài điều kiện; không thay vai trò Owner/người ngoài hoặc người đã đổi role. Dữ liệu kết quả theo bước: Đích không còn Member; không đổi vai trò theo lệnh này |
| E2.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E3.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E4.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E5.1 | REJECTED | Hệ thống kiểm lại điều kiện hiện tại; nếu cờ Tắt từ chối đúng thông báo “Hệ thống đang bận, vui lòng thử lại sau”, nếu Khóa từ chối hành vi đã bị chặn. Không dùng lần đọc trước để hoàn tất thay đổi. Dữ liệu kết quả theo bước: Không có thay đổi được yêu cầu của lần lưu này; trạng thái hiện tại giữ |
| E6.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/đích đúng Member thuộc nhóm, không Khóa. Chuyển Chi→Group Mod. Ghi thời điểm bổ nhiệm lần này=T để tính thâm niên, kể cả từng bị giáng; gửi thông báo trong ứng dụng cho Chi. Trả kết quả bổ nhiệm. Dữ liệu kết quả theo bước: Chi Member→Group Mod; appointedAt=T; recipient=Chi |
| E7.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E8.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E9.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E10.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |

### SC-M11-015 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M4 | Đích đã không còn thuộc vai trò nguồn Group Mod tại lúc xử lý | E1.1 | FR-M11-08.01, FR-M11-08.02, BR-M11-05, BR-M11-06 |
| E2 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E2.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E3 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E3.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E4 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E4.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E5 | system | M4 | Tại lúc lưu, nhóm đang Bị khóa (từ lúc đọc hoặc chuyển sau đó) hoặc cờ Group đã Tắt với người không ADMIN | E5.1 | FR-M11-16.07, FR-M11-17.01, FR-M11-17.08, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Owner; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M11-08.02, FR-M11-17.03, FR-M10-12.08, FR-M11-08.05, FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M11-08.06, FR-M11-11.06, BR-M11-05, BR-M11-26, BR-M11-37 |
| E7 | system | M1 | ACT-010 — Dũng Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-010; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-08.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-08.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-08.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 409 | Source role đã đổi: không mutation/timestamp/notice. |
| E2 | 503 | OFF nonADMIN chặn chức năng. |
| E3 | 404 | Deleted/HIDDEN không thực hiện. |
| E4 | 409/503 current guard | LOCKED/cờ đổi lúc lưu, không dùng grant từ list. |
| E5 | 409/503 current guard | LOCKED/cờ đổi lúc lưu, không dùng grant từ list. |
| E6 | 200 | ADMIN đúng Owner qua cờ, vẫn đúng source role; notice chỉ bổ nhiệm. |
| E7 | 403 | GroupMod/Member/outsider/ADMIN không Owner không đổi role. |
| E8 | 403 | GroupMod/Member/outsider/ADMIN không Owner không đổi role. |
| E9 | 403 | GroupMod/Member/outsider/ADMIN không Owner không đổi role. |

### SC-M11-015 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/đích đúng Group Mod thuộc nhóm, không Khóa. Chuyển Bình→Member. Không gửi thông báo cho người bị giáng; nếu bổ nhiệm lại thì thâm niên tính từ lần mới, không cộng lần cũ. Trả kết quả giáng. Dữ liệu kết quả theo bước: Bình Group Mod→Member; không thông báo giáng |
| E1.1 | REJECTED | Hệ thống kiểm lại loại đích và không áp chuyển role ngoài điều kiện; không thay vai trò Owner/người ngoài hoặc người đã đổi role. Dữ liệu kết quả theo bước: Đích không còn Group Mod; không đổi vai trò theo lệnh này |
| E2.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E3.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E4.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E5.1 | REJECTED | Hệ thống kiểm lại điều kiện hiện tại; nếu cờ Tắt từ chối đúng thông báo “Hệ thống đang bận, vui lòng thử lại sau”, nếu Khóa từ chối hành vi đã bị chặn. Không dùng lần đọc trước để hoàn tất thay đổi. Dữ liệu kết quả theo bước: Không có thay đổi được yêu cầu của lần lưu này; trạng thái hiện tại giữ |
| E6.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/đích đúng Group Mod thuộc nhóm, không Khóa. Chuyển Bình→Member. Không gửi thông báo cho người bị giáng; nếu bổ nhiệm lại thì thâm niên tính từ lần mới, không cộng lần cũ. Trả kết quả giáng. Dữ liệu kết quả theo bước: Bình Group Mod→Member; không thông báo giáng |
| E7.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E8.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E9.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M11-005 | Sự kiện nhóm hoặc bài vừa hoàn tất đúng nguồn | Mời→người được mời +link; yêu cầu mới→Owner/các Group Mod; chấp nhận yêu cầu→người gửi; bổ nhiệm→người được bổ nhiệm; kick→người bị kick; kế nhiệm chỉ định/tự động→Owner mới; gỡ→tác giả. Bài đăng/từ chối dùng sự kiện M03/M07, Đã đăng giao mốc embedding M13; không hứa tạo embedding xong khi cờ/lỗi của M13. Không báo khi vào ngay Public, từ chối yêu cầu, giáng. Không email hoặc lời mời chấp nhận riêng; thông báo Private vẫn lọc quyền, preview mời chỉ tên/mô tả/link. Thứ tự/lỗi phát GAP007. Thông báo bài mới cho người theo dõi tác giả theo M07 chỉ ở lần công khai đầu đủ điều kiện, không gửi cho bài ẩn danh hoặc người không có quyền xem. | FR-M11-05.02, FR-M11-06.04, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-08.03, FR-M11-08.06, FR-M11-09.06, FR-M11-10.07, FR-M11-11.07, FR-M11-14.06, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, BR-M07-01, FR-M13-03.01, FR-M07-02.22, BR-M07-23 |
| RULE-M11-001 | Quyền nhóm và tạo nhóm | Mỗi nhóm có một Owner; thứ bậc Owner > Group Mod > Member độc lập ADMIN/MODERATOR/USER hệ thống. Chỉ Owner sửa thông tin/cài đặt, xóa nhóm, bổ nhiệm/giáng Group Mod và kick Group Mod. Owner/Group Mod xét yêu cầu, quản lý chặn, duyệt/gỡ nội dung và kick Member. Tạo cần đăng nhập, tối đa 5 nhóm trong 24 giờ lăn, gồm nhóm đã xóa và cả Admin; đúng 24 giờ trước không còn tính. Không giới hạn tổng sở hữu/tham gia, không leaderboard/reputation riêng hoặc follow nhóm. Bổ nhiệm lại tính thâm niên từ lần mới; không tác động người ngang/cao hơn. | FR-M11-01.01, FR-M11-01.02, FR-M11-01.03, FR-M11-01.04, FR-M11-01.05, FR-M11-01.06, FR-M11-01.07, FR-M11-01.08, FR-M11-01.09, FR-M11-01.10, FR-M11-01.11, FR-M11-01.12, FR-M11-08.01, FR-M11-08.02, FR-M11-08.03, FR-M11-08.04, FR-M11-08.05, FR-M11-08.06, BR-M11-02, BR-M11-03, BR-M11-04, BR-M11-05, BR-M11-06, BR-M11-26, BR-M11-31, BR-M11-33 |
| RULE-M11-005 | Rời/kick/gỡ/xóa và hệ quả nội dung/điểm | Rời/kick giữ nội dung, tác giả, lựa chọn ẩn danh và điểm. Public còn cho sửa/xóa nội dung mình theo M03/M04; Private không cho sau rời. Kick không tự chặn, được quay lại theo cổng. Owner tự rời còn người khác phải chọn/xác nhận kế nhiệm, chuyển quyền trước rồi đưa người cũ ra. Owner cuối được cảnh báo và chỉ xóa khi xác nhận, khác kế nhiệm tự động. Gỡ là dấu xóa mềm, bài giữ trạng thái đăng, chỉ tập tác giả/Owner/Group Mod/Mod/Admin theo lớp quyền còn xem; không trừ điểm, có thông báo, không tự hiện lại/khiếu nại cấp nhóm. Xóa nhóm làm mọi nội dung không hiện với ai nhưng giữ dữ liệu/điểm, không tự khôi phục hoặc xóa cứng. Không suy chính sách điểm của việc tác giả tự xóa từ chính sách gỡ nhóm. | FR-M11-09.05, FR-M11-09.07, FR-M11-10.01, FR-M11-10.02, FR-M11-10.08, FR-M11-10.09, BR-M11-24, FR-M12-02.15, FR-M11-15.01, FR-M11-15.02, FR-M11-15.03, FR-M11-15.05, BR-M11-23, FR-M12-02.14, FR-M11-10.03, FR-M11-10.04, FR-M11-10.05, FR-M11-10.06, FR-M11-10.07, FR-M11-14.01, FR-M11-14.02, FR-M11-14.03, FR-M11-14.04, FR-M11-14.05, FR-M11-14.06, FR-M11-14.07, FR-M11-14.08, BR-M11-25, BR-M11-26, BR-M11-30, FR-M12-02.16, FR-M15-02.27 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Appoint/demote/reappoint | now/new seniority, joinedAtstable, demoteclear |
| IMP-02 | Repeatedpromote/concurrentrolechange | 409 no timestampreset/no notice |
| IMP-03 | Owner vsAdminonly | GroupOwnerrequired, ADMINflagonly |
| IMP-04 | LOCKED/cờafterGET | No write after changed guards |
| IMP-05 | Noticefail | Rollbackappointment/time |
| IMP-06 | Demoteeffects | No notice/points/Userrolechange |
| IMP-07 | Holderlostrole | Deny futurequeueaction, no inventedearlyrelease |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-006 giữ phần holder/role thay đổi trong hàng chờ; luồng đổi vai trò không tự quyết định nhả bài hoặc xả queue. Source role transition/seniority đã rõ; các method entity là proposed cần bổ sung, không khẳng định source có setters nghiệp vụ. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-006 | NOTE-M11-06; FR-M11-02.05, FR-M11-02.15, FR-M11-13.14, BR-M11-20, BR-M11-39, BR-M11-40, BR-M03-46 | SC018/020/021, AUT003/004: nhóm/Owner/role thay đổi giữa lúc AI/duyệt/khiếu nại chờ, Group Mod có bài chờ rồi thànhOwner, mất role holder chưa đủ hợp đồng. Kiểm quyền hiện tại, không tự nhả sớm/chuyển queue/xả bài; giữ ngoại lệ đã gửi lại không ghi đè. | SC-M11-018, SC-M11-020, SC-M11-021, AUT003/004 | yes | open | - |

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
- 34 link local hợp lệ, không source hash drift.
- 19 E / 21 terminal / 1 AUT; 7 ca IMP dự kiến. Chưa chạy runtime.
