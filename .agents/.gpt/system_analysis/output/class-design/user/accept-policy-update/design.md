# Đồng ý lại phiên bản chính sách mới — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026 — revision2. owner `user` / Thành viên 1; một `design.md` cuối cùng, không phải c hương báo cáo. Chữ ký, API, field/migration mới ghi rõ là đề xuất, không khẳng định source đã triển khai.

<!-- user-flow:accept-policy-update revision:2 -->

## 1. Phạm vi, nguồn và trạng thái

Khi mở ứng dụng kể cả đang có phiên, account chưa đồng ý currentVersion bị gate trước dùng tiếp. Có thể đọc policy rồi đồng ý, hoặc từ chối chỉ logout/deactivate. Consent lưu server timestamp+version; không đổi trạng thái/role/verification hoặc tạo phiên. Đã consent current không bị hỏi lại. BANNED vẫn lane ban ưu tiên theo login gate, không dùng consent để mở APP.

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
- [SCR-M01-10--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-10--default--desktop--dark.dc.html)
- [SCR-M01-10--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-10--default--desktop.dc.html)
- [SCR-M01-09--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-09--default--desktop--dark.dc.html)
- [SCR-M01-09--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-09--default--desktop.dc.html)
- [SCR-M01-09--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M01-09--long--desktop.dc.html)

## 2. Phân tích control → operation → owner

| Control/boundary | in/out/sub | Operation typed / owner / result |
|---|---|---|
| Bootstrap gate/currentVersion/read link | out/sub | GET /me + policy/current → kiểm authority owner trước APP |
| Đồng ý và tiếp tục | sub | PolicyService.accept(userId,versionId):AccessView; PolicyConsent owner user |
| Đăng xuất/Vô hiệu hóa khi không đồng ý | sub/sub | Handoff hai luồng riêng, không tạo consent hoặc deactivate bằng update policy flag |


## 3. Thiết kế client và UI trace

SCR-M01-10 default/dark: hiển thị current PolicyVersion, link Đọc phiên bản mới, Đồng ý và tiếp tục, hai lựa chọn khi không đồng ý. SCR-M01-09 dùng khi đọc. Không tạo ô đồng ý tự tick hoặc thông báo tài khoản ACTIVE giả; gate dùng component AppHeader/PageLayout/SectionCard có sẵn.

| owner/state typed | Nguồn/init | Event/update/reset và consumer |
|---|---|---|
| currentPolicy:PolicyView\|null,versionId:number\|null | GET current response | read+accept phải dùng cùng id; changed version reset PENDING decision |
| PENDING:boolean,epoch:string,gate:POLICY | false/sessionepoch/fromserver | khóa duplicate; no optimistic APP |
| safeNext:string,readReturnContext | local allowlist ed path | chỉ mở safeNext sauAccessView.APP; refused phải logout/deactivate |


```mermaid
classDiagram
    direction TB
    namespace View {
      class PolicyConsentGate {
        +policyLink Link
        +acceptButton Button
        +logoutButton Button
        +deactivateButton Button
        +currentVersion Text
        -pending boolean
        -requestEpoch number
        -fieldErrors FieldError[]
        -view AccessView
        -input PolicyConsentRequest
        +onAccept() Promise~void~
        +onLogout() Promise~void~
        +onDeactivate() Promise~void~
      }
    }
    namespace API {
      class UserApi {
        +currentPolicy() Promise~PolicyView~
        +acceptPolicy(input) Promise~AccessView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace State {
      class AccessView {
        +destination Destination
        +policyVersionId number
      }
      class AuthStore {
        +mergeIfEpoch(snapshot,epoch) void
      }
      class AccessRouter {
        +resolve(access,next) void
      }
    }
    PolicyConsentGate --> UserApi
    UserApi --> SharedApi
    PolicyConsentGate --> AccessView
    PolicyConsentGate --> AuthStore
    PolicyConsentGate --> AccessRouter
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)


## 4. Thiết kế server, dữ liệu và query

PolicyConsentController POST /me/policy-consent → PolicyServiceImpl.accept @transactional. Khóa user, recheck sid/state và POLICY lane; PolicyVersionRepository.findCurrent(now), compare submitted id. Nếu khác409 currentPolicyView, không tự ghi consent bản mới mà user chưa đọc. existsByUserAndPolicy dưới user lock rồi construct PolicyConsent(now,user,current), save; duplicate request idempotent một currentVersion, unique(user_id,policy_version_id) là DB safeguard đề xuất.

publication có phantom nếu chỉ lock row version cũ: insert version mới vẫn có thể commit. Đề xuất owner repository `lockPublicationForRead` dùng PostgreSQL `LOCK TABLE policy_versions IN SHARE MODE` trong **write transaction** accept, đọc current sau lock; deployment insert/update cần ROW EXCL US IVE sẽ đợi. Lock ngắn, không giữ trong lúc người dùng đọc/click. public read không khóa table. Chọn này so với advisory lock vì migration/deploy insert tự tuân table lock, đổi lại deployment chờ ngắn; không nói row PESSIMISTIC_READ cũ đã chống được phantom.

AccessDecisionService không inject PolicyService (tránh cycle); owner read repositories/snapshot tính lại gate sau consent. Không logout, đổi role hoặc clear warning. Đã consent current trả access idempotently; PolicyVersion order theo deployment releasedAt, không suy semver từ string P2.0.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class PolicyConsentController {
        +accept(principal,input) ApiResponse~AccessView~
      }
    }
    namespace Service {
      class PolicyService {
        <<interface>>
        +accept(actor,policyVersionId) AccessView
      }
      class PolicyServiceImpl {
        +accept(actor,policyVersionId) AccessView
      }
      class AccessDecisionService {
        +resolve(userSnapshot) AccessView
      }
    }
    namespace Repositories {
      class UserRepository {
        +findByIdForUpdate(id) Optional~User~
      }
      class PolicyVersionRepository {
        +lockPublicationForRead() void
        +findCurrent(now) Optional~PolicyVersion~
      }
      class PolicyConsentRepository {
        +existsByUserAndPolicy(userId,versionId) boolean
        +saveAndFlush(consent) PolicyConsent
        +save(consent) PolicyConsent
      }
    }
    namespace Entities {
      class User {
        +id Long
        +status AccountStatus
        +verificationLevel VerificationLevel
      }
      class PolicyVersion {
        +id Long
        +version String
        +content String
        +releasedAt Instant
      }
      class PolicyConsent {
        +agreedAt Instant
        +PolicyConsent(now,user,policyVersion)
      }
    }
    PolicyConsentController --> PolicyService
    PolicyServiceImpl ..|> PolicyService
    PolicyServiceImpl --> UserRepository
    PolicyServiceImpl --> PolicyVersionRepository
    PolicyServiceImpl --> PolicyConsentRepository
    PolicyServiceImpl --> AccessDecisionService
    User "1" -- "0..*" PolicyConsent
    PolicyVersion "1" -- "0..*" PolicyConsent
    class ConsentAccessGuard {
      +requireActiveSessionAllowPolicy(actor) void
    }
    PolicyServiceImpl --> ConsentAccessGuard
```

[![Class diagram server](diagrams/server-classes.svg)](diagrams/server-classes.svg)


### Hợp đồng chi tiết revision2 — dùng để gen code

| owner / signature đề xuất | Query / persistence / mapping |
|---|---|
| PolicyConsentController.accept(actor,PolicyConsentRequest):ApiResponse<AccessView> | POST /api/v1/me/policy-consent, singular canonical; validation data.errors |
| PolicyService/Impl.accept(actor:CurrentUser,policyVersionId:long):AccessView | @transactional qua proxy; Userlock→gate→publicationlock→current→exists→newConsent/save→resolve |
| ConsentAccessGuard.requireActiveSessionAllowPolicy(actor):void | current sid/owner/state/maintenance, chỉ by pass consent-only vì command đang giải quyết gate |
| PolicyVersionRepository.lockPublicationForRead():void | PostgreSQL LOCK TABLE policy_versions IN SHARE MODE trong write tx ngắn |
| PolicyVersionRepository.findCurrent(now):optional<PolicyVersion> | predicate releasedAt<=now, sort releasedAt DESC/idDESC, đọc saulock |
| PolicyConsentRepository.existsByUserAndPolicy(userId,versionId):boolean / saveAndFlush(consent):PolicyConsent | Owneruseronly, uniqueFKpair đề xuất chống race, existing giữa gre ed At |
| AccessDecisionService.resolve(snapshot):AccessView | DB authority sau consent, không service cycle hoặc create TokenPair |

constructor PolicyConsent(now,user,currentPolicy) đúng source; không newPolicyVersion trongaccept, không serialize user/PolicyConsents collection. Helper haiFK có thể in it in vers ec oll ec ti on, cần SQL accept an ce thật. Userrowlock serialize duplicate cùng user; deploymentpublication insert/update cần ROW EXCL US IVE đợ iSHARE; rowlock bản P1cũ riêng không chặn P2phantom. Deployment giữ version im mu table và không khóa user theo thứ tự ngược; không giữ table lock trong lúc user read. Rà unique p ai r data trước thêm Constraint theoADRschema, không tự thêm Flyway.

linearization currentVersion là query với Clock saupublicationlock; nếu version đã release future đến mốc trong lúc request chạy, protectedrequest tiếp theo vẫn recheck current gate. Không hứa tablelock làm đồng hồ dừng hoặc các GET cũ thành current mãi. Tablelock dễ phối hợp tự động với insert d ep loy nhưng là md ep loy đợi ngắn; advisorylock/currentpointer là phương án khác cần mọi write r hoặc thêm metadata.

409currentPolicy không được auto-consent bản mới. No-body/logout/deactivate handoff theo docs đã có, không ghi consent false/with d raw at để thay hành vi vô hiệu hóa. Gate nhắc lại lần mở sau nếu chưa consent, E4đã consent current không tạo agreedAt mới. MergeAccess giữ tokens nhưng phải guard epoch; storage fail/network unknown không khẳng định DB rollback.

## 5. HTTP, DTO và guard

```typescript
type PolicyConsentRequest = {policyVersionId:number}
type AccessView = {destination:'APP'|'VERIFY_EMAIL'|'SETUP'|'BANNED'|'POLICY';policyVersionId:number|null}
```

POST /me/policy-consent:200 AccessView; 409 data={currentPolicy:PolicyView} nếu submittedId không còn current; 400 missing/id malformed;401 sid invalid;403 state notallowed;503 maintenance non-ADMIN. Canonical singular path thống nhất ARCH; login bản đầu từng dùng plural /me/policy-consents là đề xuất cũ, lượt module này đổi sang singular, không giữ hai endpoint. GET policy/current vẫn public. Refusal không có API “consent=false” ghi vào data base: gọi logout hoặc deactivate trực tiếp.

### Hợp đồng nền dùng nhất quán

envelope `ApiResponse<T> = {code:number,message:string,data:T}` khớp HTTP status, luôn có data kể cả null; lỗi không dùng ProblemDetail/businessCode chuỗi hay so message. HTTP 400 lỗi field; 401 thiếu/không còn Proof/phiên; 403 đúng phiên nhưng không đủ quyền hoặc trạng thái; 404 tài nguyên không tồn tại/không được tiết lộ; 409 conflict/stale; 410 token hết hạn; 429 cooldown; 503 maintenance/dịch vụ. Bảng từng luồng định nghĩa chính xác hơn. OAuth redirect/SSE không bọc JSON. Các path/do main DTO mới là đề xuất cho gen code, không là hợp đồng đã triển khai.

Nguồn FE auth/api còn cookie/memory/ProblemDetail cũ. Đích ADR: cả hai token localStorage, refresh body và rotation, JWT 1h/refresh 30d; cùng record và `AuthRecord.epoch` đã cụ thể hóa trong logout design. Không giữ hai cơ chế song song. SharedApi dùng BE origin, không auto-refresh login/reset/reactivate/logout và không retry mutation sau mất mạng không biết đã commit. Giữ generation/epoch bỏ response cũ; route theo AccessView từ DB, không tự nâng ACTIVE/APP. BANNED chỉ đi lane hạn chế; maintenance non-ADMIN theo FR hiện hành không tự by pass.

request có quyền ghi phải tái kiểm principal/sid/trạng thái/role/consent dưới owner transaction, không chỉ tin FE/JWT claim cũ. public read/one-time token commands dùng guard riêng được mô tả, không đòi user đang ACTIVE trước một lệnh chính là reactivate/reset BANNED. Lock thống nhất user → own ed token/session/Profile; nhiều user thì id tăng dần. Spring transactional method qua bean proxy khác hoặc TransactionTemplate, không self-invocation. ORM hydrate implicit; constructor chỉ khi thực sự new entity, không giả caller gọi constructor lúc select. Ghi bắt buộc đa module qua work flow chung transaction và service owner; không repository/SQL xuyên owner, không broker/event/@Async/outbox tự thêm. SSE sau commit, DB là nguồn thật; không rollback giả sau email/socket đã chạy.

Nguồn UI hiện hành: screen-inventory/routes/UI-KIT/DESIGN và artboard local đã liệt kê ở nguồn. component mới chỉ gh ép từ UI-KIT. Không thêm xác nhận, field, giới hạn thử hoặc lối vào nghiệp vụ không có nguồn. Loading/network retry/PENDING là state kỹ thuật được đánh dấu; chưa phải FR mới. Các test IMP trong tài liệu là tiêu ch í nghiệm thu tương lai, chưa chạy code/backend/DB trong lượt này.


## 6. Thứ tự thực thi và transaction

1. Bootstrap /me resolve policy cho phiên đã có; protected operation cũng đọc authority gate, không chỉ mount FE. Đã current consent thì không hỏi lại.
2. accept input currentId từ view, transaction user lock → publication SHARE lock → currentPolicy read; recheck state/sid/maintenance, không để BANNED consent tự APP.
3. StaleId409 không insert; existing current consent idempotent; else new PolicyConsent(Clock.now,user,current), save. Thời gian client không là acceptedAt.
4. resolve AccessView qua owner resolver không service cycle; proxycommit trước response. UI merge access khi sameEpoch rồi mở APP chỉ nếu APP.
5. E1 refuse→logout đúng sid/history; E2 refuse→deactivate nếu ACTIVE+đúng chủ; E3 không còn quyền deactivate→403/gate hiện hành và không giả đã logout/DEACTIVATED. Lần mở sau chưa consent current vẫn hỏi.
6. E4 current consent vẫn giữ, không thêm row cùng version. Deploy policy mới đợi lock accept ngắn; saudeploy request kế tiếp thấy version mới và gate lại.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    participant P as PolicyConsentGate
    participant API as UserApi
    participant H as SharedApi
    participant BE as Server
    participant U as Chủ tài khoản
    participant T as AuthStore
    participant RO as AccessRouter
    P->>P: Show POLICY gate from bootstrap authority
    P->>API: currentPolicy()
    API->>H: GET /api/v1/policy/current
    H->>BE: GET current
    BE-->>H:200 PolicyView
    H-->>API: typed policy
    API-->>P: currentPolicy.id and content
    alt Actor accepts displayed policy
    U->>P: Accept displayed version
    P->>API: acceptPolicy(policyVersionId)
    API->>H: POST /api/v1/me/policy-consent
    H->>BE: submit consent
    alt Commit succeeded
    BE-->>H:200 AccessView
    H-->>API: verified access
    API-->>P: AccessView
    P->>T: mergeIfEpoch(access,epoch)
    P->>RO: resolve(access,safeNext)
    else Version changed or write rejected
    BE-->>H:409 currentPolicy or401,403,503,500
    H-->>API: typed error
    API-->>P: keep gate and reset decision
    end
    else Actor refuses without accepting
    U->>P: Choose logout or deactivate
    P->>P: onLogout or onDeactivate handoff
    end
```

[![Sequence chi tiết](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. session đang có vẫn phải gate, không chỉ kiểm lúc login; chính sách đã đồng ý current thì không hỏi lại.

2. GET public current để read link/render cùng version, không ghi consent.

3. SharedApi public read, numeric contract, giữ epoch.

4. Backendpolicyview hiện hành, pagelegalrender theo luồng read-public-policy.

5. Cùng id/version/content, không placeholder được gọi là approved.

6. Kiểm shape/error, không tự set accepted chỉ vì đọc xong.

7. Setdecisionid, safeNext nội bộ allowlist, requestgenerationguard.

8. Một click đồng ý khác với sc ro ll/đọc/đóng page, PENDING khóa do ubl ec lick.

9. Gửi id bản đã đọc, không timestamp/clientUserId hoặc consent false.

10. AuthenticatedcommandchoPOLICYlane, không default accept bản mới ngầm.

11. Backendrechecksid/state/current publication trongtx.

12. Consentcommit trước200, giữ token/current status role.

13. Numeric envelope không ErrorCode chuỗi.

14. NooptimisticAPP, source view authoritative.

15. Mergeaccess và oauth record đang hiện hành, không xóa token hoặc đè account mới.

16. Chỉ accepted epoch và de s tin at i on APP mới mở safeNext; lane khác giữ guard.

17. Stale không ghi; DBfailrollback; API không coi503là token expiry.

18. Giữ currentPolicy để read lại, không auto retry accept version mới.

19. Chỉ lần bấm đồng ý mới được gửi currentid mới, network unknown có thể recheck consent idempotent ly.

20. Không POST consent=false; hai hành động có luồng đã thiết kế riêng.

21. Logout chỉ s id current/history, deactivateownACTIVEthu hồi all; bị rej ec t vẫn không APP và không ghi đồng ý.

<!-- sequence-steps:authored:end -->


## 8. Sequence server

```mermaid
sequenceDiagram
    autonumber
    participant C as PolicyConsentController
    participant A as PolicyServiceImpl
    participant R as UserRepository
    participant G as ConsentAccessGuard
    participant P as PolicyVersionRepository
    participant CR as PolicyConsentRepository
    participant E as PolicyConsent
    participant D as AccessDecisionService
    C->>A: accept(actor,policyVersionId)
    A->>R: findByIdForUpdate(actor.userId)
    R-->>A: managed User
    A->>G: requireActiveSessionAllowPolicy(actor)
    A->>P: lockPublicationForRead()
    A->>P: findCurrent(Clock.instant())
    P-->>A: Optional PolicyVersion
    break Missing current or stale submitted version
    A-->>C:503 or409 currentPolicy
    end
    A->>CR: existsByUserAndPolicy(user.id,current.id)
    CR-->>A: alreadyConsented boolean
    opt No existing consent
    A->>E: new PolicyConsent(now,user,current)
    A->>CR: saveAndFlush(consent)
    end
    A->>D: resolve(currentUserSnapshot)
    D-->>A: AccessView
    A-->>C: AccessView after commit
    C->>C: new ApiResponse(200,message,access)
```

[![Sequence chi tiết](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. POST singular/me/policy-consent, input chỉ version Id, không agreedAt/userId hoặc consent=false.

2. Bean@Transactionalproxy khóa user, authority từ pr in cipal verified, không JWT role/status stale.

3. Missinguser/authfail reject trước tạo consent hoặc dùng null entity.

4. Kiểm sid/state/maintenance dưới lock; chỉ by pass consent gate, không bỏ BANNED/DELETED guard.

5. LOCK TABLE policy_versions IN SHARE MODE trong write tx, không read-only tx và không chờ lúc user đọc.

6. Lấy now sau chờ lock, current releasedAt<=now ORDER BY releasedAt DESC,idDESC; không semver hoặc isCurrent.

7. Absent503, submittedId khác current409 trước insert; row mới/deploy không bị phantom trong đoạn critical section.

8. No consent write; stale trả currentPolicyView đủ để gate render/read lại, không auto accept id mới.

9. user lock serialize cùng account; unique(user,version) là safeguard DB đề xuất.

10. E4/current đã consent không insert trùng, không reset agreedAt của lần trước.

11. constructor source đúng agreedAt/user/PolicyVersion, timestamp từ Clock; helper có thể in it coll ec ti on.

12. insert cùng tx, lỗi FK/unique/commit rollback; không ghi email/notification/session mới.

13. Resolver đọc authority/consent hiện hành, tránh vòng PolicyService↔AccessDecisionService.

14. Giữ role/status/verification, không tự đổi APP nếu còn lane khác.

15. Proxycommit trước200, tablelockrelease; không rotate token hay xóa warning.

16. Controllertransportscalar, noJPAentity; bất kỳ fail commit không success.

<!-- sequence-steps:authored:end -->


## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **4 nhánh E, 5 hậu điều kiện cuối**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

### SC-M01-039 — main event trace

| SC step | Actor/system | Hành vi nguồn | Input/output nguồn | Next | Căn cứ |
|---|---|---|---|---|---|
| M1 | ACT-002 | Chủ tài khoản mở ứng dụng trên P01. | A01 ACTIVE; đã đồng ý P1.0, hiện P2.0 | M2 | FR-M01-16.01 |
| M2 | SYSTEM | Hệ thống yêu cầu đồng ý P2.0 trước khi dùng tiếp, kể cả phiên P01 đang còn; cung cấp nội dung chính sách hiện hành. | Phiên bản minh họa P2.0; Chính sách quyền riêng tư có dữ liệu thu thập, mục đích, dịch vụ ngoài, thời gian lưu, quyền, dưới 16 tuổi, thay đổi, liên hệ; Điều khoản có quy tắc/nội dung cấm, kiểm duyệt/cảnh báo, khóa/khiếu nại, quyền với nội dung. Bốn nhóm: tài khoản/hồ sơ; nội dung tạo; an toàn cộng đồng; dữ liệu qua AI. Nêu AI xử lý cả bản soạn khi bấm Gợi ý topic, dịch vụ đăng nhập/lưu ảnh/email/AI, không bán dữ liệu, lưu bình luận/tin nhắn/nhật ký sau xóa, quyền sửa/xóa/bản sao, rút đồng ý qua vô hiệu hóa. Không nêu tên nhà cung cấp hay phiên đăng nhập; MS1 chưa có tải bản sao; câu chữ chính sách và email liên hệ còn chờ hoàn thiện.; bản đã đồng ý P1.0; chưa cho dùng tiếp vì có phiên sẵn | M3 | FR-M01-16.01, BR-M01-44 |
| M3 | ACT-002 | Chủ tài khoản chọn đồng ý P2.0. | consent=true lúc 06/11/2026 09:10 +07 | M4 | FR-M01-16.02 |
| M4 | SYSTEM | Hệ thống lưu thời điểm và phiên bản P2.0 đã đồng ý; cho tiếp tục trong quyền hiện có. | Bản ghi đồng ý A01/P2.0/09:10; không đổi trạng thái/quyền tài khoản | END:SUCCESS | FR-M01-16.02, BR-M01-44 |


### Mọi nhánh E, phản hồi tại điểm rẽ và đích cuối

| ID | Điều kiện nguồn | HTTP tại điểm rẽ / xử lý | Step nhánh đã đối chiếu | Terminal source/postcondition | Nguồn |
|---|---|---|---|---|---|
| E1 | Từ chối chính sách mới rồi đăng xuất | logout endpoint200 sau từ chối, không consent | E1.1 → E1.2 → E1.3 → E1.4 → E1.5 → E1.6 | E1.6 CANCELLED: Hệ thống triển khai UC-M01-006: kết thúc phiên P01, giữ các phiên khác, xóa lịch sử tìm kiếm trình duyệt P01; không ghi đồng ý P2.0. Dữ liệu kết quả theo bước: P01 không còn phiên, lịch sử rỗng; A01 vẫn ACTIVE; lần mở sau nếu chưa đồng ý phải hỏi lại | FR-M01-16.01, BR-M01-44, FR-M01-16.03, BR-M01-45, FR-M01-07.01, FR-M01-07.02, FR-M01-16.04, FR-M06-05.10 |
| E2 | Từ chối chính sách mới rồi vô hiệu hóa | deactivate endpoint200 nếu đủ quyền | E2.1 → E2.2 → E2.3 → E2.4 → E2.5 → E2.6 | E2.6 SUCCESS: Hệ thống triển khai UC-M01-009: kiểm ACTIVE/quyền chủ tài khoản, chuyển DEACTIVATED, kết thúc mọi phiên và áp cách hiển thị nội dung; tính cửa sổ 14×24 giờ. Không ghi đồng ý P2.0. Dữ liệu kết quả theo bước: A01 DEACTIVATED lúc 06/11/2026 09:10, hạn 20/11/2026 09:10; bài ẩn, tên thay thế cho bình luận | FR-M01-16.01, BR-M01-44, FR-M01-16.03, BR-M01-45, FR-M01-10.01, FR-M01-10.02, FR-M01-10.07, FR-M01-13.01, FR-M01-13.03, BR-M01-21 |
| E3 | Từ chối chính sách mới rồi vô hiệu hóa; Tài khoản không còn ACTIVE hoặc người yêu cầu không đủ điều kiện vô hiệu hóa | 403 deactivate/gate hiện hành | E3.1 → E3.2 → E3.3 → E3.4 → E3.5 → E3.6 | E3.6 REJECTED: Hệ thống từ chối vô hiệu hóa; không miễn kiểm trạng thái/quyền chỉ vì từ chối chính sách. Người dùng vẫn chưa được vào dùng tiếp. Dữ liệu kết quả theo bước: BANNED hoặc không có phiên/chủ tài khoản; không ghi đồng ý mới | FR-M01-16.01, BR-M01-44, FR-M01-16.03, BR-M01-45, FR-M01-10.04, FR-M01-10.05, FR-M01-10.06 |
| E4 | Mở ứng dụng khi đã đồng ý phiên bản hiện hành | 200 access current, không hỏi/lưu trùng | E4.1 → E4.2 | E4.2 SUCCESS: Hệ thống so phiên bản, không hỏi lại sự đồng ý đã có và cho tiếp tục theo quyền/trạng thái hiện hành. Dữ liệu kết quả theo bước: Bản ghi P2.0 đã có; không ghi bản đồng ý mới chỉ do mở ứng dụng | FR-M01-16.01, FR-M01-16.05, BR-M01-44 |


### Tất cả hậu điều kiện cuối nguồn

| Terminal | Result | Postcondition nguyên nghĩa từ nguồn |
|---|---|---|
| M4 | SUCCESS | Hệ thống lưu thời điểm và phiên bản P2.0 đã đồng ý; cho tiếp tục trong quyền hiện có. Dữ liệu kết quả theo bước: Bản ghi đồng ý A01/P2.0/09:10; không đổi trạng thái/quyền tài khoản |
| E1.6 | CANCELLED | Hệ thống triển khai UC-M01-006: kết thúc phiên P01, giữ các phiên khác, xóa lịch sử tìm kiếm trình duyệt P01; không ghi đồng ý P2.0. Dữ liệu kết quả theo bước: P01 không còn phiên, lịch sử rỗng; A01 vẫn ACTIVE; lần mở sau nếu chưa đồng ý phải hỏi lại |
| E2.6 | SUCCESS | Hệ thống triển khai UC-M01-009: kiểm ACTIVE/quyền chủ tài khoản, chuyển DEACTIVATED, kết thúc mọi phiên và áp cách hiển thị nội dung; tính cửa sổ 14×24 giờ. Không ghi đồng ý P2.0. Dữ liệu kết quả theo bước: A01 DEACTIVATED lúc 06/11/2026 09:10, hạn 20/11/2026 09:10; bài ẩn, tên thay thế cho bình luận |
| E3.6 | REJECTED | Hệ thống từ chối vô hiệu hóa; không miễn kiểm trạng thái/quyền chỉ vì từ chối chính sách. Người dùng vẫn chưa được vào dùng tiếp. Dữ liệu kết quả theo bước: BANNED hoặc không có phiên/chủ tài khoản; không ghi đồng ý mới |
| E4.2 | SUCCESS | Hệ thống so phiên bản, không hỏi lại sự đồng ý đã có và cho tiếp tục theo quyền/trạng thái hiện hành. Dữ liệu kết quả theo bước: Bản ghi P2.0 đã có; không ghi bản đồng ý mới chỉ do mở ứng dụng |


## 10. Kiểm thử nghiệm thu dự kiến

| ID | Điều kiện / trigger | Kỳ vọng cần kiểm khi code |
|---|---|---|
| IMP-01 | Đang giữ phiên P1 khiP2publish ed | Bootstrap/protected API chặn, không chỉ FE gate |
| IMP-02 | VersionchangesbetweenGETandPOST | 409read new, không tự consent new id |
| IMP-03 | Twoacceptsandpublicationconcurrent | user+tablelock, một row/vers và không pha ntom current |
| IMP-04 | RefuseE1/E2/E3 | Handoff đúng, no consent false/new row, rejected deactivate không giả success |
| IMP-05 | Existingconsentcurrent | idempotent, không hỏi lại hoặc tokenrotate |
| IMP-06 | Commitfailure | POLICY gate vẫn giữ, không APP optimistic |


Bao gồm reverse trace: field response phải đến từ projection/entity/owner DTO mô tả tại §4–6; không serialize user entity. Chạy lock/rollback bằng PostgreSQL integration khi triển khai; test UI cả hai theme/keyboard. Những ca trên chưa chạy runtime trong lần tài liệu.

### Acceptance bổ sung revision2 (chưa chạy runtime)

| ID | Trigger | Kỳ vọng |
|---|---|---|
| R2-01 | P2 publish ed between read/accept | 409 noINSERT, không auto accept new id |
| R2-02 | Concurrent same user accepts | 1row/currentVersion, giữa gre ed At lần đầu, noTokenPair |
| R2-03 | publication lock and deploy | SHA RE write Tx chặn insert ph an to m, không giữ khi read form |
| R2-04 | Refuse logout/deactivate E1–E3 | Không consent false, own/state checks không by pass |
| R2-05 | epoch and last response | Access merge không xóa tokens/đè new aut h; nextprotectedrequestrecheck |
| R2-06 | FK/flush/commit fail | Rollbackconsent, gate không APP optimistic, data shape numeric |

## 11. Quyết định, dependency và đánh đổi

Không GAP nghiệp vụ mới cho SC-M01-039; phụ thuộc wording policy DR-POLICY-content và DR-GROUP của handoff deactivate. Singular canonical endpoint, publication lock và unique consent index là đề xuất kỹ thuật cụ thể để gen code. Đánh đổi tablelock ngắn làm deploy policy chờ nhưng tránh phải thêm current-pointer schema; không giữ lock lúc người dùng đọc. Bản login được đồng bộ path, không tự đóng các GAP Google/verify khác.

Các method do main mới cần thêm khi code và phải kiểm invariant tại caller/transaction, không có nghĩa getter/setter hiện tại đã bảo đảm nghiệp vụ. JPA association helpers có thể initialize LAZY collection; tránh hydrate toàn bộ sessions/consents/foreign graph chỉ để cập nhật một row.

## 12. QA và bàn giao revision2

Ngày07/12/2026, thiết kế rà riêng luồng theo skill: owner/caller/method, typed DTO, query/lock, constructor hoặc managed mutation, response mapping và failure path. Một design.md cùng SVG; không tạo c hương báo cáo. Các method/DTO/schema mới là đề xuất, chưa triển khai ứng dụng. Giữ nguyên approval source và quyết định mở ở §11; không tự đóng GAP để tích check list. Acceptance IMP/R2 là tiêu ch í tương lai, chưa chạy backend/DB/provider runtime.

### snapshot nguồn đã đối chiếu

| source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/scenarios/M01/SC-M01.md` | 5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227 |
| `source/backend/src/main/java/vn/ishare/user/entity/PolicyConsent.java` | 002af31ce8a15756dca2575d2ba06c872323854af5a64566b16f21cc94017f12 |
| `source/backend/src/main/java/vn/ishare/user/entity/PolicyVersion.java` | 265d91c4907fdcc73f6cda2ed0c02aa872d39dcffb27b306461d8c93d0759949 |

### Kiểm chứng artifact

- Mermaid render/--check pass: 2class +2sequence, 4SVG.
- Authored walkthrough --check --require-author ed pass; các bước khớp message numbering.
- Đã kiểm 34tham chiếu:0link hỏng. Preview toàn bộ SVG luồng trên nền tối, nền trắng không cắt khung; mở SVG gốc để zoom bản server nhiều participant.
- 6ca IMP và6ca R2 là nghiệm thu dự kiến, chưa phải runtime pass. Checklist ghi hoàn tất soạn/tự review, user review PENDING; source quyết định ở §11 giữ nguyên.

### Kết quả rà chéo toàn module

Ngày07/12/2026: toàn module `user` đã qua `render_mermaid.py --check` với54Mermaid/54SVG và `sync_sequence_steps.py --check --require-authored` với31sequence. Riêng luồng này: 2class/2sequence; số message theo từng sequence là 21, 16. Đã đối chiếu đường dẫn, owner/caller/method, ranh giới mutation/commit và source exceptions/AUT. Chưa chạy application runtime.
