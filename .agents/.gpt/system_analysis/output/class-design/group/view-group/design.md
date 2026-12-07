# Xem trang và nội dung nhóm theo quyền — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC-M11-005: normal group page và phân biệt InvitePreview/held-case content. AUT-M11-006 kế thừa kết quả moderation M08; không tựtạochứcnăngẩn/khóaGroupchoOwner.

FR-M11 v1.3 **Đã chốt**; US-M11/SC-M11 **Chờ duyệt**, không tự coi được duyệt khi dùng làm đầu vào. ARCH v0.11 và ADR001/003 quyết định ownership/code hiện hành. Mẫu đại diện được dùng cho độ chi tiết, không copy các contract kỹ thuật cũ. Các endpoint/method/DTO và lựa chọn kỹ thuật dưới đây là đề xuất triển khai trừ phần có evidence source.

- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md)
- [US-M11.md](../../../../../../../docs/specs/us/US-M11.md)
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md)
- [FR-M09.md](../../../../../../../docs/specs/fr/FR-M09.md)
- [design.md](../../post/read-post/design.md)
- [design.md](../../post/review-own-content/design.md)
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
| M1/M2 header/posts | out | GroupQueryService.view +PostQueryService.groupPage |
| PrivateInvite E1 | out | InvitePreview name/description riêng, xem invite flow |
| Staffheldcase E10/E13 | sub/out | ReportReviewWorkflow→CaseAccessService→Post owner |
| Tabs/actions | sub | Điềuhướngluồng khác, khôngcommandvìGET |

### SC-M11-005 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-001 | Guest mở trang N11 để đọc thông tin và bài đã đăng. | N11 Public; P11 ẩn danh, Đã đăng; P-wait Chờ duyệt; Guest | M2 | FR-M11-03.04 |
| M2 | SYSTEM | Hệ thống kiểm UC024: cờ cho phép, nhóm Hoạt động/không ẩn; Khóa vẫn đọc theo quyền. UC023 cho Public, lọc lớp trạng thái nội dung và trả tên/mô tả cùng P11, hiện “Ẩn danh”; không P-wait. Hệ thống giữ tác giả thật Chi, không cấp Guest quyền tương tác chỉ vì được đọc. | N11 Ôn thi Toán/Trao đổi Toán lớp 11; P11 đủ quyền xem, authorLabel=Ẩn danh; storedAuthor=U-C không trả Guest | END:SUCCESS | FR-M11-03.04, FR-M11-03.05, FR-M11-03.06, FR-M11-03.09, FR-M11-03.10, FR-M11-03.11, FR-M11-03.12, FR-M11-03.18, BR-M11-13, BR-M11-14, BR-M11-17, BR-M11-33, FR-M11-16.03, FR-M03-04.02, FR-M03-07.02 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id}`**. SCR-M11-03 default/guest/member/mod/owner/anonymous/locked/hidden/pending theo artboard. Join/Invite/Members/Write/Menu đi sang các luồng tương ứng, không mutate chỉ vì render. Linkinvite (?invite=code) phải gọi preview endpoint riêng của invite flow, chỉname/description, không gọi normalGroupGET đểnhậnPrivatecontent. Group locked vẫnđọc, controls theoallowedActions nhưng BE luônrecheck. Không unmask anonymous bằngCSS; card đãmask phải khôngchứa id/username/avatar thật. Đổi route/account clear posts và bỏresponsecũ. BảnPublicđãtảitrướcPrivate cóthểđọctiếp, nhưngmọifetch/commandmới theoquyền mới.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupPage {
        +groupHeader DescriptionList
        +posts PostCardList
        +tabs Tabs
        +joinButton Button
        +writeLink Link
        +membersLink Link
        +inviteButton Button
        -postCursor string nullable
        -context GroupViewContext
        -preview InvitePreview nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view GroupView nullable
        +load() Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +getGroup(params) Promise~GroupView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class GroupView {
        +id number
        +name string
        +description string nullable
        +privacy GroupPrivacy
        +modState GroupModState
        +viewerRole GroupRole nullable
        +posts PostCardViewList
        +nextCursor string nullable
        +allowedActions ActionList
      }
    }
    GroupPage --> GroupApi
    GroupApi --> SharedApi
    GroupPage --> GroupView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-03--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--anonymous--desktop.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M11-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--default--desktop--dark.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M11-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--default--desktop.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M11-03--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--empty--desktop.dc.html): 10 button, 1 input/select/textarea.
- [SCR-M11-03--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--error--desktop.dc.html): 6 button, 1 input/select/textarea.
- [SCR-M11-03--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--guest--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-03--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--hidden--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-03--invite-link--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--invite-link--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-03--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--locked--desktop.dc.html): 7 button, 1 input/select/textarea.
- [SCR-M11-03--locked-owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--locked-owner--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-03--menu--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--menu--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-03--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--mod--desktop.dc.html): 8 button, 1 input/select/textarea.
- [SCR-M11-03--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--owner--desktop.dc.html): 12 button, 1 input/select/textarea.
- [SCR-M11-03--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--pending--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-03--visitor--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--visitor--desktop.dc.html): 8 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

GroupQueryService hợp nhất header của Group owner với PostQueryService.groupPage; tuyệt đối không query posts/comments repository trong Group. Post owner áp GroupPostPolicy SPI bằng GroupPostPolicyImpl (chỉGroupRepo/member, khônggọiGroupQueryService.view trởlại). Staff held-case route thuộc administration/workflow, không queryparam role/context tùyý trên normalGET. AUT006 là adapter kết quả M08 áp Group state, khôngthêm màn hình moderation ởGroup.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupController {
        +get(viewer,id,cursor) ApiResponse~GroupView~
      }
    }
    namespace Service {
      class GroupQueryService {
        <<interface>>
        +view(viewer,id,cursor) GroupView
        +authorizeRead(viewer,id) GroupReadGrant
      }
      class GroupQueryServiceImpl {
        +view(viewer,id,cursor) GroupView
        +authorizeRead(viewer,id) GroupReadGrant
      }
    }
    namespace OwnerServices {
      class UserReadService {
        +optionalCurrentViewer(proof) ViewerContext
      }
      class GroupReadPolicy {
        +authorizeNormal(viewer,header,role) GroupReadGrant
      }
      class PostQueryService {
        +groupPage(viewer,groupId,cursor) PostCardPage
        +readInHeldCase(caseGrant,postId) PostReviewView
      }
      class GroupViewMapper {
        +map(header,grant,posts) GroupView
      }
      class GroupService {
      <<interface>>
        +applyModeration(groupId,state,actorId,reason) void
      }
      class CaseAccessService {
      +requireGroupDecision(caseGrant,decision) VerifiedGroupDecision
        +requireHeldReport(actor,caseId,postId) VerifiedCaseGrant
      }
    }
    namespace Workflow {
      class ReportReviewWorkflow {
        +openPost(actor,caseId,postId) PostReviewView
      }
      class ModerationWorkflow {
        +applyGroupDecision(caseGrant,decision) ModerationReceipt
      }
    }
    namespace Repository {
      class GroupRepository {
      +findByIdForUpdate(gid) Optional~Group~
      +flush() void
        +findHeader(id) Optional~GroupHeader~
      }
      class GroupMemberRepository {
        +findRole(groupId,userId) Optional~GroupRole~
      }
    }
    namespace Entities {
      class Group {
      +applyModeration(state) void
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
    }
    GroupController --> GroupQueryService
    GroupQueryServiceImpl ..|> GroupQueryService
    GroupQueryServiceImpl --> GroupRepository
    GroupQueryServiceImpl --> GroupMemberRepository
    GroupQueryServiceImpl --> UserReadService
    GroupQueryServiceImpl --> GroupReadPolicy
    GroupQueryServiceImpl --> PostQueryService
    GroupQueryServiceImpl --> GroupViewMapper
    GroupRepository --> Group
    GroupMemberRepository --> GroupMember
    ReportReviewWorkflow --> CaseAccessService
    ReportReviewWorkflow --> PostQueryService
    ModerationWorkflow --> GroupService
    class GroupServiceImpl {
      +applyModeration(groupId,state,actorId,reason) void
    }
    GroupServiceImpl ..|> GroupService
    GroupServiceImpl --> GroupRepository
    ModerationWorkflow --> CaseAccessService
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type GroupView={id:number;name:string;description:string|null;privacy:'PUBLIC'|'PRIVATE';modState:'NORMAL'|'LOCKED';viewerRole:'OWNER'|'GROUP_MOD'|'MEMBER'|null;posts:PostCardView[];nextCursor:string|null;allowedActions:GroupAction[]}
type InvitePreview={name:string;description:string|null} // khôngphảifullGroupView
```
GET `/api/v1/groups/{id}?cursor=...`:200view;400cursor;401badproof;404missing/deleted/HIDDEN/Privateoutsider;503OFFnonADMIN. Privateinvitepreview `/api/v1/group-invites/{code}` khác endpoint normal. Held-case content dùng contract M08/Post review, không`GETGroup?isMod=true`.

GroupGroupMember query own module, Postcards quaPostQueryService interface. Cursor20/max50technical, Postcardorder theoPostread contract/Groupfeedhandoff, khônglấyGroupcreatedAt sắpbài. Khôngclaim tổngpendingđểduyệt bài ởtrangnormal. Reverseheaderfields từGroup, viewerRole từGroupMember, posts/cardidentity từPostowner/Userpresentation, nextCursorPostowner.

GroupReadPolicy vsGroupPostPolicy SPI phải cùngma trận: HIDDEN/deleted khôngaiđọc;LOCKEDreadallowed;OFFblocksopenexceptADMIN;Privaterequiresmember, staffnormalkhôngbypass. Anonymous true giữstoredAuthor nhưngmaskedDTO khôngoriginalidentity. Pending/removedfilters ởPostowner; tácgiả/Owner/GroupMod/staffrestrictedread cònphảiquaGroupvisibility, không mọi bàiđềuhiện trong publicpage.

AUT006: GroupService.applyModeration chỉđổi modState theoverifiedM08decision trongworkflowtx cóauditcaller. NORMAL→LOCKED/HIDDEN, LOCKED→NORMAL khiunlock hoặc→HIDDEN, HIDDEN terminal khôngunhide. Giữprivacy/graph/points, cờOFFkhôngchặnM08. Group source khôngcólockedBy/reason/appealableGroupfield; khôngthêmbằngsuydiễn.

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

1. Normal detail áp feature user-entry, Group lifecycle và current privacy. Guest đọc Public; Private cần membership hiện hành, role hệ thống không tự cấp quyền.
2. Projection tách group header, allowedActions và nội dung có quyền. Cờ/role/state lúc tải chỉ phục vụ UX, mọi command phải kiểm lại dưới transaction riêng.
3. LOCKED vẫn cho đọc đúng privacy, lưu/báo cáo và một số hành vi ngoại lệ theo luồng riêng; không gộp thành cấm mọi hoạt động hoặc cho Owner vượt khóa.
4. M08 case hiện được giữ chỉ cấp dữ liệu liên quan trong case đã xác minh, không toàn bộ Private. M09 chưa rõ giao nhau giữ GAP008; không mặc định từ chối mọi case hoặc mở toàn nhóm.
5. SPI GroupPostPolicy không gate feature Group; user-entry wrapper kiểm feature. Cache chỉ dùng presentation, invalidation/epoch khi viewer đổi; lỗi403/404 phải xóa dữ liệu không còn quyền.
6. Projection giảm N+1 và hạn chế lộ thông tin nhưng cần mapper rõ. Serialize entity thuận tiện hơn nhưng dễ đi xuyên association và lộ tác giả ẩn danh; không chọn cách đó.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupPage
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id}
    P->>P: capture route and auth epoch
    P->>A: getGroup(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id?cursor=...
    S-->>H:200 GroupView or typed rejection
    H-->>A: numeric envelope
    A-->>P: GroupView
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

9. Nội dung/tên/câu hỏi render như text an toàn; lỗi403/404 xóa model bị cấm, cleanup pending không ghi đè request mới.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: read, constructor, mutation và commit

```mermaid
sequenceDiagram
    autonumber
    participant C as GroupController
    participant S as GroupQueryServiceImpl
    participant U as UserReadService
    participant R as GroupRepository
    participant M as GroupMemberRepository
    participant P as GroupReadPolicy
    participant POST as PostQueryService
    participant MAP as GroupViewMapper
    C->>S: view(viewer,id,cursor)
    S->>U: optionalCurrentViewer(proof)
    U-->>S: ViewerContext
    S->>R: findHeader(id)
    R-->>S: Optional GroupHeader
    S->>M: findRole(groupId,viewerId)
    M-->>S: role or none
    S->>P: authorizeNormal(viewer,header,role)
    break No normal read grant
    S-->>C:404 or503 numeric envelope
    end
    P-->>S: GroupReadGrant
    S->>POST: groupPage(viewer,groupId,cursor)
    POST-->>S: PostCardPage
    S->>MAP: map(header,grant,posts)
    MAP-->>S: new GroupView
    S-->>C:200 read-only GroupView
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Normalroute, optionalverifiedviewer; context case không nhận từ query đểnới quyền.

2. Currentrole/session/lifecycle, invalidproof không tự thành highprivilegeviewer.

3. ADMIN chỉ cờexemption, MODERATOR không bỏquaGroupOFF.

4. Group scalar id/name/description/privacy/mod/deleted, chưaloadposts/Privatebody.

5. Missing/deleted/HIDDEN404 phảiabort ngay, không chạmfieldoptionalrỗng.

6. Guest role=null; currentmembership, không gánstaff thànhmember.

7. Private cầnmember cho normalroute.

8. GroupOFFnonADMIN503; Privateoutsider404; LOCKED vẫnreadable; deleted/HIDDEN404.

9. Không header/body/memberlist/anonymousidentityleak; no fallbackstaffcase.

10. Chỉ currentnormalgrant, allowedactions theoGroupstate/role, không mở pending posts choGuest.

11. Postowner query/cardfilter: publish/mod/lifecycle/removed/permanent vàGroupSPI, không JPAforeigngraph.

12. Anonymous realidentity chỉOwner/GroupMod/systemMod/Admin khi có readgrant; không pending/removedbody choactorbịcấm.

13. DTO id/name/description/privacy/modState/viewerRole/allowedActions +filteredpostpage.

14. Không rawcreator/UserFK, noinviteLink chooutsidernormalread.

15. GET khôngjoin, khôngbổnhiệm, khôngnotice hoặcnhận bài ngầm.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as ReportReviewWorkflow
    participant A as CaseAccessService
    participant P as PostQueryService
    W->>A: requireHeldReport(actor,caseId,postId)
    A-->>W: VerifiedCaseGrant or403
    W->>P: readInHeldCase(caseGrant,postId)
    P-->>W: PostReviewView
```

[![Sequence — held-case-sequence](diagrams/held-case-sequence.svg)](diagrams/held-case-sequence.svg)

<!-- sequence-steps:authored:start -->

1. M08 owner kiểm actualcaseholder/currentstaff/session vàtargetpost; khôngStaffroleblanketreadPrivate.

2. CaseGrant chỉmộtvụ/target, khôngcapabilitytừclient.

3. Postowner kiểmcase scope/retainedpolicy vàGroupSPI; GroupPrivatecontext chỉnộidungliênquan, khôngGroupdirectory/page.

4. Anonymous realidentity nếu nguồncho vàaccountstatecònPII; reporter/privateevidence lọc bởiM08. KhôngđổiGroupprivacy/publishstate.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as ModerationWorkflow
    participant A as CaseAccessService
    participant S as GroupServiceImpl
    participant R as GroupRepository
    participant G as Group
    W->>A: requireGroupDecision(caseGrant,decision)
    A-->>W: VerifiedGroupDecision
    W->>S: applyModeration(groupId,state,actorId,reason)
    S->>R: findByIdForUpdate(groupId)
    S->>G: applyModeration(state)
    S->>R: flush()
    S-->>W: applied or typed lifecycle conflict
```

[![Sequence — apply-moderation-sequence](diagrams/apply-moderation-sequence.svg)](diagrams/apply-moderation-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Administration owner kiểm current staff/case authority và quyết định đã chốt. Không route Group cho client tự khai modState.

2. Bound đúng Group/case/action. Caller chịu audit M08 và toàn bộ required writes trong transaction đã mở.

3. AUT006 integration nội bộ, không feature Group gate và không role Owner/GroupMod gate.

4. Đồng bộ với settings/delete/Group commands. Không áp lên ID khác verified target; không phục hồi Group đã xóa.

5. NORMAL→LOCKED/HIDDEN; LOCKED→NORMAL/HIDDEN; HIDDEN terminal không có unhide. Khóa giữ privacy/quyền đọc, ẩn ngăn mọi normal read kể cả Owner.

6. Chỉ modState, giữ graph/points/privacy. Không thêm reason/lockedBy vào entity khi source chưa có.

7. Caller hoàn tất audit/case/effects trong cùng transaction rồi commit; lỗi rollback cả case và Group. Không gửi SSE trước commit.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-005 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Guest mở link mời của N12 Private chỉ để đọc giới thiệu | E1.1 | FR-M11-03.18, FR-M11-03.06, FR-M11-04.05, BR-M11-12, BR-M11-13, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | system | M2 | N11 đã là Private ở lúc Guest mở bằng link thường/bookmark/thông báo | E2.1 | FR-M11-03.06, BR-M11-13, BR-M11-15 |
| E3 | system | M2 | N11 chuyển Public→Private sau lần tải trước, Guest tải lại/mở lại nội dung | E3.1 | FR-M11-02.12, FR-M11-02.13, BR-M11-15 |
| E4 | system | M2 | P11 đã bị gỡ khỏi nhóm; Guest không thuộc tập xem còn lại | E4.1 | FR-M11-14.01, BR-M11-30 |
| E5 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E5.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E6 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E6.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E7 | system | M1 | ACT-009 — Lan là Member N12 Private, P11 đủ quyền đọc và đăng ẩn danh. Actor khởi tạo ACT-009; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-03.05, FR-M11-03.04, FR-M11-03.06, FR-M11-03.09, FR-M11-03.10, FR-M11-03.11, FR-M11-03.12, FR-M11-03.18, BR-M11-13, BR-M11-14, BR-M11-17, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M1 | ACT-010 — Bình là Group Mod N12 Private, P11 đủ quyền đọc và đăng ẩn danh. Actor khởi tạo ACT-010; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-03.05, FR-M11-03.04, FR-M11-03.06, FR-M11-03.09, FR-M11-03.10, FR-M11-03.11, FR-M11-03.12, FR-M11-03.18, BR-M11-13, BR-M11-14, BR-M11-17, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-011 — An là Owner N12 Private, P11 đủ quyền đọc và đăng ẩn danh. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-03.05, FR-M11-03.04, FR-M11-03.06, FR-M11-03.09, FR-M11-03.10, FR-M11-03.11, FR-M11-03.12, FR-M11-03.18, BR-M11-13, BR-M11-14, BR-M11-17, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-008 — Minh không là thành viên N12 Private, mở từ vụ báo cáo mình đang giữ M08. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-03.12, FR-M11-03.10, BR-M11-17, BR-M11-33, FR-M08-04.06 |
| E11 | system | M1 | ACT-008 — Minh không là thành viên Private, mở trang thường. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E11.1 | FR-M11-03.11, FR-M11-03.06, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E12 | system | M1 | ACT-008 — Minh đọc Public, thấy danh tính thật; ADMIN có thể đọc khi cờ Tắt. Actor khởi tạo ACT-008; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E12.1 | FR-M11-03.04, FR-M11-03.10, FR-M11-17.03, BR-M11-17, BR-M11-33, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E13 | system | M1 | ACT-007 — Hòa không là thành viên N12 Private, mở từ vụ báo cáo mình đang giữ M08. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M11-03.12, FR-M11-03.10, BR-M11-17, BR-M11-33, FR-M08-04.06 |
| E14 | system | M1 | ACT-007 — Hòa không là thành viên Private, mở trang thường. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E14.1 | FR-M11-03.11, FR-M11-03.06, BR-M11-33, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E15 | system | M1 | ACT-007 — Hòa đọc Public, thấy danh tính thật; ADMIN có thể đọc khi cờ Tắt. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E15.1 | FR-M11-03.04, FR-M11-03.10, FR-M11-17.03, BR-M11-17, BR-M11-33, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E16 | system | M1 | ACT-002 — Phúc ngoài nhóm nhưng đã đăng nhập đọc Public. Actor khởi tạo ACT-002; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E16.1 | FR-M11-03.04, FR-M11-03.09, FR-M11-03.13, BR-M11-13, BR-M11-17, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E17 | system | M1 | ACT-009 — Chi đọc chính P11 bị gỡ ở nhóm Public còn hoạt động. Actor khởi tạo ACT-009; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E17.1 | FR-M11-14.01, FR-M11-14.03, FR-M11-14.05, FR-M11-14.07, BR-M11-30, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 InvitePreview | Qua linkmời hợp lệ chỉname/description; khôngPrivateposts/memberlist hoặcjoin ngầm. |
| E2 | 404 | KhôngnormalreadPrivate/removed/deleted/HIDDEN; khôngđi vòng bằngstaffrole/URL/bookmark. |
| E3 | 404 | KhôngnormalreadPrivate/removed/deleted/HIDDEN; khôngđi vòng bằngstaffrole/URL/bookmark. |
| E4 | 404 | KhôngnormalreadPrivate/removed/deleted/HIDDEN; khôngđi vòng bằngstaffrole/URL/bookmark. |
| E5 | 503 | OFFnonADMINkhôngmở, giữdirectory/lối vào, nộidungrequestmới khôngtrả. |
| E6 | 404 | KhôngnormalreadPrivate/removed/deleted/HIDDEN; khôngđi vòng bằngstaffrole/URL/bookmark. |
| E7 | 200 | MemberPrivate hoặcauthenticatedoutsiderPublic đọcđúnggrant, anonymousmask; interactioncómộtguardriêng. |
| E8 | 200 | Córeadgrant thìOwner/GroupMod/systemstaff thấyidentitythật đượcUserownercho; ADMINquaOFF, khôngPrivatebypass. |
| E9 | 200 | Córeadgrant thìOwner/GroupMod/systemstaff thấyidentitythật đượcUserownercho; ADMINquaOFF, khôngPrivatebypass. |
| E10 | 200 contextual view | Staffđanggiữvụđúngtarget quaM08, không mởtoànPrivate; khôngnormalroutebypass. |
| E11 | 404 | KhôngnormalreadPrivate/removed/deleted/HIDDEN; khôngđi vòng bằngstaffrole/URL/bookmark. |
| E12 | 200 | Córeadgrant thìOwner/GroupMod/systemstaff thấyidentitythật đượcUserownercho; ADMINquaOFF, khôngPrivatebypass. |
| E13 | 200 contextual view | Staffđanggiữvụđúngtarget quaM08, không mởtoànPrivate; khôngnormalroutebypass. |
| E14 | 404 | KhôngnormalreadPrivate/removed/deleted/HIDDEN; khôngđi vòng bằngstaffrole/URL/bookmark. |
| E15 | 200 | Córeadgrant thìOwner/GroupMod/systemstaff thấyidentitythật đượcUserownercho; ADMINquaOFF, khôngPrivatebypass. |
| E16 | 200 | MemberPrivate hoặcauthenticatedoutsiderPublic đọcđúnggrant, anonymousmask; interactioncómộtguardriêng. |
| E17 | 200 restricted content | TácgiảđọcbịgỡquaPostpolicytrongGroupPublic cònactive, khôngrestore; groupdeleted/HIDDENvẫnchặn. |

### SC-M11-005 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm UC024: cờ cho phép, nhóm Hoạt động/không ẩn; Khóa vẫn đọc theo quyền. UC023 cho Public, lọc lớp trạng thái nội dung và trả tên/mô tả cùng P11, hiện “Ẩn danh”; không P-wait. Hệ thống giữ tác giả thật Chi, không cấp Guest quyền tương tác chỉ vì được đọc. Dữ liệu kết quả theo bước: N11 Ôn thi Toán/Trao đổi Toán lớp 11; P11 đủ quyền xem, authorLabel=Ẩn danh; storedAuthor=U-C không trả Guest |
| E1.2 | SUCCESS | Hệ thống kiểm nhóm/cờ cho phép lối mở, chỉ trả tên và mô tả N12 để tham gia; không bài/bình luận/danh sách thành viên hoặc tự thêm Member. Muốn gia nhập Guest bị yêu cầu đăng nhập theo SC007. Dữ liệu kết quả theo bước: N12 tên=CLB Hóa; mô tả=Trao đổi Hóa; previewOnly=true; chưa Member |
| E2.1 | REJECTED | Hệ thống không trả thông tin/nội dung Private cho người ngoài; quyền Public trước đây không còn đủ. Dữ liệu kết quả theo bước: N11 Private; Guest không thành viên; không phải lời mời |
| E3.1 | REJECTED | Hệ thống trả “Nội dung không tồn tại”; không dùng bản đã tải hoặc bookmark/thông báo để cấp quyền xem lần mới. Dữ liệu kết quả theo bước: Bản tải09:55; N11 Private từ10:00; yêu cầu mới10:01; P11 không được trả |
| E4.1 | REJECTED | Hệ thống áp thêm lớp dấu gỡ, không hiển thị P11 cho Guest; trạng thái đăng vẫn Đã đăng, dữ liệu/điểm giữ. Dữ liệu kết quả theo bước: P11 Đã đăng và removedFromGroup=true; Guest không tác giả/nhóm staff/hệ thống staff |
| E5.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E6.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E7.2 | SUCCESS | Hệ thống kiểm cờ/trạng thái, Private cho thành viên; trả tên/mô tả và P11 với nhãn tác giả Ẩn danh. Không hiện bài chờ cho người xem thường hoặc cấp quyền staff hệ thống từ role nhóm. Dữ liệu kết quả theo bước: N12 Private; authorLabel=Ẩn danh; storedAuthor=Chi; membership=Member |
| E8.2 | SUCCESS | Hệ thống kiểm cờ/trạng thái, Private cho thành viên; trả tên/mô tả và P11 với nhãn tác giả Chi. Không hiện bài chờ cho người xem thường hoặc cấp quyền staff hệ thống từ role nhóm. Dữ liệu kết quả theo bước: N12 Private; authorLabel=Chi; storedAuthor=Chi; membership=Group Mod |
| E9.2 | SUCCESS | Hệ thống kiểm cờ/trạng thái, Private cho thành viên; trả tên/mô tả và P11 với nhãn tác giả Chi. Không hiện bài chờ cho người xem thường hoặc cấp quyền staff hệ thống từ role nhóm. Dữ liệu kết quả theo bước: N12 Private; authorLabel=Chi; storedAuthor=Chi; membership=Owner |
| E10.2 | SUCCESS | Hệ thống cho xem đúng nội dung Private trong ngữ cảnh vụ đang giữ và hiện tác giả thật Chi. Trả dữ liệu cho việc đọc nội dung trong vụ, không cấp trang nhóm/danh sách thành viên/queue nhóm. Việc xét và kết luận vụ vẫn thuộc M08. Dữ liệu kết quả theo bước: P11 nội dung và author Chi trong C11; không phải quyền toàn N12 |
| E11.2 | REJECTED | Hệ thống không trả trang/thông tin/nội dung Private vì không là thành viên. Quyền thấy danh tính thật không cấp quyền mở nhóm. Dữ liệu kết quả theo bước: N12 Private; không tiết lộ nội dung |
| E12.2 | SUCCESS | Hệ thống kiểm điều kiện mở, Public cho đọc; trả P11 với tác giả thật Chi theo quyền hệ thống, dữ liệu ẩn danh trong bài không bị xóa. Dữ liệu kết quả theo bước: authorLabel=Chi; storedAuthorChi; anonymous=true; chỉ đọc |
| E13.2 | SUCCESS | Hệ thống cho xem đúng nội dung Private trong ngữ cảnh vụ đang giữ và hiện tác giả thật Chi. Trả dữ liệu cho việc đọc nội dung trong vụ, không cấp trang nhóm/danh sách thành viên/queue nhóm. Việc xét và kết luận vụ vẫn thuộc M08. Dữ liệu kết quả theo bước: P11 nội dung và author Chi trong C11; không phải quyền toàn N12 |
| E14.2 | REJECTED | Hệ thống cho ADMIN qua cờ rồi không trả trang/thông tin/nội dung Private vì không là thành viên. Quyền thấy danh tính thật không cấp quyền mở nhóm. Dữ liệu kết quả theo bước: N12 Private; không tiết lộ nội dung |
| E15.2 | SUCCESS | Hệ thống kiểm điều kiện mở, cho ADMIN qua cờ, Public cho đọc; trả P11 với tác giả thật Chi theo quyền hệ thống, dữ liệu ẩn danh trong bài không bị xóa. Dữ liệu kết quả theo bước: authorLabel=Chi; storedAuthorChi; anonymous=true; chỉ đọc |
| E16.2 | SUCCESS | Hệ thống kiểm quyền, trả Public với nhãn Ẩn danh. Các yêu cầu bình luận/vote/báo cáo/bookmark được phép theo lớp nhóm, owner M04/M12/M08/M02 vẫn kiểm từng chức năng; không thực hiện tương tác chỉ vì đọc. Dữ liệu kết quả theo bước: P11 authorLabel=Ẩn danh; Phúc không thể gửi bài mới vào nhóm nếu chưa tham gia |
| E17.2 | SUCCESS | Hệ thống kiểm các lớp xem, Public và tập tác giả cho Chi đọc nội dung bị gỡ; giữ trạng thái Đã đăng và dấu gỡ/ẩn danh. Không cho tự hiện lại hoặc khiếu nại cấp nhóm. Dữ liệu kết quả theo bước: Nội dung P11 trả cho tác giả; removed=true; điểm giữ 20 |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M11-006 | M08 có quyết định Khóa/Ẩn/mở khóa nhóm hợp lệ | M11 chỉ áp kết quả: Khóa giữ Public/Private và đọc cũ, chặn đúng danh sách RULE006; Ẩn không hiện với ai kể cả Owner, dữ liệu giữ, không bỏ ẩn. Mở khóa trả điều kiện như trước, vẫn kiểm quyền/cờ/Private; nhóm Khóa vẫn có thể bị ẩn ở vụ sau. Xét vụ/ban/khóa/ẩn/mở khóa do M08, không BF mới trong M11. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, BR-M11-27, BR-M11-28, FR-M08-18.02, FR-M08-18.05, FR-M08-18.06 |
| RULE-M11-002 | Các lớp xem và quyền tương tác | Public mọi người đọc, Guest chưa được tương tác; người ngoài đã đăng nhập bình luận/vote/báo cáo/bookmark như thường qua owner M04/M12/M08/M02, không được tạo bài nhóm nếu chưa thành viên. Private thành viên mới đọc/tương tác; Mod/Admin ngoài nhóm chỉ xem nội dung ở vụ đang giữ M08, ngoại lệ Owner chờ Mod hệ thống theo M03. Quyền thấy tác giả thật không cấp quyền mở Private; Owner/Group Mod/Mod/Admin thấy thật nếu được đọc, người khác thấy Ẩn danh. Nhóm/bài Ẩn/Xóa và nội dung chờ/gỡ còn lớp lọc riêng. Danh sách nhóm Public+Private đã tham gia mới nhất trước, đủ tên/mô tả/chế độ; thành viên theo quyền trang, preview lời mời chỉ tên/mô tả. Public→Private: bản đang hiện chỉ đọc, bình luận/vote/báo cáo từ người ngoài bị chặn; tải lại/link/bookmark/thông báo báo Nội dung không tồn tại, tải feed/tìm sau lọc quyền mới. | FR-M11-03.01, FR-M11-03.02, FR-M11-03.03, FR-M11-03.04, FR-M11-03.05, FR-M11-03.06, FR-M11-03.07, FR-M11-03.08, FR-M11-03.09, FR-M11-03.10, FR-M11-03.11, FR-M11-03.12, FR-M11-03.13, FR-M11-03.14, FR-M11-03.15, FR-M11-03.16, FR-M11-03.17, FR-M11-03.18, FR-M11-02.02, FR-M11-02.03, FR-M11-02.04, FR-M11-02.12, FR-M11-02.13, FR-M11-14.01, BR-M11-11, BR-M11-12, BR-M11-13, BR-M11-14, BR-M11-15, BR-M11-17, BR-M11-30, BR-M11-33, BR-M11-34, BR-M11-35, FR-M02-01.07, FR-M02-01.17, FR-M02-07.03, FR-M06-01.13, FR-M06-02.08, FR-M06-02.09, FR-M06-03.08, FR-M08-01.11, FR-M12-01.11, FR-M03-06.01, FR-M03-07.02 |
| RULE-M11-006 | Nhóm Khóa/Ẩn/Xóa và cờ Group | Khóa chặn với tất cả, kể cả ADMIN/Owner/Group Mod: đăng bài, bình luận, vote, poll, tham gia, mời; duyệt yêu cầu/bài, nhận/mở queue, gỡ, kick, chặn/bỏ chặn, bổ nhiệm/giáng, sửa thông tin/cài đặt, xóa nhóm, Owner rời. Vẫn đọc theo Public/Private, bookmark, báo cáo, Member/Group Mod tự rời và tự kế nhiệm. Rút yêu cầu và chỉ xem danh sách chặn khi Khóa chưa chốt (GAP004). Cờ Tắt chặn mở nhóm/bài/tương tác/thao tác khác của người không ADMIN với đúng thông báo bận; danh sách/lối vào vẫn hiện theo quyền. Giữ dữ liệu, việc tự làm và kiểm duyệt M08; bật lại không bù thao tác bị chặn. ADMIN chỉ miễn cờ, vẫn chịu quyền nhóm, Private, Khóa và hạn tạo, không tự có vai trò nhóm. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, FR-M11-17.01, FR-M11-17.02, FR-M11-17.03, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07, FR-M10-12.08 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | GuestPublic/privateoutsider | Publicfilteredcards200, Private404 |
| IMP-02 | MembervsGroupModAnonymous | Maskordinarymember, realidentityonlyauthorized |
| IMP-03 | Staffnormalvsheldcase | NoPrivatepageblanket, onlyrelatedcasecontent |
| IMP-04 | GroupOFF/LOCKED | OFFnonADMIN503,LOCKEDread200withactionsblocked |
| IMP-05 | Public→Privateafterload | Newfetch404outsider, existingrenderread-only |
| IMP-06 | Pending/removed/permanent | Postownerfilters,noextraGroupqueryleak |
| IMP-07 | Deleted/HIDDENandInvite | No contentread, noinvitelinkbypass |
| IMP-08 | M08adapter | NoOWNERunhide, HIDDENterminal,OFFdoesnotstopM08 |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-008 giữgiao tiếpPrivateM09chưamô tảđủởM11; chỉthiếtkếM08held-reportpathđãrõ, dẫnPostreview/M09ownerchophầnappeal. AUT006 làadapterstatekhôngnewBF; callerM08chịuauthorization/audit/transaction. CầnalignGroupPostPolicySPI vớiPostdesigntrướccode, khôngtạovòngservice. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-008 | NOTE-M11-08; BR-M11-33, BR-M11-40, FR-M03-06.01, FR-M03-07.02, FR-M09-06.04, FR-M09-06.05 | SC005/AUT004: giao tiếp Private trong ngữ cảnh xét khiếu nại M09 chưa có mô tả tương ứng đủ rõ ở M11. Giữ quyền ngữ cảnh owner M09/M03/M08, không biến cấm mở trang thường thành cấm xét hợp lệ hoặc tự cho xem toàn Private. | SC-M11-005, AUT004 | yes | open | - |

Không tự sửa FR/US/SC/ARCH hoặc đóng GAP vì đã đề xuất kỹ thuật. Mọi dependency owner TV2 chỉ là contract caller cần, chưa khẳng định owner đã triển khai.

## 12. QA tài liệu và source snapshot

Trạng thái: đã render và tự review kỹ thuật; user review pending. Chưa gen code, chưa có runtime pass.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M11.md` | 1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307 |
| `docs/specs/scenarios/M11/SC-M11.md` | 9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b |
| `docs/specs/us/US-M11.md` | 3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76 |
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/fr/FR-M08.md` | a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0 |
| `docs/specs/fr/FR-M09.md` | 8ad8ae5e148c6e446f4bfec7f6e74ba9566c54747a0eda37a3930e94ab96faea |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java` | 7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java` | 19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |

<!-- group-qa:completed -->

### Tự review kỹ thuật07/12/2026

- 6 Mermaid/6 SVG render/check đạt; nền trắng, đã preview trên nền tối.
- 4 sequence authored check đạt, diễn giải1..N theo đúng message; operation/owner/constructor/transaction đã đối chiếu.
- 57 link local hợp lệ, không source hash drift.
- 17 E / 18 terminal / 1 AUT; 8 ca IMP dự kiến. Chưa chạy runtime.
