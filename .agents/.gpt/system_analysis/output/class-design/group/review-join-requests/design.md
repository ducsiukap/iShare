# Duyệt hoặc từ chối yêu cầu gia nhập — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC-M11-010: Owner/GroupMod xemPENDINGkèmanswer→approve/reject→Membership/noticeđúngnhánh.Khôngtrộnreasonrejectjoinvớirejectpost.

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
| M1/M2 requestcards/answer | out | JoinReviewService.listPending→JoinRequestPage |
| M3Approve/Rejectbutton | sub | JoinReviewWorkflow.decide(requestId,decision) |
| M4 resultrow/counters | out | JoinDecisionView; memberjoinedAt/noticeonlyapprove |

### SC-M11-010 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-010 | Bình mở danh sách yêu cầu tham gia N12. | Bình Group Mod; N12 Private; R11 U-P Chờ duyệt | M2 | FR-M11-06.01 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod của đúng nhóm, không Khóa; trả các yêu cầu đang Chờ duyệt kèm câu trả lời. | R11 Phúc; câu trả lời=11; Chờ duyệt; không yêu cầu lý do bắt buộc khi từ chối | M3 | FR-M11-06.01, FR-M11-06.05, BR-M11-08, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| M3 | ACT-010 | Bình chọn Chấp nhận R11. | R11; U-P; lựa chọn=Chấp nhận; thời điểm T | M4 | FR-M11-06.02 |
| M4 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Group Mod và R11 còn Chờ duyệt; R11→Đã chấp nhận, Phúc→Member với thời điểm tham gia=T; thông báo trong ứng dụng cho Phúc qua M07. Trả kết quả chấp nhận. | R11 Đã chấp nhận; U-P Member N12, joinAt=T; recipient=U-P | END:SUCCESS | FR-M11-06.02, FR-M11-06.04, FR-M11-06.06, BR-M11-07, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id}/requests`**. SCR-M11-06 hiểnthịPENDINGcards/câutrảlời, row actions.Owner/GroupModđúngnhóm, khôngsystemstaffnonmember. Từchốijoinrequestkhôngreasonbắtbuộc; khácRejectGroupPostluồng14.Rownetworkpending khôngblocktoànlist; successremoveonlyprocessedrowvàrefreshcount,409reload vìrequestcóthểđãrút/xửlý bởi người khác.Unknownoutcomeđọclạistate, khôngPOSTdecisionlặpđểtạoMembershipmới.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupJoinRequestsPage {
        +requestCards JoinRequestCardList
        +answerText Text
        +approveButtons ButtonList
        +rejectButtons ButtonList
        -selectedRequestId number nullable
        -rowPending IdSet
        -nextCursor string nullable
        -initialModel JoinRequestPage nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view JoinDecisionView nullable
        +load() Promise~void~
        +approveJoin(input) Promise~void~
        +rejectJoin(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +listJoinRequests(params) Promise~JoinRequestPage~
        +approveJoin(input) Promise~JoinDecisionView~
        +rejectJoin(input) Promise~JoinDecisionView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class JoinDecisionView {
        +requestId number
        +status GroupJoinRequestStatus
        +membershipId number nullable
        +joinedAt string nullable
      }
    }
    GroupJoinRequestsPage --> GroupApi
    GroupApi --> SharedApi
    GroupJoinRequestsPage --> JoinDecisionView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-06--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-06--default--desktop--dark.dc.html): 16 button, 1 input/select/textarea.
- [SCR-M11-06--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-06--default--desktop.dc.html): 16 button, 1 input/select/textarea.
- [SCR-M11-06--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-06--empty--desktop.dc.html): 10 button, 1 input/select/textarea.
- [SCR-M11-06--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-06--locked--desktop.dc.html): 16 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

Readlisttransaction riêng vớidecisiontransaction. JoinReviewWorkflow đọcscalarrequesterKey rồiUserlocks→Groupownerdecide; Groupownerrecheckrequestgroup/requester/state.Sequencecóread→actorcommandentrymớitương ứngSCmainkhônggiữtransactiontronglúcngườidùngđọc.ExactrequestlàPENDING,existingterminalphảireject,khôngcoiretryApproveidempotent200tráiFR06.06.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupJoinController {
        +requests(actor,gid,cursor) ApiResponse~JoinRequestPage~
        +approve(actor,gid,rid) ApiResponse~JoinDecisionView~
        +reject(actor,gid,rid) ApiResponse~JoinDecisionView~
      }
    }
    namespace Service {
      class JoinReviewService {
        <<interface>>
        +listPending(actor,gid,cursor) JoinRequestPage
        +requestKey(gid,rid) RequestKey
        +decide(actor,gid,rid,decision) JoinDecision
      }
      class JoinReviewServiceImpl {
        +listPending(actor,gid,cursor) JoinRequestPage
        +requestKey(gid,rid) RequestKey
        +decide(actor,gid,rid,decision) JoinDecision
      }
    }
    namespace Workflow {
      class JoinReviewWorkflow {
        +decide(actor,gid,rid,decision) JoinDecisionView
      }
    }
    namespace OwnerPorts {
      class UserActionService {
        +lockActorAndTarget(actor,userId) UserReferenceMap
      }
      class GroupPermissions {
        +requireJoinReviewer(actor,group,role) void
      }
      class UserPresentationService {
        +applicants(userIds,actor) UserPresentationMap
      }
      class NotificationService {
        +recordJoinApproved(context) NoticeReceipt
        +pushAfterCommit(receipts) void
      }
      class JoinReviewMapper {
        +page(rows,presentations) JoinRequestPage
        +decision(result) JoinDecisionView
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(gid) Optional~Group~
      }
      class GroupMemberRepository {
        +findRole(gid,uid) Optional~GroupRole~
        +save(member) GroupMember
      }
      class GroupJoinRequestRepository {
        +pagePending(gid,cursor,limitPlusOne) JoinRequestRowList
        +findByIdAndGroupForUpdate(rid,gid) Optional~GroupJoinRequest~
      }
      class GroupJoinBlockRepository {
        +exists(gid,uid) boolean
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
        +reject() void
      }
    }
    GroupJoinController --> JoinReviewService
    JoinReviewServiceImpl ..|> JoinReviewService
    JoinReviewServiceImpl --> GroupRepository
    JoinReviewServiceImpl --> GroupMemberRepository
    JoinReviewServiceImpl --> GroupJoinRequestRepository
    JoinReviewServiceImpl --> GroupJoinBlockRepository
    GroupJoinController --> JoinReviewWorkflow
    JoinReviewWorkflow --> JoinReviewService
    JoinReviewWorkflow --> UserActionService
    JoinReviewWorkflow --> NotificationService
    JoinReviewWorkflow --> JoinReviewMapper
    JoinReviewServiceImpl --> GroupPermissions
    JoinReviewServiceImpl --> UserPresentationService
    JoinReviewServiceImpl --> JoinReviewMapper
    GroupJoinRequestRepository --> GroupJoinRequest
    GroupMemberRepository --> GroupMember
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type JoinRequestView={requestId:number;requester:UserPresentation;answer:string|null;status:'PENDING'}
type JoinRequestPage={items:JoinRequestView[];nextCursor:string|null}
type JoinDecisionView={requestId:number;status:'APPROVED'|'REJECTED';membershipId:number|null;joinedAt:string|null}
```
GET `/api/v1/groups/{gid}/join-requests?cursor=...`; POST`/{rid}/approve` or`/{rid}/reject` emptybody→200decision.400badshape;401guest;403wronggroupRole;404missing/crossgroup/deleted/HIDDEN;409LOCKED/nonPENDING/inconsistentblockedpending;503OFFnonADMIN. KhôngnhậnactorId/requesterId/newRole/bodyreasonbắtbuộc.

Pendingquery`WHEREgroup_id=:gid ANDstatus=PENDING ORDERBYidASC`limit20/max50technical.No submittedAt/questionsnapshot giảvìentitykhôngcó. Rolecurrenttừmembership; scalarrequestkeytrướclockIDs,rechecksameunderGroup+requestlock.UniqueMember(group,user),partialuniquePENDINGchặndupl.Leave/kickoldMemberkhôngngănnewrequest.

Approve mutatesGroupJoinRequest.status +newGroupMember(MEMBER,now,null,requesterRef,group); rejectchỉstatus.Sourceanswerkhôngxóa, newresubmissionmớiđượcphép.NotificationGROUP_JOIN_APPROVEDchongườigửi, joinrequestRejectedkhôngnotice/noemail.Fieldmappingexplicitrowquery+UserPresentation; displaycurrentquestionkhôngđượctuyênbốlàhistoricalquestioncủarequestnếunguồnthiếusnapshot.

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

1. Chỉ Owner/Group Mod hiện hành đọc hàng chờ yêu cầu và trả lời. Không cho system role thay quyền nhóm; query lọc đúng gid/PENDING, không expose historical requests không thuộc scope.
2. Command chọn request và quyết định rõ APPROVE/REJECT. Planner lấy requesterId, User locks tăng dần rồi Group và request; recheck plan/actor/current lifecycle/block/PENDING trước mutation.
3. APPROVE tạo membership MEMBER mới với joinedAt=now, đổi request APPROVED và thông báo requester cùng transaction. REJECT đổi request REJECTED, giữ record/answer, không thêm cooldown hoặc notice không có trong nguồn.
4. Hai reviewer đồng thời chỉ một transition; request đã WITHDRAWN/đã xử lý trả409. Không tự biến retry thành approval mới hoặc reset timestamp.
5. Query response đi từ repository→service→controller, mapper không trả thẳng vượt caller. SSE sau commit, lỗi persist rollback membership/request/notice.
6. Shared transaction giữ invariant dễ kiểm chứng; eventual approval tiết kiệm thời gian request nhưng có trạng thái nửa chừng chưa được hợp đồng nguồn cho phép. Không thay bằng async. GAP002 giữ cách xử lý snapshot/format câu hỏi.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupJoinRequestsPage
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id}/requests
    P->>P: capture route and auth epoch
    P->>A: listJoinRequests(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/join-requests
    S-->>H:200 JoinRequestPage or typed rejection
    H-->>A: numeric envelope
    A-->>P: JoinRequestPage
    alt Chấp nhận yêu cầu
    U->>P: Chấp nhận yêu cầu
    P->>P: validate and capture EmptyCommand
    P->>A: approveJoin(input)
    A->>H: apiFetch approveJoin
    H->>S: POST /api/v1/groups/id/join-requests/rid/approve
    S-->>H: JoinDecisionView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: JoinDecisionView
    else Từ chối yêu cầu
    U->>P: Từ chối yêu cầu
    P->>P: validate and capture EmptyCommand
    P->>A: rejectJoin(input)
    A->>H: apiFetch rejectJoin
    H->>S: POST /api/v1/groups/id/join-requests/rid/reject
    S-->>H: JoinDecisionView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: JoinDecisionView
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
    participant S as JoinReviewServiceImpl
    participant R as GroupRepository
    participant Q as GroupJoinRequestRepository
    participant M as GroupMemberRepository
    participant P as GroupPermissions
    participant UP as UserPresentationService
    participant MAP as JoinReviewMapper
    participant W as JoinReviewWorkflow
    participant U as UserActionService
    participant B as GroupJoinBlockRepository
    participant JR as GroupJoinRequest
    participant GM as GroupMember
    participant N as NotificationService
    C->>S: listPending(actor,gid,cursor)
    S->>P: requireJoinReviewer(actor,group,role)
    S->>Q: pagePending(gid,cursor,limitPlusOne)
    Q-->>S: JoinRequestRowList
    S->>UP: applicants(userIds,actor)
    UP-->>S: UserPresentationMap
    S->>MAP: page(rows,presentations)
    MAP-->>S:200 via service
    S-->>C:200 JoinRequestPage
    C->>W: decide(actor,gid,rid,decision)
    W->>S: requestKey(gid,rid)
    S-->>W: RequestKey
    W->>U: lockActorAndTarget(actor,requesterId)
    W->>S: decide(actor,gid,rid,decision)
    S->>R: findByIdForUpdate(gid)
    S->>P: requireJoinReviewer(actor,group,role)
    S->>Q: findByIdAndGroupForUpdate(rid,gid)
    S->>B: exists(gid,requesterId)
    alt Approve still pending
    S->>JR: approve()
    S->>GM: new GroupMember(MEMBER,now,null,userRef,group)
    S->>M: save(member)
    else Reject still pending
    S->>JR: reject()
    end
    S-->>W: JoinDecision
    opt APPROVED actual transition
    W->>N: recordJoinApproved(context)
    N-->>W: NoticeReceipt
    end
    W->>MAP: decision(result)
    MAP-->>W: JoinDecisionView
    W->>N: pushAfterCommit(receipts)
    W-->>C:200 decision after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. SC010M1/M2readonlytransaction, khôngmởduyệtchoMember/systemModnonmember.

2. ImplementationđọccurrentGroup/role/flags; noLOCKED/HIDDEN/deleted, OwnerorGroupModrequired.

3. OwnqueryPENDINGonly, idkeysetASCtechnical; answerrawkhôngHTMLexecute.

4. requestId/requesterId/answer/status, sourcekhôngcóquestionSnapshothoặcsubmittedAt.

5. BatchUserpresentation, noemails/PIIdeleted.

6. Nhãn/trangcánhântheocurrentlifecycle.

7. TạolistDTOchoactorđãđượcphép, khôngJPAentities.

8. Readtxkếtthúc; actorchủđộngchọncommandmớiởclient.

9. Service trả model đã map cho controller; không vượt caller.

10. SC010M3/M4chấpnhận/từchối làrequestriêng, khôngdecisionmặcdịnhkhiGET.

11. ScalarrequesterIdforlockplanning, nopathPIIHTTP.

12. Writephasevẫnrechecktargetthuộcgroupvàkhôngđổi requester.

13. SortedUserlocks,currentactorgrant,targetreference, beforeGroup.

14. SharedwriteTXbaoMembership/Request+notice.

15. Currentflags/state/membershiprole, staleUIkhôngcấpquyền.

16. NonReviewer403/LOCKED409/OFF503beforemutation.

17. MustPENDING, crossgroup404, nonPENDING409; serializewithdraw/block/autoaccept.

18. Blockvàrequeststatesphảiđồngbộ; blockedpendinginconsistencykhôngapprovebypass.

19. PENDING→APPROVED, giữanswer/history.

20. joinedAtservernowunderlock, sourceconstructor5args.

21. Uniquemembership, failure rollbackRequesttransition.

22. PENDING→REJECTED, khôngcầnreason, khôngMemberinsert vàkhôngnotice.

23. Actualoutcome/requester/Grouprefs, notmassassignedstate.

24. GROUP_JOIN_APPROVEDrequiredin-appsametx, noemail.

25. Failure rollbackAPPROVED+Member, nocommitpartial.

26. status/requestIdtừrequest,membershipId/joinedAttừcreatedMemberorNULL.

27. NoNoticeforreject, sourcefuturependingresubmitallowed.

28. AfterDBcommit, noduplicatedBFeventfromlist/decision.

29. UIremoverow,409reloadwhenalreadyprocessed,noautomaticretry.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-010 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M3 | Bình chọn Từ chối R11 đang Chờ duyệt | E1.1 | FR-M11-06.03, FR-M11-06.06, FR-M11-06.09, FR-M11-04.04, BR-M11-09, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | system | M4 | R11 đã được xử lý/rút trước lúc nhận quyết định | E2.1 | FR-M11-06.06 |
| E3 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E3.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E4 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E4.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E5 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E5.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E6 | system | M4 | Tại lúc lưu, nhóm đang Bị khóa (từ lúc đọc hoặc chuyển sau đó) hoặc cờ Group đã Tắt với người không ADMIN | E6.1 | FR-M11-16.07, FR-M11-17.01, FR-M11-17.08, BR-M11-28, BR-M11-29 |
| E7 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Group Mod; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-06.01, FR-M11-17.03, FR-M10-12.08, FR-M11-06.05, BR-M11-08, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M11-06.02, FR-M11-06.04, FR-M11-06.06, BR-M11-07, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |
| E8 | system | M1 | ACT-009 — Chi Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-06.05, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-06.05, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-008 — Minh MODERATOR không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-06.05, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E11 | system | M1 | ACT-007 — Hòa ADMIN không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E11.1 | FR-M11-06.05, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E12 | system | M1 | ACT-011 — An Owner thực hiện chức năng kiểm duyệt/quản lý nhóm, vẫn đúng đích và holder khi cần. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E12.1 | FR-M11-06.01, FR-M11-06.05, BR-M11-08, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M11-06.02, FR-M11-06.04, FR-M11-06.06, BR-M11-07, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 REJECTED | NoMember/noreasonrequired/noNotice, mayresubmitimmediately. |
| E2 | 409 | NonPENDINGnoeffects, refreshrow. |
| E3 | 503 | OFFnonADMINcannotopenoract. |
| E4 | 404 | Deleted/HIDDENnoqueue. |
| E5 | 409/503 current guard | LOCKED/flagOFFatreadorwritechặn, giữformreadonlystate. |
| E6 | 409/503 current guard | LOCKED/flagOFFatreadorwritechặn, giữformreadonlystate. |
| E7 | 200 APPROVED | ADMINđúngGroupModquaOFF/Ownerallowed; createdMember+notice. |
| E8 | 403 | Member/outsider/systemstaffnotGroupModnoreviewrights. |
| E9 | 403 | Member/outsider/systemstaffnotGroupModnoreviewrights. |
| E10 | 403 | Member/outsider/systemstaffnotGroupModnoreviewrights. |
| E11 | 403 | Member/outsider/systemstaffnotGroupModnoreviewrights. |
| E12 | 200 APPROVED | ADMINđúngGroupModquaOFF/Ownerallowed; createdMember+notice. |

### SC-M11-010 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Group Mod và R11 còn Chờ duyệt; R11→Đã chấp nhận, Phúc→Member với thời điểm tham gia=T; thông báo trong ứng dụng cho Phúc qua M07. Trả kết quả chấp nhận. Dữ liệu kết quả theo bước: R11 Đã chấp nhận; U-P Member N12, joinAt=T; recipient=U-P |
| E1.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Group Mod/không Khóa và R11 còn Chờ duyệt, R11→Đã từ chối; không thêm Member hoặc thông báo từ chối. Trả quyết định, người gửi được gửi yêu cầu mới ngay không giới hạn lần/cooldown. Dữ liệu kết quả theo bước: R11 Đã từ chối; U-P vẫn người ngoài; không thông báo |
| E2.1 | REJECTED | Hệ thống kiểm R11 không còn Chờ duyệt, từ chối chấp nhận hoặc từ chối lần nữa; giữ trạng thái hiện tại. Dữ liệu kết quả theo bước: R11 Đã rút/Đã chấp nhận/Đã từ chối; không quyết định mới |
| E3.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E4.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E5.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E6.1 | REJECTED | Hệ thống kiểm lại điều kiện hiện tại; nếu cờ Tắt từ chối đúng thông báo “Hệ thống đang bận, vui lòng thử lại sau”, nếu Khóa từ chối hành vi đã bị chặn. Không dùng lần đọc trước để hoàn tất thay đổi. Dữ liệu kết quả theo bước: Không có thay đổi được yêu cầu của lần lưu này; trạng thái hiện tại giữ |
| E7.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Group Mod và R11 còn Chờ duyệt; R11→Đã chấp nhận, Phúc→Member với thời điểm tham gia=T; thông báo trong ứng dụng cho Phúc qua M07. Trả kết quả chấp nhận. Dữ liệu kết quả theo bước: R11 Đã chấp nhận; U-P Member N12, joinAt=T; recipient=U-P |
| E8.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E9.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E10.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E11.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E12.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm lại Group Mod và R11 còn Chờ duyệt; R11→Đã chấp nhận, Phúc→Member với thời điểm tham gia=T; thông báo trong ứng dụng cho Phúc qua M07. Trả kết quả chấp nhận. Dữ liệu kết quả theo bước: R11 Đã chấp nhận; U-P Member N12, joinAt=T; recipient=U-P |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M11-005 | Sự kiện nhóm hoặc bài vừa hoàn tất đúng nguồn | Mời→người được mời +link; yêu cầu mới→Owner/các Group Mod; chấp nhận yêu cầu→người gửi; bổ nhiệm→người được bổ nhiệm; kick→người bị kick; kế nhiệm chỉ định/tự động→Owner mới; gỡ→tác giả. Bài đăng/từ chối dùng sự kiện M03/M07, Đã đăng giao mốc embedding M13; không hứa tạo embedding xong khi cờ/lỗi của M13. Không báo khi vào ngay Public, từ chối yêu cầu, giáng. Không email hoặc lời mời chấp nhận riêng; thông báo Private vẫn lọc quyền, preview mời chỉ tên/mô tả/link. Thứ tự/lỗi phát GAP007. Thông báo bài mới cho người theo dõi tác giả theo M07 chỉ ở lần công khai đầu đủ điều kiện, không gửi cho bài ẩn danh hoặc người không có quyền xem. | FR-M11-05.02, FR-M11-06.04, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-08.03, FR-M11-08.06, FR-M11-09.06, FR-M11-10.07, FR-M11-11.07, FR-M11-14.06, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, BR-M07-01, FR-M13-03.01, FR-M07-02.22, BR-M07-23 |
| RULE-M11-003 | Tham gia/yêu cầu/mời/chặn | Public không câu hỏi vào ngay và không thông báo; Public có câu hỏi hoặc Private gửi Chờ duyệt, có câu hỏi bắt buộc trả lời, tối đa một câu hỏi. Người gửi rút của mình→Đã rút. Không trùng Chờ duyệt, sau từ chối gửi mới ngay không hạn lần/cooldown. Chặn mọi cách vào, chặn chuyển yêu cầu Chờ duyệt→Đã từ chối; bỏ chặn chỉ mở cổng lại, không khôi phục yêu cầu/membership. Mọi thành viên mời, link chung không hạn/thu hồi/tạo lại, mời cụ thể chỉ thông báo kèm link, người được mời vẫn đi cổng. Xem danh sách chặn là mục tiêu đọc độc lập, không thay dữ liệu. | FR-M11-04.01, FR-M11-04.02, FR-M11-04.03, FR-M11-04.04, FR-M11-04.05, FR-M11-04.06, FR-M11-04.07, FR-M11-04.08, FR-M11-04.09, FR-M11-04.10, FR-M11-05.01, FR-M11-05.02, FR-M11-05.03, FR-M11-05.04, FR-M11-05.05, FR-M11-05.06, FR-M11-05.07, FR-M11-06.01, FR-M11-06.02, FR-M11-06.03, FR-M11-06.04, FR-M11-06.05, FR-M11-06.06, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-07.01, FR-M11-07.02, FR-M11-07.03, FR-M11-07.04, FR-M11-07.05, BR-M11-03, BR-M11-07, BR-M11-08, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-32, BR-M11-36, BR-M11-37 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | ApprovevsReject | Member+noticeonlyapprove,noreasonreject |
| IMP-02 | Alreadyterminal/withdrawrace | 409norepeatedeffects |
| IMP-03 | OwnerGroupModvsSystemstaff | OnlyactualgroupRole grants |
| IMP-04 | Flag/lockchangesbetweenGETPOST | Writecurrentguards |
| IMP-05 | Member/noticepersistfailure | Rollbackrequeststatus/member |
| IMP-06 | Questioneditedafterrequest | Noinventedhistoricalsnapshot,answerretained |
| IMP-07 | Batchpresentation | NoUserPII/foreignreporeads |
| IMP-08 | Crossgrouprequestid | 404beforestatechange |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-002vềquestion/answer/trim/versionlàsourcegaptáctớianswersdisplay, chưađóng.CácsourceGroupJoinRequestkhôngsubmittedAt/processedBy/questionSnapshot; nếuUIcầnhistorytruyvếtphảicóDRmigrationriêng.Atomicrequirednotice theoADR003,cầnalignNotificationcontractTV1khi code. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-002 | NOTE-M11-02; FR-M11-01.08, FR-M11-01.09, FR-M11-02.11, BR-M11-31, BR-M11-08 | SC001/002/007/010: đơn vị Unicode/trim, độ dài câu hỏi/câu trả lời và phiên bản câu hỏi sau sửa chưa chốt. Biên dùng ASCII100/101 và500/501, không tự trim/chặn dài câu hỏi/snapshot câu cũ. | SC-M11-001, SC-M11-002, SC-M11-007, SC-M11-010 | yes | open | - |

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
- 12 E / 13 terminal / 1 AUT; 8 ca IMP dự kiến. Chưa chạy runtime.
