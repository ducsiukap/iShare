# Xem danh sách nhóm — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC-M11-004: Guest hoặc viewer có phiên mở directory→Public và Private đã tham gia, mới nhất trước. CờGroupOFF vẫn là lối vào, không cấp quyền mở/command.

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
| M1 Directory /groups | sub | GroupQueryService.directory(viewer,cursor,limit) |
| M2 cards name/description/privacy | out | GroupCardView[] |
| Loadmore cursor | in/sub | Directory keyset proposed; quyền kiểm mỗi page |

### SC-M11-004 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-001 | Guest mở trang danh sách nhóm. | Guest không là thành viên; tập N1–N5; có thể đến từ Khám phá Group | M2 | FR-M11-03.01, FR-M11-03.16 |
| M2 | SYSTEM | Hệ thống áp ngữ cảnh liệt kê lối vào UC024 và lọc UC023: chỉ Public N2,N1, không N3 Private, không N4 ẩn/N5 xóa. Trả tên/mô tả/chế độ, sắp tạo mới nhất trước; không mở nhóm hoặc tìm theo tên chỉ vì liệt kê. | N2(05/11,Public), N1(01/11,Public); N3/N4/N5 không hiện; mỗi mục có tên/mô tả/chế độ | END:SUCCESS | FR-M11-03.01, FR-M11-03.02, FR-M11-03.16, FR-M11-03.17, FR-M11-16.01, FR-M11-15.01, FR-M11-17.02, FR-M11-17.07, BR-M11-11, BR-M11-27, BR-M11-23, BR-M11-35 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/groups`**. SCR-M11-01 hiển thị GroupCard tên/mô tả/chế độ, số thành viên theo UI Kit nếu có và action trạng thái viewer; mới nhất trước. Empty/loading/error theo artboard, không tự tạo nhóm khi empty. Đây là directory, không ô tìm tên để thay chức năng discovery. CờOFF vẫn render danh sách/lối vào; click mở/tạo/tham gia là request riêng bị chặn theo cờ hiện tại. Cursor/loadmore là lựa chọn kỹ thuật20mục, không FR hạn sốnhóm. Link tạo nhóm điều hướng /groups/new, không CREATE trong GET.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupsPage {
        +groupCards GroupCardList
        +createGroupLink Link
        +loadMoreButton Button
        +emptyState EmptyState
        -items GroupCardViewList
        -nextCursor string nullable
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view GroupDirectoryPage nullable
        +load() Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +listGroups(params) Promise~GroupDirectoryPage~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class GroupDirectoryPage {
        +items GroupCardViewList
        +nextCursor string nullable
      }
    }
    GroupsPage --> GroupApi
    GroupApi --> SharedApi
    GroupsPage --> GroupDirectoryPage
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-01--default--desktop--dark.dc.html): 8 button, 1 input/select/textarea.
- [SCR-M11-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-01--default--desktop.dc.html): 8 button, 1 input/select/textarea.
- [SCR-M11-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-01--empty--desktop.dc.html): 6 button, 1 input/select/textarea.
- [SCR-M11-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-01--error--desktop.dc.html): 6 button, 1 input/select/textarea.
- [SCR-M11-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-01--guest--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-01--loading--desktop.dc.html): 5 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

GroupQueryServiceImpl là read-only owner query, optional verified viewer. Không gọi requireGroupEnabled cho DIRECTORY context: FR17.07 cụ thể giữ lối vào khiOFF. Private chỉ khi membership hiện hành, systemMod/Admin không blanket browse. Mapper chỉ directory fields, không inviteLink/joinQuestion/pending posts hoặc dữ liệu quản trị.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupController {
        +list(viewer,cursor,limit) ApiResponse~GroupDirectoryPage~
      }
    }
    namespace Service {
      class GroupQueryService {
        <<interface>>
        +directory(viewer,cursor,limit) GroupDirectoryPage
      }
      class GroupQueryServiceImpl {
        +directory(viewer,cursor,limit) GroupDirectoryPage
      }
    }
    namespace QuerySupport {
      class UserReadService {
        +optionalCurrentViewer(proof) ViewerContext
      }
      class GroupDirectoryMapper {
        +page(rows,summaries,cursor) GroupDirectoryPage
      }
    }
    namespace Repository {
      class GroupRepository {
        +visibleDirectory(viewerId,cursor,limitPlusOne) GroupCardRowList
      }
      class GroupMemberRepository {
        +countsAndViewerRoles(groupIds,viewerId) GroupMembershipSummaryMap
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
    GroupController --> GroupQueryService
    GroupQueryServiceImpl ..|> GroupQueryService
    GroupQueryServiceImpl --> GroupRepository
    GroupQueryServiceImpl --> GroupMemberRepository
    GroupQueryServiceImpl --> UserReadService
    GroupQueryServiceImpl --> GroupDirectoryMapper
    GroupRepository --> Group
    GroupMemberRepository --> GroupMember
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type GroupCardView={id:number;name:string;description:string|null;privacy:'PUBLIC'|'PRIVATE';createdAt:string;memberCount:number;viewerRole:'OWNER'|'GROUP_MOD'|'MEMBER'|null}
type GroupDirectoryPage={items:GroupCardView[];nextCursor:string|null}
```
GET `/api/v1/groups?cursor=...&limit=20`:200page/empty;400cursor/limit;401proof supplied invalid. Không503 chỉvìGroupOFF ởdirectory.20/default50max làtechnicalpagination, không giớihạnmember/groups. Response no-store hoặcprivatecachekeytheoauth; không sharedpubliccache chứaPrivate.

Query Group+GroupMember cùngowner đượcjoin/EXISTS: `g.is_deleted=false AND g.mod_state<>'HIDDEN' AND (g.privacy='PUBLIC' OR EXISTS(group_members where group_id=g.id and user_id=:viewer))`, created_atDESC,idDESC, keyset`(created_at,id)<(:time,:id)`. SourcePrivate staffoutsideẩn nhưGuest. LOCKED khônghidden. Batchgroupmembercount theo returnedgroupIds; index `(privacy,created_at,id)`,membershipunique `(group_id,user_id)` và lookup `(user_id,group_id)` đề xuất.

Reverse fields Group scalars; memberCount COUNTGroupMember, viewerRole currentmember. KhôngMemberPII/câu hỏi/link mời vàoDTOdirectory. Không truy Post/User repositories, không include posts đểtốiưulối vào. Search tên thuộcdiscovery, đây khôngendpointsearchdù UI cómainsearchheader.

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

1. Directory là read endpoint riêng, không gọi Group detail của từng row làm điều kiện hiển thị. Query/cursor được validate; Guest vẫn có thể xem danh sách theo contract.
2. Loại nhóm xóa/ẩn. Nhóm Private chỉ có metadata được nguồn cho phép; không tải bài, thành viên hoặc dữ liệu quản trị để làm card. Count/role của viewer dùng membership hiện hành.
3. GroupOFF vẫn giữ danh sách và lối vào theo điều khoản cụ thể; nonADMIN mở/thao tác bị gate ở request sau. Không biến OFF thành404 toàn bộ directory.
4. Khóa đọc không cần dùng write lock. Dùng projection/cursor, tránh hydrate toàn graph JPA hoặc query từng row; recheck authorization tại detail/command vì card có thể cũ.
5. Filter một lần ở owner query dễ tránh rò dữ liệu, còn lọc sau pagination có thể tạo trang rỗng/total sai. Metadata công khai rẻ để hiển thị nhưng không phải grant mở Private. GAP005 chỉ là wording nguồn, giữ ghi nhận, không tự tuyên bố đã sửa nguồn.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupsPage
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /groups
    P->>P: capture route and auth epoch
    P->>A: listGroups(params)
    A->>H: apiFetch read endpoint
    H->>S: GET /api/v1/groups?cursor=...&limit=20
    S-->>H:200 GroupDirectoryPage or typed rejection
    H-->>A: numeric envelope
    A-->>P: GroupDirectoryPage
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
    participant MAP as GroupDirectoryMapper
    C->>S: directory(viewer,cursor,limit)
    S->>U: optionalCurrentViewer(proof)
    U-->>S: ViewerContext
    S->>R: visibleDirectory(viewerId,cursor,limitPlusOne)
    R-->>S: ordered GroupCardRows
    S->>M: countsAndViewerRoles(groupIds,viewerId)
    M-->>S: membership summaries
    S->>MAP: page(rows,summaries,cursor)
    MAP-->>S: new GroupDirectoryPage
    S-->>C:200 directory page
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Parse opaque keyset/limit, missingproof=Guest; malformedcursor400 khôngnới filter.

2. Nếu có proof phải xác minh current session; không dùng staleuserId để lọc membership, không downgradeinvalidproof thànhOwner.

3. Guest id=null; ADMIN vẫn không thấy Private chưa thamgia.

4. isDeleted=false AND modState!=HIDDEN AND (privacyPUBLIC OR EXISTS membershipviewer); LOCKED vẫn có, không gateGroupOFF.

5. ORDER BY createdAtDESC,idDESC, fetchlimit+1; private chưa thamgia không xuất hiện kểcảtổngcount.

6. Batch scalar ownGroupMember query, khôngloop hydrate members/User profile; chỉ saufilter đãcórows.

7. Count cùngsnapshotread, role chínhviewer nếu có, khôngPII memberlist.

8. Constructor từngGroupCardView id/name/description/privacy/createdAt/memberCount/viewerRole, nextcursorlastkey.

9. Emptyitems[] là200, không failure/notfound. Không trả fullGroupentity hoặc raw inviteLink.

10. Read-only no writes/no notifications. UI khôngsuy đượcquyềnmởPrivate/cờ từviệc card đãtrả.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-004 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Không có nhóm nào còn đủ điều kiện hiển thị | E1.1 | FR-M11-03.01, FR-M11-03.02, FR-M11-03.16, FR-M11-03.17, BR-M11-11, BR-M11-35, FR-M11-16.01, FR-M11-15.01 |
| E2 | system | M2 | Cờ Group Tắt, Guest vẫn xem danh sách như lối vào | E2.1 | FR-M11-03.01, FR-M11-03.02, FR-M11-03.16, FR-M11-03.17, FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, BR-M11-35 |
| E3 | system | M1 | ACT-002 — Chi đăng nhập, là thành viên N3 Private, kể cả danh sách còn khi cờ Tắt. Actor khởi tạo ACT-002; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E3.1 | FR-M11-03.03, FR-M11-03.16, FR-M11-03.01, FR-M11-03.02, FR-M11-03.17, FR-M11-17.07, BR-M11-11, BR-M11-35 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 [] | Empty hợp lệ, khôngnớiPrivate/createGroup. |
| E2 | 200 | CờOFF vẫn Publicdirectory, openGroup sauđó503nonADMIN. |
| E3 | 200 | N2,N3Privateđãthamgia,N1 đúngcreatedAtDESC, kểcảOFF; khôngcấp quyềnopenOFF. |

### SC-M11-004 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống áp ngữ cảnh liệt kê lối vào UC024 và lọc UC023: chỉ Public N2,N1, không N3 Private, không N4 ẩn/N5 xóa. Trả tên/mô tả/chế độ, sắp tạo mới nhất trước; không mở nhóm hoặc tìm theo tên chỉ vì liệt kê. Dữ liệu kết quả theo bước: N2(05/11,Public), N1(01/11,Public); N3/N4/N5 không hiện; mỗi mục có tên/mô tả/chế độ |
| E1.1 | SUCCESS | Hệ thống lọc cùng quyền Public/Private/ẩn/xóa và trả danh sách rỗng; không tự tạo nhóm hoặc nới quyền Private. Dữ liệu kết quả theo bước: Nhóm ứng viên đều Private người xem không tham gia hoặc Bị ẩn/Đã xóa; results=[] |
| E2.1 | SUCCESS | Hệ thống giữ lối vào/danh sách và lọc đúng quyền, trả N2,N1 mới nhất trước với tên/mô tả/chế độ. Không mở nhóm ở lần liệt kê này; Guest mở nhóm/bài hoặc tương tác sau đó bị chặn thông báo bận tại SC005, dữ liệu/việc tự làm giữ. Dữ liệu kết quả theo bước: N2,N1 Public; không N3 Private/N4ẩn/N5xóa; Group=false |
| E3.2 | SUCCESS | Hệ thống lọc theo thành viên/ẩn/xóa, vẫn giữ danh sách như lối vào khi cờ Tắt, trả N2(05/11),N3(03/11),N1(01/11), đủ tên/mô tả/chế độ. Không cấp quyền mở khi cờ Tắt. Dữ liệu kết quả theo bước: N2 Public,N3 Private,N1 Public; mới nhất trước; chỉ đọc |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| RULE-M11-002 | Các lớp xem và quyền tương tác | Public mọi người đọc, Guest chưa được tương tác; người ngoài đã đăng nhập bình luận/vote/báo cáo/bookmark như thường qua owner M04/M12/M08/M02, không được tạo bài nhóm nếu chưa thành viên. Private thành viên mới đọc/tương tác; Mod/Admin ngoài nhóm chỉ xem nội dung ở vụ đang giữ M08, ngoại lệ Owner chờ Mod hệ thống theo M03. Quyền thấy tác giả thật không cấp quyền mở Private; Owner/Group Mod/Mod/Admin thấy thật nếu được đọc, người khác thấy Ẩn danh. Nhóm/bài Ẩn/Xóa và nội dung chờ/gỡ còn lớp lọc riêng. Danh sách nhóm Public+Private đã tham gia mới nhất trước, đủ tên/mô tả/chế độ; thành viên theo quyền trang, preview lời mời chỉ tên/mô tả. Public→Private: bản đang hiện chỉ đọc, bình luận/vote/báo cáo từ người ngoài bị chặn; tải lại/link/bookmark/thông báo báo Nội dung không tồn tại, tải feed/tìm sau lọc quyền mới. | FR-M11-03.01, FR-M11-03.02, FR-M11-03.03, FR-M11-03.04, FR-M11-03.05, FR-M11-03.06, FR-M11-03.07, FR-M11-03.08, FR-M11-03.09, FR-M11-03.10, FR-M11-03.11, FR-M11-03.12, FR-M11-03.13, FR-M11-03.14, FR-M11-03.15, FR-M11-03.16, FR-M11-03.17, FR-M11-03.18, FR-M11-02.02, FR-M11-02.03, FR-M11-02.04, FR-M11-02.12, FR-M11-02.13, FR-M11-14.01, BR-M11-11, BR-M11-12, BR-M11-13, BR-M11-14, BR-M11-15, BR-M11-17, BR-M11-30, BR-M11-33, BR-M11-34, BR-M11-35, FR-M02-01.07, FR-M02-01.17, FR-M02-07.03, FR-M06-01.13, FR-M06-02.08, FR-M06-02.09, FR-M06-03.08, FR-M08-01.11, FR-M12-01.11, FR-M03-06.01, FR-M03-07.02 |
| RULE-M11-006 | Nhóm Khóa/Ẩn/Xóa và cờ Group | Khóa chặn với tất cả, kể cả ADMIN/Owner/Group Mod: đăng bài, bình luận, vote, poll, tham gia, mời; duyệt yêu cầu/bài, nhận/mở queue, gỡ, kick, chặn/bỏ chặn, bổ nhiệm/giáng, sửa thông tin/cài đặt, xóa nhóm, Owner rời. Vẫn đọc theo Public/Private, bookmark, báo cáo, Member/Group Mod tự rời và tự kế nhiệm. Rút yêu cầu và chỉ xem danh sách chặn khi Khóa chưa chốt (GAP004). Cờ Tắt chặn mở nhóm/bài/tương tác/thao tác khác của người không ADMIN với đúng thông báo bận; danh sách/lối vào vẫn hiện theo quyền. Giữ dữ liệu, việc tự làm và kiểm duyệt M08; bật lại không bù thao tác bị chặn. ADMIN chỉ miễn cờ, vẫn chịu quyền nhóm, Private, Khóa và hạn tạo, không tự có vai trò nhóm. | FR-M11-16.01, FR-M11-16.02, FR-M11-16.03, FR-M11-16.04, FR-M11-16.05, FR-M11-16.06, FR-M11-16.07, FR-M11-16.08, FR-M11-16.09, FR-M11-16.10, FR-M11-17.01, FR-M11-17.02, FR-M11-17.03, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29, FR-M10-12.03, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07, FR-M10-12.08 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Guest andPrivatemember | GuestPubliconly, memberaddsownPrivate |
| IMP-02 | Systemstaffnonmember | NoPrivatebrowse privilege |
| IMP-03 | OFFflagdirectory/open | Directory200, openseparate503nonADMIN |
| IMP-04 | DeletedHIDDENLOCKED | Deleted/hiddenexcluded, lockedreadable |
| IMP-05 | TiedcreatedAt/keyset | Stableidtie-break,no duplicatepage |
| IMP-06 | Privacyor membershipchanges | Nextloadcurrentfilter, no sharedPrivatecache |
| IMP-07 | Emptyandcounts | 200[], onlyownsummary,noPII |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-005 vẫnopen trongnguồnvềcáchdiễnđạt “mọithao tác” so với17.07. Khôngblocking phầnđãrõ: dùng FR17.07/SC004E2/E3 choDIRECTORY, khôngsuy lối vào=quyền mởPrivate. Pagination/tie-breaker làtechnicalchoice, khôngthêmBFsearch. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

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
- 39 link local hợp lệ, không source hash drift.
- 3 E / 4 terminal / 0 AUT; 7 ca IMP dự kiến. Chưa chạy runtime.
