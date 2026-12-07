# Đọc chính sách công khai — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026 — revision2. owner `user` / Thành viên 1; một `design.md` cuối cùng, không phải c hương báo cáo. Chữ ký, API, field/migration mới ghi rõ là đề xuất, không khẳng định source đã triển khai.

<!-- user-flow:read-public-policy revision:2 -->

## 1. Phạm vi, nguồn và trạng thái

Mọi người kể cả Guest xem /policy, hoặc mở từ điểm đồng ý đăng ký rồi trở lại đúng điểm đó. Chỉ đọc nội dung phiên bản hiện hành do deployment phát hành; lần đọc không tạo PolicyConsent, không tick checkbox hộ người dùng. Không tạo màn Admin sửa/phát hành hoặc API tải bản sao dữ liệu trong MS1.

Nguồn nghiệp vụ: FR-M01 v1.10 và FR-M02 v1.6 đã chốt; US-M01/US-M02 và SC-M01/SC-M02 giữ nguyên trạng thái chờ duyệt/đang soạn trong checkout. ARCH v0.11 và ADR-001/002/003 chi phối kỹ thuật. Phạm vi của tài liệu này không phê duyệt các nguồn hoặc tự đóng GAP. Module mới theo PLAN-002; mọi thành phần ngoài user qua service owner. Các đường chỉ đọc/continuation không tự trở thành work flow ghi.

- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [US-M01.md](../../../../../../../docs/specs/us/US-M01.md)
- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [DB-M01.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-M01.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [user.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/User.java)
- [Profile.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/Profile.java)
- [LoginSession.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/LoginSession.java)
- [MagicLink.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/MagicLink.java)
- [ReactivationCode.java](../../../../../../../source/backend/src/main/java/vn/ishare/user/entity/ReactivationCode.java)
- [auth.ts](../../../../../../../source/frontend/src/shared/auth.ts)
- [api.ts](../../../../../../../source/frontend/src/shared/api.ts)
- [design.md](../login-and-access/design.md)
- [design.md](../logout/design.md)
- [SCR-M01-09--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-09--default--desktop--dark.dc.html)
- [SCR-M01-09--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-09--default--desktop.dc.html)
- [SCR-M01-09--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-09--long--desktop.dc.html)

## 2. Phân tích control → operation → owner

| Control/boundary | in/out/sub | Operation typed / owner / result |
|---|---|---|
| TOC/section/version/releasedAt | out/sub | PolicyService.current():PolicyView, PolicyVersion là owner nội dung |
| return về điểm đăng ký | sub | Navigation context nội bộ; không user write/consent |
| Mở Guest/footer | sub | GET public, không cần session/role |


## 3. Thiết kế client và UI trace

SCR-M01-09 /policy default/long và dark, TableOfContents + nội dung privacy Policy/ToS. Các phần nội dung phải đáp ứng BR-M01-42/43, bốn nhóm dữ liệu và các mục nguồn đã chỉ ra, không nêu tên provider. return navigation dùng đúng context đã có, không thêm ô đồng ý vào trang chỉ đọc.

| owner/state typed | Nguồn/init | Event/update/reset và consumer |
|---|---|---|
| PolicyPage:view:PolicyView\|null,sectionAnchor:string\|null | GET response/location hash | TOC chỉ scroll section tồn tại; hash không là bằng chứng đã đồng ý |
| returnContext:{route,entry}\|null | caller route allowlist ed | giữ form caller trong memory/tab; sanitize tránh open redirect |
| PENDING/error:typed | loading/null | GET có thể retry an toàn; không cache content/version không đồng bộ |


```mermaid
classDiagram
    direction TB
    namespace View {
      class PolicyPage {
        +tableOfContents TableOfContents
        +sections PolicySection[]
        +version Text
        +returnLink Link
        -pending boolean
        -requestEpoch number
        -fieldErrors FieldError[]
        -view PolicyView
        -input PolicyReadRequest
        +load() Promise~void~
      }
    }
    namespace API {
      class UserApi {
        +currentPolicy() Promise~PolicyView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace State {
      class PolicyView {
        +id number
        +version string
        +content string
        +releasedAt string
      }
      class AccessRouter {
        +resolve(access,next) void
      }
    }
    PolicyPage --> UserApi
    UserApi --> SharedApi
    PolicyPage --> PolicyView
    PolicyPage --> AccessRouter
    class SafePolicyRenderer {
      +renderSafe(content) SafePolicyDocument
    }
    class TableOfContents {
      +setHeadings(anchors) void
      +scrollToAnchor(id) void
    }
    PolicyPage --> SafePolicyRenderer
    PolicyPage --> TableOfContents
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)


## 4. Thiết kế server, dữ liệu và query

PolicyController.current → PolicyServiceImpl.current read-only → PolicyVersionRepository.findCurrent(now): ORDER BY released_at DESC,id DESC LIMIT1 WHERE released_at<=now. source PolicyVersion có id/version/content/releasedAt, không isCurrent; không query cột đã loại. mapper construct PolicyView từ đúng một row, không lazy consents collection. Tiebreak id là lựa chọn kỹ thuật; deployment không phát hai bản khác cùng version.

Nội dung chỉ đổi qua triển khai theo FR15.09, seed/migration version ed; không update bản cũ tại chỗ khi ến consent của version cũ trở thành đồng ý nội dung khác. Không endpoint Admin mutation. content string là dữ liệu tin cậy từ deployment nhưng vẫn render Markdown/text có sanitizer/allowlist, không arbitrary innerHTML/scripts: token dài hạn ở localStorage tăng tác động XSS. Tài liệu chưa tự viết câu chữ pháp lý hoặc email liên hệ đang TBD; DR-POLICY-content giữ nguyên nguồn.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class PolicyController {
        +current() ApiResponse~PolicyView~
      }
    }
    namespace Service {
      class PolicyService {
        <<interface>>
        +current() PolicyView
      }
      class PolicyServiceImpl {
        +current() PolicyView
      }
      class PolicyViewMapper {
        +map(policy) PolicyView
      }
    }
    namespace Repository {
      class PolicyVersionRepository {
        +findCurrent(now) Optional~PolicyVersion~
      }
    }
    namespace Entity {
      class PolicyVersion {
        +id Long
        +version String
        +content String
        +releasedAt Instant
      }
    }
    PolicyController --> PolicyService
    PolicyServiceImpl ..|> PolicyService
    PolicyServiceImpl --> PolicyVersionRepository
    PolicyServiceImpl --> PolicyViewMapper
    PolicyVersionRepository --> PolicyVersion
```

[![Class diagram server](diagrams/server-classes.svg)](diagrams/server-classes.svg)


### Hợp đồng chi tiết revision2 — dùng để gen code

| owner / signature | Query, mapping, return |
|---|---|
| PolicyController.current():ApiResponse<PolicyView> | GET /api/v1/policy/current public, no-store;503 nếu không có current |
| PolicyService/PolicyServiceImpl.current():PolicyView | Read-only transaction/query; Clock UTC → repository → mapper, không user/Consent write |
| PolicyVersionRepository.findCurrent(now:Instant):optional<PolicyVersion> | releasedAt<=now, releasedAt DESC/id DESC; chỉ version đã phát hành |
| PolicyViewMapper.map(policy):PolicyView | new PolicyView(id,version,content,releasedAt), bốn field từ cùng row |
| SafePolicyRenderer.renderSafe(content:String):SafePolicyDocument | Sanitized/escaped document + heading anchors, không script/unsafe URL/event attributes |
| TableOfContents.setHeadings / scrollToAnchor | props và event đọc thu ần, không HTTP mutation; returnContext allowlist nội bộ |

PolicyPage giữ view|null, loading/error, requestGeneration, returnContext, headings; khi đổi route/unmount hủy hoặc bỏ response cũ. currentPolicy không yêu cầu phiên nên lỗi auth cũ không được chặn đọc. public read chỉ đọc policy; không tạo hasConsented giả hoặc auto POST từ scroll, mở trang, đóng trang hay bấm quay lại. Không xuất consents collection qua DTO.

Version/source deployment immutable: new PolicyVersion(version,content,releasedAt) chỉ thuộc seed/deploy khi nội dung đã được duyệt, không trong request GET. Không update content của row mà người dùng đã consent. Nếu content/email liên hệ còn TBD thì giữ DR-POLICY-content; đây không phải lời tư vấn pháp lý hoặc nội dung pháp lý đã phê duyệt. Không bổ sung Admin editor vì FR15.09 chỉ cho deploy.

no-store giảm lợi í ch cache nhưng tránh FE dùng bản cũ như current; ETag/id-version là phương án khác cần revalidation và gate vẫn kiểm DB ở accept. Cùng bốn field đọc từ một row tránh torn view, không cần giữ table lock trong lúc người dùng đọc; chỉ accept flow mới cần publication synchronization.

## 5. HTTP, DTO và guard

```typescript
type PolicyView = {id:number;version:string;content:string;releasedAt:string}
```

GET /api/v1/policy/current public:200 ApiResponse<PolicyView>, 503 no current/config/read failure. Không response có hasConsented nếu Guest, không userId parameter; no-store hoặc revalidate ETag theo id/version đề xuất. Chọn no-store trong bộ này để tránh stale gate đơn giản. `releasedAt` UTC ISO, UI format locale. Không dùng HTTP200 với content placeholder khi nguồn chưa hoàn thiện.

### Hợp đồng nền dùng nhất quán

envelope `ApiResponse<T> = {code:number,message:string,data:T}` khớp HTTP status, luôn có data kể cả null; lỗi không dùng ProblemDetail/businessCode chuỗi hay so message. HTTP 400 lỗi field; 401 thiếu/không còn Proof/phiên; 403 đúng phiên nhưng không đủ quyền hoặc trạng thái; 404 tài nguyên không tồn tại/không được tiết lộ; 409 conflict/stale; 410 token hết hạn; 429 cooldown; 503 maintenance/dịch vụ. Bảng từng luồng định nghĩa chính xác hơn. OAuth redirect/SSE không bọc JSON. Các path/do main DTO mới là đề xuất cho gen code, không là hợp đồng đã triển khai.

Nguồn FE auth/api còn cookie/memory/ProblemDetail cũ. Đích ADR: cả hai token localStorage, refresh body và rotation, JWT 1h/refresh 30d; cùng record và `AuthRecord.epoch` đã cụ thể hóa trong logout design. Không giữ hai cơ chế song song. SharedApi dùng BE origin, không auto-refresh login/reset/reactivate/logout và không retry mutation sau mất mạng không biết đã commit. Giữ generation/epoch bỏ response cũ; route theo AccessView từ DB, không tự nâng ACTIVE/APP. BANNED chỉ đi lane hạn chế; maintenance non-ADMIN theo FR hiện hành không tự by pass.

request có quyền ghi phải tái kiểm principal/sid/trạng thái/role/consent dưới owner transaction, không chỉ tin FE/JWT claim cũ. public read/one-time token commands dùng guard riêng được mô tả, không đòi user đang ACTIVE trước một lệnh chính là reactivate/reset BANNED. Lock thống nhất user → own ed token/session/Profile; nhiều user thì id tăng dần. Spring transactional method qua bean proxy khác hoặc TransactionTemplate, không self-invocation. ORM hydrate implicit; constructor chỉ khi thực sự new entity, không giả caller gọi constructor lúc select. Ghi bắt buộc đa module qua work flow chung transaction và service owner; không repository/SQL xuyên owner, không broker/event/@Async/outbox tự thêm. SSE sau commit, DB là nguồn thật; không rollback giả sau email/socket đã chạy.

Nguồn UI hiện hành: screen-inventory/routes/UI-KIT/DESIGN và artboard local đã liệt kê ở nguồn. component mới chỉ gh ép từ UI-KIT. Không thêm xác nhận, field, giới hạn thử hoặc lối vào nghiệp vụ không có nguồn. Loading/network retry/PENDING là state kỹ thuật được đánh dấu; chưa phải FR mới. Các test IMP trong tài liệu là tiêu ch í nghiệm thu tương lai, chưa chạy code/backend/DB trong lượt này.


## 6. Thứ tự thực thi và transaction

1. public route không gọi yêu cầu consent hay refresh trước khi đọc; chỉ config/read guard chung thực sự áp dụng.
2. owner repository chọn current row đã released theo Clock now, map bốn trường; nếu không có trả503 và không gọi giả constructor PolicyVersion chứa sample text.
3. FE sanitize/render nội dung/TOC, version lấy cùng data. Không gửi POST consent do scroll/đóng trang.
4. E1 mở từ registration: giữ form/checkbox state tại caller, return nội bộ đúng entry; registration vẫn phải kiểm version tại command tạo account, không lấy id cũ của lần policy read làm đồng ý tự động.
5. Nội dung source bắt buộc có các mục BR42/43, bốn nhóm dữ liệu, AI xử lý cả bản soạn khi Gợi ý topic, nhà cung cấp dịch vụ ngoài nhưng không tên cụ thể, giữ comment/message/log sau xóa, quyền sửa/xóa/bản sao và rút đồng ý. Câu chữ/email liên hệ chưa chốt không được tự điền thành dữ liệu đã duyệt.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    participant U as Người đọc
    participant P as PolicyPage
    participant API as UserApi
    participant H as SharedApi
    participant BE as Server
    participant R as SafePolicyRenderer
    participant TOC as TableOfContents
    U->>P: Open /policy from footer or registration
    P->>API: currentPolicy()
    API->>H: public read with no-refresh policy
    H->>BE: GET /api/v1/policy/current
    alt Current policy available
    BE-->>H:200 PolicyView
    H-->>API: verified PolicyView
    API-->>P: PolicyView
    P->>R: renderSafe(content)
    R-->>P: safe document and heading anchors
    P->>TOC: setHeadings(anchors)
    U->>TOC: Choose section
    TOC->>TOC: scrollToAnchor(id)
    else Current unavailable
    BE-->>H:503 envelope
    H-->>API: typed service error
    API-->>P: unavailable state
    end
    U->>P: Return to caller
```

[![Sequence chi tiết](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Guest hoặc user mở cùng page, context quay lại nội bộ có allowlist; không mở URL redirect bất kỳ.

2. Capture request generation, loading và returnContext; không làm mất draft đăng ký ở caller.

3. Không yêu cầu cookie/Bearer/refresh trước khi đọc; API base origin cấu hình.

4. Một Server tại HTTP boundary, response không phụ thuộc auth để có nội dung.

5. Version/content/releasedAt từ cùng row, data không placeholder.

6. Kiểm numeric envelope và bốn field, không branch bằng message.

7. Chỉ apply khi route/request generation còn hiện hành.

8. Renderer không arbitrary innerHTML, allowlist tags/protocol và escape/sanitize nội dung, chống XSS khi auth token ở localStorage.

9. Heading id ổn định/unique, không dùng raw heading làm selector/HTML mà không escape.

10. TableOfContents chỉ scroll nội bộ, version/releasedAt lấy từ cùng PolicyView.

11. Navigation không POST consent và không đọc protected user info.

12. Keyboard/focus hỗ trợ theo UI-KIT, không tải nội dung policy bản khác.

13. Read/config failure, không dùng sample legal content để che lỗi.

14. public read có thể retry theo thao tác, không thay auth/consent.

15. Không render version cũ như current đã xác minh; giữ lối quay lại.

16. Trả về route nội bộ đã lưu; đăng ký/accept vẫn tự kiểm currentVersion tại command, không auto tick consent.

<!-- sequence-steps:authored:end -->


## 8. Sequence server

```mermaid
sequenceDiagram
    autonumber
    participant C as PolicyController
    participant A as PolicyServiceImpl
    participant R as PolicyVersionRepository
    participant M as PolicyViewMapper
    C->>A: current()
    A->>A: now = Clock.instant()
    A->>R: findCurrent(now)
    R-->>A: Optional PolicyVersion
    break No current policy or unavailable source
    A-->>C:503 numeric envelope
    end
    A->>M: map(policy)
    M->>M: new PolicyView(id,version,content,releasedAt)
    M-->>A: PolicyView
    A-->>C: PolicyView
    C->>C: new ApiResponse(200,message,view)
```

[![Sequence chi tiết](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. public controller không đòi phiên/consent hoặc nhận userId; không có mutation.

2. Một thời điểm server quyết định bản đã released, không lấy đồng hồ FE hoặc parse semver.

3. select releasedAt<=now ORDER BY releasedAt DESC,id DESC LIMIT1, không isCurrent column giả.

4. ORM hydrate implicit, chỉ row version/content/releasedAt, không load collection consents.

5. Không dựng PolicyVersion sample hoặc trả200 nội dung placeholder; không buộc Guest login để chữ a lỗi.

6. mapper đọc id/version/content/releasedAt từ cùng một row để không trộn version và nội dung.

7. DTO constructor mới, nội dung giữ nguyên source deployment, thời điểm UTC ISO.

8. Allowlist4fields, không hasConsented/user data hoặc JPA collection.

9. Read-only service không ghi consent/session/notification, không commit work flow giả.

10. HTTP200 JSON/no-store cho public read, không làm thay đổi trạng thái đồng ý.

<!-- sequence-steps:authored:end -->


## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **1 nhánh E, 2 hậu điều kiện cuối**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

### SC-M01-037 — main event trace

| SC step | Actor/system | Hành vi nguồn | Input/output nguồn | Next | Căn cứ |
|---|---|---|---|---|---|
| M1 | ACT-001 | Guest mở trang privacy Policy/ToS công khai từ chân trang. | P2.0; consent chưa được ghi nhận bởi lần đọc này | M2 | FR-M01-15.01, FR-M01-01.04, BR-M01-03 |
| M2 | SYSTEM | Hệ thống hiển thị đúng phiên bản và đầy đủ các phần nội dung chính sách đã quy định. | Phiên bản minh họa P2.0; Chính sách quyền riêng tư có dữ liệu thu thập, mục đích, dịch vụ ngoài, thời gian lưu, quyền, dưới 16 tuổi, thay đổi, liên hệ; Điều khoản có quy tắc/nội dung cấm, kiểm duyệt/cảnh báo, khóa/khiếu nại, quyền với nội dung. Bốn nhóm: tài khoản/hồ sơ; nội dung tạo; an toàn cộng đồng; dữ liệu qua AI. Nêu AI xử lý cả bản soạn khi bấm Gợi ý topic, dịch vụ đăng nhập/lưu ảnh/email/AI, không bán dữ liệu, lưu bình luận/tin nhắn/nhật ký sau xóa, quyền sửa/xóa/bản sao, rút đồng ý qua vô hiệu hóa. Không nêu tên nhà cung cấp hay phiên đăng nhập; MS1 chưa có tải bản sao; câu chữ chính sách và email liên hệ còn chờ hoàn thiện. | END:SUCCESS | FR-M01-15.01, FR-M01-15.02, FR-M01-15.03, FR-M01-15.04, FR-M01-15.05, FR-M01-15.06, FR-M01-15.07, FR-M01-15.08, FR-M01-15.09, BR-M01-42, BR-M01-43, BR-M01-44, BR-M01-45, BR-M01-46 |


### Mọi nhánh E, phản hồi tại điểm rẽ và đích cuối

| ID | Điều kiện nguồn | HTTP tại điểm rẽ / xử lý | Step nhánh đã đối chiếu | Terminal source/postcondition | Nguồn |
|---|---|---|---|---|---|
| E1 | Actor mở chính sách từ điểm đồng ý đăng ký rồi trở về đúng điểm đó | 200 public policy → trở lại registration, chưa consent tự động | E1.1 → E1.2 → E1.3 → E1.4 | E1.4 SUCCESS: Hệ thống tiếp tục ngữ cảnh đăng ký tại điểm đồng ý; việc đọc trang không tự đánh dấu hoặc lưu sự đồng ý. Dữ liệu kết quả theo bước: Trạng thái consent vẫn theo hành động rõ ràng của người đăng ký; chưa tạo tài khoản vì chỉ đọc | FR-M01-15.01, FR-M01-01.04, BR-M01-03, FR-M01-15.02, FR-M01-15.03, FR-M01-15.04, FR-M01-15.05, FR-M01-15.06, FR-M01-15.07, FR-M01-15.08, FR-M01-15.09, BR-M01-42, BR-M01-43, BR-M01-44, BR-M01-45, BR-M01-46, FR-M01-01.05, FR-M01-01.13, FR-M01-01.14 |


### Tất cả hậu điều kiện cuối nguồn

| Terminal | Result | Postcondition nguyên nghĩa từ nguồn |
|---|---|---|
| M2 | SUCCESS | Hệ thống hiển thị đúng phiên bản và đầy đủ các phần nội dung chính sách đã quy định. Dữ liệu kết quả theo bước: Phiên bản minh họa P2.0; Chính sách quyền riêng tư có dữ liệu thu thập, mục đích, dịch vụ ngoài, thời gian lưu, quyền, dưới 16 tuổi, thay đổi, liên hệ; Điều khoản có quy tắc/nội dung cấm, kiểm duyệt/cảnh báo, khóa/khiếu nại, quyền với nội dung. Bốn nhóm: tài khoản/hồ sơ; nội dung tạo; an toàn cộng đồng; dữ liệu qua AI. Nêu AI xử lý cả bản soạn khi bấm Gợi ý topic, dịch vụ đăng nhập/lưu ảnh/email/AI, không bán dữ liệu, lưu bình luận/tin nhắn/nhật ký sau xóa, quyền sửa/xóa/bản sao, rút đồng ý qua vô hiệu hóa. Không nêu tên nhà cung cấp hay phiên đăng nhập; MS1 chưa có tải bản sao; câu chữ chính sách và email liên hệ còn chờ hoàn thiện. |
| E1.4 | SUCCESS | Hệ thống tiếp tục ngữ cảnh đăng ký tại điểm đồng ý; việc đọc trang không tự đánh dấu hoặc lưu sự đồng ý. Dữ liệu kết quả theo bước: Trạng thái consent vẫn theo hành động rõ ràng của người đăng ký; chưa tạo tài khoản vì chỉ đọc |


## 10. Kiểm thử nghiệm thu dự kiến

| ID | Điều kiện / trigger | Kỳ vọng cần kiểm khi code |
|---|---|---|
| IMP-01 | Guest và người có phiên đọc | Cùng nội dung/version, không write consent |
| IMP-02 | currentVersion releasedAt future/duplicate timestamp | Không chọn future, tie id ổn định; deployment tránh duplicate version |
| IMP-03 | return context malicious next URL | Chỉ allowlist ed local path, không copy password/token vào URL |
| IMP-04 | Policy text có script/HTML | sanitize allowlist, không chạy JS |
| IMP-05 | Nguồn policy/contact TBD | Không tự điền approved legal text, phân biệt contract và content ready |


Bao gồm reverse trace: field response phải đến từ projection/entity/owner DTO mô tả tại §4–6; không serialize user entity. Chạy lock/rollback bằng PostgreSQL integration khi triển khai; test UI cả hai theme/keyboard. Những ca trên chưa chạy runtime trong lần tài liệu.

### Acceptance bổ sung revision2 (chưa chạy runtime)

| ID | Trigger | Kỳ vọng |
|---|---|---|
| R2-01 | current selection | Không isCurrent/semver guessing, future released row chưa current |
| R2-02 | Empty/deploy content | 503 thay vì sample200; giữ DR-POLICY-content |
| R2-03 | Renderer injection | Scripts/unsafe URL/heading collisions bị chặn, không raw innerHTML |
| R2-04 | Registration return | Draft caller giữ, safe route only, không auto consent |
| R2-05 | Version/content snapshot | Cùng row, không nội dungP2 kèm idP1 |
| R2-06 | Guest with stale auth | public endpoint/page vẫn đọc, không refresh loop hoặc required login |

## 11. Quyết định, dependency và đánh đổi

DR-POLICY-content: wording và email liên hệ OPEN/TBD nguồn còn mở; schema/render/endpoint đủ để gen code nhưng không gọi policy production content đã phê duyệt. Đánh đổi DB version ed read so với bundle static: cần query nhưng đơn giản hóa khớp versionId consent và nội dung; source đã có PolicyVersion nên chọn owner DB read. publication do deployment giữ immutable version, không tạo module quản lý policy/Admin.

Các method do main mới cần thêm khi code và phải kiểm invariant tại caller/transaction, không có nghĩa getter/setter hiện tại đã bảo đảm nghiệp vụ. JPA association helpers có thể initialize LAZY collection; tránh hydrate toàn bộ sessions/consents/foreign graph chỉ để cập nhật một row.

## 12. QA và bàn giao revision2

Ngày07/12/2026, thiết kế rà riêng luồng theo skill: owner/caller/method, typed DTO, query/lock, constructor hoặc managed mutation, response mapping và failure path. Một design.md cùng SVG; không tạo c hương báo cáo. Các method/DTO/schema mới là đề xuất, chưa triển khai ứng dụng. Giữ nguyên approval source và quyết định mở ở §11; không tự đóng GAP để tích check list. Acceptance IMP/R2 là tiêu ch í tương lai, chưa chạy backend/DB/provider runtime.

### snapshot nguồn đã đối chiếu

| source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/scenarios/M01/SC-M01.md` | 5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227 |
| `source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java` | 265d91c4907fdcc73f6cda2ed0c02aa872d39dcffb27b306461d8c93d0759949 |

### Kiểm chứng artifact

- Mermaid render/--check pass: 2class +2sequence, 4SVG.
- Authored walkthrough --check --require-author ed pass; các bước khớp message numbering.
- Đã kiểm 32tham chiếu:0link hỏng. Preview toàn bộ SVG luồng trên nền tối, nền trắng không cắt khung; mở SVG gốc để zoom bản server nhiều participant.
- 5ca IMP và6ca R2 là nghiệm thu dự kiến, chưa phải runtime pass. Checklist ghi hoàn tất soạn/tự review, user review PENDING; source quyết định ở §11 giữ nguyên.

### Kết quả rà chéo toàn module

Ngày07/12/2026: toàn module `user` đã qua `render_mermaid.py --check` với54Mermaid/54SVG và `sync_sequence_steps.py --check --require-authored` với31sequence. Riêng luồng này: 2class/2sequence; số message theo từng sequence là 16, 10. Đã đối chiếu đường dẫn, owner/caller/method, ranh giới mutation/commit và source exceptions/AUT. Chưa chạy application runtime.
