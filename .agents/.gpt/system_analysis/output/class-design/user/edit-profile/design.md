# Sửa thông tin hồ sơ và định danh hiển thị — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026 — revision2. owner `user` / Thành viên 1; một `design.md` cuối cùng, không phải c hương báo cáo. Chữ ký, API, field/migration mới ghi rõ là đề xuất, không khẳng định source đã triển khai.

<!-- user-flow:edit-profile revision:2 -->

## 1. Phạm vi, nguồn và trạng thái

Chính chủ ACTIVE mở /Profile/edit, đọc dữ liệu hiện có rồi lưu bio, grade, username và displayName trong một transaction. avatar được hiển thị và có command riêng tại change-avatar; PATCH text không đổi avatar. username cũ được giải phóng ngay sau commit, không tạo Alias và không giới hạn số lần đổi; username của DELETED vẫn được giữ vĩnh viễn. displayName được trùng, bio trống và grade null hợp lệ.

Nguồn nghiệp vụ: FR-M01 v1.10 và FR-M02 v1.6 đã chốt; US-M01/US-M02 và SC-M01/SC-M02 giữ nguyên trạng thái chờ duyệt/đang soạn trong checkout. ARCH v0.11 và ADR-001/002/003 chi phối kỹ thuật. Phạm vi của tài liệu này không phê duyệt các nguồn hoặc tự đóng GAP. Module mới theo PLAN-002; mọi thành phần ngoài user qua service owner. Các đường chỉ đọc/continuation không tự trở thành work flow ghi.

- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
- [SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md)
- [US-M02.md](../../../../../../../docs/specs/us/US-M02.md)
- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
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
- [SCR-M02-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-03--default--desktop--dark.dc.html)
- [SCR-M02-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-03--default--desktop.dc.html)
- [SCR-M02-03--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-03--error--desktop.dc.html)
- [SCR-M02-03--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-03--validation--desktop.dc.html)
- [SCR-M02-03--validation-chars--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-03--validation-chars--desktop.dc.html)
- [SCR-M02-03--validation-name--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-03--validation-name--desktop.dc.html)
- [SCR-M02-03--validation-taken--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M02-03--validation-taken--desktop.dc.html)

## 2. Phân tích control → operation → owner

| Control/boundary | in/out/sub | Operation typed / owner / result |
|---|---|---|
| GET editForm, input username/displayName/bio/grade | out/in | ProfileService.editForm → EditProfileView |
| save/counter/cancel | sub/out/sub | update(userId,fields) → normalized ProfileEditResult; user định danh, Profile optional text |
| AvatarUpload Chọn ảnh | sub | change-avatar độc lập cùng trang, không gán avatar bằng PATCHtext |


## 3. Thiết kế client và UI trace

SCR-M02-03 default/validation/validation-taken/validation-name/validation-chars/error và dark. TextArea có counter155, select Không chọn/10/11/12, username/displayName TextField, Chọn ảnh không có Gỡ ảnh, Hủy/Lưu. avatar event được mô tả ở change-avatar; không gộp với updateText giả atomic qua storage. Counter trong khi gõ với khoảng trắng chưa chốt GAP-SC-M02-001.

| owner/state typed | Nguồn/init | Event/update/reset và consumer |
|---|---|---|
| input:ProfileEditRequest,original:EditProfileView | GET /me/Profile | dirty fields/localform; cancel discardtext, không undo avatar command đã commit |
| bioCount:number hoặc unresolvedSpacingCount | helperlocal; GAP001 | save validation dùng normalizedtext; emoji/newline mỗi1, UTF16length không đủ |
| avatarPending:boolean,textPending:boolean,fieldErrors:FieldError[] | false/false/[] | khóa cùng command, lỗi avatar không đổi normalizedtext đã save |
| epoch:string,requestGeneration:number | AuthRecord/currentroute | merge only self/sameEpoch, response cũ không rename phiên mới |


```mermaid
classDiagram
    direction TB
    namespace View {
      class EditProfilePage {
        +username TextField
        +displayName TextField
        +bio TextArea
        +grade Select
        +avatar AvatarUpload
        +saveButton Button
        +cancelButton Button
        -pending boolean
        -requestEpoch number
        -fieldErrors FieldError[]
        -view ProfileEditResult
        -input ProfileEditRequest
        +onSave() Promise~void~
        -original EditProfileView
        -bioCount number
        -avatarPending boolean
        +onCancel() void
      }
    }
    namespace API {
      class UserApi {
        +updateProfile(input) Promise~ProfileEditResult~
        +editProfile() Promise~EditProfileView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace State {
      class ProfileEditResult {
        +profile EditProfileView
        +canonicalProfilePath string
      }
      class AuthStore {
        +mergeIfEpoch(snapshot,epoch) void
      }
      class AccessRouter {
        +resolve(access,next) void
      }
    }
    EditProfilePage --> UserApi
    UserApi --> SharedApi
    EditProfilePage --> ProfileEditResult
    EditProfilePage --> AuthStore
    EditProfilePage --> AccessRouter
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)


## 4. Thiết kế server, dữ liệu và query

ProfileController GET/PATCH /me/Profile gọi ProfileService interface/impl. GET xác minh chính chủ ACTIVE và trả whitelist user/Profile fields. PATCH dùng presence-aware binding: field vắng giữ nguyên theo ARCH; username/displayName null bị từ chối; gradeLevel:null bỏ chọn; bio:'' xóa bio. Sau khóa user → Profile, merge các field được gửi với dữ liệu đang khóa rồi validate effective values, không dùng DTO null mặc định để ghi đè field vắng.

user.renameProfile(username,displayName) và Profile.updateText(bio,grade) là method mới cần triển khai. Nếu Profile chưa tồn tại thì dùng constructor thật Profile(null,bio,grade,user), nếu đã có thì cập nhật managed entity. Cả hai ghi cùng transaction. Không tạo Profile thứ hai cho cùng user hoặc đổi avatar trong lệnh này.

username có 3–20 ký tự ASCII [A-Za-z0-9_], lưu đúng hoa/thường; unique không phân biệt hoa/thường trên toàn bảng user kể cả DELETED, loại trừ chính user khi đổi. Kiểm trước để phản hồi dễ hiểu và thêm DB unique index lower(username) để chống con current race. @Column(unique=true) hiện tại chưa chứng minh case-insensitive uniqueness. Migration phải rà duplicate trước khi tạo index. Không lưu Alias hoặc chuyển hướng tên cũ sang tài khoản cũ.

displayName trim, dài 1–50 ký tự, nhận chữ/số Unicode và các dấu cách .,-_'(); cho phép trùng. Bio trim đầu/cuối, whitespace-only thành rỗng; xử lý newline và emoji theo nguồn, không dùng trực tiếp Java String.length hoặc JS .length. Helper BioText phía BE và bộ đếm FE cần bộ dữ liệu Unicode chung; cách live counter xử lý khoảng trắng vẫn còn GAP-SC-M02-001. Grade wire dùng enum thật GRADE_10/11/12 hoặc null, không tăng tự động mỗi năm và không đổi grade của bài viết.

unique conflict được map 409 sau rollback cả user/Profile. Không gửi notification, đổi token hoặc tạo lịch sử username nếu nguồn không yêu cầu.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class ProfileController {
        +editForm(principal) EditProfileView
        +update(principal,input) ProfileEditResult
      }
    }
    namespace Service {
      class ProfileService {
        <<interface>>
        +editForm(actor) EditProfileView
        +update(actor,input) ProfileEditResult
      }
      class ProfileServiceImpl {
        +editForm(actor) EditProfileView
        +update(actor,input) ProfileEditResult
      }
      class BioText {
        +normalizeAndCount(raw) BioValue
      }
    }
    namespace Repositories {
      class UserRepository {
        +findById(id) Optional~User~
        +findByIdForUpdate(id) Optional~User~
        +usernameExistsIgnoreCaseExcept(username,id) boolean
      }
      class ProfileRepository {
        +findByUserId(id) Optional~Profile~
        +save(profile) Profile
        +flush() void
      }
    }
    namespace Entities {
      class User {
        +id Long
        +username String
        +displayName String
        +status AccountStatus
        +renameProfile(username,displayName) void
      }
      class Profile {
        +avatar String
        +bio String
        +gradeLevel GradeLevel
        +Profile(avatar,bio,grade,user)
        +updateText(bio,grade) void
      }
    }
    ProfileController --> ProfileService
    ProfileServiceImpl ..|> ProfileService
    ProfileServiceImpl --> UserRepository
    ProfileServiceImpl --> ProfileRepository
    ProfileServiceImpl --> BioText
    UserRepository --> User
    ProfileRepository --> Profile
    User "1" -- "0..1" Profile
    namespace Mapping {
      class ProfileAccessGuard {
        +requireActiveSelf(actor) void
      }
      class ProfileEditMapper {
        +editView(user,profile) EditProfileView
        +editResult(user,profile) ProfileEditResult
      }
    }
    ProfileServiceImpl --> ProfileAccessGuard
    ProfileServiceImpl --> ProfileEditMapper
```

[![Class diagram server](diagrams/server-classes.svg)](diagrams/server-classes.svg)


### Hợp đồng chi tiết revision2 — dùng để gen code

| typed owner / method đề xuất | Mapping, query và failure |
|---|---|
| ProfileController.editForm(actor):ApiResponse<EditProfileView> | GET /api/v1/me/Profile; service read-only, noTarget input |
| ProfileController.update(actor,PresencePatch):ApiResponse<ProfileEditResult> | PATCH /api/v1/me/Profile; unknown keys400, identity/authority từ pr in cipal |
| ProfileService/Impl.editForm(actor):EditProfileView | UserRepository.findById + ProfileRepository.findByUserId, optional Profile no-write |
| ProfileService/Impl.update(actor,patch):ProfileEditResult | @transactional proxy; lockUser→gate→Profile→merge→normalize→validate→mutate→flush→map |
| ProfileEditMapper.editView/editResult | Explicit5field DTO, canonicalProfilePath tạo từ persisted username, noentity serialize |
| BioText.normalizeAndCount(raw:String):BioValue | save trim trước count, newlinecanonicalLF/mỗi emoji một grapheme; max155; hai bên sharedfixtures cho emojiZWJ/skin-tone và CRLF |

PresencePatch phải có tri-state ABSENT/null/VALUE từng field (custom binder hoặc JSONtree kiểm present rồi typed mapping). username/displayName/bio nullreject400; gradeLevel nullclear; emptybio clear; ab SENT giữ nguyên. Không serialize missing thành null ở FE. displayName/username constraints theo FR-M01 liên quan đã dẫn; usernameASCII3–20 unique lower toàn bảng, displayNameUnicode1–50 sau trim. Chỉ thêm index lower(username) theo quy trình schema AD R, rà data duplicate trước; annotationunique hiện tại không giải quyết ignorecase. Khi Constraint fail, transaction đã rollback mới advice map409, không query tiếp trongtx đã abort ed.

API mất response: có thể save đã commit, FE không tự retry rename/draft; có thể reload edit model rồi người dùng so sánh. Lastwriterwins khi2tab cùng field là hạn chế hiện hành chưa versioning; absentfield tránh đè field khác nhưng không ngăn lostupdate cùng field. ETag/optimisticversion là phương án khác phải thêm metadata/hợp đồng, không tự chèn. Không a to micSave All với avatar: text rollback không undo provider upload đã commit.

FR bio nói mỗi emoji/newline một ký tự: helper cần grapheme-aware contract và common fix tu res, không Java Str in g.length/JS.length. Exactlivecounter trim khi đang gõ vẫn GAP-SC-M02-001, không tự đóng. Methods user.renameProfile/Profile.updateText và mapper/guard mới là đề xuất, source getters không sẵn nghiệp vụ. transaction không sinh notice/email/session mới.

## 5. HTTP, DTO và guard

```typescript
type ProfileEditRequest = {username?:string;displayName?:string;bio?:string;gradeLevel?:'GRADE_10'|'GRADE_11'|'GRADE_12'|null}
type EditProfileView = {username:string;displayName:string;bio:string;gradeLevel:'GRADE_10'|'GRADE_11'|'GRADE_12'|null;avatarUrl:string|null}
type ProfileEditResult = {profile:EditProfileView;canonicalProfilePath:string}
```

GET /me/Profile:200 EditProfileView; PATCH /me/Profile:200 ProfileEditResult. Theo ARCH, field vắng là giữ nguyên. gradeLevel:null bỏ chọn, bio:'' xóa bio; các field được gửi mới validate. GET edit model luôn trả đủ current fields; FE bình thường gửi các dirty fields. Nếu chỉ PATCH một field, resolve effective values từ user/Profile đã khóa, không dùng default rỗng ghi đè field vắng. Không nhận avatarUrl,file,points/role/status.400 validation normalizedfields,409username taken(bao gồm DELETED),401invalidsession,403notACTIVE/notowner. GET cũng check state/owner, không chỉ write. avatar là PUT /me/avatar riêng.

### Hợp đồng nền dùng nhất quán

envelope `ApiResponse<T> = {code:number,message:string,data:T}` khớp HTTP status, luôn có data kể cả null; lỗi không dùng ProblemDetail/businessCode chuỗi hay so message. HTTP 400 lỗi field; 401 thiếu/không còn Proof/phiên; 403 đúng phiên nhưng không đủ quyền hoặc trạng thái; 404 tài nguyên không tồn tại/không được tiết lộ; 409 conflict/stale; 410 token hết hạn; 429 cooldown; 503 maintenance/dịch vụ. Bảng từng luồng định nghĩa chính xác hơn. OAuth redirect/SSE không bọc JSON. Các path/do main DTO mới là đề xuất cho gen code, không là hợp đồng đã triển khai.

Nguồn FE auth/api còn cookie/memory/ProblemDetail cũ. Đích ADR: cả hai token localStorage, refresh body và rotation, JWT 1h/refresh 30d; cùng record và `AuthRecord.epoch` đã cụ thể hóa trong logout design. Không giữ hai cơ chế song song. SharedApi dùng BE origin, không auto-refresh login/reset/reactivate/logout và không retry mutation sau mất mạng không biết đã commit. Giữ generation/epoch bỏ response cũ; route theo AccessView từ DB, không tự nâng ACTIVE/APP. BANNED chỉ đi lane hạn chế; maintenance non-ADMIN theo FR hiện hành không tự by pass.

request có quyền ghi phải tái kiểm principal/sid/trạng thái/role/consent dưới owner transaction, không chỉ tin FE/JWT claim cũ. public read/one-time token commands dùng guard riêng được mô tả, không đòi user đang ACTIVE trước một lệnh chính là reactivate/reset BANNED. Lock thống nhất user → own ed token/session/Profile; nhiều user thì id tăng dần. Spring transactional method qua bean proxy khác hoặc TransactionTemplate, không self-invocation. ORM hydrate implicit; constructor chỉ khi thực sự new entity, không giả caller gọi constructor lúc select. Ghi bắt buộc đa module qua work flow chung transaction và service owner; không repository/SQL xuyên owner, không broker/event/@Async/outbox tự thêm. SSE sau commit, DB là nguồn thật; không rollback giả sau email/socket đã chạy.

Nguồn UI hiện hành: screen-inventory/routes/UI-KIT/DESIGN và artboard local đã liệt kê ở nguồn. component mới chỉ gh ép từ UI-KIT. Không thêm xác nhận, field, giới hạn thử hoặc lối vào nghiệp vụ không có nguồn. Loading/network retry/PENDING là state kỹ thuật được đánh dấu; chưa phải FR mới. Các test IMP trong tài liệu là tiêu ch í nghiệm thu tương lai, chưa chạy code/backend/DB trong lượt này.


## 6. Thứ tự thực thi và transaction

1. GET xác minh principal/sid/chủ ACTIVE rồi trả current edit model. Không lấy email/hash hoặc dữ liệu private không cần cho form.
2. PATCH chỉ bind các field cho phép. Khóa user → Profile, kiểm lại quyền/trạng thái, merge presence-aware fields, normalize bio/displayName và validate grade/username/độ dài/ký tự. invalid input không có mutation.
3. Gọi user.renameProfile và Profile.updateText hoặc constructor cho Profile mới. save/flush cùng transaction; unique index lower(username) là ràng buộc cuối cùng cho con current rename. Nếu save Profile lỗi sau user đổi tên, rollback cả hai.
4. commit trước khi trả ProfileEditResult với dữ liệu đã chuẩn hóa và canonicalProfilePath. FE merge username/displayName chỉ cho chủ đang giữ cùng epoch, giữ nguyên token/role/avatar; điều hướng tới username mới sau thành công.
5. avatar upload là command riêng, có PENDING/result riêng. Text save không upload ảnh lần nữa và không nhận URL tùy ý. Nếu avatar đã commit nhưng text save thất bại thì chỉ text rollback; không gọi toàn trang là một transaction storage+DB.
6. Hủy text form không ghi DB. Test Unicode và khoảng trắng theo BE authority; không thay đổi FR để khớp một prototype counter chưa được chốt.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    participant P as EditProfilePage
    participant API as UserApi
    participant H as SharedApi
    participant BE as Server
    participant T as AuthStore
    P->>API: editForm()
    API->>H: GET /api/v1/me/profile
    H->>BE: GET edit model
    BE-->>H:200 EditProfileView
    H-->>API: typed model
    API-->>P: form baseline
    P->>P: edit fields, track present dirty values
    P->>API: updateProfile(dirtyPatch)
    API->>H: PATCH /api/v1/me/profile
    H->>BE: submit allowed fields
    alt Commit succeeded
    BE-->>H:200 ProfileEditResult
    H-->>API: verified result
    API-->>P: normalized saved baseline
    P->>T: mergeIfEpoch(identity,epoch)
    P->>P: navigate canonicalProfilePath
    else Validation, conflict or unknown outcome
    BE-->>H:400,409,401,403 or network unknown
    H-->>API: typed field or transport error
    API-->>P: preserve draft and show error
    end
```

[![Sequence chi tiết](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. EditProfilePage mount authenticated, captureepoch/requestgeneration, ban/guest không tự render form private.

2. Feature API dùng no-target endpoint, source sharedauth cần mig rate AD R token/envelope.

3. Single Serverboundary, chỉ read whitelist fields.

4. data currentnormalized dùng in it form, không s ec ret.

5. Validate response trước form init, source lỗi data.errors.

6. Set username/displayName/bio/grade và avatar readonly, không reset draft khi response cũ.

7. Absent/null/value tách; grade bỏ chọn=null,bio xóa=empty; avatar PENDING riêng.

8. save không có targetId/role/avatarUrl, single-flight PENDING.

9. ExplicitJSONpresence, không JSON.stringify tất cả null mặc định.

10. Không auto retry network/5xx; refreshonce chỉ aut hrej ec t before command.

11. username/Profile cùng commit, normalizedfields và canonical path.

12. Không branch message, preserve numeric envelope.

13. Clear dirty fields đúng request, avatar giữ latest bởi command riêng.

14. Mergeusername/displayName và oauth hiện hành, giữ tokens/role và không đè login mới.

15. Chỉ sauacceptedepoch; đường username cũ không Alias re dir ec t.

16. Uniqueconflictrollback, authfailno-write; timeout không chứng minh rollback.

17. data.errors gắn đúng field, không exposeSQL Constraint/key/PII.

18. Không ro ute/successoptimistic, cancel chỉ bỏ text draft không rollback avatar đã commit.

<!-- sequence-steps:authored:end -->


## 8. Sequence server

```mermaid
sequenceDiagram
    autonumber
    participant C as ProfileController
    participant A as ProfileServiceImpl
    participant G as ProfileAccessGuard
    participant R as UserRepository
    participant P as ProfileRepository
    participant B as BioText
    participant U as User
    participant E as Profile
    participant M as ProfileEditMapper
    alt Read edit form
    C->>A: editForm(actor)
    A->>G: requireActiveSelf(actor)
    A->>R: findById(actor.userId)
    R-->>A: User
    A->>P: findByUserId(user.id)
    P-->>A: Optional Profile
    A->>M: editView(user,profile)
    M-->>A: EditProfileView
    A-->>C: EditProfileView
    else Save dirty fields
    C->>A: update(actor,PresencePatch)
    A->>R: findByIdForUpdate(actor.userId)
    R-->>A: managed current User
    A->>G: requireActiveSelf(actor)
    A->>P: findByUserId(user.id)
    P-->>A: Optional managed Profile
    A->>B: normalizeAndCount(effectiveBio)
    B-->>A: BioValue(normalized,count)
    A->>R: usernameExistsIgnoreCaseExcept(name,user.id)
    R-->>A: duplicate boolean
    break Effective fields invalid or username taken
    A-->>C: rollback and400 or409
    end
    A->>U: renameProfile(effectiveUsername,effectiveDisplayName)
    alt Profile exists
    A->>E: updateText(normalizedBio,effectiveGrade)
    else Missing Profile
    A->>E: new Profile(null,bio,grade,user)
    A->>P: save(profile)
    end
    A->>P: flush()
    A->>M: editResult(user,profile)
    M-->>A: ProfileEditResult
    A-->>C: result after successful commit
    end
```

[![Sequence chi tiết](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. GET/me/Profile không có targetId, actor verified từ security.

2. Kiểm sid/state/maintenance/policy thực tế qua user gate; Admin không sửa account khác.

3. Đọc current username/displayName, không serialize user entity.

4. Missing user/Profile xử lý rõ; entity hydrate implicit.

5. Profile optional: đọc avatar/bio/grade, không insert vì GET.

6. fallback null bio/grade/default avatar theo nguồn, không tạo Profile trùng.

7. mapper allowlist5field, bio null mapempty cho form, avatar chỉ hiển thị.

8. return username/displayName/bio/grade/avatarUrl đủ để dirty tracking.

9. Read response200, cache no-store per session.

10. Controller preserve absent/null/value, reject unknown avatar/role/points keys, validation data.errors.

11. transaction user lock trước Profile; không dùng form snapshot FE làm authority.

12. unknown reject401 trước mutation, role/state hiện hành dùng cho gate.

13. recheck sid/currentUser status sau lock, callback chưa thay entity.

14. Đọc Profile hiện tại dưới user lock, mọi avatar/edit cũng phải serialize cùng user lock.

15. Merge absent giữ giá trị hiện tại, không null overwrites vì deserialization.

16. Trim đầu/cuối rồi emoji/grapheme+newline count, whitespace-onlyempty, max155; live counter GAP001 tách riêng.

17. Input hiệu lực kết hợp present patch và DB, validate username/displayName/grade trước mutate.

18. precheck case-insensitive toàn user kể cả DELETED, loại trừ self; cuối cùng unique lower index chống race.

19. Nếu duplicate409, invalidfield400: no mutation, không đổi avatar/tokens.

20. Exception ra transaction proxy, data.errors field hoặc usernameconflict; không route canonical mới.

21. user method đề xuất giữ case username, trimdisplayName, không ghi Alias/history.

22. Managed Profile chỉ text/grade, giữ avatar đã upload độc lập.

23. constructor đúng source, không tự upload avatar hoặc tạo lại user.

24. Chỉ insert khi missing, user lock và uniqueFK ngăn2Profile.

25. flush user/Profile cùng tx; DBuniquelower race translate409 sau rollback ngoài fail ed tx.

26. mapper normalized fields và path/u/encodedUsername, không echo payload chưa normalize.

27. ProfileView đủ để refresh dirty baseline, path dựa username persisted.

28. Proxy commit trước200; failProfile/unique/commit rollback cả user/Profile, không notification/tokenrotate.

<!-- sequence-steps:authored:end -->


## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **12 nhánh E, 7 hậu điều kiện cuối**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

### SC-M02-003 — main event trace

| SC step | Actor/system | Hành vi nguồn | Input/output nguồn | Next | Căn cứ |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan chọn Sửa hồ sơ của mình. | U-LAN ACTIVE; username=lan_12, display_name=Lan, avatar=lan-old.png, bio="Thích Toán 📐", Lớp=11, tham gia=01/09/2026, điểm=150, badge đã đạt=B100; chưa đạt B300; đạt Ngôi sao tuần ở tuần vừa chốt; followers=2, following=2 | M2 | FR-M02-03.01 |
| M2 | SYSTEM | Hệ thống kiểm chính chủ và ACTIVE, trả trang sửa gồm bio, Lớp/Khối, avatar, username, display_name hiện có. | U-LAN ACTIVE; username=lan_12, display_name=Lan, avatar=lan-old.png, bio="Thích Toán 📐", Lớp=11, tham gia=01/09/2026, điểm=150, badge đã đạt=B100; chưa đạt B300; đạt Ngôi sao tuần ở tuần vừa chốt; followers=2, following=2; các giá trị trước sửa được điền theo dữ liệu hiện có | M3 | FR-M02-03.01, FR-M02-03.09, FR-M02-03.10, BR-M02-18, BR-M02-36 |
| M3 | ACT-002 | Lan nhập bio mới, có khoảng trắng đầu/cuối và một emoji. | bio nhập="  Thích Toán 📐  " | M4 | FR-M02-03.03 |
| M4 | SYSTEM | Hệ thống hiển thị số ký tự bio đã dùng; số dùng để nghiệm thu khi lưu được đếm sau trim, emoji/xuống dòng mỗi loại một ký tự. | bio chuẩn hóa="Thích Toán 📐", độ dài lưu=12; cách bộ đếm lúc đang gõ xử lý khoảng trắng chưa chốt, xem GAP-001 | M5 | FR-M02-03.03, FR-M02-03.11, FR-M02-03.13, BR-M02-04, BR-M02-33 |
| M5 | ACT-002 | Lan chọn Lớp 12, đổi username/display_name rồi gửi lưu. | bio="  Thích Toán 📐  "; Lớp=12; username mới=Lan_Nguyen; display_name="  Nguyễn Lan  " | M6 | FR-M02-03.02, FR-M01-03.15, FR-M01-03.16 |
| M6 | SYSTEM | Hệ thống kiểm lại chính chủ/ACTIVE, trim và kiểm bio ≤155, Lớp hợp lệ, username 3–20 ký tự cho phép và duy nhất không phân biệt hoa/thường kể cả tên DELETED; trim display_name, kiểm 1–50 ký tự và tập ký tự hợp lệ, cho trùng display_name. Lưu các giá trị hợp lệ và trả kết quả đã cập nhật; giữ nguyên avatar. Giải phóng username cũ ngay, không tạo Alias URL, không giới hạn số lần đổi. | U-LAN: bio=Thích Toán 📐 (12), Lớp 11→12, username lan_12→Lan_Nguyen giữ hoa/thường, display_name=Nguyễn Lan; /u/Lan_Nguyen là URL hiện hành; lan_12 được giải phóng | END:SUCCESS | FR-M02-03.02, FR-M02-03.04, FR-M02-03.05, FR-M02-03.06, FR-M02-03.07, FR-M02-03.08, FR-M02-03.09, FR-M02-03.10, FR-M02-03.11, FR-M02-03.12, FR-M02-03.13, FR-M02-03.14, FR-M02-03.15, BR-M02-04, BR-M02-09, BR-M02-10, BR-M02-18, BR-M02-33, BR-M02-35, BR-M02-36, FR-M01-03.05, FR-M01-03.06, FR-M01-03.07, FR-M01-03.10, FR-M01-03.11, FR-M01-03.12, FR-M01-03.13, FR-M01-03.14, FR-M01-03.15, FR-M01-03.16, BR-M01-36 |


### Mọi nhánh E, phản hồi tại điểm rẽ và đích cuối

| ID | Điều kiện nguồn | HTTP tại điểm rẽ / xử lý | Step nhánh đã đối chiếu | Terminal source/postcondition | Nguồn |
|---|---|---|---|---|---|
| E1 | Người yêu cầu khác chủ hồ sơ, kể cả Mod/Admin | 403 read | E1.1 | E1.1 REJECTED: Hệ thống từ chối sửa hồ sơ người khác; không có quyền gỡ bio bằng vai trò kiểm duyệt. Dữ liệu kết quả theo bước: Minh thao tác U-LAN hoặc Mod thao tác Lan; không cập nhật | FR-M02-03.10, BR-M02-36 |
| E2 | Tài khoản chủ hồ sơ không ACTIVE tại lần kiểm tra này | 403 read | E2.1 | E2.1 REJECTED: Hệ thống từ chối sửa thông tin hồ sơ. Dữ liệu kết quả theo bước: U-LAN BANNED/DEACTIVATED/DELETED; không sửa | FR-M02-03.09, BR-M02-18 |
| E3 | Người yêu cầu khác chủ hồ sơ, kể cả Mod/Admin | 403 write | E3.1 | E3.1 REJECTED: Hệ thống từ chối sửa hồ sơ người khác; không có quyền gỡ bio bằng vai trò kiểm duyệt. Dữ liệu kết quả theo bước: Minh thao tác U-LAN hoặc Mod thao tác Lan; không cập nhật | FR-M02-03.10, BR-M02-36 |
| E4 | Tài khoản chủ hồ sơ không ACTIVE tại lần kiểm tra này | 403 write | E4.1 | E4.1 REJECTED: Hệ thống từ chối sửa thông tin hồ sơ. Dữ liệu kết quả theo bước: U-LAN BANNED/DEACTIVATED/DELETED; không sửa | FR-M02-03.09, BR-M02-18 |
| E5 | Bio sau trim &gt;155 ký tự | 400 bio | E5.1 → E5.2 | M6 SUCCESS: Hệ thống kiểm lại chính chủ/ACTIVE, trim và kiểm bio ≤155, Lớp hợp lệ, username 3–20 ký tự cho phép và duy nhất không phân biệt hoa/thường kể cả tên DELETED; trim display_name, kiểm 1–50 ký tự và tập ký tự hợp lệ, cho trùng display_name. Lưu các giá trị hợp lệ và trả kết quả đã cập nhật; giữ nguyên avatar. Giải phóng username cũ ngay, không tạo Alias URL, không giới hạn số lần đổi. Dữ liệu kết quả theo bước: U-LAN: bio=Thích Toán 📐 (12), Lớp 11→12, username lan_12→Lan_Nguyen giữ hoa/thường, display_name=Nguyễn Lan; /u/Lan_Nguyen là URL hiện hành; lan_12 được giải phóng | FR-M02-03.04, BR-M02-04 |
| E6 | Lớp/Khối không thuộc 10/11/12 và không trống | 400 grade | E6.1 → E6.2 | M6 SUCCESS: Hệ thống kiểm lại chính chủ/ACTIVE, trim và kiểm bio ≤155, Lớp hợp lệ, username 3–20 ký tự cho phép và duy nhất không phân biệt hoa/thường kể cả tên DELETED; trim display_name, kiểm 1–50 ký tự và tập ký tự hợp lệ, cho trùng display_name. Lưu các giá trị hợp lệ và trả kết quả đã cập nhật; giữ nguyên avatar. Giải phóng username cũ ngay, không tạo Alias URL, không giới hạn số lần đổi. Dữ liệu kết quả theo bước: U-LAN: bio=Thích Toán 📐 (12), Lớp 11→12, username lan_12→Lan_Nguyen giữ hoa/thường, display_name=Nguyễn Lan; /u/Lan_Nguyen là URL hiện hành; lan_12 được giải phóng | FR-M02-03.06, BR-M02-09 |
| E7 | username sai độ dài hoặc ký tự | 400 username | E7.1 → E7.2 | M6 SUCCESS: Hệ thống kiểm lại chính chủ/ACTIVE, trim và kiểm bio ≤155, Lớp hợp lệ, username 3–20 ký tự cho phép và duy nhất không phân biệt hoa/thường kể cả tên DELETED; trim display_name, kiểm 1–50 ký tự và tập ký tự hợp lệ, cho trùng display_name. Lưu các giá trị hợp lệ và trả kết quả đã cập nhật; giữ nguyên avatar. Giải phóng username cũ ngay, không tạo Alias URL, không giới hạn số lần đổi. Dữ liệu kết quả theo bước: U-LAN: bio=Thích Toán 📐 (12), Lớp 11→12, username lan_12→Lan_Nguyen giữ hoa/thường, display_name=Nguyễn Lan; /u/Lan_Nguyen là URL hiện hành; lan_12 được giải phóng | FR-M01-03.05, FR-M01-03.15 |
| E8 | username trùng tên tài khoản khác kể cả DELETED | 409 username taken | E8.1 → E8.2 | M6 SUCCESS: Hệ thống kiểm lại chính chủ/ACTIVE, trim và kiểm bio ≤155, Lớp hợp lệ, username 3–20 ký tự cho phép và duy nhất không phân biệt hoa/thường kể cả tên DELETED; trim display_name, kiểm 1–50 ký tự và tập ký tự hợp lệ, cho trùng display_name. Lưu các giá trị hợp lệ và trả kết quả đã cập nhật; giữ nguyên avatar. Giải phóng username cũ ngay, không tạo Alias URL, không giới hạn số lần đổi. Dữ liệu kết quả theo bước: U-LAN: bio=Thích Toán 📐 (12), Lớp 11→12, username lan_12→Lan_Nguyen giữ hoa/thường, display_name=Nguyễn Lan; /u/Lan_Nguyen là URL hiện hành; lan_12 được giải phóng | FR-M01-03.06, FR-M01-03.15 |
| E9 | Display_name sau trim rỗng hoặc &gt;50 ký tự | 400 displayName length | E9.1 → E9.2 | M6 SUCCESS: Hệ thống kiểm lại chính chủ/ACTIVE, trim và kiểm bio ≤155, Lớp hợp lệ, username 3–20 ký tự cho phép và duy nhất không phân biệt hoa/thường kể cả tên DELETED; trim display_name, kiểm 1–50 ký tự và tập ký tự hợp lệ, cho trùng display_name. Lưu các giá trị hợp lệ và trả kết quả đã cập nhật; giữ nguyên avatar. Giải phóng username cũ ngay, không tạo Alias URL, không giới hạn số lần đổi. Dữ liệu kết quả theo bước: U-LAN: bio=Thích Toán 📐 (12), Lớp 11→12, username lan_12→Lan_Nguyen giữ hoa/thường, display_name=Nguyễn Lan; /u/Lan_Nguyen là URL hiện hành; lan_12 được giải phóng | FR-M01-03.12, FR-M01-03.13, FR-M01-03.16 |
| E10 | Display_name có ký tự không cho phép | 400 displayName characters | E10.1 → E10.2 | M6 SUCCESS: Hệ thống kiểm lại chính chủ/ACTIVE, trim và kiểm bio ≤155, Lớp hợp lệ, username 3–20 ký tự cho phép và duy nhất không phân biệt hoa/thường kể cả tên DELETED; trim display_name, kiểm 1–50 ký tự và tập ký tự hợp lệ, cho trùng display_name. Lưu các giá trị hợp lệ và trả kết quả đã cập nhật; giữ nguyên avatar. Giải phóng username cũ ngay, không tạo Alias URL, không giới hạn số lần đổi. Dữ liệu kết quả theo bước: U-LAN: bio=Thích Toán 📐 (12), Lớp 11→12, username lan_12→Lan_Nguyen giữ hoa/thường, display_name=Nguyễn Lan; /u/Lan_Nguyen là URL hiện hành; lan_12 được giải phóng | FR-M01-03.14, FR-M01-03.16 |
| E11 | Actor chọn bỏ trống bio và bỏ chọn Lớp đã đặt | 200 bio empty/grade null | E11.1 → E11.2 | E11.2 SUCCESS: Hệ thống kiểm lại chính chủ/ACTIVE, trim bio toàn khoảng trắng thành trống, nhận việc bỏ chọn Lớp; kiểm tên hợp lệ và lưu hồ sơ không có bio/Lớp. Không tự điền lại theo năm học hoặc theo Lớp trên bài. Dữ liệu kết quả theo bước: bio="    "→""; Lớp=trống; username/display_name hợp lệ giữ nguyên; bio không hiển thị | FR-M02-03.05, FR-M02-03.07, FR-M02-03.12, FR-M02-03.14, BR-M02-09, BR-M02-33, FR-M02-03.08, FR-M02-03.09, FR-M02-03.10, FR-M02-03.11, FR-M02-03.15, BR-M02-05, BR-M02-10, BR-M02-35 |
| E12 | Bio có xuống dòng, display_name trùng tên người khác nhưng hợp lệ | 200 multiline/duplicate displayName | E12.1 | E12.1 SUCCESS: Hệ thống đếm mỗi emoji/xuống dòng một ký tự sau trim, chấp nhận display_name trùng, lưu thay đổi hợp lệ. Dữ liệu kết quả theo bước: bio="A&lt;br&gt;📐" dài 3; display_name=Nguyễn Lan đã có ở người khác; username vẫn duy nhất | FR-M02-03.02, FR-M02-03.11, FR-M02-03.13, BR-M02-33, FR-M01-03.07, FR-M01-03.16 |


### Tất cả hậu điều kiện cuối nguồn

| Terminal | Result | Postcondition nguyên nghĩa từ nguồn |
|---|---|---|
| M6 | SUCCESS | Hệ thống kiểm lại chính chủ/ACTIVE, trim và kiểm bio ≤155, Lớp hợp lệ, username 3–20 ký tự cho phép và duy nhất không phân biệt hoa/thường kể cả tên DELETED; trim display_name, kiểm 1–50 ký tự và tập ký tự hợp lệ, cho trùng display_name. Lưu các giá trị hợp lệ và trả kết quả đã cập nhật; giữ nguyên avatar. Giải phóng username cũ ngay, không tạo Alias URL, không giới hạn số lần đổi. Dữ liệu kết quả theo bước: U-LAN: bio=Thích Toán 📐 (12), Lớp 11→12, username lan_12→Lan_Nguyen giữ hoa/thường, display_name=Nguyễn Lan; /u/Lan_Nguyen là URL hiện hành; lan_12 được giải phóng |
| E1.1 | REJECTED | Hệ thống từ chối sửa hồ sơ người khác; không có quyền gỡ bio bằng vai trò kiểm duyệt. Dữ liệu kết quả theo bước: Minh thao tác U-LAN hoặc Mod thao tác Lan; không cập nhật |
| E2.1 | REJECTED | Hệ thống từ chối sửa thông tin hồ sơ. Dữ liệu kết quả theo bước: U-LAN BANNED/DEACTIVATED/DELETED; không sửa |
| E3.1 | REJECTED | Hệ thống từ chối sửa hồ sơ người khác; không có quyền gỡ bio bằng vai trò kiểm duyệt. Dữ liệu kết quả theo bước: Minh thao tác U-LAN hoặc Mod thao tác Lan; không cập nhật |
| E4.1 | REJECTED | Hệ thống từ chối sửa thông tin hồ sơ. Dữ liệu kết quả theo bước: U-LAN BANNED/DEACTIVATED/DELETED; không sửa |
| E11.2 | SUCCESS | Hệ thống kiểm lại chính chủ/ACTIVE, trim bio toàn khoảng trắng thành trống, nhận việc bỏ chọn Lớp; kiểm tên hợp lệ và lưu hồ sơ không có bio/Lớp. Không tự điền lại theo năm học hoặc theo Lớp trên bài. Dữ liệu kết quả theo bước: bio="    "→""; Lớp=trống; username/display_name hợp lệ giữ nguyên; bio không hiển thị |
| E12.1 | SUCCESS | Hệ thống đếm mỗi emoji/xuống dòng một ký tự sau trim, chấp nhận display_name trùng, lưu thay đổi hợp lệ. Dữ liệu kết quả theo bước: bio="A&lt;br&gt;📐" dài 3; display_name=Nguyễn Lan đã có ở người khác; username vẫn duy nhất |


## 10. Kiểm thử nghiệm thu dự kiến

| ID | Điều kiện / trigger | Kỳ vọng cần kiểm khi code |
|---|---|---|
| IMP-01 | Race username differing only case, target DELETED name | DBunique lower, loser409rollbackbothUser/Profile |
| IMP-02 | Bio155/156 emoji newline/space | Normalize/countauthority, allowempty, counterliveGAP001notfakeapproved |
| IMP-03 | Ownsameusername/case change and old name reuse | Excludeownid, preserve case, oldfreednoalias |
| IMP-04 | DisplayNameUnicode,allowedpunctuation,duplicate | 1–50valid,duplicate allowed |
| IMP-05 | SaveProfilefailafterUserrename | Rollbackboth, noAvatarwrite |
| IMP-06 | Avatarindependentandcancel | NoarbitraryURLfield, canceltextnotdeletecommittedasset |


Bao gồm reverse trace: field response phải đến từ projection/entity/owner DTO mô tả tại §4–6; không serialize user entity. Chạy lock/rollback bằng PostgreSQL integration khi triển khai; test UI cả hai theme/keyboard. Những ca trên chưa chạy runtime trong lần tài liệu.

### Acceptance bổ sung revision2 (chưa chạy runtime)

| ID | Trigger | Kỳ vọng |
|---|---|---|
| R2-01 | Presence matrix | Absent giữ,grade nullclear,bioemptyclear;null identityreject |
| R2-02 | Concurrent uniqueness | Case-insensitive cả DELETED, DBindexlastline, rollbackUser/Profile409 |
| R2-03 | Unicode fixtures | EmojiZWJ,CRLF,spaces boundaries155/156 consistent save;live GAP giữ |
| R2-04 | Missing Profile race | Userlock serialize avatar/edit, tạo đúng1Profile, text không đè avatar |
| R2-05 | epoch and read latency | GET cũ không đè draft, save cũ không đè new aut h |
| R2-06 | Mixed avatar/text outcome | Textfail không undo avatar; không gửi lại file khi save text |

## 11. Quyết định, dependency và đánh đổi

DR-BIO-COUNTER/GAP-SC-M02-001 chỉ còn về số hiển thị lúc đang gõ có trim khoảng trắng hay không. save contract đã rõ; đề xuất live counter dùng cùng normalization nhưng chưa coi là đã được duyệt. unique lower index và Unicode helper là việc code/migration cần làm. PATCH theo ARCH giữ field vắng; hai tab sửa cùng field vẫn có thể last-writer-wins vì nguồn chưa chốt versioning. avatar độc lập giữ đúng SC-M02-003 không đổi ảnh; đánh đổi là trang không có save-all atomic với external storage.

Các method do main mới cần thêm khi code và phải kiểm invariant tại caller/transaction, không có nghĩa getter/setter hiện tại đã bảo đảm nghiệp vụ. JPA association helpers có thể initialize LAZY collection; tránh hydrate toàn bộ sessions/consents/foreign graph chỉ để cập nhật một row.

## 12. QA và bàn giao revision2

Ngày07/12/2026, thiết kế rà riêng luồng theo skill: owner/caller/method, typed DTO, query/lock, constructor hoặc managed mutation, response mapping và failure path. Một design.md cùng SVG; không tạo c hương báo cáo. Các method/DTO/schema mới là đề xuất, chưa triển khai ứng dụng. Giữ nguyên approval source và quyết định mở ở §11; không tự đóng GAP để tích check list. Acceptance IMP/R2 là tiêu ch í tương lai, chưa chạy backend/DB/provider runtime.

### snapshot nguồn đã đối chiếu

| source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M02.md` | e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e |
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/scenarios/M02/SC-M02.md` | e48d33cc37e887bf6732343783973402b9bf5960c0beb38646ed5cba659f5203 |
| `source/backend/src/main/java/vn/ishare/user/entity/Profile.java` | 195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969 |

### Kiểm chứng artifact

- Mermaid render/--check pass: 2class +2sequence, 4SVG.
- Authored walkthrough --check --require-author ed pass; các bước khớp message numbering.
- Đã kiểm 36tham chiếu:0link hỏng. Preview toàn bộ SVG luồng trên nền tối, nền trắng không cắt khung; mở SVG gốc để zoom bản server nhiều participant.
- 6ca IMP và6ca R2 là nghiệm thu dự kiến, chưa phải runtime pass. Checklist ghi hoàn tất soạn/tự review, user review PENDING; source quyết định ở §11 giữ nguyên.

### Kết quả rà chéo toàn module

Ngày07/12/2026: toàn module `user` đã qua `render_mermaid.py --check` với54Mermaid/54SVG và `sync_sequence_steps.py --check --require-authored` với31sequence. Riêng luồng này: 2class/2sequence; số message theo từng sequence là 18, 28. Đã đối chiếu đường dẫn, owner/caller/method, ranh giới mutation/commit và source exceptions/AUT. Chưa chạy application runtime.
