# Xem danh sách thành viên và vai trò — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC-M11-006: xem danh sách thành viên/vai trò theo quyền trang nhóm; cung cấp selection lists cho promote/kick/succession nhưng không thực hiện các command đó.

FR-M11 v1.3 **Đã chốt**; US-M11/SC-M11 **Chờ duyệt**, không tự coi được duyệt khi dùng làm đầu vào. ARCH v0.11 và ADR001/003 quyết định ownership/code hiện hành. Mẫu đại diện được dùng cho độ chi tiết, không copy các contract kỹ thuật cũ. Các endpoint/method/DTO và lựa chọn kỹ thuật dưới đây là đề xuất triển khai trừ phần có evidence source.

- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md)
- [US-M11.md](../../../../../../../docs/specs/us/US-M11.md)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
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
| M1/M2 UserRow vàrole | out | MembershipQueryService.members→UserPresentation batch |
| Cursor / row menu | in/sub | Keysetpage hoặc điều hướng luồng role/kick/leave |

### SC-M11-006 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-001 | Guest yêu cầu xem danh sách thành viên N11. | N11 Public; Guest; dữ liệu An Owner/Bình Group Mod/Chi Member | M2 | FR-M11-03.14 |
| M2 | SYSTEM | Hệ thống kiểm UC024 và quyền trang nhóm UC023; Public cho Guest. Trả thành viên cùng vai trò trong N11: An Owner, Bình/Dũng Group Mod, Chi/Lan Member. Không tự cấp quyền bổ nhiệm/kick/chuyển Owner từ việc đọc danh sách. | An Owner, Bình Group Mod bổ nhiệm 01/09/2026 09:00+07, Dũng Group Mod bổ nhiệm lại 20/10/2026 09:00+07 (lần trước không tính), Chi Member vào 01/08/2026, Lan Member vào 01/07/2026. Đây là snapshot chuẩn, từng chức năng có thể thay dữ liệu đích ghi ngay tại bước. | END:SUCCESS | FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id}/members`**. SCR-M11-05 theo currentGroupread: GuestPublic được xem, Privatechỉmember; invitationpreview khôngcấp quyềnlist. UserRow hiệntên/avatar đãlọc vàrole trongnhóm, rowMenu chỉđiềuhướng/promote/demote/kick/successor theo luồngriêng. Không tựthực hiệnlệnhvì chọnrow. Hànhđộng theoOwner/GroupMod, khôngtheo roleMod/Admin hệthống. Sort kỹthuật roleRank→joinedAt→memberId, reload khirolethayđổi, noFEmergemembershipcũ sauaccountswitch.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupMembersPage {
        +memberRows UserRowList
        +roleLabels StatusLabelList
        +tabs Tabs
        +rowMenus MenuList
        -items GroupMemberViewList
        -nextCursor string nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view GroupMemberPage nullable
        +load() Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +listMembers(params) Promise~GroupMemberPage~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class GroupMemberPage {
        +items GroupMemberViewList
        +nextCursor string nullable
        +viewerRole GroupRole nullable
      }
    }
    GroupMembersPage --> GroupApi
    GroupApi --> SharedApi
    GroupMembersPage --> GroupMemberPage
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--default--desktop--dark.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--default--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-05--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--forbidden--desktop.dc.html): 7 button, 1 input/select/textarea.
- [SCR-M11-05--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--locked--desktop.dc.html): 15 button, 1 input/select/textarea.
- [SCR-M11-05--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--owner--desktop.dc.html): 17 button, 1 input/select/textarea.
- [SCR-M11-05--visitor--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-05--visitor--desktop.dc.html): 7 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

MembershipQueryService chỉquery GroupMember sauGroupReadAccess. Identity/avatar/displayName qua UserPresentationService batch, không join Userrepository. Viewerrolegrant khôngcấp quyềnmutation; mỗicommandcầncurrentrolecheck. DTOauthor/memberdistinct, khôngđượcunmask tácgiảanonymous bằng cáchtrả mappingPostauthorIds ởlistmembers.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupMemberController {
        +members(viewer,id,cursor) ApiResponse~GroupMemberPage~
      }
    }
    namespace Service {
      class MembershipQueryService {
        <<interface>>
        +members(viewer,id,cursor) GroupMemberPage
      }
      class MembershipQueryServiceImpl {
        +members(viewer,id,cursor) GroupMemberPage
      }
    }
    namespace OwnerServices {
      class GroupReadAccess {
        +requirePageRead(viewer,groupId) GroupReadGrant
      }
      class UserPresentationService {
        +members(userIds,viewer) UserPresentationMap
      }
      class GroupMemberMapper {
        +page(rows,presentations,grant) GroupMemberPage
      }
    }
    namespace Repository {
      class GroupMemberRepository {
        +pageRows(groupId,cursor,limitPlusOne) MemberRowList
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
      }
    }
    GroupMemberController --> MembershipQueryService
    MembershipQueryServiceImpl ..|> MembershipQueryService
    MembershipQueryServiceImpl --> GroupMemberRepository
    MembershipQueryServiceImpl --> GroupReadAccess
    MembershipQueryServiceImpl --> UserPresentationService
    MembershipQueryServiceImpl --> GroupMemberMapper
    GroupMemberRepository --> GroupMember
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type GroupMemberView={memberId:number;userId:number|null;displayName:string;username:string|null;avatarUrl:string|null;profileUrl:string|null;role:'OWNER'|'GROUP_MOD'|'MEMBER';joinedAt:string;modAppointedAt:string|null;allowedActions:GroupMemberAction[]}
type GroupMemberPage={items:GroupMemberView[];nextCursor:string|null;viewerRole:GroupRole|null}
```
GET `/api/v1/groups/{id}/members`:200page;400cursor;401invalidproof;404Groupunavailable/Privateoutsider;503GroupOFFnonADMIN. Khôngcó403doGuestPublic vìđượcread. Memberquery20/default50maxtechnical. Tấtcảpage kiểmquyền, khôngcachePrivate theoURL-only.

GroupMemberRow gồm(memberId,userId,role,joinedAt,modAppointedAt), sourcekhôngdisplayname/avatarfields; batchUserowner resolve. DTOmemberId dùngoperationtarget nội bộ, userId/profileUrlnullabletheopresentation, khôngPII đãxóa. Sort roleRankOWNER0/GROUP_MOD1/MEMBER2 rồijoinedAtASC/idASC làtechnicalchoice, khôngFRseniorityselectionrule. Tiếp trangquerykeyset vớiđúngsort/cursor. PartialuniqueOWNER/memberunique làinvariantmodule, listkhôngrepairdata.

SourceGroupMember constructor5args khôngdùngkhiREAD. ModAppointedAt chỉGROUP_MOD, khôngUser.role; OwnerlàroleGroupMemberkhácGroup.creator. RowallowedActionschỉUX, khôngpermissiontoken.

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

1. Group header/lifecycle/privacy kiểm trước khi trả danh sách. Public có thể xem theo nguồn; Private yêu cầu thành viên hiện hành, không suy quyền từ ADMIN.
2. Cursor/limit validate và query projection các GroupMember hiện hành. Role là GroupRole, không thay bằng User.role; joinedAt/modAppointedAt chỉ trình bày đúng model, không tạo blockedAt/leftAt giả là đã có trong source.
3. Tập current theo DR leftAt=NULL; lịch sử kick/rời không xuất hiện như thành viên hoặc Owner. Tránh gọi getter collections trên mọi row và join toàn graph.
4. allowedActions cho row menu chỉ UX; kick/role/invite/transfer phải request riêng và recheck role/state. LOCKED vẫn đọc được, không suy phép ghi từ việc xem list.
5. Keyset cursor ổn định và query projection hạn chế chi phí; offset dễ code hơn nhưng trôi trang khi thành viên thay đổi. Không dùng list toàn nhóm trong mọi trang hoặc expose contact riêng ngoài scope.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupMembersPage
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id}/members
    P->>P: capture route and auth epoch
    P->>A: listMembers(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups/id/members?cursor=...
    S-->>H:200 GroupMemberPage or typed rejection
    H-->>A: numeric envelope
    A-->>P: GroupMemberPage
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
    participant C as GroupMemberController
    participant S as MembershipQueryServiceImpl
    participant G as GroupReadAccess
    participant R as GroupMemberRepository
    participant U as UserPresentationService
    participant M as GroupMemberMapper
    C->>S: members(viewer,groupId,cursor)
    S->>G: requirePageRead(viewer,groupId)
    G-->>S: GroupReadGrant or rejection
    S->>R: pageRows(groupId,cursor,limitPlusOne)
    R-->>S: MemberRowList
    S->>U: members(distinctUserIds,viewer)
    U-->>S: UserPresentationMap
    S->>M: page(rows,presentations,grant)
    M-->>S: new GroupMemberPage
    S-->>C:200 page
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Read-only optionalproof, cursorbounded, khôngactorUserId tựkhai.

2. CùngquyềnGroupPage: PublicGuestallowed, Privatememberonly, OFFnonADMIN503, deleted/HIDDEN404, LOCKEDreadallowed.

3. InvitePreview vàM08targetgrant khônglànormalpagegrant, khôngđượcdùngđểbrowseUserlist.

4. Ownrepo scalar memberId/userId/role/joinedAt/modAppointedAt; WHERE groupIdmandatory, khôngSELECTforeignprofile.

5. Pagination theo kỹthuật roleRank/joinedAt/id, khôngsort UserdisplayName chưaquery.

6. Batchcurrentpresentation, xửlýDEACTIVATED/DELETED/BANNED theoM01/M02; khôngemail/securityfields.

7. Tên thaythế/profilelinkpolicy khiaccountkhôngcôngkhai; khôngtáitạoPII từ audit hoặcmemberrow.

8. newGroupMemberView kết hợpmemberrole vàfilteredidentity, allowedActionsrow khôngclaimsystemstaffrole.

9. Reversefields role/timestamps từGroupMember, display/URL từUserowner, nextCursorlastkey.

10. No mutation/notice; Guestchỉread. Commandtiếp theo recheckquyềntừđầu.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-006 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E1.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E2 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E2.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E3 | system | M1 | ACT-002 — Phúc ngoài N12 Private, kể cả chỉ có preview lời mời hoặc quyền hệ thống. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E3.1 | FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E4 | system | M1 | ACT-009 — Chi có quyền trang N12 Private. Actor khởi tạo ACT-009; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E4.1 | FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E5 | system | M1 | ACT-011 — An có quyền trang N12 Private. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E5.1 | FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E6 | system | M1 | ACT-007 — Hòa ngoài N12 Private, kể cả chỉ có preview lời mời hoặc quyền hệ thống. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E6.1 | FR-M11-03.14, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E7 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng quyền Public; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-03.14, FR-M11-17.03, FR-M10-12.08, FR-M11-03.15, BR-M11-34, FR-M11-17.01, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 503 | OFFnonADMINkhôngmởmemberlist. |
| E2 | 404 | Deleted/HIDDEN khôngmemberlist. |
| E3 | 404 | Privateoutsider khônglist kểcảinvitepreview/staffrole. |
| E4 | 200 | MemberPrivate cópagegrant đượcroleslist. |
| E5 | 200 | OwnerPrivate đọc, mutationlàluồngriêng. |
| E6 | 404 | ADMINoutsiderPrivate khôngblanketaccess. |
| E7 | 200 | ADMINPublicquaOFF, khôngvượtPrivate/HIDDEN. |

### SC-M11-006 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm UC024 và quyền trang nhóm UC023; Public cho Guest. Trả thành viên cùng vai trò trong N11: An Owner, Bình/Dũng Group Mod, Chi/Lan Member. Không tự cấp quyền bổ nhiệm/kick/chuyển Owner từ việc đọc danh sách. Dữ liệu kết quả theo bước: An Owner, Bình Group Mod bổ nhiệm 01/09/2026 09:00+07, Dũng Group Mod bổ nhiệm lại 20/10/2026 09:00+07 (lần trước không tính), Chi Member vào 01/08/2026, Lan Member vào 01/07/2026. Đây là snapshot chuẩn, từng chức năng có thể thay dữ liệu đích ghi ngay tại bước. |
| E1.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E2.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E3.2 | REJECTED | Hệ thống kiểm quyền trang/nhóm/cờ và không trả danh sách vì không được xem trang Private; preview/vụ riêng không là quyền xem danh sách. Dữ liệu kết quả theo bước: N12; danh sách không được tiết lộ |
| E4.2 | SUCCESS | Hệ thống kiểm quyền trang/nhóm/cờ và trả thành viên kèm vai trò của N12, không đổi role. Dữ liệu kết quả theo bước: An Owner, Bình Group Mod bổ nhiệm 01/09/2026 09:00+07, Dũng Group Mod bổ nhiệm lại 20/10/2026 09:00+07 (lần trước không tính), Chi Member vào 01/08/2026, Lan Member vào 01/07/2026. Đây là snapshot chuẩn, từng chức năng có thể thay dữ liệu đích ghi ngay tại bước. |
| E5.2 | SUCCESS | Hệ thống kiểm quyền trang/nhóm/cờ và trả thành viên kèm vai trò của N12, không đổi role. Dữ liệu kết quả theo bước: An Owner, Bình Group Mod bổ nhiệm 01/09/2026 09:00+07, Dũng Group Mod bổ nhiệm lại 20/10/2026 09:00+07 (lần trước không tính), Chi Member vào 01/08/2026, Lan Member vào 01/07/2026. Đây là snapshot chuẩn, từng chức năng có thể thay dữ liệu đích ghi ngay tại bước. |
| E6.2 | REJECTED | Hệ thống kiểm quyền trang/nhóm/cờ và không trả danh sách vì không được xem trang Private; preview/vụ riêng không là quyền xem danh sách. Dữ liệu kết quả theo bước: N12; danh sách không được tiết lộ |
| E7.2 | SUCCESS | Hệ thống kiểm UC024 và quyền trang nhóm UC023; Public cho Hòa. Trả thành viên cùng vai trò trong N11: An Owner, Bình/Dũng Group Mod, Chi/Lan Member. Không tự cấp quyền bổ nhiệm/kick/chuyển Owner từ việc đọc danh sách. Dữ liệu kết quả theo bước: An Owner, Bình Group Mod bổ nhiệm 01/09/2026 09:00+07, Dũng Group Mod bổ nhiệm lại 20/10/2026 09:00+07 (lần trước không tính), Chi Member vào 01/08/2026, Lan Member vào 01/07/2026. Đây là snapshot chuẩn, từng chức năng có thể thay dữ liệu đích ghi ngay tại bước. |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| RULE-M11-002 | Các lớp xem và quyền tương tác | Public mọi người đọc, Guest chưa được tương tác; người ngoài đã đăng nhập bình luận/vote/báo cáo/bookmark như thường qua owner M04/M12/M08/M02, không được tạo bài nhóm nếu chưa thành viên. Private thành viên mới đọc/tương tác; Mod/Admin ngoài nhóm chỉ xem nội dung ở vụ đang giữ M08, ngoại lệ Owner chờ Mod hệ thống theo M03. Quyền thấy tác giả thật không cấp quyền mở Private; Owner/Group Mod/Mod/Admin thấy thật nếu được đọc, người khác thấy Ẩn danh. Nhóm/bài Ẩn/Xóa và nội dung chờ/gỡ còn lớp lọc riêng. Danh sách nhóm Public+Private đã tham gia mới nhất trước, đủ tên/mô tả/chế độ; thành viên theo quyền trang, preview lời mời chỉ tên/mô tả. Public→Private: bản đang hiện chỉ đọc, bình luận/vote/báo cáo từ người ngoài bị chặn; tải lại/link/bookmark/thông báo báo Nội dung không tồn tại, tải feed/tìm sau lọc quyền mới. | FR-M11-03.01, FR-M11-03.02, FR-M11-03.03, FR-M11-03.04, FR-M11-03.05, FR-M11-03.06, FR-M11-03.07, FR-M11-03.08, FR-M11-03.09, FR-M11-03.10, FR-M11-03.11, FR-M11-03.12, FR-M11-03.13, FR-M11-03.14, FR-M11-03.15, FR-M11-03.16, FR-M11-03.17, FR-M11-03.18, FR-M11-02.02, FR-M11-02.03, FR-M11-02.04, FR-M11-02.12, FR-M11-02.13, FR-M11-14.01, BR-M11-11, BR-M11-12, BR-M11-13, BR-M11-14, BR-M11-15, BR-M11-17, BR-M11-30, BR-M11-33, BR-M11-34, BR-M11-35, FR-M02-01.07, FR-M02-01.17, FR-M02-07.03, FR-M06-01.13, FR-M06-02.08, FR-M06-02.09, FR-M06-03.08, FR-M08-01.11, FR-M12-01.11, FR-M03-06.01, FR-M03-07.02 |
| RULE-M11-006 | Nhóm Khóa/Ẩn/Xóa và cờ Group | Khóa chặn với tất cả, kể cả ADMIN/Owner/Group Mod: đăng bài, bình luận, vote, poll, tham gia, mời; duyệt yêu cầu/bài, nhận/mở queue, gỡ, kick, chặn/bỏ chặn, bổ nhiệm/giáng, sửa thông tin/cài đặt, xóa nhóm, Owner rời. Vẫn đọc theo Public/Private, bookmark, báo cáo, Member/Group Mod tự rời và tự kế nhiệm. Rút yêu cầu và chỉ xem danh sách chặn khi Khóa chưa chốt (GAP004). Cờ Tắt chặn mở nhóm/bài/tương tác/thao tác khác của người không ADMIN với đúng thông báo bận; danh sách/lối vào vẫn hiện theo quyền. Giữ dữ liệu, việc tự làm và kiểm duyệt M08; bật lại không bù thao tác bị chặn. ADMIN chỉ miễn cờ, vẫn chịu quyền nhóm, Private, Khóa và hạn tạo, không tự có vai trò nhóm. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, FR-M11-17.01, FR-M11-17.02, FR-M11-17.03, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07, FR-M10-12.08 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | PublicGuest | 200members/roles butno mutationgrant |
| IMP-02 | Privateoutsider/invite/staff | 404 noPII |
| IMP-03 | Privatemember | 200filteredpresentations |
| IMP-04 | OFF/admin/LOCKED | OFFnonADMIN503,ADMINeligible200,lockedread |
| IMP-05 | UserlifecyclePII | Replacementlabels andnolink asUserpolicy,noemail |
| IMP-06 | Manymembers | BatchUserlookup, stablekeyset/nofullgraph |
| IMP-07 | Rolechangedafterload | Commandrecheck, listreload |

## 11. Quyết định, trade-off, dependency và source GAP

Sort/pagination vànullablepresentation làđềxuấtkỹthuật, khôngthaynghiệpvụkế nhiệmtựđộng dựatrênmodAppointedAt/joinedAt. Sourcepermissionđãrõ, khôngđiểmmởriêngcầnchặnthiếtkế. Userpresentationcontract kếthừamoduleUser, không viết lạiM01/M02ởđây. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

Không tự sửa FR/US/SC/ARCH hoặc đóng GAP vì đã đề xuất kỹ thuật. Mọi dependency owner TV2 chỉ là contract caller cần, chưa khẳng định owner đã triển khai.

## 12. QA tài liệu và source snapshot

Trạng thái: đã render và tự review kỹ thuật; user review pending. Chưa gen code, chưa có runtime pass.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M11.md` | 1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307 |
| `docs/specs/scenarios/M11/SC-M11.md` | 9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b |
| `docs/specs/us/US-M11.md` | 3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76 |
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/fr/FR-M02.md` | e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java` | 7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java` | 19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |

<!-- group-qa:completed -->

### Tự review kỹ thuật07/12/2026

- 4 Mermaid/4 SVG render/check đạt; nền trắng, đã preview trên nền tối.
- 2 sequence authored check đạt, diễn giải1..N theo đúng message; operation/owner/constructor/transaction đã đối chiếu.
- 41 link local hợp lệ, không source hash drift.
- 7 E / 8 terminal / 0 AUT; 7 ca IMP dự kiến. Chưa chạy runtime.
