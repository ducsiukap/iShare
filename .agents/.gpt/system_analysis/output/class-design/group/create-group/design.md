# Tạo nhóm và trở thành Owner — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

Actor có phiên mở form tạo→Group active/NORMAL và membership OWNER duy nhất. SC-M11-001; không avatar nhóm, không nguồn điểm riêng và không notification tự tạo ngoài BR-M11-37.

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
| SC001/M1 CreateGroup form fields | in | CreateGroupRequest→GroupService.create |
| SC001/M1 Tạo nhóm | sub | GroupController.create(actor,request) |
| SC001/M2 created name/privacy/link/Owner | out | GroupMapper.created:CreatedGroupView |

### SC-M11-001 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Phúc gửi yêu cầu tạo nhóm với tên, mô tả và chế độ. | Tên=Ôn thi Toán; mô tả=Trao đổi Toán lớp 11; Public; không đặt hai công tắc/câu hỏi; T | M2 | FR-M11-01.01, FR-M11-01.10, FR-M11-01.11, FR-M11-01.12, BR-M11-31 |
| M2 | SYSTEM | Hệ thống kiểm đã đăng nhập/cờ, tên không trống và ≤100 ký tự, mô tả ≤500. Đếm 4 nhóm người này tạo trong 24 giờ ngay trước T, gồm đã xóa, không tính nhóm đúng T−24h; không giới hạn tổng sở hữu. Tạo N11 Hoạt động/Bình thường, Phúc là Owner duy nhất/thành viên đầu tiên với thời điểm tham gia=T; duyệt trước và ẩn danh mặc định Tắt, câu hỏi trống, một link chung không hết hạn. Trả nhóm đã tạo. | 4→5 nhóm trong khoảng; Owner=Phúc; tên trùng được; tồn tại=Hoạt động; kiểm duyệt=Bình thường; duyệt trước=false; ẩn danh=false; question=trống; LINK-N11 | END:SUCCESS | FR-M11-01.01, FR-M11-01.02, FR-M11-01.03, FR-M11-01.05, FR-M11-01.06, FR-M11-01.08, FR-M11-01.09, FR-M11-01.10, FR-M11-01.12, FR-M11-05.06, BR-M11-02, BR-M11-03, BR-M11-04, BR-M11-31, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/groups/new`**. SCR-M11-02 dùng form theo artboard, hai switch mặc định false, câu hỏi null/trống, privacy do người tạo chọn. name bắt buộc<=100, description tùy chọn<=500; cho tên trùng. Không thêm upload avatar/banner/slug hoặc câu hỏi thứ hai. Giữ field values khi400 hoặc429;429 dùng retryAfterSeconds từ server, không reset form. Guest route guard yêu cầu login nhưng BE vẫn401 nếu gọi trực tiếp. Sau201 route /g/{id}, Owner/currentmembership từ response, không đếm tổng số nhóm sở hữu trên FE để cấm tạo.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class CreateGroupPage {
        +nameField TextField
        +descriptionField TextArea
        +privacyRadio Radio
        +preApprovalSwitch Switch
        +anonymousSwitch Switch
        +joinQuestionField TextArea
        +createButton Button
        -draft CreateGroupRequest
        -fieldErrors FieldErrorList
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view CreatedGroupView nullable
        +load() Promise~void~
        +createGroup(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +createGroup(input) Promise~CreatedGroupView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class CreatedGroupView {
        +id number
        +name string
        +description string nullable
        +privacy GroupPrivacy
        +role GroupRole
        +joinedAt string
        +inviteLink string
      }
    }
    CreateGroupPage --> GroupApi
    GroupApi --> SharedApi
    CreateGroupPage --> CreatedGroupView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-02--default--desktop--dark.dc.html): 8 button, 6 input/select/textarea.
- [SCR-M11-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-02--default--desktop.dc.html): 8 button, 6 input/select/textarea.
- [SCR-M11-02--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-02--error--desktop.dc.html): 8 button, 6 input/select/textarea.
- [SCR-M11-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-02--forbidden--desktop.dc.html): 8 button, 6 input/select/textarea.
- [SCR-M11-02--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-02--validation--desktop.dc.html): 8 button, 6 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

GroupServiceImpl.create là transaction duy nhất tạo Group và Owner membership. User owner lock actor để serialize hạn tạo theo creator, GroupFeaturePolicy wrapper dùng FeatureSwitchService.isOn(GROUP_ENABLED) thực. Repository chỉ thuộc group; mapper dựng view explicit. Không notification/AI/Statistics cho việc tạo nhóm, không đổi creator khi sau này chuyển Owner.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupController {
        +create(actor,request) ApiResponse~CreatedGroupView~
      }
    }
    namespace Service {
      class GroupService {
        <<interface>>
        +create(actor,draft) CreatedGroupView
      }
      class GroupServiceImpl {
        +create(actor,draft) CreatedGroupView
      }
    }
    namespace OwnerPorts {
      class UserActionService {
        +lockAndRequire(actor,action) ActorGrant
      }
      class GroupFeaturePolicy {
        +requireEnabledOrAdmin(grant) void
      }
      class FeatureSwitchService {
        +isOn(name) boolean
      }
      class InviteLinkFactory {
        +newPermanentCode() String
      }
      class GroupMapper {
        +created(group,member) CreatedGroupView
      }
    }
    namespace Repository {
      class GroupRepository {
        +countCreatedInWindow(creatorId,fromExclusive,toInclusive) long
        +oldestCreatedInWindow(creatorId,fromExclusive,toInclusive) Instant
        +save(group) Group
        +flush() void
      }
      class GroupMemberRepository {
        +save(member) GroupMember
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
    }
    GroupController --> GroupService
    GroupServiceImpl ..|> GroupService
    GroupServiceImpl --> GroupRepository
    GroupServiceImpl --> GroupMemberRepository
    GroupServiceImpl --> UserActionService
    GroupServiceImpl --> GroupFeaturePolicy
    GroupFeaturePolicy --> FeatureSwitchService
    GroupServiceImpl --> InviteLinkFactory
    GroupServiceImpl --> GroupMapper
    GroupRepository --> Group
    GroupMemberRepository --> GroupMember
    Group "1" -- "1..*" GroupMember
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type CreateGroupRequest={name:string;description?:string|null;privacy:'PUBLIC'|'PRIVATE';isPreApprovalOn?:boolean;isAnonymousOn?:boolean;joinQuestion?:string|null}
type CreatedGroupView={id:number;name:string;description:string|null;privacy:'PUBLIC'|'PRIVATE';role:'OWNER';joinedAt:string;inviteLink:string}
```
POST `/api/v1/groups`:201 view;400 field errors;401;403 current account gate;429 create quota;503GroupOFF nonADMIN. Không `ownerId/creatorId/state/createdAt` client input. Chưa có idempotency receipt cho create: UI single-flight, timeout thì refresh danh sách của mình, không gửi lại POST tự động.

SQL owner group: `COUNT(*) WHERE creator_id=:actor AND created_at>:now-24h AND created_at<=:now`, không `is_deleted=false`; index `(creator_id,created_at)`. Partial unique `(group_id) WHERE role='OWNER'` chỉ đảm bảo tối đa1; transaction phải đảm bảo có1 Owner trước commit. Unique `(group_id,user_id)` membership. Tên không unique, invite_link unique theo source. `isInstantJoin` là derived, không cột mới. CreatedDTO.reverse: Group.id/name/description/privacy/inviteLink, GroupMember.role/joinedAt; creator khác Owner hiện tại.

Unicode/trim chưa chốt: đề xuất code point count và không mutate/trim nội dung lưu âm thầm; blank validation cần chốt theoGAP002. Không tự đặt max question/answer ngoài source hoặc hardcodevarchar100 cho câu hỏi; request-body budget hạ tầng phải tách businesslimit.

**Invite representation:** `Group.inviteLink` lưu opaque URL-safe code, không lưu URL chứa ID chưa được sinh. Factory `newPermanentCode()` dùng CSPRNG; mapper sau khi có groupId dựng URL `{trustedOrigin}/g/{id}?invite={code}` cho DTO. Không xoay code hoặc thêm invitation record.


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

1. UI khởi tạo mặc định, kiểm tên/miêu tả theo giới hạn nguồn rồi gửi allowlist. Actor và thời điểm tạo lấy từ server, không nhận Owner/createdAt/modState từ body.
2. User owner xác minh phiên và khóa row người tạo trước khi đếm nhóm. Cờ OFF chỉ miễn cho ADMIN; ADMIN vẫn chịu hạn tạo nhóm và mọi điều kiện còn lại.
3. Đếm nhóm do creator tạo trong cửa sổ (now−24h, now], gồm cả nhóm đã xóa/ẩn. Đúng mốc now−24h không tính. Row lock người tạo tuần tự hóa hai request đồng thời; count đạt5 trả429, không ghi một phần.
4. Tạo Group bằng constructor source, sinh code mời ngẫu nhiên bằng CSPRNG và thử lại có giới hạn nếu unique collision. Lưu Group lấy ID rồi tạo GroupMember OWNER; không coi creator FK là quyền Owner hiện hành.
5. Group và membership commit cùng transaction. Lỗi constraint rollback cả hai; response201 chỉ sau commit, mapper dựng link từ origin tin cậy, groupId và code. Không gửi notification không được nguồn yêu cầu.
6. Khóa User row đơn giản, dễ chứng minh quota chính xác nhưng tuần tự hóa việc tạo theo từng người. Counter theo ngày rẻ hơn nhưng sai cửa sổ24h; chỉ COUNT không khóa sẽ vượt hạn khi chạy đồng thời. Unicode/trim/câu hỏi giữ GAP002, không tự coi lựa chọn format là đã duyệt.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as CreateGroupPage
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /groups/new
    P->>P: capture route and auth epoch
    alt Tạo nhóm
    U->>P: Tạo nhóm
    P->>P: validate and capture CreateGroupRequest
    P->>A: createGroup(input)
    A->>H: apiFetch createGroup
    H->>S: POST /api/v1/groups
    S-->>H: CreatedGroupView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: CreatedGroupView
    end
    P->>P: render current model and restore focus
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Route/component thuộc bàn giao UI; khởi tạo state theo mục3, không lấy role nhóm từ role hệ thống trên client.

2. Xóa dữ liệu quyền cao của viewer/target trước; abort request cũ và chỉ apply response đúng generation/epoch.

3. Actor chọn đúng command này; các nhánh không tự chạy nối tiếp vì vừa mở trang.

4. Validation từ controls, giữ input khi lỗi; pending một command, không optimistic quyền/thành viên hoặc tự submit sau login.

5. Typed input ở mục5; actor/role và các field trạng thái server quản lý không nhận từ client.

6. Chọn HTTP/body theo contract; mutation unknown không tự retry mù hoặc đảo trạng thái để hoàn tác.

7. Server kiểm lại quyền/state trong transaction, không tin allowedActions từ lần đọc trước.

8. HTTP cụ thể trong bảng nhánh; success chỉ sau required writes commit, validation/no-write được phân biệt với continuation.

9. Không ép lỗi thành success/empty collection, không thay business state bằng toast giả.

10. Apply cùng target/generation/epoch, refresh list/count/quyền liên quan; giữ input và focus cho lỗi có thể sửa.

11. Nội dung/tên/câu hỏi render như text an toàn; lỗi403/404 xóa model bị cấm, cleanup pending không ghi đè request mới.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: read, constructor, mutation và commit

```mermaid
sequenceDiagram
    autonumber
    participant C as GroupController
    participant S as GroupServiceImpl
    participant U as UserActionService
    participant F as GroupFeaturePolicy
    participant R as GroupRepository
    participant L as InviteLinkFactory
    participant G as Group
    participant M as GroupMember
    participant MR as GroupMemberRepository
    participant MAP as GroupMapper
    C->>S: create(actor,request)
    S->>U: lockAndRequire(actor,CREATE_GROUP)
    U-->>S: ActorGrant and userRef
    S->>F: requireEnabledOrAdmin(grant)
    S->>S: validate CreateGroupRequest
    S->>R: countCreatedInWindow(actorId,nowMinus24h,now)
    R-->>S: count
    break count at least5
    S->>R: oldestCreatedInWindow(actorId,cutoff,now)
    R-->>S: earliest Instant
    S-->>C:429 numeric envelope
    end
    S->>L: newPermanentCode()
    L-->>S: inviteLink
    S->>G: new Group(name,description,privacy,question,pre,anon,now,false,NORMAL,link,userRef)
    S->>R: save(group)
    S->>M: new GroupMember(OWNER,now,null,userRef,group)
    S->>MR: save(ownerMembership)
    S->>R: flush()
    S->>MAP: created(group,ownerMembership)
    MAP-->>S: new CreatedGroupView
    S-->>C:201 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Bind DTO, chỉ field người tạo được chọn; actor/createdAt/state/owner không nhận từ body.

2. Xác minh current sid/account/consent theo User owner; khóa actor trước đếm quota, tránh hai request cùng count4 tạo thành6.

3. Managed reference chỉ attach creator/member FK, không thay service bằng đi xuyên User collections.

4. OFF nonADMIN503; ADMIN qua cờ nhưng vẫn chịu5/24h và validate.

5. Tên không trống, <=100; description<=500; defaults switchesfalse/questionnull, privacy enum. Unicode/trim giữ GAP002.

6. Clock sau User lock; query createdAt>cutoff AND <=now, gồm isDeleted=true và modHIDDEN, không đếm theo currentOwner.

7. count>=5 bị429 trước Group insert; ownership40 không tự bị cấm nếu trong cửa sổ còn4.

8. Để tính Retry-After đến khi mốc cũ nhất ra khỏi24h, không dùng reset vào0h Việt Nam.

9. retryAfterSeconds=ceil(max(0,earliest+24h-now)), tối thiểu1 khi thực sự còn quota window.

10. No writes, data.retryAfterSeconds và headerRetry-After; ADMIN cũng bị hạn này.

11. CSPRNG256bit URL-safe đề xuất, một link chung không hạn/rotate/revoke; collision unique rollback và request mới, không tạo multiplegroups.

12. Không token cá nhân hoặc Invitation entity.

13. Đúng11args constructor source: tồn tại active bằng isDeleted=false, kiểm duyệtNORMAL, createdAt server, creator bất biến.

14. INSERT group identity trước FK membership, không constructor giả cho entity hydrate.

15. Một Owner/thành viên đầu tiên, joinedAt cùng createdAt; modAppointedAt chỉ dành GROUP_MOD nên null.

16. Unique(group,user) và partialunique groupOwner đề xuất; không cascade foreign User.

17. Group và membership cùng transaction; lỗi bất kỳ rollback cả hai, không trả nhóm thiếu Owner.

18. id/name/privacy/description/inviteLink từGroup, role/joinedAt từGroupMember.

19. DTO không serialize User/entity/lazy graph.

20. FE route /g/id; không tự retry POST sau network unknown vì tên trùng được phép nên có thể tạo hai nhóm.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-001 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Phúc đã tạo đủ 5 nhóm trong 24 giờ ngay trước T, trong đó một nhóm đã xóa | E1.1 | FR-M11-01.03, FR-M11-01.06, BR-M11-03 |
| E2 | system | M1 | Dữ liệu tên trống; người dùng sửa về bộ hợp lệ | E2.1 | FR-M11-01.08, BR-M11-31, FR-M11-01.01 |
| E3 | system | M1 | Dữ liệu tên gồm101 chữ A; người dùng sửa về bộ hợp lệ | E3.1 | FR-M11-01.08, BR-M11-31, FR-M11-01.01 |
| E4 | system | M1 | Dữ liệu mô tả gồm501 chữ B; người dùng sửa về bộ hợp lệ | E4.1 | FR-M11-01.09, BR-M11-31, FR-M11-01.01 |
| E5 | user-choice | M1 | Người tạo đặt ngay cấu hình và dùng biên100/500 ASCII | E5.1 | FR-M11-01.01, FR-M11-01.10, FR-M11-01.11, FR-M11-01.12, BR-M11-31, FR-M11-01.02, FR-M11-01.03, FR-M11-01.04, FR-M11-01.05, FR-M11-01.06, FR-M11-01.07, FR-M11-01.08, FR-M11-01.09, FR-M11-05.06, BR-M11-03, BR-M11-04, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | Nhóm tạo cũ đúng T−24h rời cửa sổ, không giới hạn tổng40 nhóm sở hữu | E6.1 | BR-M11-03, FR-M11-01.01, FR-M11-01.02, FR-M11-01.03, FR-M11-01.05, FR-M11-01.06, FR-M11-01.08, FR-M11-01.09, FR-M11-01.10, FR-M11-01.12, FR-M11-05.06, BR-M11-02, BR-M11-04, BR-M11-31, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E7 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E7.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E8 | system | M1 | ACT-001 — Guest chưa đăng nhập yêu cầu tạo. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-01.04, FR-M11-01.03, FR-M11-01.07, BR-M11-03, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-007 — Hòa Admin có đủ 5 nhóm đã tạo trong 24h, kể cả cờ Tắt. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-01.07, FR-M11-01.03, FR-M11-01.04, BR-M11-03, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng ngữ cảnh người dùng/người gửi; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-01.01, FR-M11-01.10, FR-M11-01.11, FR-M11-01.12, BR-M11-31, FR-M11-17.03, FR-M10-12.08, FR-M11-01.02, FR-M11-01.03, FR-M11-01.05, FR-M11-01.06, FR-M11-01.08, FR-M11-01.09, FR-M11-05.06, BR-M11-02, BR-M11-03, BR-M11-04, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 429 | Đủ5 trong24h gồm deleted, noGroup/noOwner mới. |
| E2 | 400 → actor sửa →201 | Tên trống bị chặn, giữ form; gửi lại kiểm lạiquota/flags, không bypassguard. |
| E3 | 400 → actor sửa →201 | Tên101 bị chặn, sửa100/hợp lệ rồi kiểm lại toàn bộ. |
| E4 | 400 → actor sửa →201 | Description501 bị chặn, không partialgroup; giữ input. |
| E5 | 201 | Biên100/500 ASCII, Private, switchestrue/question lưu đúng, Owner唯一. |
| E6 | 201 | ĐúngT−24h không tính, count4→5; không hạn tổng40 sở hữu. |
| E7 | 503 | GroupOFF nonADMIN không ghi, giữ lối vào, không làm bù khiON. |
| E8 | 401 | Guest không tạo, không tự cấp phiên hoặc gọi login trongserverflow. |
| E9 | 429 | ADMIN qua cờOFF nhưng vẫn quota5/24h. |
| E10 | 201 | ADMIN đúng current session/underquota qua cờ, cácinvariant không được miễn. |

### SC-M11-001 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm đã đăng nhập/cờ, tên không trống và ≤100 ký tự, mô tả ≤500. Đếm 4 nhóm người này tạo trong 24 giờ ngay trước T, gồm đã xóa, không tính nhóm đúng T−24h; không giới hạn tổng sở hữu. Tạo N11 Hoạt động/Bình thường, Phúc là Owner duy nhất/thành viên đầu tiên với thời điểm tham gia=T; duyệt trước và ẩn danh mặc định Tắt, câu hỏi trống, một link chung không hết hạn. Trả nhóm đã tạo. Dữ liệu kết quả theo bước: 4→5 nhóm trong khoảng; Owner=Phúc; tên trùng được; tồn tại=Hoạt động; kiểm duyệt=Bình thường; duyệt trước=false; ẩn danh=false; question=trống; LINK-N11 |
| E1.1 | REJECTED | Hệ thống tính cả nhóm đã xóa, từ chối tạo nhóm thứ6; tổng sở hữu không làm thay đổi phép đếm. Dữ liệu kết quả theo bước: 5 trong cửa sổ24h; N11 mới chưa được tạo; xóa nhóm cũ không làm giảm đếm |
| E5.2 | SUCCESS | Hệ thống kiểm đăng nhập/cờ, tên100/mô tả500 ASCII hợp lệ, count24h=4; tạo N11 Private/Hoạt động/Bình thường, Phúc Owner duy nhất và joinAt=T. Lưu duyệt trước Bật, ẩn danh Bật và đúng một câu hỏi đã gửi, trả nhóm với link chung không hạn. Dữ liệu kết quả theo bước: Tên A×100/mô tả B×500/Private/true/true/Bạn học lớp mấy?; count4→5; Owner Phúc |
| E6.2 | SUCCESS | Hệ thống kiểm đã đăng nhập/cờ, tên không trống và ≤100 ký tự, mô tả ≤500. Đếm 4 nhóm người này tạo trong 24 giờ ngay trước T, gồm đã xóa, không tính nhóm đúng T−24h; không giới hạn tổng sở hữu. Tạo N11 Hoạt động/Bình thường, Phúc là Owner duy nhất/thành viên đầu tiên với thời điểm tham gia=T; duyệt trước và ẩn danh mặc định Tắt, câu hỏi trống, một link chung không hết hạn. Trả nhóm đã tạo. Dữ liệu kết quả theo bước: 4→5 nhóm trong khoảng; Owner=Phúc; tên trùng được; tồn tại=Hoạt động; kiểm duyệt=Bình thường; duyệt trước=false; ẩn danh=false; question=trống; LINK-N11 |
| E7.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E8.2 | REJECTED | Hệ thống từ chối vì chưa đăng nhập. Dữ liệu kết quả theo bước: Chưa tạo nhóm mới |
| E9.2 | REJECTED | Hệ thống cho ADMIN qua cờ nhưng vẫn từ chối tạo vượt5 trong 24h. Dữ liệu kết quả theo bước: Chưa tạo nhóm mới |
| E10.2 | SUCCESS | Hệ thống kiểm đã đăng nhập/cờ, tên không trống và ≤100 ký tự, mô tả ≤500. Đếm 4 nhóm người này tạo trong 24 giờ ngay trước T, gồm đã xóa, không tính nhóm đúng T−24h; không giới hạn tổng sở hữu. Tạo N11 Hoạt động/Bình thường, Hòa là Owner duy nhất/thành viên đầu tiên với thời điểm tham gia=T; duyệt trước và ẩn danh mặc định Tắt, câu hỏi trống, một link chung không hết hạn. Trả nhóm đã tạo. Dữ liệu kết quả theo bước: 4→5 nhóm trong khoảng; Owner=Hòa; tên trùng được; tồn tại=Hoạt động; kiểm duyệt=Bình thường; duyệt trước=false; ẩn danh=false; question=trống; LINK-N11 |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| RULE-M11-001 | Quyền nhóm và tạo nhóm | Mỗi nhóm có một Owner; thứ bậc Owner > Group Mod > Member độc lập ADMIN/MODERATOR/USER hệ thống. Chỉ Owner sửa thông tin/cài đặt, xóa nhóm, bổ nhiệm/giáng Group Mod và kick Group Mod. Owner/Group Mod xét yêu cầu, quản lý chặn, duyệt/gỡ nội dung và kick Member. Tạo cần đăng nhập, tối đa 5 nhóm trong 24 giờ lăn, gồm nhóm đã xóa và cả Admin; đúng 24 giờ trước không còn tính. Không giới hạn tổng sở hữu/tham gia, không leaderboard/reputation riêng hoặc follow nhóm. Bổ nhiệm lại tính thâm niên từ lần mới; không tác động người ngang/cao hơn. | FR-M11-01.01, FR-M11-01.02, FR-M11-01.03, FR-M11-01.04, FR-M11-01.05, FR-M11-01.06, FR-M11-01.07, FR-M11-01.08, FR-M11-01.09, FR-M11-01.10, FR-M11-01.11, FR-M11-01.12, FR-M11-08.01, FR-M11-08.02, FR-M11-08.03, FR-M11-08.04, FR-M11-08.05, FR-M11-08.06, BR-M11-02, BR-M11-03, BR-M11-04, BR-M11-05, BR-M11-06, BR-M11-26, BR-M11-31, BR-M11-33 |
| RULE-M11-006 | Nhóm Khóa/Ẩn/Xóa và cờ Group | Khóa chặn với tất cả, kể cả ADMIN/Owner/Group Mod: đăng bài, bình luận, vote, poll, tham gia, mời; duyệt yêu cầu/bài, nhận/mở queue, gỡ, kick, chặn/bỏ chặn, bổ nhiệm/giáng, sửa thông tin/cài đặt, xóa nhóm, Owner rời. Vẫn đọc theo Public/Private, bookmark, báo cáo, Member/Group Mod tự rời và tự kế nhiệm. Rút yêu cầu và chỉ xem danh sách chặn khi Khóa chưa chốt (GAP004). Cờ Tắt chặn mở nhóm/bài/tương tác/thao tác khác của người không ADMIN với đúng thông báo bận; danh sách/lối vào vẫn hiện theo quyền. Giữ dữ liệu, việc tự làm và kiểm duyệt M08; bật lại không bù thao tác bị chặn. ADMIN chỉ miễn cờ, vẫn chịu quyền nhóm, Private, Khóa và hạn tạo, không tự có vai trò nhóm. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, FR-M11-17.01, FR-M11-17.02, FR-M11-17.03, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07, FR-M10-12.08 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | 4created then2parallelcreate | Chỉ1 thành công, requestcòn lại429, count5 |
| IMP-02 | Exactly24h/deleted/admin | Boundaryexcluded, deletedincluded,ADMINnotexemptquota |
| IMP-03 | ASCII100/101 and500/501 | 201/400, no partial writes |
| IMP-04 | Duplicate names/defaults/Private | Allowed name, switchesfalse/questionnull or supplied |
| IMP-05 | Membershipinsertfails | No orphanGroup afterrollback |
| IMP-06 | GroupOFF GuestADMIN | 503nonADMIN,401Guest,ADMINeligible201 |
| IMP-07 | Returned DTOmapping | Owner frommember, creatorimmutable, nolazyPII |
| IMP-08 | Networkunknown | NoautoPOSTretry,no false success |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-002 còn đơn vịUnicode/trim vàquestionlength. Có đề xuất codepoint/blankpolicy, cần review trước validationmigration; không tự đóng nguồn. CSPRNGlink/uniqueindex làtechnicalchoice, không thêmexpire/rotation. Group.creator phảigiữlịch sử người tạo đểquota đúngsauownershiptransfer. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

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
- 10 E / 8 terminal / 0 AUT; 8 ca IMP dự kiến. Chưa chạy runtime.
