# Xem lịch sử sửa bài — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:view-revisions revision:1 -->

## 1. Hành trình, phạm vi và nguồn

SC-M03-012: người đang đọc mở lịch sử và xem nội dung trước sửa kèm người sửa/thời gian. Không phải rollback-version feature; chỉ author write flow đã có mới tạo PostRevision.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md)
- [US-M03.md](../../../../../../../docs/specs/us/US-M03.md)
- [PostRevision.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PostRevision.java)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

## 2. Phân tích theo SC: boundary, từng control và owner

| Control / SC trigger | in/out/sub | Operation / logical owner / kết quả |
|---|---|---|
| Xem lịch sử | sub | PostApi.revisions(id,cursor):RevisionPage |
| Title/body/editor/time cũ | out | RevisionMapper từ PostRevision và author presentation |
| Tải tiếp / quay lại | sub | Keyset cursor / route nội bộ, không write |

### SC-M03-012 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Minh chọn Xem lịch sử trên P301. | Phiên bản trước V1: nội dung "Cách giải thứ nhất", U-LAN sửa 08/11 09:00; V2: "Cách giải thứ hai", U-LAN sửa 08/11 10:00; nội dung hiện hành "Cách giải thứ ba" | M2 | FR-M03-12.02 |
| M2 | SYSTEM | Hệ thống kiểm người xem còn quyền đọc, hiển thị các nội dung trước sửa kèm người sửa và thời điểm; giữ bài hiện tại, không tạo phiên bản mới. | Phiên bản trước V1: nội dung "Cách giải thứ nhất", U-LAN sửa 08/11 09:00; V2: "Cách giải thứ hai", U-LAN sửa 08/11 10:00; nội dung hiện hành "Cách giải thứ ba" | END:SUCCESS | FR-M03-12.01, FR-M03-12.02, FR-M03-12.03, FR-M03-12.04, BR-M03-27 |

## 3. Thiết kế client: composition, state, API và UML

PostHistoryPage /p/{id}/history có danh sách PostCard của phiên bản trước, người sửa/time và link về bài. State postId:number, items:RevisionView[]=[], cursor:string|null, pending/error, requestGeneration/viewerEpoch. Đổi target/epoch xóa list và bỏ response cũ; scroll tiếp dùng cursor server, không sort theo string thời gian FE. Page chỉ đọc, không nút restore version hoặc editor cho người xem. Body các bản cũ cũng đi safe renderer, không chèn HTML thô.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PostHistoryPage {
        +revisionCards PostCard[]
        +backLink Link
        -postId number
        -items RevisionView[]
        -cursor string
        -pending boolean
        -requestGeneration number
        -viewerEpoch number
        +load(cursor) Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +revisions(postId,cursor) Promise~RevisionPage~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class RevisionView {
        +id number
        +title string
        +content string
        +editor AuthorView
        +editedAt string
      }
      class RevisionPage {
        +items RevisionView[]
        +nextCursor string nullable
      }
    }
    PostHistoryPage --> PostApi
    PostApi --> SharedApi
    PostHistoryPage --> RevisionPage
    RevisionPage --> RevisionView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--default--desktop--dark.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--default--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-03--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--forbidden--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-03--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--loading--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

PostRevisionController → PostRevisionQueryService/Impl. Read grant phải kiểm lại mỗi request, không tin hasRevisions/cached actor của trang bài. PostRevisionRepository chỉ đọc các row thuộc đúng postId. Mapper dựa PostRevision.title/content/editedAt và presentation của tác giả theo grant. Source không có editedBy field; M03 chỉ author được sửa, vì vậy editor derive từ post.author trong baseline; nếu mở quyền editor khác phải bổ sung field, không tự bịa cột.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class PostRevisionController {
        +revisions(id,viewer,cursor) ApiResponse~RevisionPage~
      }
    }
    namespace Service {
      class PostRevisionQueryService {
        <<interface>>
        +revisions(id,viewer,cursor) RevisionPage
      }
      class PostRevisionQueryServiceImpl {
        +revisions(id,viewer,cursor) RevisionPage
      }
      class PostReadService {
        +requireNormalRead(id,viewer) ReadSnapshot
      }
      class RevisionMapper {
        +map(row,authorPresentation) RevisionView
      }
    }
    namespace Repository {
      class PostRevisionRepository {
        +pageByPostId(id,cursor,limit) List~PostRevision~
      }
    }
    namespace Entity {
      class PostRevision {
        +id Long
        +title String
        +content String
        +editedAt Instant
        +post Post
      }
    }
    PostRevisionController --> PostRevisionQueryService
    PostRevisionQueryServiceImpl ..|> PostRevisionQueryService
    PostRevisionQueryServiceImpl --> PostReadService
    PostRevisionQueryServiceImpl --> PostRevisionRepository
    PostRevisionQueryServiceImpl --> RevisionMapper
    PostRevisionRepository --> PostRevision
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type RevisionView={id:number;title:string;content:string;editor:AuthorView;editedAt:string}
type RevisionPage={items:RevisionView[];nextCursor:string|null}
```
GET `/api/v1/posts/{id}/revisions?cursor=`:200 RevisionPage,404 khi không normal-read được,401 invalid supplied proof,400 malformed cursor. No-store perviewer. Emptyitems hợp lệ khi không có row; khác404 mấtquyền.

PostRevisionRepository.pageByPostId: tuple(edited_at,id) keyset DESC đềxuất kỹthuật do FR không chốt order; cùngpostId trongpredicate không query revisionId độc lập rồi quên target. Source PostRevision cótitle/content/editedAt/post, khôngeditor FK hoặc tags/attachment/poll snapshots. Theo invariant chỉauthor edit, editor=currentauthor presentation; nếu yêu cầu lịch sử danh tính theo thời điểm sửa hoặc nhiềueditor sẽ cầnsource/schema decision riêng.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Mỗi trang history kiểm lại normal read grant của Post. hasRevisions hoặc quyền ở lần tải trước không cấp quyền cho lần đọc sau. Guest được đọc nếu Post còn cho Guest xem.
2. Chỉ query PostRevisionRepository sau grant, điều kiện postId bắt buộc. Keyset(editedAtDESC,idDESC), limit20/max50 là lựa chọn kỹ thuật; cursor opaque và kiểm shape, không dùng offset vô hạn.
3. Source PostRevision chỉ có title/content/editedAt/post, không editedBy. Baseline chỉ tác giả được sửa, vì vậy editor presentation derive từ tác giả bài qua User owner, không giả snapshot tên/avatar tại thời điểm sửa.
4. Map safe RevisionView và nextCursor. Không có restore revision, không thay nội dung hiện tại hoặc ghi revision mới khi GET. Nội dung cũ cũng phải sanitize/render an toàn và che identity theo quyền hiện tại.
5. Client clear list khi đổi post/auth epoch, loại response cũ và merge theo revision ID. Mất quyền phải xóa cards, không coi empty list là đã đọc thành công.
6. Keyset bền hơn offset khi có bản sửa mới nhưng không cung cấp nhảy trang tùy ý. Nếu sau này cho nhiều loại editor sửa phải mở schema editorId, không lặng lẽ suy từ post.author nữa.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người xem
    participant P as PostHistoryPage
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    U->>P: Open history from post
    P->>API: revisions(postId,cursor)
    API->>H: apiFetch revision page
    H->>BE: GET /api/v1/posts/id/revisions
    alt Grant remains valid
    BE-->>H:200 RevisionPage
    H-->>API: typed page
    API-->>P: items and nextCursor
    P->>P: render safe revision cards
    else No longer readable
    BE-->>H:404 or authentication error
    H-->>API: typed denial
    API-->>P: clear cards and unavailable state
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Guest cũng đọc được nếu còn quyền xem bài; hasRevisions chỉ giúp hiện link.

2. Capture route generation/epoch, initialcursor=null và list rỗng.

3. GET read-only, optional verified viewer; query không nhận editor/userId filter để lách quyền.

4. Server tự kiểm quyền hiện hành của bài trước khi query các bản cũ.

5. Rows title/content/editedAt/editor đã che identity, nextCursor opaque.

6. Validate numeric envelope và cursor, không đọc legacy ProblemDetail.

7. Apply chỉ đúng generation+epoch, merge keyid chống trùng khi tải tiếp.

8. Không tạo revision mới hoặc thay current body chỉ vì mở lịch sử.

9. Không có old content hoặc editor identifier trong error payload.

10. Không trả list empty như đã đọc được khi bị mất quyền.

11. Không giữ history đã cache của viewer trước; back theo route nội bộ.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant C as PostRevisionController
    participant A as PostRevisionQueryServiceImpl
    participant G as PostReadService
    participant R as PostRevisionRepository
    participant M as RevisionMapper
    C->>A: revisions(postId,viewer,cursor)
    A->>G: requireNormalRead(postId,viewer)
    G-->>A: ReadSnapshot or404
    A->>R: pageByPostId(postId,cursor,limitPlusOne)
    R-->>A: managed revision rows
    loop Returned visible row
    A->>M: map(row,authorPresentation)
    M-->>A: RevisionView
    end
    A->>A: construct RevisionPage(items,nextCursor)
    A-->>C: RevisionPage
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Controller bind postId/cursor, không accept bypassContext hoặc staff=true.

2. Reuse normal read-policy, author lifecycle/private/hidden/permanent rules theo read-post; query trong owner service.

3. Read snapshot gồm author presentation được phép, không rawUser; denied short-circuit trước revisions.

4. Own query post_id=:id AND tuple(editedAt,id)<cursor, ORDERBY DESC; mặc định20/max50 là tuning đềxuất.

5. Hydration implicit, không constructor PostRevision khi SELECT; chỉ content/title snapshots nguồn.

6. id/title/content/editedAt từ row, editor từ author invariant/presentation, không fake editedBy column.

7. Không lịch sử tags/poll/attachments khi schema không snapshot các field đó; không lộ anonymous identity.

8. Cắt limit+1 row và encode tuplecursor đúng query; không sửa body hiện tại.

9. Read-only200, no INSERT/update/events; nếu quyền đổi giữa các page request sau phải recheck lại.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M03-012 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Người xem không còn quyền xem bài theo trạng thái/nhóm | E1.1 | FR-M03-12.04 |
| E2 | system | M1 | ACT-001 — Guest có quyền đọc bài công khai; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | E2.1 | FR-M03-12.03, FR-M03-12.02, FR-M03-12.04, BR-M03-27 |
| E3 | system | M1 | ACT-001 — Guest không có quyền đọc bài do Private/trạng thái; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E3.1 | FR-M03-07.01, FR-M03-07.02, FR-M03-12.04, FR-M03-07.05 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 404 | Không query/serialize revisions, xóa UI cached rows. |
| E2 | 200 | Guest có normalreadgrant thấy revision list readonly, không cầnconsent write. |
| E3 | 404 | Guest Private/khôngvisible no rows; không bypass bằnghistoryURL. |

### SC-M03-012 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm người xem còn quyền đọc, hiển thị các nội dung trước sửa kèm người sửa và thời điểm; giữ bài hiện tại, không tạo phiên bản mới. Dữ liệu kết quả theo bước: Phiên bản trước V1: nội dung "Cách giải thứ nhất", U-LAN sửa 08/11 09:00; V2: "Cách giải thứ hai", U-LAN sửa 08/11 10:00; nội dung hiện hành "Cách giải thứ ba" |
| E1.1 | REJECTED | Hệ thống không hiển thị lịch sử. Dữ liệu kết quả theo bước: P301 không còn công khai cho Minh hoặc Minh không thuộc Private |
| E2.2 | SUCCESS | Hệ thống kiểm quyền rồi trả các nội dung phiên bản trước, người sửa và thời điểm, không cho Guest sửa lịch sử. Dữ liệu kết quả theo bước: P301 của U-LAN, ngoài nhóm; tiêu đề="Giải phương trình bậc hai"; nội dung chữ="x^2 + 2x + 1 = 0" (7 từ); Lớp bài=10, Lớp hồ sơ=12; Topic Toán trong danh mục; Tag #daiso; không có Accepted Answer/ảnh bìa; Phiên bản trước V1: nội dung "Cách giải thứ nhất", U-LAN sửa 08/11 09:00; V2: "Cách giải thứ hai", U-LAN sửa 08/11 10:00; nội dung hiện hành "Cách giải thứ ba" |
| E3.2 | REJECTED | Hệ thống không cung cấp nội dung bài/lịch sử; không để quyền đọc công khai vượt quyền nhóm/trạng thái. Dữ liệu kết quả theo bước: Không có dữ liệu riêng tư trả cho Guest |

Kiểm kê luồng này: **3nhánh E, 4terminal rows**, 0AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Guest read grant | Public200, private404, no implied authrequired |
| IMP-02 | Permanent/hidden target | History404 normalroute, no oldcontentleak |
| IMP-03 | Revision mapper | DifferentV1/V2 giữcontent đúngrow, notcurrent body |
| IMP-04 | Anonymous editor | No rawauthorid/name khi presentationmask |
| IMP-05 | Cursor tie/page permissionchange | Stabletupleorder, recheckgrant everyrequest |
| IMP-06 | Read effects | No revision INSERT or postupdate, emptylist khácdenied |

## 11. Quyết định, source gap, dependency và trade-off

Không source GAP riêng SC-M03-012. Editor derive từ author là implementation invariant hiện hành vì FR-M03 chỉcho tác giả sửa. Schema khônglưu lịch sửavatar/username/editor khác; không hứa historicalidentitysnapshot. Keyset DESC làlựa chọn kỹthuật cótrade-off khôngnhảy page số nhưngổnđịnh hơnoffset khi nhiềurevision mới.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/scenarios/M03/SC-M03.md` | cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687 |
| `source/backend/src/main/java/vn/ishare/post/entity/PostRevision.java` | 1e5894d9a68fb75af9b27eccb4150187653db722839e7ad1876be79941fb71aa |

### Kết quả tự review07/12/2026

- Render/--check: 4Mermaid/4SVG khớp source.
- Authored walkthrough --check --require-authored: 2sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 29tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 3E/4terminal và0AUT; 6ca IMP dự kiến. Không có runtime pass được báo.
