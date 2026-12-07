# Administration — hợp đồng chung để gen code

[Vietnamese Doc] — 07/12/2026. Dùng cùng từng `design.md`. Đây là thiết kế kỹ thuật theo ARCH v0.11/ADR-001/003; không thay trạng thái phê duyệt FR/US/SC hoặc tự đóng GAP nghiệp vụ.

## Ownership và cấu trúc

Administration sở hữu ReportCase, Report, ReportEvidence, Warning, Ban, Appeal, AppealEvidence, Proposal, Banner, BannerDismissal. Common sở hữu ConfigSwitch, ModerationLog, AdminLog; User sở hữu account, role, session và UserWarningStatus. Post sở hữu cả bài và bình luận; Group sở hữu nhóm. Workflow điều phối các owner services, không import repository/SQL của owner khác. FE đặt trong `features/administration`; controller, DTO, repository, interface/impl ở package tương ứng của Administration theo ARCH §5.15. Tên `execute` trong UML chỉ dispatch request của đúng luồng, không phải một endpoint generic hoặc service chạy toàn bộ hành trình trong một transaction.

Các sơ đồ là chữ ký đề xuất cần gộp khi gen module; không tạo nhiều class cùng tên theo từng folder. Entity constructors/fields lấy skeleton hiện tại; các `create`, `overturn`, `respond`, `conclude`, `publishOrUpdate` là mutator/factory cần bổ sung, không giả định source đã có. Interface/impl và owner port phải được kiểm khi gen, không gọi method bằng reflection hoặc serialize JPA graph.

## HTTP, DTO và client

HTTP trả `ApiResponse<T>={code:number,message:string,data:T}`, `code` bằng status thực. Validation trong `data.errors:[{field,message}]`; `data.reason` là chi tiết machine-readable đề xuất cho nghiệp vụ, không thay code số bằng chuỗi. Không dùng ProblemDetail từ report cũ. Shared `apiFetch` unwrap data; feature API không unwrap lần hai. Query/command200, creation201 khi tài liệu ghi rõ; không trả204 rồi parse JSON. Actor, role, root và ownership lấy từ principal/current User owner; không tin body.

DTO discriminated union không nhận nhiều target cùng lúc. IDs theo convention number hiện có, kiểm safe integer trước khi gen; không tự đổi toàn dự án sang string trong lượt này. Instant lưu UTC, hiển thị Asia/Ho_Chi_Minh; ngày chính sách là N×24h, không ngày lịch. Cursor kỹ thuật đề xuất `{scope,viewerId,filterHash,lastAt,lastId}` ký HMAC, bind viewer/filter và kiểm quyền lại từng page. Page size20/max100 là lựa chọn kỹ thuật cho màn chưa có quy định, không áp public suggestion limit3 vào Admin search. Tie bằng ID chỉ pagination ổn định khi nguồn chưa nêu thứ tự nghiệp vụ; fuzzy score/tie không tự chốt.

FE state gồm route target/ref, typed form, server projection, field errors, pending theo command, request generation và viewerEpoch. Bỏ response cũ khi đổi target/account; clear private cache khi mất quyền. Không optimistic đổi role/ban/appeal hoặc tự retry POST unknown. 400 giữ input;401 login theo User;403/404 clear dữ liệu không còn quyền;409 refetch claim/state, giữ draft và yêu cầu người dùng quyết định;503 giữ lối vào và thông điệp cờ theo owner. Không mọi endpoint đều có tất cả mã. Accessibility: focus dialog, label/file errors, pending aria-live, plaintext output. Current `administration/api.ts` mới có banner, các page là skeleton; API/DTO còn lại là phần cần implement.

## Quyền và contextual read

Report queue/detail/claim/actions/conclude dùng cùng predicate: staff hiện tại; không post/comment/account của chính actor; Mod không nhắm Mod khác; Admin không bị báo cáo/cảnh cáo/ban. Group tự nhắm staff và Owner chuyển sau ban còn GAP-M08-004/006, không tự mở rộng cấm/cho. Không dùng actor role snapshot để cấp quyền hiện tại.

Appeal queue/detail/claim/conclude dùng predicate riêng: Mod không xét xử lý do chính mình ra hoặc appellant có role MODERATOR **lúc bị xử lý**; Admin xét mọi appeal kể cả do chính Admin ra. Không mượn luật cấm Admin tự xử lý report cho appeal. Không có bước chuyển lên Admin. Mọi retained/private content phải được owner cấp trong context đúng case/appeal, scope gắn subject và actor; context không là token công khai do client tự tạo. Có log ID không có nghĩa được browse nội dung đã xóa ngoài vụ. Own appeal view tuyệt đối không có reporter, lý do họ chọn, mô tả hay ảnh tố cáo.

BANNED đăng nhập được nhưng chỉ màn khóa, reset password theo User và gửi appeal chính ban hiện hành; không tự mở portal toàn bộ lịch sử. UI handoff cập nhật cho `/banned` có pending/rejected/expired và status tối thiểu; nguồn SC-M09-002 vẫn GAP001 cho phạm vi đọc rộng hơn, giữ GAP mở. Maintenance áp theo User gate; staff cần account/quyền hợp lệ. Cờ Group/Chat không chặn moderation/lifecycle bắt buộc, ADMIN bypass cờ vẫn phải đúng permission owner.

## Transaction, locks và claim

Mỗi command HTTP có transaction riêng. Workflow gọi owner services REQUIRED trên cùng database cho các writes bắt buộc: state, ledger, audit, Notification/email history. Lỗi trước commit rollback toàn command; không lưu appeal kết luận thành công khi inverse effects lỗi. Notification delivery/SSE sau commit; không event bus/outbox/@Async/Flyway. Email provider ngoài transaction theo dispatcher M07. Network unknown sau commit không chứng minh rollback; FE refetch và không replay tự động. Đây là lựa chọn kỹ thuật theo ADR cho GAP-M09-003/M10-004, **GAP nguồn vẫn mở**.

Preflight các User/subject IDs trước transaction; lock User theo ID tăng dần qua owner → content/group theo loại và ID ổn định qua owner → case/appeal/proposal/sanction rows theo loại/ID cố định. Recheck tập ID sau lock; nếu thay đổi cần preplan lại thay vì lấy User lock muộn. Lock order phải thống nhất cả Post/Group/Chat workflows và FK/Notification inserts; chưa chạy PostgreSQL thì không tuyên bố đã loại deadlock. Không giữ transaction qua UI dialog, AI/provider hoặc Cloudinary upload. Các lệnh multi-measure phải preplan toàn bộ liên kết trước khi khóa; không vừa lật warning rồi mới phát hiện ban cần khóa User khác.

`ClaimRules` hiện có chỉ là pure predicates, **không phải ClaimService ghi DB**. Đúng30 phút không thao tác đã expired; holder có timestamp null là lỗi dữ liệu. Queue projection coi expired như unheld, không cần cron/job xóa holder. Claim owner atomic conditional update hoặc FOR UPDATE cả khi hai actor nhận đồng thời. Action/conclude yêu cầu holder là actor **và chưa expired**; predicate `!isHeldByOther` một mình không đủ vì unheld cũng trả false. Actor giữ cũ phải nhận lại sau expiry; không tự tiếp tục action. Mở xem của chính holder còn hiệu lực refresh lastAction; người khác xem không refresh. Không ghi log claim/auto-release. Combined AI appeal cần serialize cả post/rejection identity và linked warning để không có appeal riêng trùng.

### Non-2xx có commit

Warn khi target đã HEAVY: không thêm warning, nhưng ghi `ReportCase.isBanRequest=true`, giữ case OPEN, rồi trả409 `data.reason=BAN_REQUIRED`. Dùng transaction trả `CommittedOutcome` để controller map409 **sau khi commit**; không throw rollback exception làm mất ban request. Không tự ban. Lazy proposal expiry cũng có thể commit EXPIRED trước khi trả409; khác với validation/no-scope/holder rejection không ghi dữ liệu. Phải test riêng hai loại này.

## Persistence cần bổ sung có chủ đích

Snapshot hiện tại không đủ biểu diễn tất cả historic identities:

| Thiếu trong skeleton | Thiết kế cần bổ sung / lý do |
|---|---|
| Warning/Ban không có `roleAtAction` | Snapshot do service lấy lúc sanction; Appeal.roleAtAction phải lấy snapshot xử lý, không current role lúc gửi appeal. Không suy từ User sau revokeMod. |
| Appeal không lưu `rejectedAt`/original action identity | Cần bind đúng lần AI từ chối/lần gỡ và warning đi kèm, kể cả post sửa gửi lại. `post_id` đơn lẻ không đủ. |
| Warning/Ban chỉ liên kết ReportCase, thiếu removal action identity | Thêm association/key đúng lần gỡ để overturn sanctions “cùng lần”, không lật mọi sanction cùng case. Có thể dùng audit action reference ổn định nếu schema owner hỗ trợ; phải review FK, không hardcode suy từ timestamp gần nhất. |
| Report/Warning thiếu scan generation key | Dedup theo content revision/scan finding; unique identity phải persist, không chỉ check in-memory hoặc unique post FK cấm mọi lần quét mới. |
| Banner không có revision | Thêm revision bền; dismissal command phải bind revision để không đóng nhầm nội dung mới. Guest key id+revision; cùng nội dung sửa lại/đơn vị Unicode còn GAP-M10-003. |
| Một OPEN case/target; một pending proposal/type/nominee; một appeal/measure | Constraint/index theo đúng discriminator và null semantics PostgreSQL, serialize cả khi chưa có row. Không coi SELECT rỗng FOR UPDATE là khóa chống hai inserts. |

Các delta này là yêu cầu triển khai schema, chưa sửa DB/CD đã duyệt trong lượt viết tài liệu. Phải cập nhật mapping/migration theo cơ chế schema được ADR cho phép khi triển khai; không tự thêm Flyway. JPA nullable FK chỉ attach reference qua owner khi authorization đã xong, không đi xuyên association để thay nghiệp vụ owner. Report không có status riêng trong Java; effective status/conclusion lấy từ ReportCase, tránh gen một field không có rồi claim đã tồn tại.

Constructors thật cần giữ đúng thứ tự nullable như source. New ReportCase15 args, Report8, Warning10, Ban8, Appeal16, Proposal5, Banner2, BannerDismissal2, evidence2. Gọi factory đề xuất phải delegate constructor thực; entity lấy từ repository do ORM hydrate implicit. Ban constructor hiện đòi ReportCase và bannedBy nonnull dù có association nullable: không tự tạo ban AI/system ngoài chính sách “chỉ con người ban trong case”.

## Chế tài, appeal và kết quả

Warning count1–2 LIGHT7d,3–4 MEDIUM10d,5–6 HEAVY15d; count0 sạch. Thêm warning reset deadline theo mức mới. Bỏ AI hoặc lật warning giữ deadline hiện tại; riêng M08 count0 khi bỏAI còn GAP002, không mượn sàn0 M09 để tự đóng. Decay một bậc đặt4/2/0; mốc mới bắt đầu lúc giảm theo nguồn. `SanctionExpiryJob` duy nhất mỗi phút điều phối probation và temporary ban; read quyền phải xét deadline, không chờ job mới hết hạn chế. Catch-up khi job chậm là lựa chọn triển khai cần review, không tự tạo nhiều bậc nguồn chưa nêu.

Ban trước0→30d,1→90d,tiếp→permanent; mọi ban từng hiệu lực kể cả LIFTED/manual permanent được tính, OVERTURNED loại. Ban ACTIVE chuyển User BANNED; nếu MODERATOR thu USER và AdminLog bySystem ngay cùng ban, không đợi expiry. Unban LIFTED, expire EXPIRED, appeal OVERTURNED khác nhau; không tự khôi phục Mod, Owner hay nội dung. Owner Group mất quyền vì ban phải chạy Group owner succession trong workflow; tie/eligibility và kết luận case sau đổi Owner còn GAP-M11/M08, không gán tội cho Owner mới.

Appeal deadline cố định theo đúng lần: warning issuedAt + probation(levelAfter), ban tạm endsAt, permanent issuedAt+90d, human post removal+30d, AI reject linked warning deadline hoặc3d. `now < deadline` mới gửi. Hồ sơ gửi trong hạn được xét sau expiry. Một measure chỉ appeal một lần, combined AI chiếm cả bài/lần reject và linked warning; không appeal riêng linked AI warning. Không appeal comment/group hide/lock/role demotion.

ACCEPT human post: Post restore đúng removal, Statistics hoàn đúng khoản ledger một lần, Sanction overturn đúng linked action trừ riêng measure có appeal REJECTED. AI post: nếu đã submit lại, giữ post current, chỉ lật warning gốc; nếu chưa thì ngoài nhóm publish, trong nhóm qua gate sạch không rescan. Không gỡ lớp deleted/selfhidden hoặc xử lý chồng chưa chốt. OVERTURNED no-op còn appeal pending vẫn kết luận được; REMOVED warning khác OVERTURNED còn GAP-M09-002. Ban acceptance app+email, warning/post app only. Không đồng nhất conclusion notification với notification từng warning/ban trước đó.

## Audit, delivery và media

Audit append-only bất biến, giữ vĩnh viễn; Admin hành động kiểm duyệt thuộc danh sách nguồn ghi cả ModerationLog và AdminLog. Role accept/resign actor chính người đó; revokeModOnBan actor Hệ thống. Optional reason trong M10 không bị biến thành bắt buộc toàn cục. M08 list không có dòng overturn appeal mới; chỉ AdminLog khi nguồn yêu cầu. Mod log chỉ các vụ chính mình đã xử lý; Admin toàn bộ/filter actor/action; deleted actor vẫn tra username, display [Người dùng đã xóa].

Report conclusion: mọi reporter người dùng nhận cùng kết quả chung; AI không có recipient. ACTION_TAKEN mới gửi target lý do/mức xử lý; DISMISSED không gửi target. Không đưa reporter identity/evidence vào target DTO/email/SSE. Nhóm sau đổi Owner còn GAP006. Submit report không ẩn nội dung, không phát conclusion sớm. AI reject+warning cùng lần tạo một notice gộp; comment hide không có appeal hide, warning nếu có là measure khác. Không tự mở rộng dedup gộp các sự kiện khác ngoài nguồn.

Evidence tối đa3 ảnh, mỗi ảnh≤5MB JPEG/PNG/WebP; validate decoded MIME/bytes và authorize media access, không URL tùy ý cho SSRF. Upload ngoài transaction; recheck quyền/deadline trước lưu, cleanup orphan best effort và theo dõi vận hành khi cloud/DB không atomic. Không xóa retained evidence khi User deleted. Storage outage/cleanup policy là lựa chọn kỹ thuật cần test, không báo nguồn BA đã quyết rollback cloud.

## Các phương án và giới hạn

Direct required transaction giữ kết quả nghiệp vụ nguyên tử trên modular monolith, ít hạ tầng; đánh đổi lock duration và coupling đồng database. Saga/outbox tách process chịu lỗi độc lập hơn nhưng tăng schema, retry, compensation, khác ADR nên chưa áp dụng. Lazy claim/expiry giảm job writes và tránh quyền còn hiệu lực do scheduler trễ, đánh đổi mọi entry phải dùng chung predicate và conditional write. Source GAP còn mở được liệt kê từng flow; self-review tài liệu không phải BA approval hoặc runtime verification.
