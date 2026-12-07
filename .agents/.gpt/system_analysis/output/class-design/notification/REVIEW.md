# Review thiết kế module Notification

[Vietnamese Doc] — 07/12/2026, Thành viên1. Đã soạn và tự review **7/7 luồng checklist**, mỗi luồng một `design.md` và SVG cạnh tài liệu. Chưa gen code/runtime; tất cả chờ user review.

## 1. Đầu ra và kiểm kê

Tổng **13 class diagram +19 sequence =32 SVG**;82 ca nghiệm thu dự kiến khi implement, không phải82 test runtime đã chạy.5 luồng UI có client/server class và sequence; luồng tạo/đẩy nền bổ sung client thực của shared SSE; email-job chỉ server1class+2sequence, client N/A vì không có form nghiệp vụ. Giữ49 candidates toàn TV1, không thêm hành trình giả để đủ hình.

| Tài liệu | Class / sequence / SVG | E / terminal | IMP dự kiến | Điểm mở |
|---|---|---|---|---|
| [Popup và số cuộc trò chuyện chưa đọc](chat-popup-and-badge/design.md) | 2 / 3 / 5 | 7 / 8 | 10 | Không điểm mở riêng |
| [Xếp hàng, gửi và retry email](email-queue-job/design.md) | 1 / 2 / 3 | 0 / 0 | 14 | DR-NOTIFICATION-EMAIL-ATTEMPTS, DR-NOTIFICATION-EMAIL-LIFECYCLE |
| [Bật và tắt popup toàn bộ Chat](mute-all-chat/design.md) | 2 / 2 / 4 | 3 / 4 | 9 | Không điểm mở riêng |
| [Bật và tắt popup từng cuộc trò chuyện](mute-conversation/design.md) | 2 / 3 / 5 | 6 / 7 | 10 | Không điểm mở riêng |
| [Bật và tắt thông báo của bài](mute-post/design.md) | 2 / 2 / 4 | 3 / 4 | 10 | Không điểm mở riêng |
| [Tạo, gộp và đẩy thông báo theo kết quả nghiệp vụ](produce-dispatch-notifications/design.md) | 2 / 4 / 6 | 0 / 0 | 17 | GAP-SC-M07-001 |
| [Xem, đọc, mở đích và đánh dấu thông báo](read-notifications/design.md) | 2 / 3 / 5 | 39 / 43 | 12 | GAP-SC-M07-003, DR-NOTIFICATION-PAGINATION |

Primary coverage7SC: SC-M07-003/004/005/007/008/009/010 với44E. SC006 phản hồi proposal là handoff bổ sung14E/15terminal, owner Administration; tổng58E/66terminal được trace. SC001/002 Follow thuộc Interaction TV2, không bỏ sót rồi gán Notification. Đọc nguồn M07 tổng10SC/72E không có nghĩa cần10tài liệu; AUT được nhóm vào journey đúng owner.

| AUT nguồn | Tài liệu chịu trách nhiệm thiết kế |
|---|---|
| AUT001/002/003/006 | [Tạo, gộp, đẩy](produce-dispatch-notifications/design.md): whitelist/recipient, upvote fixed window, aftercommit SSE, firstpublic follower |
| AUT004/005 | [Email queue/job](email-queue-job/design.md):6types, minute tick, initial+3retry |
| AUT007 | [Đọc và proposal handoff](read-notifications/design.md): lifecycle projection, role write M10 |
| AUT008 | [Popup/badge](chat-popup-and-badge/design.md): pertab popup, count distinct visible conversations |
| AUT009 | [Mute cuộc trò chuyện](mute-conversation/design.md): clear pair cùng Chat departure transaction |

5RULE nguồn được dẫn trong mỗi flow, giữ status nguồn FR-M07 v1.5 Đã chốt; US Chờ duyệt; SC v1.5 Đang soạn. Structured source có3GAP dù intro còn ghi2; không sửa nguồn hoặc coi quyền viết liên tục là approval.

## 2. Quy tắc codegen không được làm sai

- Read click phải **commit isRead trước request đích**. Target404/503 vẫn read; foreign/BANNED/Guest bị chặn trước writes. Mở chuông/page không markread; mark-all toàn own unread set, không10row đang nhìn; Chat markers không đổi. Markread không thay lastUpdatedAt.
- Bell10/page20, retained indefinitely. Dữ liệu/thông tin actor qua current owner projection, không foreign repository/SQL hoặc lộ private body. BANNED/DEACTIVATED recipient vẫn lưu khác với viewer/session permission.
- Upvote window **[occurredAt,occurredAt+5phút)** không sliding. Distinct newcomer mới làm actor/read/time đổi, withdrawal hoặc counteduser re-up không thay gì. Policy quyền/mute áp cả append existing window, không chỉ tạo row đầu. CountedUpvoter required refs, unique pair, count derived.
- Mute bài chỉ chặn4event comment/reply/upvote; mention bypassmute không bypassprivate/self/deleted. Mute cuộc/global chỉ popup, không badge/tin/read marker/bell/email. Globalfalse giữ per-state; leave/kick clear per pair cùng Chat tx, rejoin không khôi phục cũ.
- Badge Chat là **số cuộc** có unread visible messages do Chat owner; muted vẫn tính, formermember chỉ phần trước leftAt. ChatOFF vẫn icon/count, không grant mở inbox khi gateoff. chat.* invalidations vẫn cập nhật count dù popup bị mute; route suppression chỉ tab đang xem đúngcuộc.
- Required Notification/queue writes cùng workflow transaction trực tiếp, socketpush saucommit, SMTP ngoài tx/locks. Offline push no-op, không retry từngthiếtbị. Current DB/API catchup; không eventbus/outbox/replaytable/exactlyonce.
- NEW_FOLLOWER onceever pair, firstpublicpost follower notices chỉ current Userfollowers đủquyền, anonymous/edit/restore khônglặp. Post/Interaction/Administration/Statistics giữ actual transition guard; Notification không phát sinh business transition thay owner.

## 3. Những quyết định cần review

| Điểm | Điều cần chốt và giới hạn hiện tại |
|---|---|
| GAP-SC-M07-001 | M01 yêu cầu notice bảo mật chínhchủ nhưng M07 noself chưa định nghĩa causer/ngoại lệ. Không gán actor=null để né. Chặn nhánh tạo security bell, không chặn các luồng đọc/mute độc lập hoặc email channel đã chốt. |
| GAP-SC-M07-003 / M10-001 | Proposal role/account invalid: role không đổi đã rõ, trạng thái đề xuất sau rejection và retry chưa rõ tại Administration. UI disabled không tự là persisted expiry. |
| DR-NOTIFICATION-PAGINATION / NOTE04 | Keyset updatedAt,id +dedup/refresh đề xuất; grouped row di chuyển giữa pages có thể vượt head. Cần chốt consistency/snapshot/reconciliation, chưa hứa tuyệt đối không thiếu ở concurrency. |
| DR-NOTIFICATION-EMAIL-ATTEMPTS | Source retryCount0/statusPENDING không phân biệt chưa gửi/lần đầu thấtbại; chưa có claim/recovery. Đề xuất4metadata fields attemptsStarted,claimToken,leaseUntil,nextAttemptAt, giữ3EmailStatus. Chốt schema/crashbudget trước implementjob. |
| DR-NOTIFICATION-EMAIL-LIFECYCLE | Queued email gặp đổiđịachỉ/xóaanonymize/rút yêu cầu xóa trướcdispatch chưa có sourcepolicy. Không tự snapshotsend/suppress rồi báoSENT giả. |

GAP002 quyền **bắt đầu Follow target DEACTIVATED** thuộc Interaction, được ghi dependency nhưng không tự tạo thiết kế Follow củaTV1. NOTE02 không cam kết push mọi update gộp: dùng countinvalidation+currentAPI, không giả typeevent mới.

SMTP source gateway chỉ send(to,subject,text), không provideridempotency. Reservationcommit trướcSMTP và tokenfencing làm budget/restart bounded, vẫn có thể duplicate nếu accepted rồi crash trước completion; cũng có thể crash trướcsend tiêu một reservation. Tài liệu ghi rõ đánh đổi này, không hứa exactlyonce hoặc đủ4actualSMTPcalls sau crash. Source chỉ yêu cầu tốiđa4opportunities, cách hiểu crash là technicalproposal cần review cùng DR.

## 4. Hiện trạng code và hợp đồng liên module

6entities source được đối chiếu constructor/association: Notification17args, NotificationEmail6args, các pair/setting2args. Warning/Appeal/Proposal OneToOne cần tránh2notificationcùngcontext. Notification không có body/content/windowopen/storedothercount. Schema/index/domainmethods/DTO mới trong thiết kế là đề xuất, chưa được sourcecode implement.

Shared frontend **đã có** SseProvider/SseBus/useSseEvent/fetchAuthorization/UTF8parser/backoff30scap và App reconnect invalidation. Delta là boundedbuffer/schemaguard/statusspecificretry/aborttimer/readinesscatchup. Common backend **đã có** SseService, boundedqueues/fanout và SseHttpLifecycleBridge; authendpoint/sessionbindingadapter còn phải viết. Không tạo provider thứ2, không gọi method SseService.closeSession không tồn tại. MailGateway/SmtpMailGateway hiện gửi1lần, job sở hữu retry.

| Owner cần bàn giao | Contract trọng tâm |
|---|---|
| User TV1 | Current actor/session/account gate, managedrefs/lockorder, safeactor, deliveryrecipient/lifecycle, session revoke→close đúng stream |
| Post/Group TV1 | Current scope/private/owner-review, parentPost của comment, actual publish/mention/upvote transitions, target serialization, safecontext batch |
| Interaction TV2 | Current userfollowers, follow onceever actualguard; noTopicnewpostsubscription |
| Chat TV2 | Visible unreadconversation count, currentmember preference grant/Conversation lock, departurecleanup cùngtx, chat.* invalidations không bị Notificationmute chặn |
| Administration/Statistics TV2 | Proposalstate/action/grant/contextrefs; actual discipline/award outcomes và idempotency; Notification không viết role/points |

## 5. QA và bước tiếp theo

Đã render/check32Mermaid/32SVG nền trắng, kiểm19sequence authored1..N và xem7contact sheets trên nền tối. Audit local links, SHA256 source snapshots và method declarations/calls không phát hiện lỗi. Đây là tĩnh tài liệu, không chứng minh compiler/SQLlocks/runtime. Bằng chứng chi tiết tại mục12 từngdesign và metadata trong flow-manifest.

Checklist tích4luồng không có điểm mở riêng (popup/badge và3mute), còn3luồng giữ[ ] dù đã viết/render/tựreview vì các quyết định trên. Tất cả vẫn userreviewpending. Saureview: chốt DR/GAP→ownerports/schema→Notificationqueries/mutes→transactionalproducers/groupedupvotes→authenticatedstreamintegration→emailjob→82IMP trên PostgreSQL/browser/fakeSMTP. Không emailthật trong lượt tài liệu, không sửa FR/US/SC/ARCH hoặc source app.
