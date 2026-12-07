# Rời nhóm và kế nhiệm Owner — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC017 voluntaryleave + AUT002 system succession là hai trigger khác nhau trong một thiết kế vòng đời Owner. Không tạo BF tự động có actor giả; đường manual chọn successor khác quy tắc seniority của AUT.

FR-M11 v1.3 **Đã chốt**; US-M11/SC-M11 **Chờ duyệt**, không tự coi được duyệt khi dùng làm đầu vào. ARCH v0.11 và ADR001/003 quyết định ownership/code hiện hành. Mẫu đại diện được dùng cho độ chi tiết, không copy các contract kỹ thuật cũ. Các endpoint/method/DTO và lựa chọn kỹ thuật dưới đây là đề xuất triển khai trừ phần có evidence source.

- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md)
- [US-M11.md](../../../../../../../docs/specs/us/US-M11.md)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md)
- [design.md](../../user/deactivate-account/design.md)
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
| Leave dialog preview/count/candidates | out | MembershipService.leavePreview |
| Successor selection/confirmDelete | in/sub | LeaveRequest→GroupLeaveWorkflow.leave |
| Account status changed | system | OwnerSuccessionService plan/apply theo verifiedtransition |

### SC-M11-017 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-011 | An chọn rời N11 còn thành viên khác. | An Owner; Bình/Dũng/Chi/Lan còn trong N11 | M2 | FR-M11-10.03 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner/không Khóa; UC015 chèn UC006/023 hiện thành viên kèm vai trò, yêu cầu chọn một thành viên khác làm Owner và xác nhận rời. | An Owner, Bình Group Mod bổ nhiệm 01/09/2026 09:00+07, Dũng Group Mod bổ nhiệm lại 20/10/2026 09:00+07 (lần trước không tính), Chi Member vào 01/08/2026, Lan Member vào 01/07/2026. Đây là snapshot chuẩn, từng chức năng có thể thay dữ liệu đích ghi ngay tại bước. | M3 | FR-M11-10.03, FR-M11-08.05, FR-M11-03.14, FR-M11-03.15, BR-M11-04, BR-M11-25, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| M3 | ACT-011 | An chọn Chi làm Owner rồi xác nhận rời. | Người kế nhiệm U-C hiện Member; An xác nhận rời; T | M4 | FR-M11-10.04 |
| M4 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/không Khóa và Chi là thành viên khác; chuyển Chi→Owner TRƯỚC đưa An ra khỏi nhóm. Gửi thông báo trở thành Owner cho Chi. Giữ nội dung/tác giả/ẩn danh/điểm của An; Public còn quyền nội dung mình theo M03/M04. Trả đã chuyển quyền và An đã rời. | Owner duy nhất Chi; An người ngoài N11; Chi nhận thông báo; dữ liệu/điểm An giữ; không tự kế nhiệm theo thâm niên | END:SUCCESS | FR-M11-10.02, FR-M11-10.04, FR-M11-10.07, FR-M11-10.08, BR-M11-04, BR-M11-24, BR-M11-25, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id} leave dialog`**. SCR-M11-09 có ba composition: Member/GroupMod rời thường; Owner còn người phải chọn successor; Owner cuối có cảnh báo xóa và xác nhận rõ. Cancel đóng dialog không gọi mutation. Preview chỉ hỗ trợ UI, POST phải kiểm lại count/role/target. Owner không được tự chọn theo thâm niên ở đường tự nguyện. Sau rời Private clear nội dung/cache không còn quyền; Public giữ Post tác giả theo policy. Checkbox là cách đề xuất biểu diễn confirmDelete, không thêm password/reason. Tự kế nhiệm AUT002 không có client/HTTP actor riêng.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupLeaveDialog {
        +successorRows UserRowList
        +confirmLeaveButton Button
        +cancelButton Button
        +lastOwnerWarning Text
        +confirmDeleteCheckbox Checkbox
        -successorUserId number nullable
        -confirmDelete boolean
        -preview LeavePreview
        -initialModel LeavePreview nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view GroupLeaveView nullable
        +load() Promise~void~
        +leaveGroup(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +leavePreview(params) Promise~LeavePreview~
        +leaveGroup(input) Promise~GroupLeaveView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class GroupLeaveView {
        +groupId number
        +left boolean
        +groupDeleted boolean
        +newOwnerId number nullable
      }
    }
    GroupLeaveDialog --> GroupApi
    GroupApi --> SharedApi
    GroupLeaveDialog --> GroupLeaveView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-09--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-09--default--desktop--dark.dc.html): 12 button, 1 input/select/textarea.
- [SCR-M11-09--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-09--default--desktop.dc.html): 12 button, 1 input/select/textarea.
- [SCR-M11-09--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-09--locked--desktop.dc.html): 10 button, 1 input/select/textarea.
- [SCR-M11-09--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-09--owner--desktop.dc.html): 12 button, 2 input/select/textarea.
- [SCR-M11-09--owner-last--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-09--owner-last--desktop.dc.html): 12 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

GroupLeaveWorkflow transaction phối hợp departure/transfer/delete với required notice. OwnerSuccessionService là adapter AUT002 được Account/M08 workflow gọi khi có verified status transition, không route cho client tự khai Owner mất quyền. Tất cả current membership theo DR leftAt; oldOwner ở lại Member trong tự chuyển, khác voluntary departure. Partialunique currentOwner đòi flush oldOwner demotion trước promote successor, nhưng successor phải thành Owner trước khi đánh dấu người cũ đã rời.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupMemberController {
        +leavePreview(actor,gid) ApiResponse~LeavePreview~
        +leave(actor,gid,request) ApiResponse~GroupLeaveView~
      }
    }
    namespace Service {
      class MembershipService {
        <<interface>>
        +leavePreview(actor,gid) LeavePreview
        +leave(actor,gid,request) LeaveTransition
      }
      class MembershipServiceImpl {
        +leavePreview(actor,gid) LeavePreview
        +leave(actor,gid,request) LeaveTransition
      }
    }
    namespace Workflow {
      class GroupLeaveWorkflow {
        +leave(actor,gid,request) GroupLeaveView
      }
      class AccountStatusWorkflow {
        +applyStatusChange(actor,subject,input) AccountOutcome
      }
    }
    namespace OwnerServices {
      class OwnerSuccessionService {
        <<interface>>
        +planOwnerUnavailable(uid) SuccessionPlan
        +applyOwnerUnavailable(uid,verifiedTransition,plan) SuccessionOutcome
      }
      class OwnerSuccessionServiceImpl {
        +planOwnerUnavailable(uid) SuccessionPlan
        +applyOwnerUnavailable(uid,verifiedTransition,plan) SuccessionOutcome
      }
      class UserActionService {
        +lockActorAndTargets(actor,targetIds) UserReferenceMap
        +lockStatusPlanUsers(plan) UserReferenceMap
      }
      class GroupPermissions {
        +requireLeave(actor,group,member,request) void
      }
      class NotificationService {
        +recordOwnerTransferred(context) NoticeReceiptList
        +pushAfterCommit(receipts) void
      }
      class MembershipMapper {
        +left(transition) GroupLeaveView
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(gid) Optional~Group~
      }
      class GroupMemberRepository {
        +findCurrentForUpdate(gid,uid) Optional~GroupMember~
        +currentMembersForUpdate(gid) GroupMemberList
        +flush() void
        +ownedGroupAndCandidateKeys(uid) SuccessionPlan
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
        +demoteOwnerForTransfer() void
        +becomeOwner() void
      }
    }
    MembershipServiceImpl ..|> MembershipService
    MembershipServiceImpl --> GroupRepository
    MembershipServiceImpl --> GroupMemberRepository
    GroupMemberController --> GroupLeaveWorkflow
    GroupLeaveWorkflow --> UserActionService
    GroupLeaveWorkflow --> MembershipService
    GroupLeaveWorkflow --> NotificationService
    GroupLeaveWorkflow --> MembershipMapper
    MembershipServiceImpl --> GroupPermissions
    GroupMemberRepository --> GroupMember
    GroupRepository --> Group
    AccountStatusWorkflow --> OwnerSuccessionService
    AccountStatusWorkflow --> UserActionService
    AccountStatusWorkflow --> NotificationService
    OwnerSuccessionServiceImpl ..|> OwnerSuccessionService
    OwnerSuccessionServiceImpl --> GroupRepository
    OwnerSuccessionServiceImpl --> GroupMemberRepository
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type LeavePreview={groupId:number;myRole:GroupRole;requiresSuccessor:boolean;requiresDeleteConfirmation:boolean;candidates:GroupMemberView[]}
type LeaveRequest={successorUserId?:number|null;confirmDelete?:boolean}
type GroupLeaveView={groupId:number;left:true;groupDeleted:boolean;newOwnerId:number|null}
type SuccessionOutcome={groupId:number;kind:'TRANSFERRED'|'GROUP_DELETED'|'ALREADY_CHANGED'|'REQUIRES_DECISION';newOwnerId:number|null}
```
GET `/api/v1/groups/{gid}/leave-preview` chỉ cho currentmember, trả candidate list khiOwner. POST `/groups/{gid}/leave`200view;400shape;401;403notmember;404groupunavailable;409OwnerLOCKED/missingsuccessor/staleplan/lastownerconfirmationmissing;503OFFnonADMIN. Cancel khôngcall. Không cho Ownerchoose cùng actor hoặc outsider.

**Transfer SQL ordering:** Group row lock; oldMember.demoteOwnerForTransfer→flush, newMember.becomeOwner→flush, sau đó oldMember.depart. Chỉ invariant exactly1currentOwner ở commit; transient0 Owner chỉ trong cùng transaction không observable bởi caller khác. Partialunique currentOwner ngăn2Owner, mọi authorityconsumer đọc current state saucommit/Grouplock. Không promote trước khi clearoldrole vì immediateuniqueviolation; không departureoldtrước promote vì tráiFR10.04.

Current membership/leftAt theoDR từ kick; voluntary rejoin tạo rowmới. Automatic oldOwner vẫn currentMember leftAtnull, không tự phục hồiOwner khiaccountactiveagain. creatorimmutable. Candidate AUT002: unique min modAppointedAt từ lần bổ nhiệm gần nhất, khôngMod thì unique min joinedAt Member; tie/accounteligibility cònGAP001, không mặcđịnhsortid/lọcACTIVE. Plan recheck candidate set dưới lock, không ápoldplan sau promotion/kick.

Systemadapter được gọi trực tiếp trong Account/M08transaction khiOwner ban/deactivate/delete; GroupOFF/LOCKED khôngchặn. Không cron/sựkiện mấtbền thaycho immediate requiredsuccession. NotificationGROUP_OWNER_TRANSFERRED chỉnewOwner thực; soledeletekhôngtạoOwnernoticegiả. Rawentity/UserPII khôngraeventSSE.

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

1. Preview giữ ba nhánh UI nhưng không là authorization token. POST kiểm lại role/count/target/flags dưới lock; Member/GroupMod rời allowed khiLOCKED, Owner thì không.
2. Manual Owner còn người phải chọn successor hiện hành; không dùng seniority tự chọn. Demote oldOwner vàflush đểunique an toàn, promote/flush newOwner rồi mới depart oldMember. Tất cả atomic với notice.
3. SoleOwner chỉ softdelete khi đã xác nhận cảnh báo; cancel no-write. Không thời hạnrestore7ngày củaPost, không purge/pointsdelete.
4. AUT002 là verifiedAccountstatus continuation. Plan UserIDs/GroupIDs đểlocktheothứtự, chọn unique minimum theo nguồn; Owner cũ ở lại Member, tidak lấy lại role khi reactivation.
5. Tie/accountstate chưa chốt không được tự chọn một người hoặc silently commit account success. Ghi RequiresDecision và dependency caller policy, source GAP001/007 là phần cần review trước runtime cho nhánh đó.
6. MembershipleftAt giữholder FK và revokes currentgroup access; không nhả bài sớm ngoàiGAP006. Sourcegroup softdelete và retained points áp cảautomaticsolebranch.
7. Wholeaccount+allownedgroups transaction giữ immediateinvariant nhưng có thể khóa nhiều nhóm vì không giới hạn sở hữu. Tách từng nhóm quaqueue giảm thời gianlock nhưng partial/noimmediate và cần thay nguồn/ADR; không tự chọn. Đo kế hoạch query/locks khi code và review longtail.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupLeaveDialog
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id} leave dialog
    P->>P: capture route and auth epoch
    P->>A: leavePreview(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/leave-preview
    S-->>H:200 LeavePreview or typed rejection
    H-->>A: numeric envelope
    A-->>P: LeavePreview
    alt Xác nhận rời nhóm
    U->>P: Xác nhận rời nhóm
    P->>P: validate and capture LeaveRequest
    P->>A: leaveGroup(input)
    A->>H: apiFetch leaveGroup
    H->>S: POST /api/v1/groups/id/leave
    S-->>H: GroupLeaveView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: GroupLeaveView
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
    participant W as GroupLeaveWorkflow
    participant U as UserActionService
    participant S as MembershipServiceImpl
    participant R as GroupRepository
    participant M as GroupMemberRepository
    participant P as GroupPermissions
    participant OLD as oldMember (GroupMember)
    participant NEW as successor (GroupMember)
    participant G as Group
    participant N as NotificationService
    participant MAP as MembershipMapper
    C->>W: leave(actor,gid,request)
    W->>U: lockActorAndTargets(actor,successorIds)
    W->>S: leave(actor,gid,request)
    S->>R: findByIdForUpdate(gid)
    S->>M: currentMembersForUpdate(gid)
    M-->>S: current actor and candidate memberships
    S->>P: requireLeave(actor,group,member,request)
    alt Member or Group Mod leaves
    S->>OLD: depart(now)
    else Owner leaves with chosen current successor
    S->>OLD: demoteOwnerForTransfer()
    S->>M: flush()
    S->>NEW: becomeOwner()
    S->>M: flush()
    S->>OLD: depart(now)
    else Sole Owner confirms deletion
    S->>G: softDelete()
    S->>OLD: depart(now)
    end
    S-->>W: LeaveTransition
    opt New Owner appointed
    W->>N: recordOwnerTransferred(context)
    N-->>W: NoticeReceiptList
    end
    W->>MAP: left(transition)
    MAP-->>W: GroupLeaveView
    W->>N: pushAfterCommit(receipts)
    W-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. successorUserId?/confirmDelete; actor từ principal, không ownRole/count tự khai.

2. User IDs tăng trướcGroup, current actor gate và target refs. Không successor không tự đi tìm người theo thâm niên.

3. Sharedtransaction cho departure/transfer và target notice.

4. Deleted/HIDDEN404, OFFnonADMIN503; LOCKED tùy role: Owner cấm, Member/GroupMod được tự rời.

5. Lấy current membership count/actor/successor; query tối thiểu count+target khi nhóm lớn, tránh fullgraph User.

6. Predicate leftAt=null proposed, successor phải là người khác còn trong nhóm.

7. Owner còn người mà chưa chọn successor409/no-write; lastOwner chưa confirm không xóa, UI cancel không POST.

8. leftAt=now, giữ role/timestamps làm lịch sử/FK holder; không transfer hoặc deleteGroup.

9. Tạm roleMEMBER trong tx nhưng vẫn chưa departed; giải phóng partialunique Owner, không observer thấy trạng thái giữa.

10. Bảo đảm SQL oldOwner không còn OWNER trước khi promote, tránh Hibernate order gây uniqueviolation.

11. roleOWNER, giữjoinedAt, clear modAppointedAt; không đổi Group.creator.

12. Owner mới đã tồn tại trong transaction trước khi oldMember rời theo FR10.04.

13. Chỉ sau khi chuyển Owner, mark leftAt; không xóa FK holder row.

14. Group.isDeleted=true, giữ graph/points; không successor giả, không Post purge.

15. Voluntary departure khỏi group đã softdelete; activeGroup-only Owner invariant không áp lên groupdeleted.

16. left/groupDeleted/newOwnerId, chỉ transfer thực sự tạo newOwner notice.

17. GROUP_OWNER_TRANSFERRED in-app cho successor, requiredwrite cùng tx.

18. Failedpersist rollback cả demotion/promotion/departure; oldOwner vẫn Owner khi rollback.

19. Map DTO, không UserStatus hoặc điểm thay đổi.

20. left=true saucommit, groupDeleted đúng solebranch.

21. Không publish giữa demote/promote, chỉ sau toàn transaction commit.

22. Public tác giả giữ quyền theo Post rules, Private mất quyền hiện hành; không tự block.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as AccountStatusWorkflow
    participant U as UserActionService
    participant S as OwnerSuccessionServiceImpl
    participant R as GroupRepository
    participant M as GroupMemberRepository
    participant OLD as oldMember (GroupMember)
    participant NEW as successor (GroupMember)
    participant G as Group
    participant N as NotificationService
    W->>S: planOwnerUnavailable(subjectId)
    S->>M: ownedGroupAndCandidateKeys(subjectId)
    M-->>S: SuccessionPlan
    S-->>W: plan or RequiresDecision
    W->>U: lockStatusPlanUsers(plan)
    loop Groups in increasing id
    W->>S: applyOwnerUnavailable(subjectId,verifiedTransition,plan)
    S->>R: findByIdForUpdate(groupId)
    S->>M: currentMembersForUpdate(groupId)
    alt Unique source-defined successor
    S->>OLD: demoteOwnerForTransfer()
    S->>M: flush()
    S->>NEW: becomeOwner()
    else Sole Owner
    S->>G: softDelete()
    else Ambiguous candidate or changed plan
    S-->>W: RequiresDecision or stale-plan conflict
    end
    S-->>W: SuccessionOutcome
    opt New Owner actual transition
    W->>N: recordOwnerTransferred(context)
    end
    end
    W->>W: commit account and group outcomes together
    W->>N: pushAfterCommit(receipts)
```

[![Sequence — automatic-succession-sequence](diagrams/automatic-succession-sequence.svg)](diagrams/automatic-succession-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Scalar group/candidate IDs trước status-write tx, không đặt quyền user chưa mất vào body public.

2. CurrentOwner groups, candidate GroupMod latestappointment/MemberjoinedAt; Group IDs tăng. No foreignUserSQL.

3. Không lọc ACTIVE hoặc phá hòa theoid ngoài nguồn; target account state lấy User owner nếu cần chốt candidate eligibility.

4. Tie/nullinvalidseniority/accountstate chưa có luật là GAP001, không silently skip group rồi báo completed.

5. Account workflow khóa tất cả User IDs tăng trước Group, recheck plan/current statuses; sharedtx với verified ban/deactivate/delete.

6. System continuation bypass GroupOFF/LOCKED, không bypass verified transition hoặc concurrentOwnerchange.

7. Recheck group còn hoạt động và source user vẫn currentOwner; alreadytransferred skip idempotent, không cướp lại quyền.

8. Chọn GroupMod có modAppointedAt nhỏ nhất; nếu không Mod thì MemberjoinedAt nhỏ nhất. Chỉ current memberships, oldOwner excluded.

9. OldOwner→MEMBER, leftAt vẫnnull: họ ở lại nhóm theoFR11.05 kể cả sau khi tài khoản hoạt động lại.

10. Giải phóng Ownerpartialunique, chưa departure.

11. NewOwner, joinedAt giữ, clear modtime. Thâm niên Mod dùng lần bổ nhiệm gần nhất, không cộng lần cũ.

12. Không candidate thì softdeleteGroup, retained content/points; không harddelete hoặc giả successor.

13. Không tự tie-break/filter account hoặc trả account transition success thiếu requiredsuccession; caller failure contract còn GAP001/007.

14. Transferred/GroupDeleted/AlreadyChanged; không đổi creator. Account workflow không commit nếu requiredoutcome chưa có hợp đồng hợp lệ.

15. Một notice successor theoactualtransition, requiredwrite cùng account/grouptransaction.

16. Role/departure/notice không commit riêng nối tiếp. Retry chưa được reset/sourceactor giả; recheck idempotence theo status transition.

17. SSE saucommit; GroupOFF không làm bù usercommands, systemsuccession vẫn chạy.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-017 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E1.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E2 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E2.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E3 | system | M1 | Owner còn người nhưng chưa chọn kế nhiệm khi xác nhận rời | E3.1 | FR-M11-10.03, FR-M11-08.05, FR-M11-03.14, FR-M11-03.15, BR-M11-04, BR-M11-25, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M11-10.05 |
| E4 | user-choice | M1 | Owner cuối chọn rời, xác nhận cảnh báo xóa | E4.1 | FR-M11-10.06, BR-M11-25, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M11-15.01, FR-M11-15.02, FR-M11-15.03, FR-M11-15.05, FR-M12-02.14, FR-M11-01.06 |
| E5 | user-choice | M1 | Owner cuối không xác nhận cảnh báo xóa | E5.1 | FR-M11-10.06, BR-M11-25, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | Owner muốn rời khi nhóm Bị khóa | E6.1 | FR-M11-16.08, BR-M11-28 |
| E7 | system | M1 | ACT-010 — Bình Group Mod tự rời kể cả nhóm Bị khóa. Actor khởi tạo ACT-010; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-16.09, FR-M11-10.01, FR-M11-10.02, FR-M11-10.08, BR-M11-24, BR-M11-28, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-29 |
| E8 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Member; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-10.01, FR-M11-17.03, FR-M10-12.08, FR-M11-10.02, FR-M11-10.08, FR-M11-16.09, BR-M11-24, BR-M11-28, FR-M12-02.15, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-29 |
| E9 | system | M1 | ACT-009 — Chi tự rời N12 Private, nội dung giữ nhưng không sửa/xóa sau rời. Actor khởi tạo ACT-009; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-10.01, FR-M11-10.02, FR-M11-10.09, BR-M11-24, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-009 — Chi Member tự rời N11 Public, kể cả Bị khóa nếu cờ cho phép. Actor khởi tạo ACT-009; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-10.01, FR-M11-10.02, FR-M11-10.08, FR-M11-16.09, BR-M11-24, BR-M11-28, FR-M12-02.15, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 503 | OFFnonADMINchặn voluntaryleave, systemAUT vẫn chạy. |
| E2 | 404 | Deleted/HIDDEN không userleave. |
| E3 | 409 | Owner còn người chưa chọn successor, không tự chọn theo seniority. |
| E4 | 200 groupDeleted | SoleOwner đã confirm softdelete, retained graph/points. |
| E5 | N/A local CANCELLED | Không POST khi cancel; Group/membership/Owner giữ nguyên. |
| E6 | 409 | LOCKED chặnOwnerleave, kểcảADMINOwner. |
| E7 | 200 left | GroupMod được rời khiLOCKED, no transfer/delete/points. |
| E8 | 200 left | ADMIN đúngMember quaOFF nhưng không Ownerprivilege. |
| E9 | 200 left | Private giữcontent/points nhưng tác giả mất quyền sửa/xóa đến khijoinlại. |
| E10 | 200 left | Member Public rời được khiLOCKED, authorrights/cổngjoin giữ đúng. |

### SC-M11-017 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Owner/không Khóa và Chi là thành viên khác; chuyển Chi→Owner TRƯỚC đưa An ra khỏi nhóm. Gửi thông báo trở thành Owner cho Chi. Giữ nội dung/tác giả/ẩn danh/điểm của An; Public còn quyền nội dung mình theo M03/M04. Trả đã chuyển quyền và An đã rời. Dữ liệu kết quả theo bước: Owner duy nhất Chi; An người ngoài N11; Chi nhận thông báo; dữ liệu/điểm An giữ; không tự kế nhiệm theo thâm niên |
| E1.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E2.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E3.4 | REJECTED | Hệ thống từ chối rời vì chưa chỉ định, không tự chọn theo thâm niên thay Owner. Dữ liệu kết quả theo bước: An vẫn Owner/thành viên; Chi vẫn Member; không thông báo kế nhiệm |
| E4.4 | SUCCESS | Hệ thống kiểm lại căn cứ Owner cuối đã xác nhận/nhóm cho phép. Áp xóa mềm UC022: nhóm→Đã xóa, nhóm và mọi nội dung không hiện với bất kỳ ai kể cả thành viên cũ; giữ dữ liệu, giữ điểm từng người (Chi có 20 điểm từ bài vẫn 20). Từ chối mở/tham gia/đăng vào nhóm đã xóa; nhóm vẫn tính vào lịch sử tạo trong 24 giờ nếu còn trong khoảng. Trả kết quả Đã xóa. Dữ liệu kết quả theo bước: N11 Hoạt động→Đã xóa; dữ liệu/điểm giữ; không gọi chọn kế nhiệm |
| E5.4 | CANCELLED | Hệ thống không thực hiện xóa/rời do không có xác nhận. Dữ liệu kết quả theo bước: N11 Hoạt động; An vẫn Owner/thành viên duy nhất |
| E6.2 | REJECTED | Hệ thống từ chối Owner rời nhóm Bị khóa; không chuyển Owner hoặc xóa nhóm theo yêu cầu này. Dữ liệu kết quả theo bước: An chưa rời; nhóm/role giữ |
| E7.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Group Mod được tự rời nhóm Khóa, đưa Bình ra; giữ nội dung/tác giả/ẩn danh/điểm. Public còn quyền nội dung mình, quay lại theo cổng khi điều kiện cho phép. Trả đã rời. Dữ liệu kết quả theo bước: Bình→người ngoài; không chuyển/xóaOwner; dữ liệu/điểm giữ |
| E8.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Hòa là thành viên, Member được tự rời kể cả Bị khóa; đưa Hòa ra. Giữ nội dung/tác giả/ẩn danh và điểm. N11 Public nên vẫn sửa/xóa nội dung mình qua M03/M04; quay lại theo SC007, không đặt giới hạn nhóm hoặc tự khôi phục role. Trả đã rời. Dữ liệu kết quả theo bước: Hòa Member→người ngoài; P11/C11 giữ; 20→20; Public; không chặn |
| E9.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Member; đưa Chi ra, giữ nội dung/tác giả/ẩn danh/điểm. Vì Private, sau rời không sửa/xóa nội dung mình; tham gia lại theo cổng nếu đủ điều kiện. Trả đã rời. Dữ liệu kết quả theo bước: Chi ngoài N12; P11/C11 giữ; 20→20; không tự chặn |
| E10.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Chi là thành viên, Member được tự rời kể cả Bị khóa; đưa Chi ra. Giữ nội dung/tác giả/ẩn danh và điểm. N11 Public nên vẫn sửa/xóa nội dung mình qua M03/M04; quay lại theo SC007, không đặt giới hạn nhóm hoặc tự khôi phục role. Trả đã rời. Dữ liệu kết quả theo bước: Chi Member→người ngoài; P11/C11 giữ; 20→20; Public; không chặn |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M11-002 | Owner bị ban tạm/vĩnh viễn, vô hiệu hóa kể cả tự làm, hoặc xóa tài khoản từ M01/M08 | Tự chuyển ngay, không actor giả/SC riêng. N11: Bình bổ nhiệm01/09 sớm hơn Dũng bổ nhiệm lại20/10→Bình Owner; không cộng lần cũ của Dũng. Không Group Mod: Lan vào01/07 sớm hơn Chi01/08→Lan Owner. Chỉ Owner: dùng xóa mềm UC022, nhóm Đã xóa, mọi nội dung không hiện, dữ liệu/điểm giữ. Owner cũ ở lại Member kể cả hoạt động lại; không lấy lại quyền. Thông báo người kế nhiệm. Chạy khi Group Tắt/Bị khóa. Không tự đặt tie-break hoặc lọc ACTIVE (GAP001). | FR-M11-11.01, FR-M11-11.02, FR-M11-11.03, FR-M11-11.04, FR-M11-11.05, FR-M11-11.06, FR-M11-11.07, FR-M11-16.10, FR-M11-15.01, FR-M11-15.02, FR-M11-15.03, FR-M11-01.06, BR-M11-04, BR-M11-23, BR-M11-26, BR-M11-28, BR-M11-29, BR-M11-37, FR-M01-10.01, FR-M01-12.01, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |
| AUT-M11-005 | Sự kiện nhóm hoặc bài vừa hoàn tất đúng nguồn | Mời→người được mời +link; yêu cầu mới→Owner/các Group Mod; chấp nhận yêu cầu→người gửi; bổ nhiệm→người được bổ nhiệm; kick→người bị kick; kế nhiệm chỉ định/tự động→Owner mới; gỡ→tác giả. Bài đăng/từ chối dùng sự kiện M03/M07, Đã đăng giao mốc embedding M13; không hứa tạo embedding xong khi cờ/lỗi của M13. Không báo khi vào ngay Public, từ chối yêu cầu, giáng. Không email hoặc lời mời chấp nhận riêng; thông báo Private vẫn lọc quyền, preview mời chỉ tên/mô tả/link. Thứ tự/lỗi phát GAP007. Thông báo bài mới cho người theo dõi tác giả theo M07 chỉ ở lần công khai đầu đủ điều kiện, không gửi cho bài ẩn danh hoặc người không có quyền xem. | FR-M11-05.02, FR-M11-06.04, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-08.03, FR-M11-08.06, FR-M11-09.06, FR-M11-10.07, FR-M11-11.07, FR-M11-14.06, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, BR-M07-01, FR-M13-03.01, FR-M07-02.22, BR-M07-23 |
| RULE-M11-005 | Rời/kick/gỡ/xóa và hệ quả nội dung/điểm | Rời/kick giữ nội dung, tác giả, lựa chọn ẩn danh và điểm. Public còn cho sửa/xóa nội dung mình theo M03/M04; Private không cho sau rời. Kick không tự chặn, được quay lại theo cổng. Owner tự rời còn người khác phải chọn/xác nhận kế nhiệm, chuyển quyền trước rồi đưa người cũ ra. Owner cuối được cảnh báo và chỉ xóa khi xác nhận, khác kế nhiệm tự động. Gỡ là dấu xóa mềm, bài giữ trạng thái đăng, chỉ tập tác giả/Owner/Group Mod/Mod/Admin theo lớp quyền còn xem; không trừ điểm, có thông báo, không tự hiện lại/khiếu nại cấp nhóm. Xóa nhóm làm mọi nội dung không hiện với ai nhưng giữ dữ liệu/điểm, không tự khôi phục hoặc xóa cứng. Không suy chính sách điểm của việc tác giả tự xóa từ chính sách gỡ nhóm. | FR-M11-09.05, FR-M11-09.07, FR-M11-10.01, FR-M11-10.02, FR-M11-10.08, FR-M11-10.09, BR-M11-24, FR-M12-02.15, FR-M11-15.01, FR-M11-15.02, FR-M11-15.03, FR-M11-15.05, BR-M11-23, FR-M12-02.14, FR-M11-10.03, FR-M11-10.04, FR-M11-10.05, FR-M11-10.06, FR-M11-10.07, FR-M11-14.01, FR-M11-14.02, FR-M11-14.03, FR-M11-14.04, FR-M11-14.05, FR-M11-14.06, FR-M11-14.07, FR-M11-14.08, BR-M11-25, BR-M11-26, BR-M11-30, FR-M12-02.16, FR-M15-02.27 |
| RULE-M11-006 | Nhóm Khóa/Ẩn/Xóa và cờ Group | Khóa chặn với tất cả, kể cả ADMIN/Owner/Group Mod: đăng bài, bình luận, vote, poll, tham gia, mời; duyệt yêu cầu/bài, nhận/mở queue, gỡ, kick, chặn/bỏ chặn, bổ nhiệm/giáng, sửa thông tin/cài đặt, xóa nhóm, Owner rời. Vẫn đọc theo Public/Private, bookmark, báo cáo, Member/Group Mod tự rời và tự kế nhiệm. Rút yêu cầu và chỉ xem danh sách chặn khi Khóa chưa chốt (GAP004). Cờ Tắt chặn mở nhóm/bài/tương tác/thao tác khác của người không ADMIN với đúng thông báo bận; danh sách/lối vào vẫn hiện theo quyền. Giữ dữ liệu, việc tự làm và kiểm duyệt M08; bật lại không bù thao tác bị chặn. ADMIN chỉ miễn cờ, vẫn chịu quyền nhóm, Private, Khóa và hạn tạo, không tự có vai trò nhóm. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, FR-M11-17.01, FR-M11-17.02, FR-M11-17.03, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07, FR-M10-12.08 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | ManualOwnerwithsuccessor | NewOwnerbeforedeparture, creatorstable, singlenotice |
| IMP-02 | Missing/cancel/soleOwner | 409/no-write/confirmedsoftdelete |
| IMP-03 | LOCKEDrolematrix | Ownerdeny,Member/Modleaveallowed |
| IMP-04 | AUTseniority/reappointment | Latestmodappointment only; Memberfallback |
| IMP-05 | AUToldOwnerreactivates | StaysMember,noOwnerreclaim |
| IMP-06 | Tiedcandidate/ineligiblestate | No inventedtie-break/filter,RequiresDecisionexplicit |
| IMP-07 | Transferunique/failure | Correctflushorder, rollbackrestoresoldOwner |
| IMP-08 | OFF/systemandmanual | Systemstillruns,nonADMINmanual503 |
| IMP-09 | HolderFK/rejoin | Historicalmembershipkept,currentaccessrevoked |
| IMP-10 | AccountmultiGroupatomic | No statussuccesswithmissingsuccession/notice |

## 11. Quyết định, trade-off, dependency và source GAP

Giữ GAP-SC-M11-001 về hòa thâm niên/trạng thái ứng viên,007 về multi-owner/account/group/notification transaction và006 về holder mất role. DR-GROUP-MEMBERSHIP-LIFECYCLE phải đồng bộ mọi consumer. Nhánh ambiguity chưa đủ để gen runtime an toàn nếu chưa chốt caller outcome; không tự chọn id hoặc lọc ACTIVE. Proposal transaction/flush giữ source “chuyển trước rời” mà không vi phạm immediateunique. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-001 | NOTE-M11-01; FR-M11-11.01, FR-M11-11.02, BR-M11-26 | AUT002: hòa thời điểm bổ nhiệm/tham gia hoặc trạng thái tài khoản ứng viên kế nhiệm chưa chốt. Chỉ minh họa ứng viên có mốc khác nhau; không tự tie-break/lọc ACTIVE. Chặn đúng trường hợp ứng viên chưa xác định. | AUT002 / kế nhiệm Owner | yes | open | - |

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-006 | NOTE-M11-06; FR-M11-02.05, FR-M11-02.15, FR-M11-13.14, BR-M11-20, BR-M11-39, BR-M11-40, BR-M03-46 | SC018/020/021, AUT003/004: nhóm/Owner/role thay đổi giữa lúc AI/duyệt/khiếu nại chờ, Group Mod có bài chờ rồi thànhOwner, mất role holder chưa đủ hợp đồng. Kiểm quyền hiện tại, không tự nhả sớm/chuyển queue/xả bài; giữ ngoại lệ đã gửi lại không ghi đè. | SC-M11-018, SC-M11-020, SC-M11-021, AUT003/004 | yes | open | - |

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
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/fr/FR-M08.md` | a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0 |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java` | 7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java` | 19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |

<!-- group-qa:completed -->

### Tự review kỹ thuật07/12/2026

- 5 Mermaid/5 SVG render/check đạt; nền trắng, đã preview trên nền tối.
- 3 sequence authored check đạt, diễn giải1..N theo đúng message; operation/owner/constructor/transaction đã đối chiếu.
- 43 link local hợp lệ, không source hash drift.
- 10 E / 11 terminal / 2 AUT; 10 ca IMP dự kiến. Chưa chạy runtime.
