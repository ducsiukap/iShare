# Kick thành viên — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC-M11-016: Owner/GroupMod chọn target thấp hơn→đưa khỏi currentmembership+notice, giữ content và points. Không tạo block hoặc ban.

FR-M11 v1.3 **Đã chốt**; US-M11/SC-M11 **Chờ duyệt**, không tự coi được duyệt khi dùng làm đầu vào. ARCH v0.11 và ADR001/003 quyết định ownership/code hiện hành. Mẫu đại diện được dùng cho độ chi tiết, không copy các contract kỹ thuật cũ. Các endpoint/method/DTO và lựa chọn kỹ thuật dưới đây là đề xuất triển khai trừ phần có evidence source.

- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md)
- [US-M11.md](../../../../../../../docs/specs/us/US-M11.md)
- [DB-SYS.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-SYS.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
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
| List target/role | out | Tái sử dụng view-members, role chỉ giúp UX |
| Kick row action | sub | GroupKickWorkflow.kick(actor,gid,targetId) |
| Membership active=false | out | GroupKickView, không Post deletion ack |

### SC-M11-016 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-011 | An mở chức năng kick thành viên N11. | An Owner; N11 Hoạt động/Bình thường; Chi Member | M2 | FR-M11-09.01 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner và nhóm không Khóa; chèn UC006/023 trả thành viên kèm vai trò để chọn. | An Owner, Bình Group Mod bổ nhiệm 01/09/2026 09:00+07, Dũng Group Mod bổ nhiệm lại 20/10/2026 09:00+07 (lần trước không tính), Chi Member vào 01/08/2026, Lan Member vào 01/07/2026. Đây là snapshot chuẩn, từng chức năng có thể thay dữ liệu đích ghi ngay tại bước. | M3 | FR-M11-08.05, FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| M3 | ACT-011 | An chọn kick Chi khỏi N11. | target=U-C Member N11; An Owner; T | M4 | FR-M11-09.01 |
| M4 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner và đích thấp hơn, đưa Chi ra khỏi nhóm; giữ P11/C11, tên tác giả như trước (P11 vẫn ẩn danh), điểm 20 giữ 20. Gửi thông báo kick cho Chi, không tự chặn. N11 Public nên quyền sửa/xóa nội dung mình còn theo M03/M04; quay lại qua cổng tham gia nếu không bị chặn. Trả kết quả đã kick. | U-C Member→người ngoài N11; P11/C11 giữ; 20→20; thông báo U-C; không blocked | END:SUCCESS | FR-M11-09.01, FR-M11-09.05, FR-M11-09.06, FR-M11-09.07, FR-M11-10.08, BR-M11-05, BR-M11-06, BR-M11-24, BR-M11-37, FR-M12-02.15, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id}/members`**. Dùng row menu SCR-M11-05: Owner chọn Member hoặc Group Mod, Group Mod chỉ chọn Member. Không nút kick Owner/đồng cấp, không biến kick thành block hoặc systemBan. Không thêm reason/password khi SC không yêu cầu. Khi success bỏ target khỏi danh sách hiện hành và refresh count; không xóa các bài/bình luận của target trên UI. Bài cũ vẫn ẩn danh nếu trước đó ẩn danh. Target rời Private sẽ mất quyền sửa/xóa nội dung của mình trong nhóm đó; Public giữ quyền tác giả theo Post/Comment owner.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupKickAction {
        +memberRows UserRowList
        +kickButtons ButtonList
        -targetUserId number nullable
        -initialModel GroupMemberPage nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view GroupKickView nullable
        +load() Promise~void~
        +kickMember(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +listMembers(params) Promise~GroupMemberPage~
        +kickMember(input) Promise~GroupKickView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class GroupKickView {
        +groupId number
        +userId number
        +membershipActive boolean
      }
    }
    GroupKickAction --> GroupApi
    GroupApi --> SharedApi
    GroupKickAction --> GroupKickView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-05--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--owner--desktop.dc.html): 17 button, 1 input/select/textarea.
- [SCR-M11-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--default--desktop--dark.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--default--desktop.dc.html): 11 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

MembershipService owner chọn logical departure để giữ FK Post.groupHolder khi nguồn chưa cho phép nhả sớm. Source GroupMember chưa có leftAt: đây là DR-GROUP-MEMBERSHIP-LIFECYCLE cần migration, tất cả current-membership queries/index phải cùng thay đổi. Không hard-delete GroupMember rồi tự clear holder hoặc cascade Post. GroupKickWorkflow ghi notice cùng departure transaction; không Statistics hoặc Post content mutation.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupMemberController {
        +kick(actor,gid,uid) ApiResponse~GroupKickView~
      }
    }
    namespace Service {
      class MembershipService {
        <<interface>>
        +kick(actor,gid,uid) MembershipDeparture
      }
      class MembershipServiceImpl {
        +kick(actor,gid,uid) MembershipDeparture
      }
    }
    namespace Workflow {
      class GroupKickWorkflow {
        +kick(actor,gid,uid) GroupKickView
      }
    }
    namespace Policy {
      class UserActionService {
        +lockActorAndTarget(actor,uid) UserReferenceMap
      }
      class GroupPermissions {
        +requireKick(actor,group,actorMembership,targetMembership) void
      }
      class NotificationService {
        +recordGroupKicked(context) NoticeReceipt
        +pushAfterCommit(receipts) void
      }
      class MembershipMapper {
        +kicked(departure) GroupKickView
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(gid) Optional~Group~
      }
      class GroupMemberRepository {
        +findCurrentForUpdate(gid,uid) Optional~GroupMember~
        +flush() void
      }
    }
    namespace Entities {
      class GroupMember {
        +id Long
        +role GroupRole
        +joinedAt Instant
        +modAppointedAt Instant nullable
        +user User
        +group Group
        +GroupMember(role,joinedAt,modAppointedAt,user,group)
        +leftAt Instant nullable proposed
        +depart(now) void
      }
    }
    MembershipServiceImpl ..|> MembershipService
    MembershipServiceImpl --> GroupRepository
    MembershipServiceImpl --> GroupMemberRepository
    GroupMemberController --> GroupKickWorkflow
    GroupKickWorkflow --> UserActionService
    GroupKickWorkflow --> MembershipService
    MembershipServiceImpl --> GroupPermissions
    GroupKickWorkflow --> NotificationService
    GroupKickWorkflow --> MembershipMapper
    GroupMemberRepository --> GroupMember
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type GroupKickView={groupId:number;userId:number;membershipActive:false}
```
DELETE `/api/v1/groups/{gid}/members/{userId}`200view;401,403hierarchy/current role,404Group/targetmissing/deleted/HIDDEN,409LOCKED/alreadyleft,503GroupOFFnonADMIN. Không body reason/block flag hoặc list post IDs. Read prerequisite GETmembers theo luồng6.

**DR-GROUP-MEMBERSHIP-LIFECYCLE:** source GroupMember không có trạng thái rời, trong khi posts.group_holder_id tham chiếu group_members.id và GAP006 không cho tự nhả sớm khi mất role. Đề xuất thêm `group_members.left_at timestamptz NULL`, depart chỉ set now. Current membership=`left_at IS NULL`; historical row giữ để FK/lease tồn tại. Rejoin tạo row MEMBER mới và joinedAt mới, không hồi sinh seniority cũ.

Thay unique `(group_id,user_id)` đề xuất bằng partialunique `WHERE left_at IS NULL`; partialunique Owner cũng chỉ current rows. Mọi isMember/roleOf/count/list/join/notification recipients/GroupPostPolicy/autoaccept/succession phải cùng lọc current. Group.isDeleted=false phải có đúng1 currentOwner qua transaction invariant; deletedGroup có thể chỉ giữ historical rows. Không tạo enum role LEFT giả hoặc sử dụng User.status thay membership.

Nguồn dữ liệu/điểm giữ nguyên: GroupMember departure không update Post.author/isAnonymous, Comment.author, Upvote hoặc Stats. Sau Public kick, PostSPI vẫn cho tác giả sửa/xóa theo Post/Comment rules; Private kick từ chối vì không currentmember. GroupKick không autoBlock, mọi cách vào lại đi SC007.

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

1. Current actor gate và sorted User locks, Group lock, reread actor/target currentmemberships. Hierarchy dựa GroupRole trong đúng nhóm, không system role.
2. Owner kick Member/GroupMod; GroupMod chỉ Member. Target đã trở thành Owner hoặc rời trước đó phải từ chối, không dùng cached row.
3. Proposed departure đánh dấu leftAt, không xóa row có holder FK. Giữ content/points và anonymous state. GroupJoinBlock không đổi.
4. Notification target cùngtx; failure rollback departure. Aftercommit trả membershipActive=false và SSE best-effort.
5. Read/command từ đây dùng predicate currentmembership; rejoin row mới reset joinedAt/modseniority đúng ngữ nghĩa. Không tự clear Post.groupHolder để tránh quyết định sớm GAP006.
6. Historical membership thêm column/index và ảnh hưởng mọi query, nhưng tránh FK gãy/nhả holder ngoài nguồn. Hard-delete chỉ đơn giản khi không holder, nhưng một policy hai kiểu delete rất khó giữ rejoin/lease nhất quán. Không code migration này trước khi review DR và đồng bộ consumer contracts.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupKickAction
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id}/members
    P->>P: capture route and auth epoch
    P->>A: listMembers(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/members
    S-->>H:200 GroupMemberPage or typed rejection
    H-->>A: numeric envelope
    A-->>P: GroupMemberPage
    alt Kick thành viên
    U->>P: Kick thành viên
    P->>P: validate and capture EmptyCommand
    P->>A: kickMember(input)
    A->>H: apiFetch kickMember
    H->>S: DELETE /api/v1/groups/id/members/userId
    S-->>H: GroupKickView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: GroupKickView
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
    participant C as GroupMemberController
    participant W as GroupKickWorkflow
    participant U as UserActionService
    participant S as MembershipServiceImpl
    participant R as GroupRepository
    participant M as GroupMemberRepository
    participant P as GroupPermissions
    participant E as GroupMember
    participant N as NotificationService
    participant MAP as MembershipMapper
    C->>W: kick(actor,gid,targetId)
    W->>U: lockActorAndTarget(actor,targetId)
    W->>S: kick(actor,gid,targetId)
    S->>R: findByIdForUpdate(gid)
    S->>M: findCurrentForUpdate(gid,actorId)
    S->>M: findCurrentForUpdate(gid,targetId)
    S->>P: requireKick(actor,group,actorMembership,targetMembership)
    break Current role/state denied
    S-->>W:403/404/409 no transition
    W-->>C: typed rejection
    end
    S->>E: depart(now)
    S->>M: flush()
    S-->>W: MembershipDeparture
    W->>N: recordGroupKicked(context)
    N-->>W: NoticeReceipt
    W->>MAP: kicked(departure)
    MAP-->>W: GroupKickView
    W->>N: pushAfterCommit(receipts)
    W-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Target UserId từ row, không nhận beforeRole/actorRole hoặc postIds để xóa.

2. Sorted User locks và current actor gate trước Group; FK refs do User owner quản lý.

3. Jointx với required target notice.

4. Current active/notHIDDEN/notLOCKED, feature gate ADMIN exemption chỉ cho cờ.

5. Current nghĩa leftAt=null theo migration đề xuất, không chỉ tồn tại row lịch sử.

6. Target phải vẫn hiện hành, không kick row đã rời; groupId đúng scope.

7. Owner>GroupMod>Member; Mod không kick Mod/Owner, actor Member/outsider denied, ADMIN không nâng groupRole.

8. No departure/notice, không dùng role target từ lúc list để vượt Owner mới.

9. Giữ dữ liệu trước, UI reload row/quyền.

10. Set proposed leftAt=servernow, giữ historical role/joinedAt/modAppointedAt và FK row; loại khỏi currentmembership.

11. Departure same tx, Post.groupHolder vẫn tham chiếu historical row đến timeout/policy đã xác minh.

12. Context group/target/previousmembership, không DELETE bài/comment/points/block.

13. GROUP_KICKED in-app cho target, requiredwrite cùngtx, không email.

14. Failure rollback leftAt để membership vẫn current.

15. groupId/userId từ context, membershipActive=false sau transition.

16. Không label BANNED hoặc GroupJoinBlock giả.

17. Aftercommit, không rollback membership vì socket chết.

18. Read/command tương lai phải query currentmembership; target có thể JOIN lại nếu không block.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-016 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M3 | Owner chọn kick Bình Group Mod thay vì Chi Member | E1.1 | FR-M11-09.01, FR-M11-09.05, FR-M11-09.06, FR-M11-09.07, FR-M11-10.08, BR-M11-05, BR-M11-24, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | system | M4 | Đích đã thành Owner trước lúc xử lý | E2.1 | FR-M11-09.01, FR-M11-09.03, BR-M11-05, BR-M11-06 |
| E3 | system | M1 | Owner kick thành viên ở nhóm Private, hệ quả quyền sau kick khác Public | E3.1 | FR-M11-09.01, FR-M11-08.05, FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M11-09.05, FR-M11-09.06, FR-M11-09.07, FR-M11-10.09, BR-M11-24, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |
| E4 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E4.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E5 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E5.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E6 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E6.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E7 | system | M4 | Tại lúc lưu, nhóm đang Bị khóa (từ lúc đọc hoặc chuyển sau đó) hoặc cờ Group đã Tắt với người không ADMIN | E7.1 | FR-M11-16.07, FR-M11-17.01, FR-M11-17.08, BR-M11-28, BR-M11-29 |
| E8 | system | M1 | ACT-010 — Bình Group Mod kick Chi Member. Actor khởi tạo ACT-010; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-09.02, FR-M11-09.05, FR-M11-09.06, FR-M11-09.07, FR-M11-10.08, BR-M11-05, BR-M11-24, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-010 — Bình Group Mod cố kick An Owner. Actor khởi tạo ACT-010; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-09.03, BR-M11-05 |
| E10 | system | M1 | ACT-010 — Bình Group Mod cố kick Dũng Group Mod. Actor khởi tạo ACT-010; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-09.03, BR-M11-05 |
| E11 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Owner; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E11.1 | FR-M11-09.01, FR-M11-17.03, FR-M10-12.08, FR-M11-08.05, FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M11-09.05, FR-M11-09.06, FR-M11-09.07, FR-M11-10.08, BR-M11-05, BR-M11-24, BR-M11-37, FR-M12-02.15, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |
| E12 | system | M1 | ACT-009 — Lan Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E12.1 | FR-M11-09.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E13 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M11-09.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E14 | system | M1 | ACT-008 — Minh MODERATOR không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M11-09.04, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 | Kick đúng hierarchy, notice target; giữ content/ẩn danh/points, không block. Private mất quyền như source. |
| E2 | 403/409 current role | Target đã thành Owner thì không kick theo stale role; recheck trước write. |
| E3 | 200 | Kick đúng hierarchy, notice target; giữ content/ẩn danh/points, không block. Private mất quyền như source. |
| E4 | 503 | CờOFF nonADMIN chặn. |
| E5 | 404 | Deleted/HIDDEN không thực hiện. |
| E6 | 409/503 | LOCKED hoặc cờOFF ở write giữ nguyên membership. |
| E7 | 409/503 | LOCKED hoặc cờOFF ở write giữ nguyên membership. |
| E8 | 200 | Kick đúng hierarchy, notice target; giữ content/ẩn danh/points, không block. Private mất quyền như source. |
| E9 | 403 | Mod ngang/cao, Member/outsider/systemMod không có quyền nhóm đều bị chặn. |
| E10 | 403 | Mod ngang/cao, Member/outsider/systemMod không có quyền nhóm đều bị chặn. |
| E11 | 200 | Kick đúng hierarchy, notice target; giữ content/ẩn danh/points, không block. Private mất quyền như source. |
| E12 | 403 | Mod ngang/cao, Member/outsider/systemMod không có quyền nhóm đều bị chặn. |
| E13 | 403 | Mod ngang/cao, Member/outsider/systemMod không có quyền nhóm đều bị chặn. |
| E14 | 403 | Mod ngang/cao, Member/outsider/systemMod không có quyền nhóm đều bị chặn. |

### SC-M11-016 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner và đích thấp hơn, đưa Chi ra khỏi nhóm; giữ P11/C11, tên tác giả như trước (P11 vẫn ẩn danh), điểm 20 giữ 20. Gửi thông báo kick cho Chi, không tự chặn. N11 Public nên quyền sửa/xóa nội dung mình còn theo M03/M04; quay lại qua cổng tham gia nếu không bị chặn. Trả kết quả đã kick. Dữ liệu kết quả theo bước: U-C Member→người ngoài N11; P11/C11 giữ; 20→20; thông báo U-C; không blocked |
| E1.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner/đích Group Mod/không Khóa, đưa Bình ra khỏi nhóm; giữ bài/bình luận/cách hiện tác giả/điểm, thông báo kick cho Bình. Không tự chặn; Public còn quyền nội dung mình theo M03/M04, tham gia lại theo cổng. Dữ liệu kết quả theo bước: Bình Group Mod→người ngoài; nội dung/điểm giữ; recipient U-B |
| E2.1 | REJECTED | Hệ thống kiểm thứ bậc hiện tại và không kick Owner theo lệnh cũ; không dùng dữ liệu danh sách cũ để cấp quyền. Dữ liệu kết quả theo bước: Target không còn thấp hơn; tư cách hiện tại giữ |
| E3.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner và đích thấp hơn/không Khóa, kick Chi, giữ bài/bình luận/tác giả/ẩn danh/điểm; thông báo Chi. Vì Private, Chi không sửa/xóa được nội dung mình sau kick; quay lại theo cổng nếu không bị chặn. Dữ liệu kết quả theo bước: Chi ngoài N12; dữ liệu/điểm giữ; recipient U-C; không tự chặn |
| E4.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E5.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E6.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E7.1 | REJECTED | Hệ thống kiểm lại điều kiện hiện tại; nếu cờ Tắt từ chối đúng thông báo “Hệ thống đang bận, vui lòng thử lại sau”, nếu Khóa từ chối hành vi đã bị chặn. Không dùng lần đọc trước để hoàn tất thay đổi. Dữ liệu kết quả theo bước: Không có thay đổi được yêu cầu của lần lưu này; trạng thái hiện tại giữ |
| E8.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm/Chi thấp hơn/không Khóa, đưa Chi ra; giữ nội dung/tác giả/ẩn danh/điểm 20; thông báo Chi; không tự chặn, cho quay lại theo cổng. Public còn quyền sửa/xóa nội dung mình. Dữ liệu kết quả theo bước: Chi Member→người ngoài N11; điểm 20; P11/C11 giữ; recipient U-C |
| E9.2 | REJECTED | Hệ thống từ chối kick vì thứ bậc, không đưa đích ra khỏi nhóm. Dữ liệu kết quả theo bước: Membership/role của An Owner giữ |
| E10.2 | REJECTED | Hệ thống từ chối kick vì thứ bậc, không đưa đích ra khỏi nhóm. Dữ liệu kết quả theo bước: Membership/role của Dũng Group Mod giữ |
| E11.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner và đích thấp hơn, đưa Chi ra khỏi nhóm; giữ P11/C11, tên tác giả như trước (P11 vẫn ẩn danh), điểm 20 giữ 20. Gửi thông báo kick cho Chi, không tự chặn. N11 Public nên quyền sửa/xóa nội dung mình còn theo M03/M04; quay lại qua cổng tham gia nếu không bị chặn. Trả kết quả đã kick. Dữ liệu kết quả theo bước: U-C Member→người ngoài N11; P11/C11 giữ; 20→20; thông báo U-C; không blocked |
| E12.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E13.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E14.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |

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
| IMP-01 | Owner/Modkick hierarchy | Allowed lower only, targetbecameOwnerdenied |
| IMP-02 | KickPublicvsPrivateauthorrights | Contentretained, Publicauthoreditallowed/Privateblocked |
| IMP-03 | HeldpostFKtargetMod | NoFKdelete/noearlyclearholder, currentaccessrevoked |
| IMP-04 | Rejoin | Newmembership/newjoinedAt, noautoblock |
| IMP-05 | Noticepersistfail | Departure rollback |
| IMP-06 | State/rolechangeafterlist | Currentgatebeforewrite |
| IMP-07 | Points/anonymous/noBan | Noindirectdeduction/unmask |
| IMP-08 | Allmembershipconsumers | leftAtfilter required, oldrownotcounts/authority |

## 11. Quyết định, trade-off, dependency và source GAP

DR-GROUP-MEMBERSHIP-LIFECYCLE là schema/consumer change cần review trước gen code, source405cột chưa có leftAt. Giữ GAP-SC-M11-006 cho holder mất role/kick/rejoin; phương án retention không tự đóng policy nguồn. Không giả ON DELETE SET NULL là nghiệp vụ cho phép nhả bài sớm. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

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
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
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
- 14 E / 15 terminal / 1 AUT; 8 ca IMP dự kiến. Chưa chạy runtime.
