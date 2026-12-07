# Mời và vào nhóm qua link — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC-M11-009: member lấylinkchung hoặcgửinotice mời→recipientpreview→handoffjoin. Khôngaccept/reject Invitationentity, khôngjoinngầm trongGET.

FR-M11 v1.3 **Đã chốt**; US-M11/SC-M11 **Chờ duyệt**, không tự coi được duyệt khi dùng làm đầu vào. ARCH v0.11 và ADR001/003 quyết định ownership/code hiện hành. Mẫu đại diện được dùng cho độ chi tiết, không copy các contract kỹ thuật cũ. Các endpoint/method/DTO và lựa chọn kỹ thuật dưới đây là đề xuất triển khai trừ phần có evidence source.

- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md)
- [US-M11.md](../../../../../../../docs/specs/us/US-M11.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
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
| Invitepicker/userId | in/sub | DiscoveryApi.suggestPeople,GroupInviteWorkflow.send |
| Sharedlink/copy | out/sub | getLink +Clipboardlocal |
| Privatepreview | out | GroupInviteService.preview chỉname/description |

### SC-M11-009 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-009 | Chi yêu cầu mời Phúc vào N12. | N12 Private; Chi Member; người nhận=U-P; LINK-N12 | M2 | FR-M11-05.01, FR-M11-05.02 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Chi là thành viên và nhóm không Khóa, cung cấp M07 thông báo mời trong ứng dụng cho Phúc kèm LINK-N12. Trả đã gửi mời; đây là link chung không hết hạn/thu hồi/tạo lại, không tạo thực thể chấp nhận/từ chối hoặc tự thêm thành viên. Người nhận muốn tham gia thực hiện SC007 theo cổng hiện hành. | Người nhận=U-P; nhóm N12; tên/mô tả/link được preview; Phúc chưa Member; không bỏ câu hỏi/chặn/duyệt | END:SUCCESS | FR-M11-05.01, FR-M11-05.02, FR-M11-05.04, FR-M11-05.05, FR-M11-05.06, FR-M11-05.07, BR-M11-12, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id} invite dialog`**. SCR-M11-07: lấy link cần thànhviênhiện tại, khôngOwner-only. Chọn một người từUserRow rồi mời; FE gọiDiscoveryApi riêngchopeoplepicker theoM06, khôngGroupbackendqueryforeignUserrepo. CopyClipboard làlocalaction, khôngservercommand/notification. Khôngnútthu hồi/tạo lạilink, countdownexpire hoặcInvitationInboxaccept/reject. Người mởlink→previewchỉname/description→join actionriêng; Guestchỉpreviewvàđăngnhập đểjoin.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupInviteDialog {
        +peopleQuery TextField
        +recipientRows UserRowList
        +inviteButton Button
        +copyLinkButton Button
        +sharedLink TextField
        -selectedUserId number nullable
        -suggestions UserSuggestionList
        -initialModel GroupInviteLinkView nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view InviteReceipt nullable
        +load() Promise~void~
        +inviteUser(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +getInviteLink(params) Promise~GroupInviteLinkView~
        +inviteUser(input) Promise~InviteReceipt~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class InviteReceipt {
        +groupId number
        +recipientId number
        +sent boolean
      }
    }
    GroupInviteDialog --> GroupApi
    GroupApi --> SharedApi
    GroupInviteDialog --> InviteReceipt
    class DiscoveryApi {
      +suggestPeople(query) UserSuggestionList
    }
    class ClipboardPort {
      +writeText(text) Promise~void~
    }
    GroupInviteDialog --> DiscoveryApi
    DiscoveryApi --> SharedApi
    GroupInviteDialog --> ClipboardPort
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-07--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-07--default--desktop--dark.dc.html): 13 button, 3 input/select/textarea.
- [SCR-M11-07--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-07--default--desktop.dc.html): 13 button, 3 input/select/textarea.
- [SCR-M11-07--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-07--validation--desktop.dc.html): 12 button, 3 input/select/textarea.
- [SCR-M11-03--invite-link--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--invite-link--desktop.dc.html): 5 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

GroupInviteService córeadgetLink/preview vàwritecontextchoGroupInviteWorkflow ghiNotificationcùngtx. LinklưutrữduynhấttrongGroup, khôngInvitationentity. TargetUserRef đượcUserownercấp, khôngGroupRepojoinUser. Preview khôngnormalPrivatepage, vàgetLinkkhácpreview: outsiderkhônglấylinkquaGroupid, nhưngngườicócodeđượcxemgiớithiệu theoFR03.18.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupJoinController {
        +link(actor,id) ApiResponse~GroupInviteLinkView~
        +invite(actor,id,input) ApiResponse~InviteReceipt~
        +preview(viewer,code) ApiResponse~InvitePreview~
      }
    }
    namespace Service {
      class GroupInviteService {
        <<interface>>
        +getLink(actor,id) GroupInviteLinkView
        +invite(actor,id,targetId) InviteContext
        +preview(viewer,code) InvitePreview
      }
      class GroupInviteServiceImpl {
        +getLink(actor,id) GroupInviteLinkView
        +invite(actor,id,targetId) InviteContext
        +preview(viewer,code) InvitePreview
      }
    }
    namespace Workflow {
      class GroupInviteWorkflow {
        +send(actor,id,targetId) InviteReceipt
      }
    }
    namespace Policy {
      class UserActionService {
        +lockActors(actor,targetId) UserReferenceMap
      }
      class GroupPermissions {
        +requireMemberInvite(actor,group,role) void
        +requirePreview(viewer,group) void
      }
      class NotificationService {
        +recordGroupInvite(context) NoticeReceipt
        +pushAfterCommit(receipts) void
      }
      class InviteMapper {
        +link(group) GroupInviteLinkView
        +preview(group) InvitePreview
        +receipt(context) InviteReceipt
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(id) Optional~Group~
        +findByInviteLink(code) Optional~Group~
      }
      class GroupMemberRepository {
        +findRole(gid,uid) Optional~GroupRole~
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
    }
    GroupInviteServiceImpl ..|> GroupInviteService
    GroupInviteServiceImpl --> GroupRepository
    GroupInviteServiceImpl --> GroupMemberRepository
    GroupJoinController --> GroupInviteWorkflow
    GroupInviteWorkflow --> UserActionService
    GroupInviteWorkflow --> GroupInviteService
    GroupInviteWorkflow --> NotificationService
    GroupInviteWorkflow --> InviteMapper
    GroupInviteServiceImpl --> GroupPermissions
    GroupInviteServiceImpl --> InviteMapper
    GroupRepository --> Group
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type InviteUserRequest={recipientId:number}
type GroupInviteLinkView={groupId:number;inviteUrl:string}
type InviteReceipt={groupId:number;recipientId:number;sent:true}
type InvitePreview={name:string;description:string|null}
```
GET `/api/v1/groups/{id}/invite-link` currentmember+inviteaction; POST `/groups/{id}/invites`200receipt; GET `/api/v1/group-invites/{code}`200limitedpreview.401noactoronsend/getlink;403nonmember;404missingGroup/target/code/deleted/HIDDEN;409LOCKEDinvites;503OFFnonADMIN. Unsupportedrotate/revoke khôngcóroute/button, trực tiếpgọi404/405; khôngtựthêmAPIchoE2.

Technicalrepresentation: Group.inviteLink String giữmộtopaqueCSPRNGURLsafe code, unique/sourcekhôngquyđịnhformatfullURL. DTOcompose trustedFEorigin+`/g/{id}?invite={code}` saukhiGroupidđãcó, khôngcầnthêmcolumninviteCodehoặctạoURLcóidtrướcIDENTITYinsert. Factorytrongcreate phảialign representationnày, khônglưuthêmInvitationtable. MọiGETgetLinktrảcùngcode, khôngexpiry/regeneration.

NotificationGROUP_INVITED chỉin-app target+actor/group/link, Privatepreviewname/description, noPostbody; targeteligibility theoUser/NotificationownerpolicykhôngsuyraRoleGroupmới. RecipientlinkkhôngđượcbỏquaBlock/Question/approval. Việccopynhiềulầnkhôngnotice, gửi lại explicitlàcommandmớicònthôngbáotrùng/deliverytheoownerpolicy, khônghứaexactly-onceexternalSSE.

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

1. Thành viên hiện hành lấy link cố định của Group hoặc chọn người nhận để gửi lời mời ứng dụng. Không thêm Invitation entity, trạng thái accepted/rejected, expiry hoặc revoke khi nguồn không có.
2. Link dùng code lưu trong Group.inviteLink; trình bày URL từ origin tin cậy và groupId. Preview Private cho Guest chỉ tên/miêu tả được nguồn cho phép; không mở bài hoặc cấp membership bằng code.
3. Send invite khóa actor/recipient theo thứ tự, Group recheck membership/flags/lifecycle; required GROUP_INVITED cho đúng recipient cùng transaction. Không gọi email hoặc auto-join.
4. Recipient nhấn link vẫn qua luồng join bình thường: block/current question/approval áp dụng đầy đủ. Copy link dùng Clipboard API, lỗi chỉ báo copy thất bại, không gửi lại invite ngoài ý muốn.
5. Một permanent code ít trạng thái và đúng nguồn nhưng lộ link không thể tự xoay vòng khi chưa có yêu cầu revoke. Expiring token có thể giảm lộ lọt nhưng thay đổi nghiệp vụ; không tự thêm. GAP007 giữ các câu hỏi transaction/duplicate còn mở.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupInviteDialog
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    participant D as DiscoveryApi
    participant CL as ClipboardPort
    U->>P: Open /g/{id} invite dialog
    P->>P: capture route and auth epoch
    P->>A: getInviteLink(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/invite-link
    S-->>H:200 GroupInviteLinkView or typed rejection
    H-->>A: numeric envelope
    A-->>P: GroupInviteLinkView
    P->>D: suggestPeople(query)
    D-->>P: current UserSuggestionList
    opt Copy shared link instead of send invite
    P->>CL: writeText(inviteUrl)
    CL-->>P: copied or denied
    end
    alt Mời người đã chọn
    U->>P: Mời người đã chọn
    P->>P: validate and capture InviteUserRequest
    P->>A: inviteUser(input)
    A->>H: apiFetch inviteUser
    H->>S: POST /api/v1/groups/id/invites
    S-->>H: InviteReceipt or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: InviteReceipt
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

9. Picker reuseSearchownercontract, abortstalesearch; khôngđặtranking/limitmớikhôngnguồn.

10. Chỉpubliceligiblepresentation, chọnscalarUserId; khôngUserentity.

11. Browserclipboard, failhiểnthịfallbackselecttext, khôngnoticehoặcMemberwrite.

12. No businessmutation, khôngfakesuccessnếucopybịdeny.

13. Actor chọn đúng command này; các nhánh không tự chạy nối tiếp vì vừa mở trang.

14. Validation từ controls, giữ input khi lỗi; pending một command, không optimistic quyền/thành viên hoặc tự submit sau login.

15. Typed input ở mục5; actor/role và các field trạng thái server quản lý không nhận từ client.

16. Chọn HTTP/body theo contract; mutation unknown không tự retry mù hoặc đảo trạng thái để hoàn tác.

17. Server kiểm lại quyền/state trong transaction, không tin allowedActions từ lần đọc trước.

18. HTTP cụ thể trong bảng nhánh; success chỉ sau required writes commit, validation/no-write được phân biệt với continuation.

19. Không ép lỗi thành success/empty collection, không thay business state bằng toast giả.

20. Apply cùng target/generation/epoch, refresh list/count/quyền liên quan; giữ input và focus cho lỗi có thể sửa.

21. Nội dung/tên/câu hỏi render như text an toàn; lỗi403/404 xóa model bị cấm, cleanup pending không ghi đè request mới.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: read, constructor, mutation và commit

```mermaid
sequenceDiagram
    autonumber
    participant C as GroupJoinController
    participant W as GroupInviteWorkflow
    participant U as UserActionService
    participant S as GroupInviteServiceImpl
    participant R as GroupRepository
    participant MR as GroupMemberRepository
    participant P as GroupPermissions
    participant N as NotificationService
    participant M as InviteMapper
    C->>W: send(actor,groupId,targetId)
    W->>U: lockActors(actor,targetId)
    W->>S: invite(actor,groupId,targetId)
    S->>R: findByIdForUpdate(groupId)
    S->>MR: findRole(groupId,actorId)
    MR-->>S: role or none
    S->>P: requireMemberInvite(actor,group,role)
    S-->>W: InviteContext
    W->>N: recordGroupInvite(context)
    N-->>W: NoticeReceipt
    W->>M: receipt(context)
    M-->>W: InviteReceipt
    W->>N: pushAfterCommit(receipts)
    W-->>C:200 InviteReceipt
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. POSTrecipientId phảiUseridthậtđãchọn, khôngemail/têntexttựdo/actorRole.

2. User IDs tăng, requirecurrentactor vàresolveexistingtargetref; khôngsuyđịnhInvitationstatehoặcautoMembership.

3. Jointx, currentrole/cờ/state trướcnotice.

4. Deleted/HIDDEN404, LOCKED409; ADMINchỉflagexempt.

5. Member/GroupMod/Ownerallowed, outsidersystemstaffkhôngthayrole.

6. KhôngchochọnmộtPrivateGroupbấtkỳbằngid.

7. 403nonmember,503OFFnonADMIN; trướcNotificationinsert.

8. Group/target/actorrefs vàpermanentlink hiệncó, chỉname/description/link choPrivatepreview.

9. GROUP_INVITED in-app cho ngườiđược mời, actualNotificationconstructorowner; khôngemail.

10. Requiredpersistfailrollback/no sentack; khôngcreateGroupMember/request.

11. sent=true nghĩaDBnoticeđãghi,cònSSEtransportbest-effort.

12. KhôngInvitationId/acceptedstatus/deadlineđượcbịa.

13. Aftercommit, khôngSSEtrongGroup/Userlock.

14. Người nhậncầnjoinworkflowtheocurrentquestion/block/approval, khôngautoaccept.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant C as GroupJoinController
    participant S as GroupInviteServiceImpl
    participant R as GroupRepository
    participant MR as GroupMemberRepository
    participant P as GroupPermissions
    participant M as InviteMapper
    alt Existing member requests shared link
    C->>S: getLink(actor,groupId)
    S->>R: findByIdForUpdate(groupId)
    S->>MR: findRole(groupId,actorId)
    S->>P: requireMemberInvite(actor,group,role)
    S->>M: link(group)
    M-->>S: GroupInviteLinkView
    S-->>C:200 link view
    else Recipient opens invite preview
    C->>S: preview(viewer,code)
    S->>R: findByInviteLink(code)
    S->>P: requirePreview(viewer,group)
    S->>M: preview(group)
    M-->>S: InvitePreview
    S-->>C:200 limited preview
    end
```

[![Sequence — link-preview-sequence](diagrams/link-preview-sequence.svg)](diagrams/link-preview-sequence.svg)

<!-- sequence-steps:authored:start -->

1. AuthenticatedreadforINVITEaction, khôngpublicGroupfield.

2. Shorttxcurrentstate đểserializevớiKhóa/delete; khôngrenewlink.

3. RequirecurrentMemberorhigher, cùngguardINVITE.

4. LOCKEDchặngetinviteaction, OFFnonADMIN503, nonmember403.

5. DựngURLtừtrustedFEorigin/groupid vàcodeđãlưu, khôngtạomới/expire/rotate.

6. Samepermanentcodecho mọi member/request.

7. No notification/write.

8. Guestoptionalviewer, codeURLsafeparse, khôngproofthayPrivatepage.

9. Ownrepo lookup uniquecode, invalid/missing404, nocodeenumerationAPI.

10. Deleted/HIDDEN404, OFFnonADMIN503; LOCKEDgiớithiệuđọcđược nhưngjoinriêngsẽbịchặn.

11. Onlyname/description; khôngposts/members/pending/creator/anonymousidentity.

12. KhôngsetMember hoặcrequestPENDINGvìGET.

13. JoinbuttonkíchhoạtSC007, Guestphảilogin, block/question/approvalkhôngđượcmiễn.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-009 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Chi chọn lấy link chung thay vì mời một người cụ thể | E1.1 | FR-M11-05.01, FR-M11-05.06, FR-M11-05.04, FR-M11-05.07, BR-M11-12, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | user-choice | M1 | Chi muốn thu hồi hoặc tạo lại link mời | E2.1 | FR-M11-05.07, FR-M11-05.06, BR-M11-12 |
| E3 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E3.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E4 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E4.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E5 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E5.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E6 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Member; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M11-05.01, FR-M11-05.02, FR-M11-17.03, FR-M10-12.08, FR-M11-05.04, FR-M11-05.05, FR-M11-05.06, FR-M11-05.07, BR-M11-12, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E7 | system | M1 | ACT-001 — Guest yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-05.03, BR-M11-12, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-05.03, BR-M11-12, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-008 — Minh MODERATOR không thành viên yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-05.03, BR-M11-12, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-007 — Hòa ADMIN không thành viên yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-05.03, BR-M11-12, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 link | Samepermanentlink, copylocal/noNotice/Member. |
| E2 | N/A unsupported;404/405 ifcalled | Khôngrotate/revoke, khônggiớihạnexpire. |
| E3 | 503 | OFFnonADMINchặninvite/getlinkaction. |
| E4 | 404 | Deleted/HIDDENkhônginvite. |
| E5 | 409 | LOCKEDchặninvitekểcảOwner/ADMIN. |
| E6 | 200 | ADMINmemberquaOFF, khôngtựthêmrecipientlàmMember. |
| E7 | 401 | Guestkhôngmời/getlink, chỉpreviewkhinắmcodehợplệ. |
| E8 | 403 | Outsiderkhôngmời. |
| E9 | 403 | MODERATORnonmemberkhôngmời. |
| E10 | 403 | ADMINnonmemberkhôngmời. |

### SC-M11-009 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Chi là thành viên và nhóm không Khóa, cung cấp M07 thông báo mời trong ứng dụng cho Phúc kèm LINK-N12. Trả đã gửi mời; đây là link chung không hết hạn/thu hồi/tạo lại, không tạo thực thể chấp nhận/từ chối hoặc tự thêm thành viên. Người nhận muốn tham gia thực hiện SC007 theo cổng hiện hành. Dữ liệu kết quả theo bước: Người nhận=U-P; nhóm N12; tên/mô tả/link được preview; Phúc chưa Member; không bỏ câu hỏi/chặn/duyệt |
| E1.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm thành viên/không Khóa, trả chính LINK-N12 chung không hết hạn; không tạo link theo từng thành viên, không thông báo khi chỉ lấy link hoặc tạo lời mời có Chấp nhận/Từ chối. Dữ liệu kết quả theo bước: LINK-N12 đã có→cùng LINK-N12; không thay membership/yêu cầu |
| E2.2 | REJECTED | Hệ thống không cho thu hồi/tạo lại link chung; giữ LINK-N12 cũ, không tạo link khác. Dữ liệu kết quả theo bước: LINK-N12 còn nguyên; không thực hiện thao tác không được hỗ trợ |
| E3.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E4.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E5.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E6.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Hòa là thành viên và nhóm không Khóa, cung cấp M07 thông báo mời trong ứng dụng cho Phúc kèm LINK-N12. Trả đã gửi mời; đây là link chung không hết hạn/thu hồi/tạo lại, không tạo thực thể chấp nhận/từ chối hoặc tự thêm thành viên. Người nhận muốn tham gia thực hiện SC007 theo cổng hiện hành. Dữ liệu kết quả theo bước: Người nhận=U-P; nhóm N12; tên/mô tả/link được preview; Phúc chưa Member; không bỏ câu hỏi/chặn/duyệt |
| E7.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E8.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E9.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E10.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M11-005 | Sự kiện nhóm hoặc bài vừa hoàn tất đúng nguồn | Mời→người được mời +link; yêu cầu mới→Owner/các Group Mod; chấp nhận yêu cầu→người gửi; bổ nhiệm→người được bổ nhiệm; kick→người bị kick; kế nhiệm chỉ định/tự động→Owner mới; gỡ→tác giả. Bài đăng/từ chối dùng sự kiện M03/M07, Đã đăng giao mốc embedding M13; không hứa tạo embedding xong khi cờ/lỗi của M13. Không báo khi vào ngay Public, từ chối yêu cầu, giáng. Không email hoặc lời mời chấp nhận riêng; thông báo Private vẫn lọc quyền, preview mời chỉ tên/mô tả/link. Thứ tự/lỗi phát GAP007. Thông báo bài mới cho người theo dõi tác giả theo M07 chỉ ở lần công khai đầu đủ điều kiện, không gửi cho bài ẩn danh hoặc người không có quyền xem. | FR-M11-05.02, FR-M11-06.04, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-08.03, FR-M11-08.06, FR-M11-09.06, FR-M11-10.07, FR-M11-11.07, FR-M11-14.06, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, BR-M07-01, FR-M13-03.01, FR-M07-02.22, BR-M07-23 |
| RULE-M11-003 | Tham gia/yêu cầu/mời/chặn | Public không câu hỏi vào ngay và không thông báo; Public có câu hỏi hoặc Private gửi Chờ duyệt, có câu hỏi bắt buộc trả lời, tối đa một câu hỏi. Người gửi rút của mình→Đã rút. Không trùng Chờ duyệt, sau từ chối gửi mới ngay không hạn lần/cooldown. Chặn mọi cách vào, chặn chuyển yêu cầu Chờ duyệt→Đã từ chối; bỏ chặn chỉ mở cổng lại, không khôi phục yêu cầu/membership. Mọi thành viên mời, link chung không hạn/thu hồi/tạo lại, mời cụ thể chỉ thông báo kèm link, người được mời vẫn đi cổng. Xem danh sách chặn là mục tiêu đọc độc lập, không thay dữ liệu. | FR-M11-04.01, FR-M11-04.02, FR-M11-04.03, FR-M11-04.04, FR-M11-04.05, FR-M11-04.06, FR-M11-04.07, FR-M11-04.08, FR-M11-04.09, FR-M11-04.10, FR-M11-05.01, FR-M11-05.02, FR-M11-05.03, FR-M11-05.04, FR-M11-05.05, FR-M11-05.06, FR-M11-05.07, FR-M11-06.01, FR-M11-06.02, FR-M11-06.03, FR-M11-06.04, FR-M11-06.05, FR-M11-06.06, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-07.01, FR-M11-07.02, FR-M11-07.03, FR-M11-07.04, FR-M11-07.05, BR-M11-03, BR-M11-07, BR-M11-08, BR-M11-09, BR-M11-10, BR-M11-12, BR-M11-32, BR-M11-36, BR-M11-37 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Allmemberroles | Member/Mod/Ownercaninvite |
| IMP-02 | Permanentlink repeated | Samecode,noexpire/rotation |
| IMP-03 | Noticevsmembership | Onlyinappnotice,noInvitationrow/autojoin |
| IMP-04 | PrivateGuestpreview | Onlyname/description,noPII/content |
| IMP-05 | Codejoinblocked/question | Joinstillrespectsallgates |
| IMP-06 | OFF/LOCKED/staffnonmember | Correct503/409/403 |
| IMP-07 | Failedpersist/clipboard | No sentack/falsecopiedsuccess |
| IMP-08 | Origin/idcomposition | Groupcodeinsertbeforeid, URLafterid,no untrustedorigin |

## 11. Quyết định, trade-off, dependency và source GAP

Linkformatcode+URLcompose làtechnicalchoicephảialigncreate/read/notificationadapter; khôngthêmInvitationentity.SSE/dedupe/deliverykếthừaNotificationowner; sourceGAP007giữchođộatomic/failureliênmodule,thiếtkếrequirednoticejointxtheoADRkhôngtựđóngGAP. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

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
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java` | 7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java` | 19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |

<!-- group-qa:completed -->

### Tự review kỹ thuật07/12/2026

- 5 Mermaid/5 SVG render/check đạt; nền trắng, đã preview trên nền tối.
- 3 sequence authored check đạt, diễn giải1..N theo đúng message; operation/owner/constructor/transaction đã đối chiếu.
- 40 link local hợp lệ, không source hash drift.
- 10 E / 11 terminal / 1 AUT; 8 ca IMP dự kiến. Chưa chạy runtime.
