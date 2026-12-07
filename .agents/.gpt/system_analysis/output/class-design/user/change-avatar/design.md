# Thay avatar và dọn ảnh tải lên cũ — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026 — revision2. owner `user` / Thành viên 1; một `design.md` cuối cùng, không phải c hương báo cáo. Chữ ký, API, field/migration mới ghi rõ là đề xuất, không khẳng định source đã triển khai.

<!-- user-flow:change-avatar revision:2 -->

## 1. Phạm vi, nguồn và trạng thái

Chính chủ ACTIVE chọn JPEG/PNG/WebP không quá 5 MB, lưu ảnh gốc, gán avatar mới, rồi xóa ảnh đã tải lên trước đó. UI chỉ hiển thị hình tròn; không cắt hoặc thay đổi kích thước ảnh gốc được lưu. Không có chức năng Gỡ ảnh và không xóa tài nguyên avatar mặc định dùng chung. FileStorage đã có, nhưng ownership, metadata và compensation thuộc user caller; xem các thay đổi schema đề xuất ở §11.

Nguồn nghiệp vụ: FR-M01 v1.10 và FR-M02 v1.6 đã chốt; US-M01/US-M02 và SC-M01/SC-M02 giữ nguyên trạng thái chờ duyệt/đang soạn trong checkout. ARCH v0.11 và ADR-001/002/003 chi phối kỹ thuật. Phạm vi của tài liệu này không phê duyệt các nguồn hoặc tự đóng GAP. Module mới theo PLAN-002; mọi thành phần ngoài user qua service owner. Các đường chỉ đọc/continuation không tự trở thành work flow ghi.

- [FR-M02.md](../../../../../../../docs/specs/fr/FR-M02.md)
- [SC-M02.md](../../../../../../../docs/specs/scenarios/M02/SC-M02.md)
- [US-M02.md](../../../../../../../docs/specs/us/US-M02.md)
- [FileStorage.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FileStorage.java)
- [StoredFile.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/storage/StoredFile.java)
- [UploadPolicy.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/storage/UploadPolicy.java)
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
| AvatarUpload Chọn ảnh/file | in/sub | AvatarService.change(userId,file):AvatarChangeView; user owns reference, common storage owns provider transport |
| Avatarpreview/PENDING/error | out | Gán URL sau commit, hình tròn CSS; PENDING old cleanup được phản ánh, không thay new ảnh bằng default khi backend cleanup fail |


## 3. Thiết kế client và UI trace

SCR-M02-03 chỉ Chọn ảnh, không Gỡ ảnh hoặc cropdialog. UIcircular pre view không biến đổi original bytes. AcceptedJPEG/PNG/WebP≤5MB; declineGIF kể cả ảnh động. Progress/PENDING cleanup là tech nical state đề xuất cần review, không add business con trol.

| owner/state typed | Nguồn/init | Event/update/reset và consumer |
|---|---|---|
| file:file\|null,previewURL:string\|null | null | objectURL để pre view, revokeonreplace/unmount; giữ file memory only |
| uploadPending:boolean,epoch:string,error:ApiError\|null | false/session/null | khóa đổi ảnh lặp, response cũ không merge avatar vào login mới |
| result:AvatarChangeView\|null | serverack | old cleanup PENDING không show toàn luồng SUCCESS; text form khác giữ nguyên |


```mermaid
classDiagram
    direction TB
    namespace View {
      class AvatarUploadAction {
        +chooseButton AvatarUpload
        +preview Avatar
        +progress Text
        +error InlineAlert
        -pending boolean
        -requestEpoch number
        -fieldErrors FieldError[]
        -view AvatarChangeView
        -input AvatarMultipart
        +onChooseImage() Promise~void~
      }
    }
    namespace API {
      class UserApi {
        +changeAvatar(input) Promise~AvatarChangeView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace State {
      class AvatarChangeView {
        +avatarUrl string
        +oldAssetCleanup CleanupState
      }
      class AuthStore {
        +mergeIfEpoch(snapshot,epoch) void
      }
      class AccessRouter {
        +resolve(access,next) void
      }
    }
    AvatarUploadAction --> UserApi
    UserApi --> SharedApi
    AvatarUploadAction --> AvatarChangeView
    AvatarUploadAction --> AuthStore
    AvatarUploadAction --> AccessRouter
```

[![Class diagram client](diagrams/client-classes.svg)](diagrams/client-classes.svg)


## 4. Thiết kế server, dữ liệu và query

`AvatarController` → `AvatarServiceImpl` là coordinator không bao transaction dài. `ImageValidator.validateOriginal` kiểm dung lượng tối đa 5 × UploadPolicy.MB = 5.000.000 byte và nội dung thực sự là JPEG/PNG/WebP; MIME do client khai báo không đủ chứng minh. Core `UploadPolicy` chỉ kiểm declared MIME nên phải bổ sung kiểm nội dung ở caller. FileStorage.store giữ nguyên ảnh gốc, không crop/resize vì UI hiển thị tròn.

`AvatarWriteTx.replace(userId,newAsset)` là bean transactional riêng: khóa user rồi Profile, kiểm lại chủ/sid/ACTIVE sau khi upload. Profile.replaceAvatar gán URL và metadata mới, đồng thời lưu metadata ảnh cũ đang chờ xóa; save trong cùng transaction và trả snapshot ảnh cũ. Không sửa tên, bio hoặc grade.

source Profile hiện chỉ có avatarUrl. Đề xuất bổ sung `avatarAsset` JSONB chứa toàn bộ StoredFile và `pendingAvatarCleanup` JSONB chứa danh sách StoredFile chờ xóa. StoredFile có url/publicId/resourceType/bytes/contentType/originalName; core yêu cầu giữ publicId cùng resourceType khi delete. Không suy publicId tùy tiện từ URL. Ảnh legacy thiếu metadata cần inventory hoặc hỗ trợ resolve từ storage owner, không được delete dựa vào dữ liệu đoán.

Sau commit gọi FileStorage.delete(oldAsset) cho ảnh cũ thuộc user; không gọi với default asset. Thành công thì AvatarWriteTx.ackCleanup bỏ đúng cặp publicId/resourceType khỏi PENDING list. delete thất bại giữ PENDING metadata bền và trả PENDING, không đổi lại avatar cũ hoặc báo DB rollback giả. Upload thành công nhưng DB ghi thất bại thì chỉ compensation-delete ảnh mới, giữ reference và file cũ. compensation thất bại cần vết repair có kiểm soát; policy retention/repair còn phải review.

Đây là migration đề xuất, không phải field đã có trong source. FR thành công đầy đủ đòi ảnh cũ đã được xóa; PENDING chỉ là kết quả kỹ thuật chưa hoàn tất cleanup. Không tự tạo lịch retry hoặc AUT mới khi nguồn AUT-M02-001 chưa quy định.

```mermaid
classDiagram
    direction TB
    namespace HTTP {
      class AvatarController {
        +change(principal,file) ApiResponse~AvatarChangeView~
      }
    }
    namespace Service {
      class AvatarService {
        <<interface>>
        +change(actor,file) AvatarChangeView
      }
      class AvatarServiceImpl {
        +change(actor,file) AvatarChangeView
      }
      class AvatarWriteTx {
        +replace(actor,newAsset) AvatarReplacement
        +claimCleanup(userId,key) CleanupClaim
        +ackCleanup(userId,key,claim) void
      }
      class ImageValidator {
        +validateOriginal(file,policy) ValidatedOriginal
      }
      class FileStorage {
        +store(file,policy,folder) StoredFile
        +delete(asset) void
      }
    }
    namespace Repositories {
      class UserRepository {
        +findByIdForUpdate(id) Optional~User~
      }
      class ProfileRepository {
        +findByUserId(id) Optional~Profile~
        +saveAndFlush(profile) Profile
      }
    }
    namespace Entities {
      class Profile {
        +avatar String
        +avatarAsset StoredFile proposed
        +pendingAvatarCleanup StoredFile[] proposed
        +replaceAvatar(asset) AvatarReplacement
      }
      class StoredFile {
        +url String
        +publicId String
        +resourceType String
        +bytes long
        +contentType String
        +originalName String
      }
    }
    AvatarController --> AvatarService
    AvatarServiceImpl ..|> AvatarService
    AvatarServiceImpl --> ImageValidator
    AvatarServiceImpl --> FileStorage
    AvatarServiceImpl --> AvatarWriteTx
    AvatarWriteTx --> UserRepository
    AvatarWriteTx --> ProfileRepository
    ProfileRepository --> Profile
    Profile o-- StoredFile
    class ProfileAccessGuard {
      +requireActiveSelf(actor) void
    }
    AvatarServiceImpl --> ProfileAccessGuard
    AvatarWriteTx --> ProfileAccessGuard
```

[![Class diagram server](diagrams/server-classes.svg)](diagrams/server-classes.svg)


### Hợp đồng chi tiết revision2 — dùng để gen code

| owner / typed method | Persistence / error semantics |
|---|---|
| AvatarService/Impl.change(actor:CurrentUser,file:MultipartFile):AvatarChangeView | Coordinator không @transactional bao provider; pre flight→validate→store→replaceTx→delete/ack |
| AvatarWriteTx.replace(actor,newAsset:StoredFile):AvatarReplacement | Userlock→gate→Profile; createProfile nếu thiếu; saveURL+fullasset+PENDING old cùng tx, return sau commit |
| AvatarWriteTx.claimCleanup(userId,key):CleanupClaim? | Recheckpending/notcurrent; du ra ble claim đề xuất để không delete current và sử lý2request đồng thời |
| AvatarWriteTx.ackCleanup(userId,key,claim):void | Tx nhỏ xóa đúng PENDING key, không tác động avatar hiện hành hoặc text fields |
| ImageValidator.validateOriginal(file,UploadPolicy):ValidatedOriginal | Kiểm content ảnh thật ở caller; Upload Policy core chỉ dec lare dM IM E, không magic byte/de code verification |
| FileStorage.store(file,policy,folder):StoredFile / delete(StoredFile):void | source thật ở common/service/interfaces; Cloudinary a da pter không authorization/cleanup thay caller |

source hiện tại StoredFile(url,publicId,resourceType,bytes,contentType,originalName); UploadPolicy.MB=1_000_000, IMAGE_TYPES=JPEG/PNG/WebP. Không đoán publicId từ URL, resourceType phải là image cho avatar dù core store auto accept vi de o/raw metadata. validateOriginal không đổi byte s;contentType canonical phải khớp file thật. Cần image in spec ti on đủ JPEG/PNG/WebP và bounded m em ory; chưa có im pl em ent at i one n code r/de code r để khẳng định đã chạy. Foldertrustedserver và metadata ownership ở user, không FE target.

Profile mới=newProfile(asset.url,null,null,user) rồi at tac h metadata; existingProfile.replaceAvatar chỉ đổi field ảnh. avatarAsset/pendingCleanup/claim là migration đề xuất, Profile hiện chỉ avatarUrl; source không tự đủ AUT-M02-001. old default asset không own ed nên NO T_NEEDED. legacy URL thiếu metadata chưa thể hứa xóa đúng object. Mọi as sign phải dùng new unique a sse t key và cấm reactivate/re use key đã claimed delete; check-not-current rồi thảlock không tự đủ chống TO C TO U nếu key được tái gán.

**Crash/commit uncertainty:** upload response/DB commit lỗi không luôn là rollback. Chỉ compensation delete khi biết write đã rollback và a sse t không current; unknown để r ec on cile, giữ r ep ai r metadata đề xuất. Cr as h sau store trước per s is t metadata có thể orph an vì core không id em po ten cy key transaction; phải inventory/recoverypolicyDR-ASSET-FAILURE, không claim đã giải quyết mọi cr as h bằng PENDING list. Deletenotfoundsourceidempotent, ack fail có thể re delete cùng key an toàn nếu no re use. Không thêm lịch retry/AUT mới chưa chốt.

Trade-off: sau commit delete old giữ D Br e fe rence an toàn nhưng cần PENDING r ep ai r; delete old trước commit có thể mất ảnh khi transaction rollback, không chọn. TypedPENDINGminh bạch partial completion, không đồng nhất FR“ảnh cũ đã xóa”với chỉ upload thành công.

## 5. HTTP, DTO và guard

```typescript
type AvatarChangeView = {avatarUrl:string;oldAssetCleanup:'DONE'|'NOT_NEEDED'|'PENDING'}
```

PUT /me/avatar multipart file, principalself.200Avatar change view sau khi đặt ảnh mới commit; DONE/NOT_NEEDED thỏa cleanup FR, PENDING partial delivery tech nical proposal chờ review.400missing file,413>5,000,000 bytes,415notJPEG/PNG/WebP(content verified),401guest,403notACTIVE/owner,503storageunavailablebeforeDBcommit. Không nhận publicId/resourceType client để delete;full StoredFile chỉ internal. GET/me/Profile trả URL không provider secrets. AUT-M02-001ngay trong command không tự đặt retry timer/hạn mới.

### Hợp đồng nền dùng nhất quán

envelope `ApiResponse<T> = {code:number,message:string,data:T}` khớp HTTP status, luôn có data kể cả null; lỗi không dùng ProblemDetail/businessCode chuỗi hay so message. HTTP 400 lỗi field; 401 thiếu/không còn Proof/phiên; 403 đúng phiên nhưng không đủ quyền hoặc trạng thái; 404 tài nguyên không tồn tại/không được tiết lộ; 409 conflict/stale; 410 token hết hạn; 429 cooldown; 503 maintenance/dịch vụ. Bảng từng luồng định nghĩa chính xác hơn. OAuth redirect/SSE không bọc JSON. Các path/do main DTO mới là đề xuất cho gen code, không là hợp đồng đã triển khai.

Nguồn FE auth/api còn cookie/memory/ProblemDetail cũ. Đích ADR: cả hai token localStorage, refresh body và rotation, JWT 1h/refresh 30d; cùng record và `AuthRecord.epoch` đã cụ thể hóa trong logout design. Không giữ hai cơ chế song song. SharedApi dùng BE origin, không auto-refresh login/reset/reactivate/logout và không retry mutation sau mất mạng không biết đã commit. Giữ generation/epoch bỏ response cũ; route theo AccessView từ DB, không tự nâng ACTIVE/APP. BANNED chỉ đi lane hạn chế; maintenance non-ADMIN theo FR hiện hành không tự by pass.

request có quyền ghi phải tái kiểm principal/sid/trạng thái/role/consent dưới owner transaction, không chỉ tin FE/JWT claim cũ. public read/one-time token commands dùng guard riêng được mô tả, không đòi user đang ACTIVE trước một lệnh chính là reactivate/reset BANNED. Lock thống nhất user → own ed token/session/Profile; nhiều user thì id tăng dần. Spring transactional method qua bean proxy khác hoặc TransactionTemplate, không self-invocation. ORM hydrate implicit; constructor chỉ khi thực sự new entity, không giả caller gọi constructor lúc select. Ghi bắt buộc đa module qua work flow chung transaction và service owner; không repository/SQL xuyên owner, không broker/event/@Async/outbox tự thêm. SSE sau commit, DB là nguồn thật; không rollback giả sau email/socket đã chạy.

Nguồn UI hiện hành: screen-inventory/routes/UI-KIT/DESIGN và artboard local đã liệt kê ở nguồn. component mới chỉ gh ép từ UI-KIT. Không thêm xác nhận, field, giới hạn thử hoặc lối vào nghiệp vụ không có nguồn. Loading/network retry/PENDING là state kỹ thuật được đánh dấu; chưa phải FR mới. Các test IMP trong tài liệu là tiêu ch í nghiệm thu tương lai, chưa chạy code/backend/DB trong lượt này.


## 6. Thứ tự thực thi và transaction

1. Xác thực principal và kiểm quyền ban đầu trước upload; kiểm file theo dung lượng và nội dung, không tin filename/MIME hoặc publicId từ client.
2. Gọi FileStorage.store ngoài transaction ghi user. Nhận StoredFile đầy đủ để quản lý ownership và xóa về sau; ảnh gốc được giữ nguyên.
3. Gọi AvatarWriteTx.replace qua bean proxy: khóa user → Profile, kiểm lại sid/ACTIVE. Nếu đã logout/deactivate trong lúc upload thì reject và compensation ảnh mới. Nếu chưa có Profile thì construct một Profile đúng owning user. Gán URL, metadata mới và PENDING ảnh cũ trong cùng transaction.
4. DB rollback: chỉ xóa ảnh mới, không đụng ảnh cũ. DB commit: xóa ảnh cũ bên ngoài DB transaction; thành công thì ack đúng asset key trong transaction nhỏ. Nếu provider lỗi, giữ avatar mới đã commit và PENDING metadata để xử lý tiếp, không trả một kết quả rollback giả.
5. Với hai upload đồng thời, khóa Profile tuần tự hóa thay reference. Các asset A → B → C được xử lý theo asset key, không xóa C đang được dùng. Trước cleanup phải bảo đảm asset cũ không còn là current reference và provider không tái sử dụng object key cho ảnh khác.
6. FE chỉ merge avatarUrl nếu epoch còn đúng, hủy objectURL pre view và giữ nguyên text form. Hủy sửa text không khôi phục ảnh đã được command avatar commit.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    participant U as Chủ hồ sơ
    participant P as AvatarUploadAction
    participant API as UserApi
    participant H as SharedApi
    participant S as Server
    participant T as AuthStore
    U->>P: Chọn file avatar
    P->>P: validate size/type and preview objectURL
    P->>API: changeAvatar(file)
    API->>H: multipart PUT no manual boundary
    H->>S: PUT /api/v1/me/avatar
    alt DB avatar committed
    S-->>H:200 AvatarChangeView
    H-->>API: typed committed result
    API-->>P: avatarUrl and cleanupstate
    P->>T: mergeIfEpoch(avatar,epoch)
    P->>P: revoke preview and reset file input
    else Rejection, provider failure or unknown
    S-->>H:400,413,415,401,403,503 or unknown
    H-->>API: typed failure
    API-->>P: show error or reconcile state
    end
```

[![Sequence chi tiết](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Thao tác nằm trên EditProfilePage; lệnh đổi avatar độc lập với việc lưu các trường chữ.

2. FE chỉ precheck UX, không chứng minh ảnh hợp lệ; lưu file và previewURL tạm.

3. Single-flight PENDING, snapshotEpoch/requestId, không xóa file gốc/crop.

4. Browser dùng FormData và tự đặt Content-Type boundary, không JSON avatarUrl hoặc publicId.

5. VerifiedBearerSnapshot, no auto retry unknown upload.

6. URL new và cleanup state là committed view, không hứa physical cleanup xong nếu PENDING.

7. Numeric envelope, validation data.errors, giữ partial state.

8. apply nếu epoch hiện hành, giữ dirty text draft.

9. Không đè tokens/name/role hoặc login mới, không reload form xóa text draft.

10. Sau khi nhận kết quả hợp lệ hoặc unmount, thu hồi object URL, không undo avatar vì cancel text.

11. Ảnh sai định dạng/provider precommit không đổi DB; unknown commit không suy rollback.

12. Không retry PUT tự động sau provider uncertainty, không giữ publicId trên FE để delete.

13. Giữ current known URL, người dùng recheck model kết quả chưa rõ, không khẳng định ảnh cũ đã xóa.

<!-- sequence-steps:authored:end -->


## 8. Sequence server

```mermaid
sequenceDiagram
    autonumber
    participant C as AvatarController
    participant A as AvatarServiceImpl
    participant G as ProfileAccessGuard
    participant V as ImageValidator
    participant S as FileStorage
    participant T as AvatarWriteTx
    participant R as UserRepository
    participant P as ProfileRepository
    participant E as Profile
    C->>A: change(actor,file)
    A->>G: requireActiveSelf(actor)
    A->>V: validateOriginal(file,avatarPolicy)
    V-->>A: ValidatedOriginal
    A->>S: store(file,policy,ownedFolder)
    S-->>A: StoredFile
    A->>T: replace(actor,newAsset)
    T->>R: findByIdForUpdate(actor.userId)
    R-->>T: managed User
    T->>G: requireActiveSelf(actor)
    T->>P: findByUserId(userId)
    P-->>T: Optional managed Profile
    T->>E: replaceAvatar(newAsset)
    T->>P: saveAndFlush(profile)
    alt Definite rollback
    T-->>A: rolled-back replacement failure
    A->>S: delete(newAsset)
    else Commit confirmed
    T-->>A: AvatarReplacement after commit
    opt Previous owned asset pending
    A->>T: claimCleanup(userId,oldAssetKey)
    T-->>A: CleanupClaim or no-op
    opt Cleanup claim granted
    A->>S: delete(oldStoredFile)
    S-->>A: deleted or provider exception
    opt Provider deletion confirmed
    A->>T: ackCleanup(userId,key,claim)
    end
    end
    end
    A-->>C: AvatarChangeView
    else Commit result unknown
    T-->>A: uncertain commit result
    A-->>C: safe uncertain outcome
    end
```

[![Sequence chi tiết](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Multipart chỉ file, actor verified, không publicId/URL/target account từ client.

2. Preflight reject trước external upload, Admin không được đổi avatar người khác.

3. Kiểm<=5_000_000byte và act ual JPEG/PNG/WebP, không dựa filename/declaredMIME.

4. Không c ro p/resize/reencode; MIMEcanonical khớp thực tế, falseimage/GIFreject415 trước store.

5. common.service.interfaces.FileStorage.store ngoài user write tx, policy=newUploadPolicy(5MB,IMAGE_TYPES), folder từ server.

6. Cloudinary core kiểm dec lar ed type/size và metadata, owner phải a sse rt resourceType=image; giữ publicId+resourceType đúng record.

7. Gọi be an p ro xy AvatarWriteTx, không self-invocation, mở transaction ngắn sau provider.

8. Serialize user với edit/deactivate/purge/avatar, recheckauthority sau upload.

9. unknown/state/sidchangedreject trước at tac h newAsset; dữ liệu trả provider không tự cấp quyền.

10. CurrentDBsid/state/maintenance/consentgates, không tin pre flight cũ.

11. Đọc current Profile/metadata dưới user lock, không for eign repo si to ry.

12. MissingProfile dùng new Profile(asset.url,null,null,user), nooverwritebio/grade.

13. Ent it ymet ho d mới gán URL+avatarAsset và APP end old key vào PENDING cleanup, default a sse t không delete.

14. Cùng tx metadata ảnh cũ+re fe rence ảnh mới; constructor Profile chỉ nếu missing, helper có thể lazy query.

15. Không current re fe rence đổi; chỉ sau confirmed rollback newAsset đủ điều kiện compensation.

16. Chỉ ảnh vừa upload, không ảnh cũ. delete fail giữ r ep ai r trace; cr as h gap còn DR-ASSET-FAILURE.

17. Snapshotoldassets/current new key, không m an age de nt it y hoặc provider cre de ntials ra HTTP.

18. Tx nhỏ kiểm old key PENDING và không current, claim idempotent; mọi as signa sse t phải không tái dùng key đã claim delete.

19. default/unowned/current a sse t không đủ điều kiện delete, không suy publicId từ URL.

20. Ngoài DB lock, core delete đúng publicId/resourceType, notfound được coi thành công theo source.

21. provider fail giữ PENDING không rollback new avatar, typed PENDING không báo FR com plete.

22. Thành công mới ack đúng key/claim, không pop toàn PENDING list của request khác.

23. 200new URL và cleanup DONE/NOT_NEEDED/PENDINGtheoproposal; DB commit không giả rollback vì delete old fail.

24. Không compensation delete ngay newAsset vì có thể đã current; cần owner r ec on cile DB khiavailable.

25. Giữ r ec on cile trace, không auto retry upload hoặc khẳng định rollback;nhánh này còn DR-ASSET-FAILURE.

<!-- sequence-steps:authored:end -->


## 9. Truy vết toàn bộ scenario và hậu điều kiện

Bảng sau đối chiếu toàn bộ main/nhánh và terminal source: **5 nhánh E, 6 hậu điều kiện cuối**. HTTP ở điểm lỗi đầu không đồng nhất với terminal SUCCESS khi actor sửa và gửi lại; không coi E là hành trình phải chạy nối tiếp. Chuỗi E có bước sửa/resend phải về cùng command guard, không sinh tác động hai lần.

### SC-M02-004 — main event trace

| SC step | Actor/system | Hành vi nguồn | Input/output nguồn | Next | Căn cứ |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan tải ảnh mới làm avatar của mình. | lan-new.png; PNG 2 MB; bản gốc 1200×900; chủ U-LAN | M2 | FR-M02-04.01 |
| M2 | SYSTEM | Hệ thống kiểm chính chủ/ACTIVE, loại ảnh và dung lượng; lưu nguyên ảnh gốc, đặt ảnh mới làm avatar rồi xóa ảnh tải lên cũ sau khi đặt thành công. Trả avatar mới hiển thị cắt tròn, không bắt actor cắt ảnh gốc. | avatar=lan-new.png; bản gốc 1200×900 được giữ; lan-old.png bị xóa; bio/Lớp/tên giữ nguyên | END:SUCCESS | FR-M02-04.01, FR-M02-04.02, FR-M02-04.05, FR-M02-04.06, FR-M02-04.07, FR-M02-01.03, BR-M02-06, BR-M02-07, BR-M02-08, BR-M02-18, BR-M02-36 |


### Mọi nhánh E, phản hồi tại điểm rẽ và đích cuối

| ID | Điều kiện nguồn | HTTP tại điểm rẽ / xử lý | Step nhánh đã đối chiếu | Terminal source/postcondition | Nguồn |
|---|---|---|---|---|---|
| E1 | Sai loại, kể cả GIF động | 415 | E1.1 | E1.1 REJECTED: Hệ thống từ chối ảnh/yêu cầu theo điều kiện vi phạm; không đặt ảnh đó làm avatar. Dữ liệu kết quả theo bước: lan.gif 1 MB hoặc lan.svg | FR-M02-04.03 |
| E2 | Dung lượng &gt;5 MB | 413 | E2.1 | E2.1 REJECTED: Hệ thống từ chối ảnh/yêu cầu theo điều kiện vi phạm; không đặt ảnh đó làm avatar. Dữ liệu kết quả theo bước: lan.png 6 MB | FR-M02-04.04 |
| E3 | Tài khoản không ACTIVE | 403 | E3.1 | E3.1 REJECTED: Hệ thống từ chối ảnh/yêu cầu theo điều kiện vi phạm; không đặt ảnh đó làm avatar. Dữ liệu kết quả theo bước: U-LAN không ACTIVE | FR-M02-04.06 |
| E4 | Người thao tác khác chủ, kể cả Mod/Admin | 403 | E4.1 | E4.1 REJECTED: Hệ thống từ chối ảnh/yêu cầu theo điều kiện vi phạm; không đặt ảnh đó làm avatar. Dữ liệu kết quả theo bước: Mod thao tác avatar của U-LAN | FR-M02-04.07, BR-M02-36 |
| E5 | Chưa có avatar tải lên trước đó, hoặc chọn JPEG/WebP hợp lệ | 200 no old own ed asset cleanup hoặc JPEG/WebP | E5.1 | E5.1 SUCCESS: Hệ thống nhận ảnh JPEG/PNG/WebP không quá 5 MB, lưu bản gốc và đặt avatar; không xóa ảnh mặc định dùng chung như ảnh cá nhân. Với ảnh tải lên cũ thì xóa sau thành công. Dữ liệu kết quả theo bước: lan.webp 5 MB theo đơn vị nguồn; chưa có ảnh tải lên cũ; avatar mặc định được thay hiển thị, tài nguyên mặc định giữ nguyên | FR-M02-04.01, FR-M02-04.02, FR-M02-04.05, BR-M02-06, BR-M02-07, BR-M02-08 |


### Tất cả hậu điều kiện cuối nguồn

| Terminal | Result | Postcondition nguyên nghĩa từ nguồn |
|---|---|---|
| M2 | SUCCESS | Hệ thống kiểm chính chủ/ACTIVE, loại ảnh và dung lượng; lưu nguyên ảnh gốc, đặt ảnh mới làm avatar rồi xóa ảnh tải lên cũ sau khi đặt thành công. Trả avatar mới hiển thị cắt tròn, không bắt actor cắt ảnh gốc. Dữ liệu kết quả theo bước: avatar=lan-new.png; bản gốc 1200×900 được giữ; lan-old.png bị xóa; bio/Lớp/tên giữ nguyên |
| E1.1 | REJECTED | Hệ thống từ chối ảnh/yêu cầu theo điều kiện vi phạm; không đặt ảnh đó làm avatar. Dữ liệu kết quả theo bước: lan.gif 1 MB hoặc lan.svg |
| E2.1 | REJECTED | Hệ thống từ chối ảnh/yêu cầu theo điều kiện vi phạm; không đặt ảnh đó làm avatar. Dữ liệu kết quả theo bước: lan.png 6 MB |
| E3.1 | REJECTED | Hệ thống từ chối ảnh/yêu cầu theo điều kiện vi phạm; không đặt ảnh đó làm avatar. Dữ liệu kết quả theo bước: U-LAN không ACTIVE |
| E4.1 | REJECTED | Hệ thống từ chối ảnh/yêu cầu theo điều kiện vi phạm; không đặt ảnh đó làm avatar. Dữ liệu kết quả theo bước: Mod thao tác avatar của U-LAN |
| E5.1 | SUCCESS | Hệ thống nhận ảnh JPEG/PNG/WebP không quá 5 MB, lưu bản gốc và đặt avatar; không xóa ảnh mặc định dùng chung như ảnh cá nhân. Với ảnh tải lên cũ thì xóa sau thành công. Dữ liệu kết quả theo bước: lan.webp 5 MB theo đơn vị nguồn; chưa có ảnh tải lên cũ; avatar mặc định được thay hiển thị, tài nguyên mặc định giữ nguyên |


## 10. Kiểm thử nghiệm thu dự kiến

| ID | Điều kiện / trigger | Kỳ vọng cần kiểm khi code |
|---|---|---|
| IMP-01 | JPEG/PNG/WebP exactly5MB/over/GIF | original giữ,content không trust header,413/415đúng |
| IMP-02 | Defaultavatarold | Không FileStorage.delete(default) |
| IMP-03 | UploadsuccessDBfailure/deactivatewhileupload | rollback DB và compensate new,old giữ |
| IMP-04 | Deleteoldfailaftercommit | Newavatarkeep,PENDING metadata bền,không500rollback giả |
| IMP-05 | A/B/Cconcurrentreplace | Không xóa currentC,old cleanup đúng asset key |
| IMP-06 | MetadataJSONmigration/legacyURL | Không bịa StoredFile từ URL,migration dependency rõ |


Bao gồm reverse trace: field response phải đến từ projection/entity/owner DTO mô tả tại §4–6; không serialize user entity. Chạy lock/rollback bằng PostgreSQL integration khi triển khai; test UI cả hai theme/keyboard. Những ca trên chưa chạy runtime trong lần tài liệu.

### Acceptance bổ sung revision2 (chưa chạy runtime)

| ID | Trigger | Kỳ vọng |
|---|---|---|
| R2-01 | Actualcontent spoof | Dec lar ed JPEG nhưng GIF/video/corruptreject, >5MB413, original byte s giữ |
| R2-02 | Post-upload deactivation | Rechecksid/statusundertx, confirmedrollbackcompensatenewonly |
| R2-03 | Commituncertain | Không delete ngay new có thể current;reconcile/repair |
| R2-04 | Two replacements/claim race | Keyexactack, noassetreuseafterclaim, không delete current C |
| R2-05 | Providerdelete/ackfail | URL new giữ, PENDING bền, không500rollback giả |
| R2-06 | Storagecontractcurrent | FullStoredFile/source path s đúng, Profile migration chưa implementation |

## 11. Quyết định, dependency và đánh đổi

DR-ASSET-metadata: cần migration lưu full StoredFile và PENDING cleanup; URL hiện tại không đủ bảo đảm xóa đúng ảnh theo core contract. DR-ASSET-FAILURE: FR/SC chưa chốt kết quả khi xóa ảnh cũ hoặc compensation thất bại. Đề xuất typed PENDING và metadata bền để repair; không tự đặt lịch retry mới. Xóa ảnh cũ trước DB commit có thể làm mất ảnh khi transaction rollback, nên chọn xóa sau commit và chấp nhận thêm việc quản lý PENDING cleanup. Hai điểm này cần review cùng module trước nghiệm thu các nhánh storage lỗi.

Các method do main mới cần thêm khi code và phải kiểm invariant tại caller/transaction, không có nghĩa getter/setter hiện tại đã bảo đảm nghiệp vụ. JPA association helpers có thể initialize LAZY collection; tránh hydrate toàn bộ sessions/consents/foreign graph chỉ để cập nhật một row.

## 12. QA và bàn giao revision2

Ngày07/12/2026, thiết kế rà riêng luồng theo skill: owner/caller/method, typed DTO, query/lock, constructor hoặc managed mutation, response mapping và failure path. Một design.md cùng SVG; không tạo c hương báo cáo. Các method/DTO/schema mới là đề xuất, chưa triển khai ứng dụng. Giữ nguyên approval source và quyết định mở ở §11; không tự đóng GAP để tích check list. Acceptance IMP/R2 là tiêu ch í tương lai, chưa chạy backend/DB/provider runtime.

### snapshot nguồn đã đối chiếu

| source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M02.md` | e86aca71e0415ee2e121a4fdc3628261be335e9d266fcf6e9654b2fdf3cd357e |
| `source/backend/src/main/java/vn/ishare/common/storage/StoredFile.java` | ce8f726d80d9ed470f1ef8e9c9cef0c79a633b2281756431e7bc254b22cd86b9 |
| `source/backend/src/main/java/vn/ishare/common/storage/UploadPolicy.java` | 59e7208fa2441759b3f67ad5bd1acaf9b9cdf9b45659937a15f45c336b4580de |
| `source/backend/src/main/java/vn/ishare/common/integration/storage/CloudinaryFileStorage.java` | b4fd44054b0d15f3992da81d880444909e076d85217c4bccd3a5839c31d5ff99 |
| `source/backend/src/main/java/vn/ishare/user/entity/Profile.java` | 195e2956c4de58f5c5e2767420f07eaf2962af2408ce0d0b8489291d6c7e5969 |

### Kiểm chứng artifact

- Mermaid render/--check pass: 2class +2sequence, 4SVG.
- Authored walkthrough --check --require-author ed pass; các bước khớp message numbering.
- Đã kiểm 39tham chiếu:0link hỏng. Preview toàn bộ SVG luồng trên nền tối, nền trắng không cắt khung; mở SVG gốc để zoom bản server nhiều participant.
- 6ca IMP và6ca R2 là nghiệm thu dự kiến, chưa phải runtime pass. Checklist ghi hoàn tất soạn/tự review, user review PENDING; source quyết định ở §11 giữ nguyên.

### Kết quả rà chéo toàn module

Ngày07/12/2026: toàn module `user` đã qua `render_mermaid.py --check` với54Mermaid/54SVG và `sync_sequence_steps.py --check --require-authored` với31sequence. Riêng luồng này: 2class/2sequence; số message theo từng sequence là 13, 25. Đã đối chiếu đường dẫn, owner/caller/method, ranh giới mutation/commit và source exceptions/AUT. Chưa chạy application runtime.
