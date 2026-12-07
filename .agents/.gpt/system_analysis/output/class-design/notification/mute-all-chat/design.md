# Bật và tắt popup toàn bộ Chat — phân tích và thiết kế phục vụ code

[Vietnamese Doc] — 07/12/2026. Module code `notification`, Thành viên1. Một design.md cuối cùng và SVG kèm theo, không chương báo cáo. Chưa application code/runtime; user review pending.

## 1. Phạm vi và căn cứ

SC-M07-010: cài đặt cá nhân currentUser, ghi desiredstate và giữ các dữ liệu/badge khác. 

Các endpoint/method/DTO/domain methods và index/schema bổ sung là đề xuất triển khai, không khẳng định skeleton đã có. Source status giữ nguyên; dùng mẫu đại diện để kiểm độ chi tiết, ưu tiên ARCH/ADR hiện hành ở technical contract.

- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [US-M07.md](../../../../../../../docs/specs/us/US-M07.md)
- [SC-M07.md](../../../../../../../docs/specs/scenarios/M07/SC-M07.md)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [CountedUpvoter.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java)
- [MutedConversation.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java)
- [MutedPost.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java)
- [Notification.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/Notification.java)
- [NotificationEmail.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java)
- [NotificationSetting.java](../../../../../../../source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java)
- [FR-M16.md](../../../../../../../docs/specs/fr/FR-M16.md)

## 2. Suy dẫn boundary, control và operation

| Control/trigger SC | in/out/sub | Operation/owner/result |
|---|---|---|
| Mute visible control | in/out/sub | AllChatMuteToggle→MuteService.setPreference(actor,target,desired) |
| Initial state | out | rowexistence hoặc isAllChatMuted, defaultfalse chỉ khi absence thật |
| Committed ack | out | MuteStateView; không read marker hoặc unread counters |

### SC-M07-010 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan bật Tắt thông báo cho toàn bộ Chat. | Global false→true; C71 mute riêng=true, C72=false | M2 | FR-M07-09.03 |
| M2 | SYSTEM | Hệ thống ghi global mute cho Lan, trả đã tắt popup mọi cuộc1-1/nhóm chat, không có ngoại lệ. Giữ mute riêng từng cuộc, badge/read marker, chuông và cài đặt người khác. | global=true; per C71=true, C72=false giữ; Chat badge 3→3; chuông 3 giữ | END:SUCCESS | FR-M07-09.03, FR-M07-09.04, FR-M07-09.07, FR-M07-07.05, FR-M07-07.06, FR-M07-07.07, BR-M07-08, BR-M07-28 |

## 3. Thiết kế client và state

InboxPage SCR-M16-01, Switch “Tắt thông báo cho toàn bộ Chat”. Đây là cài đặt duy nhất global Chat, không tạo trang preference theo từng event. Draft/pending riêng; success mới đổi committed state, lỗi giữ cài đặt trước. Guest chỉ nhắc login, không tự gửi lại. Không đổi badge/read marker/chuông khi đổi switch.

```mermaid
classDiagram
    direction TB
    namespace View {
      class AllChatMuteToggle {
        +muteSwitch Switch
        +statusLabel Text
        +userSettings UserNotificationSettings
        +initialMuted boolean
        -draftMuted boolean
        -globalMuted boolean
        -model MuteStateView nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +getPreference(input) Promise~void~
        +setPreference(input) Promise~void~
      }
    }
    namespace API {
      class NotificationApi {
        +getPreference(input) Promise~MuteStateView~
        +setPreference(input) Promise~MuteStateView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class MuteStateView {
        +muted boolean
        +allChatMuted boolean nullable
        +targetId number nullable
      }
    }
    AllChatMuteToggle --> NotificationApi
    NotificationApi --> SharedApi
    AllChatMuteToggle --> MuteStateView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M16-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-01--default--desktop--dark.dc.html): 11 controls, labels chính: “”, “”, “”.
- [SCR-M16-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-01--default--desktop.dc.html): 11 controls, labels chính: “”, “”, “”.
- [SCR-M16-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-01--empty--desktop.dc.html): 8 controls, labels chính: “”, “”, “Tạo nhóm chat”.
- [SCR-M16-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-01--error--desktop.dc.html): 8 controls, labels chính: “”, “”, “Thử lại”.
- [SCR-M16-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M16-01--loading--desktop.dc.html): 7 controls, labels chính: “MA”, “”, “”.

## 4. Thiết kế server, lớp thực thể và owner

Chỉ vẽ entity và methods tham gia luồng. Các domain methods mới phải được viết; source hiện có fields/constructors/association helpers, không phải use-case implementation.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class MuteController {
        +getSettings(actor) ApiResponse~MuteStateView~
        +putSettings(actor,input) ApiResponse~MuteStateView~
      }
    }
    namespace Service {
      class MuteService {
        <<interface>>
        +getPreference(actor,target) MuteStateView
        +setPreference(actor,target,desired) MuteStateView
      }
      class MuteServiceImpl {
        +getPreference(actor,target) MuteStateView
        +setPreference(actor,target,desired) MuteStateView
      }
    }
    namespace Repository {
      class NotificationSettingRepository {
        +findForUserTarget(uid,target) Optional~NotificationSetting~
        +save(entity) NotificationSetting
        +deleteForUserTarget(uid,target) long
        +flush() void
      }
    }
    namespace Entities {
      class NotificationSetting {
        +id Long
        +isAllChatMuted boolean
        +user User
        +NotificationSetting(isAllChatMuted,user)
        +setAllChatMuted(desired) void
      }
    }
    namespace OwnerPorts {
      class UserAccessService {
        +lockActorReference(proof,action) ActorReference
        +requireAuthenticated(proof,action) ActorContext
      }
      class PreferenceMapper {
        +view(committed,target) MuteStateView
      }
    }
    MuteController --> MuteService
    MuteServiceImpl ..|> MuteService
    MuteServiceImpl --> NotificationSettingRepository
    MuteServiceImpl --> UserAccessService
    MuteServiceImpl --> PreferenceMapper
    NotificationSettingRepository --> NotificationSetting
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP/trigger, DTO, query và reverse mapping

```typescript
type MuteStateView={targetId:number|null;muted:boolean;allChatMuted?:boolean}
type GlobalChatMuteRequest={allChatMuted:boolean}
```
GET/PUT /api/v1/me/notification-settings; PUT body allChatMuted:boolean, không toggle. Absent settingfalse, GET không insert.

Success200 JSON MuteStateView,401 phiên,403 account/targetpermission,404 missing target,400 malformed input,503 owner/DB failure; không204 cóbody. Không client recipient/userId. Unique DB(user,post)/(user,conversation), NotificationSetting uniqueuser. Các unique constraints thiếu cần khai báo JPA và xác minh schema thực theo ADR003/Hibernate update, không tự thêm Flyway. DTO fieldmuted từ row existence (global từ isAllChatMuted), targetId từ route/ref, allChatMuted optional từsetting; không unreadCount suy ra từ mute.
isAllChatMuted true chặn tất cả1-1/group popup, không allow riêng; false quay vềperstate không xóaMutedConversation. Không globalnotificationevent preferences/digest hoặc mute bell.

### Baseline kiến trúc và transaction

FR-M07 v1.5 Đã chốt; US-M07 Chờ duyệt; SC-M07 v1.5 **Đang soạn**. ARCH v0.11/ADR001/003 xác định `notification` sở hữu6 bảng: notifications,notification_emails,notification_settings,muted_posts,muted_conversations,counted_upvoters. Follow/Bookmark thuộc interaction, Chat messages/read markers thuộc chat, role proposal thuộc administration, Post/Comment thuộc post. Không SQL/repository xuyên owner hoặc dùng JPA association để thay service quyền. Foreign service signatures ở đây là proposed contracts nếu chưa có implementation.

HTTP dùng `ApiResponse<T>={code:number,message:string,data:T}`, numeric code khớp HTTP; validation `data.errors:[{field,message}]`. JSON success không dùng204; không copy ProblemDetail/businessCode chuỗi từ mẫu cũ. SSE khác HTTP JSON: `event: type`, `data: JSON của data`, không bọc ApiResponse, theo SseMessage source.

Viewer/principal/sid/current account qua User owner. Guest401; BANNED không được chuông/page/mark-read, DEACTIVATED/DELETED không tự có phiên ứng dụng. Mod/Admin chỉ có dữ liệu cá nhân. Điều kiện **tạo cho recipient** khác điều kiện **viewer**: BANNED/DEACTIVATED vẫn được lưu thông báo, DELETED không tạo mới. Causer DEACTIVATED/DELETED thay tên backend, không lấy tên/PII cũ từ snapshot để lộ. Không báo self ở sự kiện thường; bảo mật M01 còn GAP001, không gán actor=null hoặc bypass self tùy tiện.

Required owner writes cùng một workflow transaction proxy/TransactionTemplate, không REQUIRES_NEW nối tiếp hoặc @Async/broker/outbox cho dữ liệu bắt buộc. SSE sau commit, SMTP ngoài write transaction/locks. Khi cần nhiều User/reference lock, caller preplan scalar IDs và khóa tăng dần trước Group/Post/Conversation→notification rows; plan đổi thì abort/replan trước write. Notification service không tự lấy late User write lock sau khi caller đã giữ Post/Conversation. FK refs qua owner, không Notification tự tìm User/Post repo. Các read chỉ dùng projection/mapper, ORM hydrate implicit; constructor chỉ khi tạo entity/DTO mới. Helper JPA có thể initialize association, cần đo SQL thật.

Không event bus, durable SSE replay, Last-Event-ID hay exactly-once. Một stream có Authorization mỗi tab; mở nhiều tab tạo nhiều connection của cùng user là hợp lệ. DB lưu thông báo là nguồn tải lại; Chat badge lấy mốc đọc/tin được thấy từ Chat, không COUNT Notification hay cộng local số tin. Không cron xóa notifications cũ.


## 6. Thực thi, invariant, failure và đánh đổi

1. Read initial state qua đúng owner/handoff; giữ prop/model committed riêng draft, pending single-flight theo target. Khôngdefaultfalse khiquerylỗi.
2. Desired command xác minh actor/target, current scope, owner-managedref và lock protocol trước pairwrite. Nguồn roleMod/Admin không cấp quyền dữ liệu người khác.
3. So desired vớicurrent, no-op nếubằng; khác thì insert2arg/deletepair hoặc set globalfield, flush vàcommit. Không sửa messages/Post content hoặc notification read/count.
4. Unmute chỉ áp futureevents, không phátbù. GlobalORper chỉpopup, badge từChat owner và bellread độc lập.
5. PUT/DELETEdesired state dễretry hơn toggle nhưng unknownoutcome cần GET/hostreload, không tự đảo trạng thái. Userrow serialization đơn giản bảo vệmissing-rowinsert nhưng có contention; uniqueconstraint+retry bounded có thể tối ưu sau đo, không thay authorization.
6. Pairabsence tiết kiệm rows và đúngsource so với bool row giữmọi target; đổi lại phải unique/transaction cho concurrentcreate. Không tạo cột mutedAt/reason/history ngoài source.

## 7. Sequence client

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as AllChatMuteToggle
    participant A as NotificationApi
    participant H as SharedApi
    participant S as Server
    U->>P: open personal surface
    P->>P: capture route and viewer epoch
    alt Đọc cài đặt cá nhân
    U->>P: getPreference(input)
    P->>A: getPreference(input)
    A->>H: apiFetch(path,options)
    H->>S: GET /api/v1/me/notification-settings
    S-->>H: MuteStateView or typed rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: rejected command
    end
    H-->>A: numeric envelope data
    A-->>P: MuteStateView
    else Đặt global mute đích
    U->>P: setPreference(input)
    P->>A: setPreference(input)
    A->>H: apiFetch(path,options)
    H->>S: PUT /api/v1/me/notification-settings
    S-->>H: MuteStateView or typed rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: rejected command
    end
    H-->>A: numeric envelope data
    A-->>P: MuteStateView
    end
    P->>P: render safe current state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor vào boundary thuộc luồng này, controls/state theo mục3. Không lấy userId tùy ý để xem/chỉnh người khác.

2. Khởi tạo model=null, pending=false; hủy/loại response cũ khi đổi target hoặc phiên.

3. Actor chọn nhánh Đọc cài đặt cá nhân, không tự chạy nối tiếp các lệnh chỉ vì vừa mở trang.

4. Typed TargetInput, user/role từ principal chứ không body. Pending một lệnh theo target, không optimistic committed state.

5. URL/method/body theo mục5, Authorization và numeric envelope; unknown mutation không tự retry mù.

6. Một Server tại HTTP boundary, operation bên trong thuộc server sequence.

7. Success có write chỉ sau commit.400/401/403/404/409/503 theo từng contract, không giả error thành empty.

8. Giữ HTTP code số và data.errors, không điều khiển bằng message hoặc cho UI ghi quyền giả.

9. Giữ model/input phù hợp,401/403 clear dữ liệu mất quyền; không apply success hoặc tự replay sau login.

10. JSON ApiResponse cho HTTP thường, không dùng envelope này parse SSE.

11. Apply đúng target/generation/epoch, refetch/invalidate dữ liệu liên quan theo committed result; không thay read marker Chat bằng số local.

12. Actor chọn nhánh Đặt global mute đích, không tự chạy nối tiếp các lệnh chỉ vì vừa mở trang.

13. Typed GlobalChatMuteRequest, user/role từ principal chứ không body. Pending một lệnh theo target, không optimistic committed state.

14. URL/method/body theo mục5, Authorization và numeric envelope; unknown mutation không tự retry mù.

15. Một Server tại HTTP boundary, operation bên trong thuộc server sequence.

16. Success có write chỉ sau commit.400/401/403/404/409/503 theo từng contract, không giả error thành empty.

17. Giữ HTTP code số và data.errors, không điều khiển bằng message hoặc cho UI ghi quyền giả.

18. Giữ model/input phù hợp,401/403 clear dữ liệu mất quyền; không apply success hoặc tự replay sau login.

19. JSON ApiResponse cho HTTP thường, không dùng envelope này parse SSE.

20. Apply đúng target/generation/epoch, refetch/invalidate dữ liệu liên quan theo committed result; không thay read marker Chat bằng số local.

21. Tên/text render an toàn, kiểm A11y/focus/menu keyboard theo UI Kit; role/quyền UI chỉ UX.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải từng message

```mermaid
sequenceDiagram
    autonumber
    participant C as MuteController
    participant S as MuteServiceImpl
    participant U as UserAccessService
    participant R as NotificationSettingRepository
    participant E as NotificationSetting
    participant M as PreferenceMapper
    C->>S: getPreference(actor,target)
    S->>U: requireAuthenticated(proof,READ_PREFERENCE)
    S->>R: findForUserTarget(uid,target)
    R-->>S: setting or absent
    S-->>C:200 current setting
    C->>S: setPreference(actor,target,desired)
    S->>U: lockActorReference(proof,CHANGE_PREFERENCE)
    break Actor denied
    S-->>C:401 or403 no write
    end
    S->>R: findForUserTarget(uid,target)
    R-->>S: existing or absent
    alt Desired state already current
    S-->>S: preserve current state
    else Actual state transition
    alt Existing setting
    S->>E: setAllChatMuted(desired)
    else Missing default false and desired true
    S->>E: new NotificationSetting(desired,userRef)
    S->>R: save(entity)
    end
    S->>R: flush()
    end
    S->>M: view(committed,target)
    M-->>S: MuteStateView
    S-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Read-only initial setting, principal scope; absent row=mutedfalse, GET không save default.

2. Guest401/current session/account kiểm bởi User owner.

3. Chỉ own target, global uniqueuser; không settings người khác từ userId query.

4. Không đồng nhất absence và DB error; error503, không fakefalse.

5. Không read marker/count/post/conversation mutation.

6. PUT/DELETE ánh xạ desiredtrue/false, global body explicit boolean. Không toggle dựa stale client value.

7. User row trước reference target/Notification rows, serialize cùng actor thiếu row/PUT/DELETE. Notif không query User repo.

8. Không persist preference hoặc đổi badge/read marker, UI giữ committed state.

9. Under owner protocol, exactpair; absent=false, unique(user,target) chống duplicate row.

10. Global unique user theo source OneToOne; không tạo mặc định khi read.

11. Authorized no-op, không duplicate insert hoặc đảo bool lần2.

12. Chỉ đổi isAllChatMuted; không xóa/chỉnh MutedConversation hoặc read markers.

13. Đúng constructor source2args, userRef từ User owner, không Notification tự tạo User.

14. Một setting mỗi User; missing+desiredfalse no-op, không insert vô nghĩa.

15. Commit setting/pair, error rollback; không provider/SSE socket dưới lock.

16. Map exact per/globalstate, không source BANNED/warning riêng hoặc count mutation.

17. Response trạng thái đã lưu, không desired state giả khi lỗi.

18. FE invalidate preference key và đóng menu/focus; badge/count/old notice giữ nguyên.

<!-- sequence-steps:authored:end -->

## 9. Trace exceptions, terminal và tự động hóa

### SC-M07-010 — nguồn và mapping

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Lan bỏ Tắt toàn bộ Chat để nhận lại theo từng cuộc | E1.1 | FR-M07-09.04, FR-M07-09.07, FR-M07-07.05, FR-M07-07.06, FR-M07-07.07, BR-M07-08, BR-M07-28 |
| E2 | system | M1 | ACT-001 — Guest chưa có phiên yêu cầu chức năng này. Actor khởi tạo ACT-001; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E2.1 | FR-M07-09.06 |
| E3 | system | M1 | ACT-003 — Mod/Admin thực hiện chức năng cá nhân như User; snapshot dữ liệu/cài đặt thuộc Mod Mai thay Lan, không cấp quyền với dữ liệu người khác. Actor khởi tạo ACT-003; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E3.1 | FR-M07-09.03, FR-M07-09.04, FR-M07-09.07, FR-M07-07.05, FR-M07-07.06, FR-M07-07.07, BR-M07-08, BR-M07-28 |

| E | HTTP/result | Writes, UI/continuation |
|---|---|---|
| E1 | 200 | Đúng desired per/global state, giữ người khác/read marker/count/notice cũ. |
| E2 | 401 | Guest no-write, nhắc login, không tự replay. |
| E3 | 200 | Đúng desired per/global state, giữ người khác/read marker/count/notice cũ. |

### SC-M07-010 — terminal nguyên văn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống ghi global mute cho Lan, trả đã tắt popup mọi cuộc1-1/nhóm chat, không có ngoại lệ. Giữ mute riêng từng cuộc, badge/read marker, chuông và cài đặt người khác. Dữ liệu kết quả theo bước: global=true; per C71=true, C72=false giữ; Chat badge 3→3; chuông 3 giữ |
| E1.2 | SUCCESS | Hệ thống bỏ global mute, giữ nguyên từng cài đặt riêng; trả global=false. Tin mới C71 vẫn không popup vì mute riêng; C72 có thể popup nếu đủ điều kiện, badge vẫn3. Dữ liệu kết quả theo bước: global=false; per C71=true, C72=false; không tự bật nhận mọi cuộc |
| E2.2 | REJECTED | Hệ thống từ chối thao tác cần phiên và yêu cầu đăng nhập; không tự đăng nhập hoặc sửa dữ liệu. Dữ liệu kết quả theo bước: Không có kết quả cá nhân hoặc thay đổi từ yêu cầu Guest |
| E3.2 | SUCCESS | Hệ thống ghi global mute cho Mod Mai, trả đã tắt popup mọi cuộc1-1/nhóm chat, không có ngoại lệ. Giữ mute riêng từng cuộc, badge/read marker, chuông và cài đặt người khác. Dữ liệu kết quả theo bước: global=true; per C71=true, C72=false giữ; Chat badge 3→3; chuông 3 giữ |

### AUT/RULE liên quan

| ID | Trigger/phạm vi | Contract/kết quả | Nguồn |
|---|---|---|---|
| RULE-M07-001 | Kênh/người nhận/quyền | Chỉ các loại BR01/03, đúng owner và quyền Private; không tự nhận sự kiện của mình, không tạo cho DELETED; giữ tạo cho BANNED/DEACTIVATED nhưng quyền xem độc lập. Không Accepted Answer, nhắc Lớp/Khối, thông báo Topic có bài mới, đổi Topic/Tag bởi Mod/Admin, khiếu nại chỉ ADMIN thấy, digest hay cài đặt theo loại. Nhắc tên vẫn chịu quyền/recipient chung và mốc công khai của M01; bảo mật cần làm rõ causer theo GAP001. | FR-M07-02.01, FR-M07-02.02, FR-M07-02.07, FR-M07-02.10, FR-M07-02.11, FR-M07-02.17, FR-M07-02.24, FR-M07-02.25, FR-M07-02.26, FR-M07-02.27, BR-M07-01, BR-M07-03, BR-M07-06, BR-M07-18, BR-M07-21, BR-M07-24 |
| RULE-M07-002 | Lưu/hiện/đọc/mở | Giữ vô thời hạn, lưu UTC và hiện Asia/Ho_Chi_Minh; chuông 10/trang 20 mỗi lần, cập nhật cuối giảm dần, số unread toàn tập không tính Chat. Chỉ xem của mình, Guest bị từ chối, BANNED không xem. Mở danh sách không đọc; click từng thông báo đọc trước kiểm đích, đã đọc giữ nguyên; mark-all chỉ thông báo mình. Đích xóa/ẩn/mất quyền hiện Nội dung không tồn tại vẫn giữ read/bản ghi; ngoại lệ chủ nội dung chỉ đọc thuộc M03/M04. Causer DEACTIVATED/DELETED hiện nhãn đã chốt, không tự đổi thông báo về unread ngoài gộp upvote. | FR-M07-05.01, FR-M07-05.02, FR-M07-05.03, FR-M07-05.04, FR-M07-05.05, FR-M07-05.06, FR-M07-05.07, FR-M07-05.09, FR-M07-05.10, FR-M07-05.11, FR-M07-05.12, FR-M07-05.13, FR-M07-06.01, FR-M07-06.02, FR-M07-06.03, FR-M07-06.04, FR-M07-06.05, FR-M07-06.06, BR-M07-09, BR-M07-12, BR-M07-13, BR-M07-14, BR-M07-22, BR-M07-24, BR-M07-27 |
| RULE-M07-003 | Follow và vòng đời | Chỉ User/Topic; phiên bắt buộc, không tự follow mình hoặc bắt đầu follow BANNED. Quan hệ cũ với BANNED/DEACTIVATED giữ; M01 xóa quan hệ khi DELETED, M05 chuyển/bỏ follow khi gộp/xóa Topic. Unfollow không báo; follow lại không lặp sự kiện của cặp; Topic không sinh thông báo. Chưa tự chốt bắt đầu follow DEACTIVATED ngoài nguồn (GAP002). | FR-M07-01.01, FR-M07-01.02, FR-M07-01.03, FR-M07-01.04, FR-M07-01.08, FR-M07-01.09, FR-M07-01.10, FR-M07-01.11, FR-M07-01.12, FR-M07-01.13, BR-M07-15, BR-M07-25, FR-M01-12.08, FR-M05-07.06, FR-M05-08.06 |
| RULE-M07-004 | Mute Chat, popup và chỉ báo | Popup cần thành viên+đang mở ứng dụng+không xem đúng cuộc+không mute riêng+không global mute. Global chặn mọi cuộc không ngoại lệ; bỏ global giữ per mute; mute không đổi số cuộc unread. Rời/kick nhóm chat reset per mute khi vào lại, global vẫn chi phối. Mark-all chuông không đọc Chat. ACT-003 có quyền cá nhân như User, không xem thông báo hay mốc tin của người khác. | FR-M07-07.02, FR-M07-07.05, FR-M07-07.06, FR-M07-07.07, FR-M07-09.01, FR-M07-09.02, FR-M07-09.03, FR-M07-09.04, FR-M07-09.05, FR-M07-09.06, FR-M07-09.07, FR-M07-09.08, BR-M07-02, BR-M07-08, BR-M07-28, FR-M16-07.10 |
| RULE-M07-005 | Mute theo bài | Công tắc mọi bài cho người đăng nhập, không đòi từng tương tác/tác giả. Theo cặp người–bài, chặn4 nhóm: bình luận mới/trả lời/upvote bài/upvote bình luận mình trong bài. Nhắc tên và xử lý khác vẫn theo điều kiện quyền/recipient. Bật lại nhận từ thời điểm đó; không ảnh hưởng người khác hay xóa thông báo cũ, không tự thêm replay sự kiện đã mute. | FR-M07-08.01, FR-M07-08.02, FR-M07-08.03, FR-M07-08.04, FR-M07-08.05, FR-M07-02.07, FR-M07-02.08, FR-M07-02.09, BR-M07-06, BR-M07-07 |

## 10. Nghiệm thu dự kiến khi code

Chưa chạy runtime; test PostgreSQL thật cho transaction/unique/locks, browser cho focus/epoch/SSE, fake SMTP kiểm số lần thử mà không gửi email thật.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | Desired true/false/repeat | Idempotent, không duplicate row/flip state |
| IMP-02 | Missing default | GETfalse no insert, falsecommand no-op, trueconstruct đúng2args |
| IMP-03 | Guest/foreign actor body | 401/scope own, không ghi người khác |
| IMP-04 | Concurrent PUT/DELETE | User/target protocol+unique pair, committed ack |
| IMP-05 | DB persist failure | Rollback preference, UI giữ committed |
| IMP-06 | Badge/read/notifications | Không thay dữ liệu hoặc số đếm, no bell/email |
| IMP-07 | Unmute future only | Không replay sự kiện/popup đã bị mute |
| IMP-08 | Clear global with pertrue | pertrue giữ, không tự bật lại mọi cuộc |
| IMP-09 | Two users | Chỉ one-to-one settingactor, không ảnh hưởng người khác |

## 11. Quyết định, dependency và source GAP

Các index/no-op/defaults/desired-state và lock protocol là technical proposals theo source hiện có, không có source GAP riêng chặn các thao tác độc lập này. Hợp đồng Chat member/departure do TV2 và MuteService phối hợp; không tự implement Chat hoặc Post ở Notification.

Không tự sửa/duyệt nguồn hoặc cho rằng technical proposal đã đóng GAP. Codegen phải dùng cùng owner contract, các phụ thuộc TV2 là interface bàn giao, chưa xác nhận đã implement.

## 12. QA và snapshot nguồn

Đã render/check 4 Mermaid/SVG và kiểm 2 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Đã audit 36 liên kết, hash nguồn và đối chiếu called methods với class declarations: không phát hiện lỗi. Đây là kiểm định tài liệu, không Java compiler/DB/browser runtime. User review pending. Tích hoàn tất bước tài liệu/tự review kỹ thuật, chưa nghiệm thu code.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/us/US-M07.md` | a92bb6ef6814b185ae2d26884977b7703a2a064e269aebfff2eaf7575bd2d3a9 |
| `docs/specs/scenarios/M07/SC-M07.md` | eceb34c94dc8c938f5f2f929fb8b77a576b6d2aa0413b59a857b3dbb74cfb203 |
| `.agent-instructions/skills/designing-class-diagrams/SKILL.md` | 7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa |
| `.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md` | 663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c |
| `.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md` | b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f |
| `.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md` | 5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8 |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md` | c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1 |
| `.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md` | 56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6 |
| `docs/specs/design/DESIGN.md` | 44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2 |
| `docs/specs/design/screen-inventory.md` | 61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539 |
| `docs/specs/design/handoff/routes.md` | aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5 |
| `docs/specs/design/handoff/UI-KIT.md` | 3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071 |
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `source/backend/src/main/java/vn/ishare/notification/entity/CountedUpvoter.java` | bef96223233bea86821e9253a62bc89d94eaa1390caaf530ced27c8ccbff0137 |
| `source/backend/src/main/java/vn/ishare/notification/entity/MutedConversation.java` | 9ac6a22752dd7d52c4d1985eb821d7da943f3009e6faffb2fddb46bda4cddf3d |
| `source/backend/src/main/java/vn/ishare/notification/entity/MutedPost.java` | 09dc02e9e17572371a0557119c4c30260028ce668d73b8dc488fa9231279cf8d |
| `source/backend/src/main/java/vn/ishare/notification/entity/Notification.java` | 8c9ed5f908274718ace0a06a22301b0ce123a1170db029987a1c984cfc8fa0cc |
| `source/backend/src/main/java/vn/ishare/notification/entity/NotificationEmail.java` | 168d4b7d3efd062b423fdfd290c0a0c663553739ef115691b77049dda7435ef8 |
| `source/backend/src/main/java/vn/ishare/notification/entity/NotificationSetting.java` | d8e4b8d6f22a167d6a797f2dbe2a3bc246952414e2e11b74b431c7cf9899cc96 |
| `docs/specs/fr/FR-M16.md` | c8ef96e52479806637b0eac334bbe57fa9fe4f73bdacc73913467960050f0671 |
