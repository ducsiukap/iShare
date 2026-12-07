# Gia nhập hoặc rút yêu cầu đang chờ — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC007/008 gộp một hành trình gia nhập và quản lý request của chính mình; sự khácbiệt instant/request/withdraw nằm trong command guards. Không cócooldown, inviteaccept khôngbỏquacổng.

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
| Joinbutton/state | sub/out | JoinService.options/join→JoinOutcome |
| Question/answerdialog | in/out | CurrentJoinOptions.question→JoinRequest.answer |
| Rút ownrequest | sub | withdraw(actor,gid,rid), giữrow |

### SC-M11-007 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Phúc chọn Tham gia N11. | N11 Public, không câu hỏi; Phúc người ngoài; T; có thể đến từ LINK-N11 | M2 | FR-M11-04.01, FR-M11-05.05 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm đăng nhập, nhóm không Khóa, Phúc không bị nhóm chặn và không có yêu cầu Chờ duyệt trùng. Public không câu hỏi nên thêm ngay Member với thời điểm tham gia=lúc chọn T; không giới hạn tổng nhóm. Không phát thông báo vào ngay. Trả kết quả đã tham gia. | U-P ngoài nhóm→Member; joinAt=T; không tạo yêu cầu Chờ duyệt hoặc lời mời riêng | END:SUCCESS | FR-M11-04.01, FR-M11-04.06, FR-M11-04.07, FR-M11-04.09, FR-M11-05.04, FR-M11-05.05, FR-M11-06.08, BR-M11-03, BR-M11-07, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

### SC-M11-008 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Phúc yêu cầu rút R11 của mình. | R11/U-P/N12/Chờ duyệt; không xóa bản ghi yêu cầu | M2 | FR-M11-04.10 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm R11 thuộc Phúc và còn Chờ duyệt; chuyển R11→Đã rút, giữ dữ liệu yêu cầu. Trả kết quả đã rút, không thêm Phúc làm Member. | R11 Chờ duyệt→Đã rút; U-P vẫn người ngoài N12 | END:SUCCESS | FR-M11-04.10, BR-M11-36, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id} join controls`**. SCR-M11-03/04: Public khôngquestion vào ngay; Publiccóquestion/Private mởanswerdialog khi cần. Nút chính phảnánh JOINED/PENDING/OUTSIDE của chínhviewer. Không cooldown sau reject, không reuse request bịrút thànhPENDING. Question bắtbuộccóanswer khi groupcurrentquestionkhôngtrống; lỗi400giữanswer,409reloadjoinstate. Guestnhắc login, khôngauto-join chỉvìmởinvitepreview. RútPENDING giữrecord vàđượcphépkhiGroupLOCKED, khácJOINbịchặn. Invitecode chỉlocator luồngmời, khôngcấpPrivatebodygrant.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupJoinAction {
        +joinButton Button
        +withdrawButton Button
        +questionDialog Dialog
        +answerField TextArea
        +pendingStatus StatusLabel
        -answer string
        -ownRequestId number nullable
        -joinOptions JoinOptions
        -initialModel JoinOptions nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view JoinOutcome nullable
        +load() Promise~void~
        +joinGroup(input) Promise~void~
        +withdrawRequest(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +getJoinOptions(params) Promise~JoinOptions~
        +joinGroup(input) Promise~JoinOutcome~
        +withdrawRequest(input) Promise~JoinOutcome~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class JoinOutcome {
        +state JoinState
        +requestId number nullable
        +membershipId number nullable
        +joinedAt string nullable
      }
    }
    GroupJoinAction --> GroupApi
    GroupApi --> SharedApi
    GroupJoinAction --> JoinOutcome
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-03--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--pending--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-04--default--desktop--dark.dc.html): 8 button, 2 input/select/textarea.
- [SCR-M11-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-04--default--desktop.dc.html): 8 button, 2 input/select/textarea.
- [SCR-M11-04--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-04--forbidden--desktop.dc.html): 7 button, 1 input/select/textarea.
- [SCR-M11-04--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-04--validation--desktop.dc.html): 8 button, 2 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

GroupJoinWorkflow đặt transaction cho actualmembership/request+requirednotice. JoinService ownerGroup xử lýgate/samegroup/ownrequest/block/uniqueness. Không dùngGroupPage normalread làmđiềukiệnPrivatejoin vìngười ngoàiđangxinmember; JoinOptions chỉcâuhỏi/mystatus, khônggroupposts/memberlist. Requestsource4args khôngcreatedAt/questionsnapshot, đểGAP002nếucầnformat/snapshotmới.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupJoinController {
        +options(actor,id) ApiResponse~JoinOptions~
        +join(actor,id,input) ApiResponse~JoinOutcome~
        +withdraw(actor,id,rid) ApiResponse~JoinOutcome~
      }
    }
    namespace Service {
      class JoinService {
        <<interface>>
        +options(actor,id) JoinOptions
        +join(actor,id,input) JoinTransition
        +withdraw(actor,id,rid) JoinTransition
      }
      class JoinServiceImpl {
        +options(actor,id) JoinOptions
        +join(actor,id,input) JoinTransition
        +withdraw(actor,id,rid) JoinTransition
      }
    }
    namespace Workflow {
      class GroupJoinWorkflow {
        +execute(actor,id,command) JoinOutcome
      }
    }
    namespace Policy {
      class UserActionService {
        +lockAndRequire(actor,action) ActorGrant
      }
      class GroupPermissions {
        +requireJoin(actor,group) void
        +requireOwnWithdraw(actor,group,request) void
      }
      class NotificationService {
        +recordJoinRequested(group,request,moderatorIds) NoticeReceiptList
        +pushAfterCommit(receipts) void
      }
      class JoinMapper {
        +outcome(transition) JoinOutcome
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(id) Optional~Group~
      }
      class GroupMemberRepository {
        +findByGroupAndUser(gid,uid) Optional~GroupMember~
        +save(member) GroupMember
        +moderatorUserIds(gid) IdList
      }
      class GroupJoinRequestRepository {
        +findPendingForUserForUpdate(gid,uid) Optional~GroupJoinRequest~
        +findByIdAndGroupForUpdate(rid,gid) Optional~GroupJoinRequest~
        +save(request) GroupJoinRequest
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
        +withdraw() void
      }
    }
    JoinServiceImpl ..|> JoinService
    JoinServiceImpl --> GroupRepository
    JoinServiceImpl --> GroupMemberRepository
    JoinServiceImpl --> GroupJoinRequestRepository
    JoinServiceImpl --> GroupJoinBlockRepository
    GroupJoinController --> GroupJoinWorkflow
    GroupJoinWorkflow --> UserActionService
    GroupJoinWorkflow --> JoinService
    JoinServiceImpl --> GroupPermissions
    GroupJoinWorkflow --> NotificationService
    GroupJoinWorkflow --> JoinMapper
    GroupJoinRequestRepository --> GroupJoinRequest
    GroupMemberRepository --> GroupMember
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type JoinOptions={groupId:number;joinQuestion:string|null;mode:'INSTANT'|'REQUEST';myState:'OUTSIDE'|'PENDING'|'JOINED';myRequestId:number|null}
type JoinRequest={answer?:string|null}
type JoinOutcome={state:'JOINED'|'PENDING'|'WITHDRAWN';requestId:number|null;membershipId:number|null;joinedAt:string|null}
```
GET `/api/v1/groups/{id}/join-options` authenticated narrowforminfo, khôngnormalPrivatepage; POST `/groups/{id}/join` bodyanswer?200outcome. DELETE `/groups/{id}/join-requests/{rid}`200WITHDRAWN (pathproposedtườngminhridđểkiểmown, ARCHminealiascóthểadapter).400answer,401Guest,403blocked/nonown,404missing/crossgroup/deleted/hidden,409pendingduplicate/LOCKEDjoin/nonPENDINGwithdraw,503OFFnonADMIN.

QueryunderGrouplock: blockexists, ownPENDING, ownmembership. Unique `(group_id,user_id)` membership; partialunique `(group_id,requester_id) WHERE status='PENDING'`; khônguniqueallrequests vìtừchốigửilạingay. Requestsource khôngtimestamp/questionSnapshot; currentquestion áprequestmới, historyanswerkhôngrewrite. GROUPLOCKED allowownWITHDRAW nhưngkhôngJOIN; sourceGAP004đãresolved, khônggiữchặnnhầm.

CreatedMember joinedAtnow, modAppointedAtnull, roleMEMBER. CreatedRequest(answer,PENDING,requesterRef,group). WithdrawchỉstatusWITHDRAWN; noDELETErecord/noMember/no notice. Requestcreated notificationGROUP_JOIN_REQUESTED choOwner/currentGroupMods cùngtx; instantjoinkhôngnotice. JoinOptions khôngpost/memberlist/privatefullmetadata, khôngcấpreadgrant chỉvìbiếtID/đọcquestion.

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

1. JoinOptions là cổng tham gia riêng: chỉ metadata/câu hỏi/trạng thái của chính viewer. Người ngoài Private không cần vượt normal Group detail để gửi yêu cầu; không vì vậy được xem bài hoặc danh sách thành viên.
2. User lock rồi Group lock; kiểm current group/state/cờ, membership, block và PENDING hiện tại. Block chặn mọi lối kể cả invite; chỉ một PENDING, nhưng REJECTED/WITHDRAWN không cản nộp lại ngay.
3. PUBLIC không câu hỏi tạo Member ngay, không tạo request hoặc notice ngoài nguồn. Các trường hợp khác tạo GroupJoinRequest PENDING, answer bắt buộc khi câu hỏi hiện tại có nội dung. Không overwrite request cũ.
4. Với PENDING mới, đọc recipient IDs của Owner/Group Mod hiện hành qua Group owner, trả trong transition rồi workflow gọi NotificationService. Request/required notices cùng transaction.
5. Withdraw chỉ requester và đúng PENDING của nhóm đích; đặt WITHDRAWN, giữ record và answer. LOCKED cho rút yêu cầu của mình nhưng OFF vẫn gate user-entry nonADMIN. Không notification rút theo suy đoán.
6. Partial unique PENDING/current membership bảo vệ cạnh tranh nhưng không thay quyền/current state check. Khóa Group đơn giản hơn optimistic-only khi phải đồng bộ block/settings/autoaccept; giá là contention, cần đo. Format/snapshot câu hỏi còn GAP002.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupJoinAction
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id} join controls
    P->>P: capture route and auth epoch
    P->>A: getJoinOptions(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/join-options
    S-->>H:200 JoinOptions or typed rejection
    H-->>A: numeric envelope
    A-->>P: JoinOptions
    alt Tham gia hoặc gửi yêu cầu
    U->>P: Tham gia hoặc gửi yêu cầu
    P->>P: validate and capture JoinRequest
    P->>A: joinGroup(input)
    A->>H: apiFetch joinGroup
    H->>S: POST /api/v1/groups/id/join
    S-->>H: JoinOutcome or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: JoinOutcome
    else Rút yêu cầu của mình
    U->>P: Rút yêu cầu của mình
    P->>P: validate and capture EmptyCommand
    P->>A: withdrawRequest(input)
    A->>H: apiFetch withdrawRequest
    H->>S: DELETE /api/v1/groups/id/join-requests/requestId
    S-->>H: JoinOutcome or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: JoinOutcome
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
    participant W as GroupJoinWorkflow
    participant U as UserActionService
    participant S as JoinServiceImpl
    participant R as GroupRepository
    participant P as GroupPermissions
    participant B as GroupJoinBlockRepository
    participant Q as GroupJoinRequestRepository
    participant M as GroupMemberRepository
    participant JR as GroupJoinRequest
    participant GM as GroupMember
    participant N as NotificationService
    participant MAP as JoinMapper
    C->>W: execute(actor,groupId,command)
    W->>U: lockAndRequire(actor,JOIN_OR_WITHDRAW)
    U-->>W: ActorGrant and userRef
    W->>S: join(actor,id,input) or withdraw(actor,id,rid)
    S->>R: findByIdForUpdate(groupId)
    alt JOIN
    S->>P: requireJoin(actor,group)
    S->>B: exists(groupId,actorId)
    B-->>S: blocked boolean
    S->>Q: findPendingForUserForUpdate(groupId,actorId)
    Q-->>S: own pending or none
    S->>M: findByGroupAndUser(groupId,actorId)
    M-->>S: membership or none
    alt PUBLIC and no current question
    S->>GM: new GroupMember(MEMBER,now,null,userRef,group)
    S->>M: save(member)
    else Request-based join
    S->>S: validate answer against current question
    S->>JR: new GroupJoinRequest(answer,PENDING,userRef,group)
    S->>Q: save(request)
    end
    else WITHDRAW own PENDING
    S->>Q: findByIdAndGroupForUpdate(rid,groupId)
    S->>P: requireOwnWithdraw(actor,group,request)
    S->>JR: withdraw()
    end
    opt New PENDING requires recipients
    S->>M: moderatorUserIds(groupId)
    M-->>S: current moderator IDs
    end
    S-->>W: JoinTransition
    opt Newly created PENDING request
    W->>N: recordJoinRequested(group,request,moderatorIds)
    N-->>W: NoticeReceiptList
    end
    W->>MAP: outcome(transition)
    MAP-->>W: JoinOutcome
    W->>N: pushAfterCommit(receipts)
    W-->>C:200 JoinOutcome after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. commandJOIN(answer?) hoặcWITHDRAW(rid); actor khôngtừbody.

2. Usercurrentproof/flags, ADMINcờexempt nhưngLOCKEDjoinkhôngđượcmiễn.

3. Managedref choownFK, khôngtựlấyUserrepo.

4. Join cùngworkflowtx, desiredowntransition khôngauthorizationbằngFEbuttons.

5. Serialize join/autoaccept/block/delete/privacychanges; missing/deleted/HIDDEN404 trướcchildquery.

6. CurrentGroupOFFnonADMIN503, LOCKED409. Privatejoinlàrequest, khôngcấpreadbody.

7. Blockchặnvàongay/request/invite, khôngbypass bằngInvitecode.

8. true403no-write, khôngngầmdeleteblock.

9. Chỉ1PENDING; existingPending409 khôngoverwriteanswer.

10. REJECTED/WITHDRAWN làhistory, khôngcảnresubmit vàkhôngbịxoá.

11. Existingmember409/đọc lại status, không chènthànhviênthứhai.

12. No globalmembershipquota.

13. now sauGroup lock; khôngPENDINGrequest choinstantjoin.

14. Uniquemembership(group,user), requiredwrite. No noticeforinstantjoin.

15. Cóquestion thìanswerkhôngtrống; khôngtựmaxlen/trim/oldquestionsnapshotngoàinguồn.

16. Đúng4args, giữoldrequests, khôngInvitationentity.

17. Partialunique pending(group,requester), not globalunique(requester,group) vìlịch sử đượcgửi lại.

18. Crossgroup/missing404; currentrequester phảiactor, rid khônggrant.

19. Nonowner403, nonPENDING409. LOCKEDvẫnallowtheoUS2.3/SC008E6; GroupOFFvẫnbịchặnnonADMIN.

20. PENDING→WITHDRAWN, giữanswer/requestrow, khôngMember insert hoặcnotice.

21. Owner và Group Mod hiện hành, leftAt=NULL; trả IDs qua transition, không gọi foreign repository.

22. Chỉ recipient scope nhóm này, không system Mod/Admin mặc định.

23. JOINED/PENDING/WITHDRAWN vàactualIDs, khôngfalse joinednếu chỉrequest.

24. Owner+cácGroupMod nhậnin-app; recipients currentmembership quaJoinService result, khôngforeignrepo ởNotificationcaller.

25. Requirednoticefailrollbacknewrequest; instantjoin/withdrawkhôngnotice.

26. Map currentstate vàownID/joinedAt từmember/request.

27. Committrướcack; typedstate choFEbutton/requestdialog.

28. Saucommit, khôngauto-retryDBwritevìSSEdisconnect.

29. FEjoinstateđúng, privatebodychỉreloadsauactualJOINED/approved theoquyềnmới.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-007 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Public có câu hỏi cần gửi yêu cầu | E1.1 | FR-M11-04.02, FR-M11-04.03, FR-M11-04.06, FR-M11-04.07, FR-M11-04.08, FR-M11-04.09, FR-M11-05.05, FR-M11-06.07, BR-M11-07, BR-M11-08, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |
| E2 | user-choice | M1 | Private không câu hỏi cần gửi yêu cầu | E2.1 | FR-M11-04.02, FR-M11-04.03, FR-M11-04.06, FR-M11-04.07, FR-M11-04.08, FR-M11-04.09, FR-M11-05.05, FR-M11-06.07, BR-M11-07, BR-M11-08, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |
| E3 | user-choice | M1 | Private có câu hỏi cần gửi yêu cầu | E3.1 | FR-M11-04.02, FR-M11-04.03, FR-M11-04.06, FR-M11-04.07, FR-M11-04.08, FR-M11-04.09, FR-M11-05.05, FR-M11-06.07, BR-M11-07, BR-M11-08, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |
| E4 | system | M1 | Nhóm có câu hỏi, Phúc gửi trống rồi bổ sung câu trả lời | E4.1 | FR-M11-04.02, FR-M11-04.03, FR-M11-04.06, FR-M11-04.07, FR-M11-04.08, FR-M11-04.09, FR-M11-05.05, FR-M11-06.07, BR-M11-07, BR-M11-08, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11 |
| E5 | system | M2 | Phúc đang có R11 Chờ duyệt tới N11 | E5.1 | FR-M11-04.09, BR-M11-09 |
| E6 | system | M1 | Phúc đang bị N11 chặn và vào bằng vào ngay | E6.1 | FR-M11-04.06, BR-M11-10 |
| E7 | system | M1 | Phúc đang bị N11 chặn và vào bằng gửi yêu cầu | E7.1 | FR-M11-04.06, BR-M11-10 |
| E8 | system | M1 | Phúc đang bị N11 chặn và vào bằng LINK-N11/lời mời | E8.1 | FR-M11-04.06, BR-M11-10 |
| E9 | system | M1 | Phúc từng bị từ chối/rời/kick, không bị chặn và quay lại ngay | E9.1 | FR-M11-04.04, FR-M11-04.07, FR-M11-09.07, FR-M11-04.01, FR-M11-04.06, FR-M11-04.09, FR-M11-05.04, FR-M11-05.05, FR-M11-06.08, BR-M11-03, BR-M11-07, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-37, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E10.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E11 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E11.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E12 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E12.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E13 | system | M1 | ACT-001 — Guest yêu cầu tham gia kể cả qua link mời. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M11-04.05, BR-M11-07 |
| E14 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng ngữ cảnh người dùng/người gửi; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M11-04.01, FR-M11-05.05, FR-M11-17.03, FR-M10-12.08, FR-M11-04.06, FR-M11-04.07, FR-M11-04.09, FR-M11-05.04, FR-M11-06.08, BR-M11-03, BR-M11-07, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-37, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 PENDING | Requestmới, answerkhiquestion, noticeOwner/Mods, khôngMemberngay. |
| E2 | 200 PENDING | Requestmới, answerkhiquestion, noticeOwner/Mods, khôngMemberngay. |
| E3 | 200 PENDING | Requestmới, answerkhiquestion, noticeOwner/Mods, khôngMemberngay. |
| E4 | 400 → bổ sung →200 | No-write khiemptyanswer, gửi lạiđọccurrentquestionvàguards. |
| E5 | 409 | ExistingPENDING khôngduplicate/overwrite. |
| E6 | 403 | Blockmọicáchvào kểcảinvite, no writes. |
| E7 | 403 | Blockmọicáchvào kểcảinvite, no writes. |
| E8 | 403 | Blockmọicáchvào kểcảinvite, no writes. |
| E9 | 200 according to current gate | Khôngcooldown/limitresubmit, giữhistory, kick/rời khôngtựblock. |
| E10 | 503 | OFFnonADMINchặnJOIN. |
| E11 | 404 | Deleted/HIDDENchặn. |
| E12 | 409 | LOCKEDchặnJOINkểcảADMIN. |
| E13 | 401 | Guestkhôngjoin kểcảinvite, khôngautologin/Member. |
| E14 | 200 | ADMINquaOFFvẫntheoinstant/request/block/state. |

### SC-M11-007 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm đăng nhập, nhóm không Khóa, Phúc không bị nhóm chặn và không có yêu cầu Chờ duyệt trùng. Public không câu hỏi nên thêm ngay Member với thời điểm tham gia=lúc chọn T; không giới hạn tổng nhóm. Không phát thông báo vào ngay. Trả kết quả đã tham gia. Dữ liệu kết quả theo bước: U-P ngoài nhóm→Member; joinAt=T; không tạo yêu cầu Chờ duyệt hoặc lời mời riêng |
| E1.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm đăng nhập/nhóm cho phép, không chặn/không pending và câu trả lời không trống. Tạo R11 Chờ duyệt, lưu câu trả lời đã gửi khi có; M07 thông báo yêu cầu mới tới Owner/các Group Mod. Trả đã ghi nhận yêu cầu, chưa thêm Member. Dữ liệu kết quả theo bước: R11/U-P/N11/Chờ duyệt; answer=11; recipients=An,Bình,Dũng; U-P vẫn ngoài nhóm |
| E2.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm đăng nhập/nhóm cho phép, không chặn/không pending và không buộc câu trả lời vì không có câu hỏi. Tạo R11 Chờ duyệt, lưu câu trả lời đã gửi khi có; M07 thông báo yêu cầu mới tới Owner/các Group Mod. Trả đã ghi nhận yêu cầu, chưa thêm Member. Dữ liệu kết quả theo bước: R11/U-P/N12/Chờ duyệt; answer=không có; recipients=An,Bình,Dũng; U-P vẫn ngoài nhóm |
| E3.4 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm đăng nhập/nhóm cho phép, không chặn/không pending và câu trả lời không trống. Tạo R11 Chờ duyệt, lưu câu trả lời đã gửi khi có; M07 thông báo yêu cầu mới tới Owner/các Group Mod. Trả đã ghi nhận yêu cầu, chưa thêm Member. Dữ liệu kết quả theo bước: R11/U-P/N12/Chờ duyệt; answer=11; recipients=An,Bình,Dũng; U-P vẫn ngoài nhóm |
| E4.6 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm đăng nhập/nhóm cho phép, không chặn/không pending và câu trả lời không trống. Tạo R11 Chờ duyệt, lưu câu trả lời đã gửi khi có; M07 thông báo yêu cầu mới tới Owner/các Group Mod. Trả đã ghi nhận yêu cầu, chưa thêm Member. Dữ liệu kết quả theo bước: R11/U-P/N12/Chờ duyệt; answer=11; recipients=An,Bình,Dũng; U-P vẫn ngoài nhóm |
| E5.1 | REJECTED | Hệ thống từ chối gửi thêm yêu cầu cùng nhóm, giữ R11 hiện tại; người gửi có thể rút bằng SC008. Dữ liệu kết quả theo bước: R11 Chờ duyệt; không tạo R12 trùng |
| E6.2 | REJECTED | Hệ thống kiểm chặn và từ chối mọi cách gia nhập, không tạo thành viên/yêu cầu mới. Dữ liệu kết quả theo bước: blockedU-P giữ; lời mời không vượt chặn |
| E7.2 | REJECTED | Hệ thống kiểm chặn và từ chối mọi cách gia nhập, không tạo thành viên/yêu cầu mới. Dữ liệu kết quả theo bước: blockedU-P giữ; lời mời không vượt chặn |
| E8.2 | REJECTED | Hệ thống kiểm chặn và từ chối mọi cách gia nhập, không tạo thành viên/yêu cầu mới. Dữ liệu kết quả theo bước: blockedU-P giữ; lời mời không vượt chặn |
| E9.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm đăng nhập, nhóm không Khóa, Phúc không bị nhóm chặn và không có yêu cầu Chờ duyệt trùng. Public không câu hỏi nên thêm ngay Member với thời điểm tham gia=lúc chọn T; không giới hạn tổng nhóm. Không phát thông báo vào ngay. Trả kết quả đã tham gia. Dữ liệu kết quả theo bước: U-P ngoài nhóm→Member; joinAt=T; không tạo yêu cầu Chờ duyệt hoặc lời mời riêng |
| E10.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E11.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E12.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E13.2 | REJECTED | Hệ thống từ chối và yêu cầu đăng nhập theo M01; chưa ghi yêu cầu/thành viên. Đây là từ chối hợp lệ của lần chưa đăng nhập, không tự include toàn phiên xác thực vào M11. Dữ liệu kết quả theo bước: Chưa Member/chưa yêu cầu mới; muốn tiếp tục phải đăng nhập rồi chủ động thực hiện SC007 |
| E14.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm đăng nhập, nhóm không Khóa, Hòa không bị nhóm chặn và không có yêu cầu Chờ duyệt trùng. Public không câu hỏi nên thêm ngay Member với thời điểm tham gia=lúc chọn T; không giới hạn tổng nhóm. Không phát thông báo vào ngay. Trả kết quả đã tham gia. Dữ liệu kết quả theo bước: U-H ngoài nhóm→Member; joinAt=T; không tạo yêu cầu Chờ duyệt hoặc lời mời riêng |

### SC-M11-008 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | R11 đã Đã chấp nhận/Đã từ chối/Đã rút khi xử lý | E1.1 | FR-M11-04.10, BR-M11-36 |
| E2 | system | M1 | Phúc yêu cầu rút R-other của Xuân | E2.1 | FR-M11-04.10, BR-M11-36 |
| E3 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E3.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E4 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E4.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E5 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng ngữ cảnh người dùng/người gửi; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M11-04.10, FR-M11-17.03, FR-M10-12.08, BR-M11-36, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M2 | Nhóm Bị khóa, Phúc rút R11 của chính mình. Cờ và quyền đích cho phép, R11 vẫn Chờ duyệt. | E6.1 | FR-M11-04.10, FR-M11-16.04, FR-M11-16.07, FR-M11-16.08, BR-M11-28, BR-M11-36 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 409 | NonPENDINGkhôngrút, giữterminalstate. |
| E2 | 403 | Khôngownrequestkhôngrút. |
| E3 | 503 | OFFnonADMINchặnwithdraw. |
| E4 | 404 | Deleted/HIDDENkhôngthựchiện. |
| E5 | 200 WITHDRAWN | ADMINrútđúngrequestcủamìnhquaOFF. |
| E6 | 200 WITHDRAWN | LOCKEDvẫnchorútownPENDING, khôngrestoreMember. |

### SC-M11-008 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm R11 thuộc Phúc và còn Chờ duyệt; chuyển R11→Đã rút, giữ dữ liệu yêu cầu. Trả kết quả đã rút, không thêm Phúc làm Member. Dữ liệu kết quả theo bước: R11 Chờ duyệt→Đã rút; U-P vẫn người ngoài N12 |
| E1.1 | REJECTED | Hệ thống không rút yêu cầu không còn Chờ duyệt; giữ trạng thái hiện tại, không xóa hoặc đưa thành viên đã vào ra khỏi nhóm. Dữ liệu kết quả theo bước: R11 hiện tại không Chờ duyệt; không có lần rút mới |
| E2.2 | REJECTED | Hệ thống kiểm người gửi và không cho rút yêu cầu người khác. Dữ liệu kết quả theo bước: R-other vẫn Chờ duyệt; không xóa |
| E3.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E4.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E5.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm R11 thuộc Hòa và còn Chờ duyệt; chuyển R11→Đã rút, giữ dữ liệu yêu cầu. Trả kết quả đã rút, không thêm Hòa làm Member. Dữ liệu kết quả theo bước: R11 Chờ duyệt→Đã rút; U-H vẫn người ngoài N12 |
| E6.1 | SUCCESS | Kiểm đúng người gửi và yêu cầu vẫn Chờ duyệt. Ghi Đã rút và trả kết quả rút. Dữ liệu kết quả theo bước: R11 của Phúc Chờ duyệt → Đã rút. Nhóm vẫn Bị khóa, không phát sinh tư cách thành viên. |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M11-005 | Sự kiện nhóm hoặc bài vừa hoàn tất đúng nguồn | Mời→người được mời +link; yêu cầu mới→Owner/các Group Mod; chấp nhận yêu cầu→người gửi; bổ nhiệm→người được bổ nhiệm; kick→người bị kick; kế nhiệm chỉ định/tự động→Owner mới; gỡ→tác giả. Bài đăng/từ chối dùng sự kiện M03/M07, Đã đăng giao mốc embedding M13; không hứa tạo embedding xong khi cờ/lỗi của M13. Không báo khi vào ngay Public, từ chối yêu cầu, giáng. Không email hoặc lời mời chấp nhận riêng; thông báo Private vẫn lọc quyền, preview mời chỉ tên/mô tả/link. Thứ tự/lỗi phát GAP007. Thông báo bài mới cho người theo dõi tác giả theo M07 chỉ ở lần công khai đầu đủ điều kiện, không gửi cho bài ẩn danh hoặc người không có quyền xem. | FR-M11-05.02, FR-M11-06.04, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-08.03, FR-M11-08.06, FR-M11-09.06, FR-M11-10.07, FR-M11-11.07, FR-M11-14.06, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, BR-M07-01, FR-M13-03.01, FR-M07-02.22, BR-M07-23 |
| RULE-M11-003 | Tham gia/yêu cầu/mời/chặn | Public không câu hỏi vào ngay và không thông báo; Public có câu hỏi hoặc Private gửi Chờ duyệt, có câu hỏi bắt buộc trả lời, tối đa một câu hỏi. Người gửi rút của mình→Đã rút. Không trùng Chờ duyệt, sau từ chối gửi mới ngay không hạn lần/cooldown. Chặn mọi cách vào, chặn chuyển yêu cầu Chờ duyệt→Đã từ chối; bỏ chặn chỉ mở cổng lại, không khôi phục yêu cầu/membership. Mọi thành viên mời, link chung không hạn/thu hồi/tạo lại, mời cụ thể chỉ thông báo kèm link, người được mời vẫn đi cổng. Xem danh sách chặn là mục tiêu đọc độc lập, không thay dữ liệu. | FR-M11-04.01, FR-M11-04.02, FR-M11-04.03, FR-M11-04.04, FR-M11-04.05, FR-M11-04.06, FR-M11-04.07, FR-M11-04.08, FR-M11-04.09, FR-M11-04.10, FR-M11-05.01, FR-M11-05.02, FR-M11-05.03, FR-M11-05.04, FR-M11-05.05, FR-M11-05.06, FR-M11-05.07, FR-M11-06.01, FR-M11-06.02, FR-M11-06.03, FR-M11-06.04, FR-M11-06.05, FR-M11-06.06, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-07.01, FR-M11-07.02, FR-M11-07.03, FR-M11-07.04, FR-M11-07.05, BR-M11-03, BR-M11-07, BR-M11-08, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-32, BR-M11-36, BR-M11-37 |
| RULE-M11-006 | Nhóm Khóa/Ẩn/Xóa và cờ Group | Khóa chặn với tất cả, kể cả ADMIN/Owner/Group Mod: đăng bài, bình luận, vote, poll, tham gia, mời; duyệt yêu cầu/bài, nhận/mở queue, gỡ, kick, chặn/bỏ chặn, bổ nhiệm/giáng, sửa thông tin/cài đặt, xóa nhóm, Owner rời. Vẫn đọc theo Public/Private, bookmark, báo cáo, Member/Group Mod tự rời và tự kế nhiệm. Rút yêu cầu và chỉ xem danh sách chặn khi Khóa chưa chốt (GAP004). Cờ Tắt chặn mở nhóm/bài/tương tác/thao tác khác của người không ADMIN với đúng thông báo bận; danh sách/lối vào vẫn hiện theo quyền. Giữ dữ liệu, việc tự làm và kiểm duyệt M08; bật lại không bù thao tác bị chặn. ADMIN chỉ miễn cờ, vẫn chịu quyền nhóm, Private, Khóa và hạn tạo, không tự có vai trò nhóm. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, FR-M11-17.01, FR-M11-17.02, FR-M11-17.03, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07, FR-M10-12.08 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | InstantvsPublicquestion/Private | Membernocase/noNotice vsPENDING+notice |
| IMP-02 | Missinganswer/currentquestionchanged | 400thenrevalidate, no staleformatassumption |
| IMP-03 | Paralleljoin/duplicatepending | Onepending,409other; oldRejectedcanresubmit |
| IMP-04 | Blockedallentry/invite | 403, no bypass |
| IMP-05 | Withdrawvsapprove/block/settings | Onecommittedtransition,no doublemembership |
| IMP-06 | LOCKEDownwithdraw | Allowed; JOINstilldenied |
| IMP-07 | Noticepersistfails | Rollbacknewrequest |
| IMP-08 | Guest/admin/flag | 401/ADMINflagonly/503others |
| IMP-09 | Requesthistory/DTO | Preserveanswers/terminalrows, nofalseJoined |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-002: trim/Unicode/answerlength/questionsnapshot cầnreview; narrowJoinOptions khôngphảiquyềnđọcPrivatepage. GAP004đãresolved theoUSrevision2.3: khôngchặnwithdrawownrequestkhiLOCKED. Atomicrequirednotices theоADR; AUT005policykept. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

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
- 38 link local hợp lệ, không source hash drift.
- 20 E / 22 terminal / 1 AUT; 9 ca IMP dự kiến. Chưa chạy runtime.
