# ADR-003 — Quyết định triển khai backend sau Q&A

**Trạng thái:** Accepted — Q&A 2026-12-03; bổ sung package/i18n 2026-12-04 (Q-19/Q-20); đồng bộ trạng thái common/SSE và bổ sung phạm vi audit core scalar 2026-12-05 tại mục 7; bổ sung quyết định quan hệ/khóa và trạng thái entity 2026-12-06 tại mục 8; Q-07 được thay bằng hai chiều trừ hai entity audit, các quyết định nghiệp vụ khác giữ nguyên.
**Ngôn ngữ:** Tiếng Việt theo cuộc trao đổi.

## 1. Phạm vi và thứ tự áp dụng

ADR này cập nhật các lựa chọn triển khai của [ARCH-001](../architecture/ARCH-001-kien-truc-va-skeleton.md), [ADR-001](ADR-001-chia-module-he-thong.md) và [ADR-002](ADR-002-four-layer-backend-modules.md). Các lựa chọn dưới đây thay thế mô tả khác biệt của ARCH-001 v0.4. Không sửa yêu cầu nghiệp vụ FR, không tuyên bố scaffold đã triển khai các chức năng.

## 2. Các quyết định đã chốt

| Mã | Nội dung | Quyết định |
|---|---|---|
| Q-01 | Đơn vị chạy/build | Một main Spring Boot, một Gradle project; Java 25, Spring Boot 4.2.0; một instance backend |
| Q-02 | Cấu trúc | Modular monolith: 11 module nghiệp vụ + common, bốn layer; workflow chỉ điều phối |
| Q-03 | Phối hợp | Gọi service trực tiếp và job; không RabbitMQ, outbox hay event nội bộ |
| Q-04 | Giao dịch | Gom các ghi bắt buộc trong cùng transaction; gọi AI ngoài transaction ghi; SSE sau commit |
| Q-05 | Đọc/ghi liên module | Chỉ qua service; không SQL/JDBC/repository đọc hay ghi trực tiếp bảng module khác, kể cả discovery/statistics |
| Q-06 | Schema | Hibernate ddl-auto=update; không Flyway, không script FK riêng làm phương án mặc định |
| Q-07 | Quan hệ persistence | Có FK tại DB, tạo từ association annotation JPA/Hibernate; cho phép entity xuyên module; hai chiều trừ AdminLog/ModerationLog một chiều, một owning side |
| Q-08 | Cascade | Mặc định không dùng; hạn chế cho cha–con chung vòng đời trong cùng module; không cascade/orphanRemoval xuyên module |
| Q-09 | Mapping | Giữ MapStruct và Lombok; không dùng @Data máy móc trên entity JPA |
| Q-10 | API | JSON envelope {code, message, data}; code số HTTP, HTTP status thực tế khớp code; không ProblemDetail/mã lỗi chuỗi trên wire |
| Q-11 | Ownership | common sở hữu ConfigSwitch, ModerationLog, AdminLog; administration kiểm quyền chỉnh config/xem audit |
| Q-12 | AI | OpenAI Java SDK; gửi bài lưu trạng thái chờ để job quét; tối đa hai lần gọi AI cho mỗi phiên bản nội dung, sau đó lỗi thì chuyển duyệt thủ công; không retry chồng SDK/job |
| Q-13 | Realtime | SSE một kết nối chung mỗi tab, gửi tin bằng HTTP POST; DB là nguồn tải lại khi kết nối gián đoạn |
| Q-14 | Phiên | Access JWT 1 giờ, refresh token 30 ngày; cả hai lưu localStorage; refresh xoay vòng, DB lưu bản băm/trạng thái phiên |
| Q-15 | Google | OAuth redirect qua backend trong popup; backend callback xác minh và cấp phiên; postMessage tới đúng origin frontend; frontend kiểm origin/source và chỉ tiếp nhận/lưu token |
| Q-16 | Local | Hai origin: FE http://localhost:5173, BE http://localhost:8080; CORS allowlist FE; không Vite proxy làm mặc định; cấu hình triển khai để sau |
| Q-17 | Upvote | Đặt trạng thái thêm/bỏ rõ ràng; gửi lặp không đảo trạng thái; điểm/thông báo chỉ thay đổi theo delta thực tế |
| Q-18 | Lưu giữ | Theo từng loại dữ liệu và FR; bài hết 7 ngày chỉ đánh dấu không khôi phục, bình luận giữ nội dung, tài khoản xử lý PII theo FR, audit append-only; thời hạn chưa có FR vẫn mở |
| Q-19 | Tổ chức package (2026-12-04) | Bốn layer logic không giới hạn bốn thư mục. Controller chỉ chứa controller; service chỉ chứa service/use case. Config/properties, security, exception, dto.response, web helper và util.time tách riêng theo ADR-002 cập nhật; test theo cùng package. |
| Q-20 | i18n backend (2026-12-04) | Người dùng chọn giữ thông báo tiếng Việt như hiện tại. Không thêm MessageSource/resource bundle/chọn locale trong MS1; không thêm businessCode/khóa i18n vào envelope. DEC-128 về frontend một locale vi theo khóa vẫn giữ nguyên. |

## 3. Hệ quả và các phương án đã cân nhắc

| Quyết định chọn | Phương án thay thế | Đánh đổi chấp nhận |
|---|---|---|
| Gọi trực tiếp + job | Outbox + RabbitMQ | Ít hạ tầng; phải lưu trạng thái/phiên bản/lần thử để phục hồi và chống ghi trùng |
| Hibernate update | Flyway + validate | Entity thuận tiện cho local; không có lịch sử migration tái lập, cần kiểm schema thực tế kể cả FK |
| Entity association xuyên module | ID-only + FK bằng DDL riêng | Hibernate có metadata tạo FK; entity có thể phụ thuộc vòng, cần ngoại lệ persistence trong ArchUnit |
| Chỉ đọc qua service | SQL đọc xuyên module | Bảo vệ ownership; cần batch API và đo chi phí ghép/lọc/phân trang, không khẳng định đã tối ưu tải |
| MapStruct/Lombok | Mapping/accessor thủ công | Giảm code lặp; thêm annotation processing và cần kiểm soát equals/hashCode/toString của entity |
| Envelope code số HTTP | DTO trực tiếp + ProblemDetail code chuỗi | Giữ contract đã chọn; status không phân biệt đủ mọi lỗi nghiệp vụ, chi tiết payload từng endpoint còn thuộc API Contract |
| localStorage cả hai token | Refresh cookie HttpOnly | Chấp nhận JavaScript/XSS có thể đọc cả token dài hạn; xoay vòng không loại bỏ rủi ro này |
| OAuth popup + postMessage | FE nhận mã rồi đổi token; hoặc phiên cookie | Backend giữ nghiệp vụ OAuth; phải kiểm origin/source, popup lifecycle và OAuth state; token không đưa vào URL |
| Upvote đặt trạng thái | Toggle + idempotency key | Gửi lặp cùng trạng thái an toàn; cần unique constraint và cập nhật điểm theo thay đổi thực tế |

## 4. Ranh giới và kiểm chứng

Đồ thị gọi service giữ chiều tầng ở ADR-001. Đồ thị entity có thể hai chiều: không kiểm cấm vòng module trên mọi Java import như trước. Chỉ entity được tham chiếu entity liên module cho persistence; service của caller không được đi qua association để đọc/ghi dữ liệu module khác thay cho gọi service owner. DTO không chứa entity. Cascade xuyên module bị cấm, kiểm N+1 và tải LAZY trong test PostgreSQL.

Hai service ghi có transaction riêng nối tiếp không tạo ra rollback chung. Workflow cần một bước transactional qua bean khác hoặc TransactionTemplate bao toàn bộ ghi bắt buộc. Job nhận việc bằng khóa/cập nhật có điều kiện, lưu phiên bản và số lần thử bền; áp kết quả và điểm/thông báo trong cùng transaction, SSE sau commit. Tối đa hai lần gọi gồm cả lần đầu; không tự cấp lại ngân sách thử sau restart.

## 5. Nội dung còn mở và phạm vi cập nhật

- Trước khi code job, đối chiếu schema hiện có với nhu cầu lưu phiên bản/lần thử/claim bền; nếu thiếu metadata thì thiết kế bổ sung phải được ghi nhận riêng. Đợt mapping vẫn giữ 405 cột, không tuyên bố schema này đã đủ cho mọi cơ chế phục hồi.
- Tần suất/batch/concurrency job, NFR định lượng và dữ liệu kiểm định tải; không tự suy ra từ một instance.
- Danh sách association cần chiều ngược/cascade trong module sẽ xác định theo use case, không mặc định mọi quan hệ UML là JPA association hoặc JPA inheritance.
- Thời hạn dọn token, dữ liệu tạm, audit/provider log chưa được FR quy định; không xóa hash token cũ khi còn cần phát hiện reuse.
- Các body lỗi chi tiết và đường dẫn OAuth callback sẽ được ghi ở API Contract. Không so sánh message để điều khiển frontend và không tự thêm businessCode vào envelope đã chốt.
- Namespace Java, tên property/biến môi trường chưa được chọn lại trong Q&A: scaffold hiện dùng vn.ishare/app.*, các ví dụ com.ishare/ishare.* ở ARCH phải được đối chiếu khi code.
- Chỉ cấu hình local; domain/TLS/reverse proxy/triển khai để sau. Stack frontend và các OPEN ngoài phạm vi Q&A giữ nguyên.

Đợt này cập nhật tài liệu và công cụ sinh góc nhìn ownership EC/CD/DB, không sửa source/backend, FR, EC/CD/DB-SYS hay tạo schema thật. Các mô hình SYS/Mxx vẫn là góc nhìn BA; CODE-MODULES là góc nhìn ownership mới.

## 6. Đối chiếu lịch sử common/SSE, 2026-12-05

Trạng thái audit/OPEN-AUDIT-READ trong snapshot này được thay bằng mục 7 bên dưới.

Đồng bộ implementation, không thay Q-01–Q-20, ownership, FR hoặc schema. Common đã
có ConfigSwitch/seed/cache/API, HTTP/CORS, thời gian/cursor/claim, rate limiter,
SMTP/Cloudinary và SSE core một instance. FileStorage.delete(StoredFile) giữ đủ
publicId/resourceType; StatPeriod nằm trong common.enums, ALL_TIME trả cận dưới
null. Backend giữ message tiếng Việt theo Q-20; frontend vẫn theo DEC-128.

Phần SSE đã có: SseProperties/SseConfiguration, SseMessage, SseService/SseServiceImpl
và các lớp common.web.sse quản lý identity/readiness, hàng đợi hữu hạn, snapshot
khung UTF-8, worker gửi, heartbeat comment lúc rảnh, expiry/shutdown và metrics.
Bốn layer logic vẫn giữ nguyên; không chuyển config hoặc transport vào controller.
SSE core được review đủ năm bước, không đồng nghĩa endpoint/auth/FE đã tích hợp.

Mười tham số môi trường và giá trị mặc định xem [ARCH-001 v0.9 §5.7.4](../architecture/ARCH-001-kien-truc-va-skeleton.md#574-đẩy-sự-kiện-thời-gian-thực)
và [README backend](../../../../../source/backend/README.md#common-sse-core---current-implementation).
Chúng là budget một instance cần restart để thay đổi, không phải công suất đo
được. Comment đầu tiên đi qua queue để flush headers; heartbeat sau đó theo idle
interval 25s mặc định, dùng timer do SmartLifecycle quản lý. Không thêm event bus,
@Async, outbox/RabbitMQ, Redis hoặc bảng log sự kiện SSE.

Overflow chỉ đóng kết nối quá tải; phần queued/pre-ready/in-flight cùng tính
ngân sách count/byte. Worker dùng chung có giới hạn; tất cả worker kẹt mạng vẫn
có thể làm chậm các luồng khác. Shutdown dừng admission, chờ một grace chung rồi
interrupt best-effort/detach logic; không hứa hủy tức thì mọi socket write.
Không có durable replay/exactly-once. Owner kiểm quyền và gửi sau commit; FE
cần parser có Authorization phù hợp, reconnect hữu hạn và đồng bộ API tránh gap.

JWT, principal/CurrentUser, kiểm tài khoản/phiên và thu hồi thật, endpoint
/api/v1/stream có xác thực và FE chưa triển khai. Audit/AdminLog/ModerationLog
cùng FK đích vẫn chờ module liên quan. OPEN-AUDIT-READ giữ nguyên mâu thuẫn owner
hợp đồng đọc/chiều phụ thuộc; chưa chọn phương án mới và không tạo placeholder.

Đợt bàn giao SSE đã đóng gói bootJar offline và kiểm tra archive không có private
env/test/fixture/thư viện test. Kiểm thử HTTP thật của pipeline hiện tại,
concurrency/client chậm/shutdown, full regression/PostgreSQL và load chưa chạy
theo yêu cầu chỉ tạo/chạy test khi được yêu cầu. Kết quả test Step 1 cũ không
chứng minh registry/queue/lifecycle hiện tại. Test/fixture vẫn local/ignored,
clone repo không nhận các suite này.

Lượt đồng bộ tài liệu này chỉ đối chiếu source và cập nhật trạng thái, không
chạy build/test/provider/DB hay sửa code, quyết định nghiệp vụ hoặc schema.

## 7. Mốc lịch sử core audit scalar, 2026-12-05

**Mốc lịch sử:** trạng thái FK/DTO ở mục này được thay bởi mục 8 ngày 2026-12-06; chính sách caller transaction vẫn giữ.

Người dùng đã chốt tách AuditCommandService/AuditCommandServiceImpl và
AuditQueryService/AuditQueryServiceImpl, đều trong common. OPEN-AUDIT-READ đóng
về ownership/chiều phụ thuộc; administration kiểm quyền và triển khai API/màn
hình sau, không có interface administration được implementation common sử dụng.

Phạm vi core không quyết định cách module gọi log: thời điểm, transaction,
retry, đồng bộ/bất đồng bộ và xử lý lỗi do module sử dụng quyết định. Không còn
yêu cầu core bắt buộc audit phải cùng transaction với mọi thao tác nghiệp vụ.
Q-04 về các ghi nghiệp vụ bắt buộc giữ nguyên; không mặc định xếp mọi audit write
vào nhóm đó. Code core không thêm @Transactional/REQUIRES_NEW/MANDATORY, event/
after-commit/async/retry hay bắt rồi bỏ lỗi; repository dùng semantics Spring Data
thông thường và có thể tham gia transaction caller.

Theo yêu cầu scalar trước/FK sau và QU-13, hai entity/repository hiện chỉ có:
id identity, action_type varchar(30), reason text (Admin tùy chọn, Moderation
bắt buộc), created_at timestamptz/Instant, is_by_system/is_by_ai. Hibernate
@Immutable/cột không updatable/getter bảo vệ luồng update ORM, không chứng minh
không ai sửa/xóa DB. Không có API/service sửa/xóa hoặc công việc dọn audit.

DTO Command/Query/View chỉ chứa scalar được hỗ trợ. Command dùng Clock và strict
MapStruct; Query dùng owner Specifications, lọc AND action/cờ (cả false)/khoảng
[từ,đến), sort createdAt DESC,id DESC, page từ 0, mặc định 20, size 1..100, kiểm
miền offset. Detail ID dương trả Optional, không trả entity hoặc join owner khác.
Các giới hạn 20/100 là thông số core ban đầu đã review, không phải số FR quy định.

Cả 18 FK vẫn hoãn, kể cả config_switch_id dù entity ConfigSwitch đã có. QU-13
yêu cầu bổ sung association/DTO/validation/reference/mapper/query/view trong cùng
đợt triển khai entity đích; không tạo entity giả, ID-only substitute hay bỏ input
đã nhận. Thêm cột không khôi phục được actor/target của bản ghi scalar cũ.
FR audit giữ nguyên làm đích đầy đủ; chưa đáp ứng nhật ký có danh tính/đối tượng
hoặc quyền Mod chỉ xem phần của mình/ngoại lệ khiếu nại. Không mở audit endpoint.

Xem [ARCH-001 v0.10](../architecture/ARCH-001-kien-truc-va-skeleton.md),
[QU-13](../data-model/conventions.md#qu-13---checklist-fk-audit-khi-triển-khai-entity-khác)
và [README](../../../../../source/backend/README.md#audit-core---staged-scalar-mapping-qu-13).
Đã review bước 1-4; bàn giao bước 5 có source review và bootJar offline, archive
không chứa private env/test/fixture/thư viện test. Chưa tạo/chạy test, khởi động
backend/DB, xác minh PostgreSQL/schema/FK hay đo truy vấn/tải theo yêu cầu hiện tại.
Không tuyên bố full audit hoặc nghiệm thu runtime; không sửa lược đồ logic DB/FR.


## 8. Q&A module/entity và trạng thái source, 2026-12-06

- PK độc lập: Long/IDENTITY, không sequence riêng. Sequence từng được trao đổi nhưng người dùng đã chọn quay lại IDENTITY.
- PostTrendingStat/TagTrendingStat/TopicTrendingStat độc lập, MapsId + OneToOne hai chiều tới Post/Tag/Topic; không JPA JOINED.
- Entity hai chiều, riêng AdminLog/ModerationLog một chiều; không miễn AiDecisionLog.
- Tên field ngược theo vai trò do người triển khai rà và trình review; giữ CD khi phù hợp.
- Chưa bytecode enhancement. LAZY không chứng minh không SELECT phụ/N+1.
- List theo CD, không OrderColumn mặc định; helper giữ hai phía, không association trong toString/equals/hashCode, mặc định identity equality.
- Audit đã có đủ 18 association + ID DTO/mapping/filter; reference không thay kiểm quyền/tồn tại, không backfill lịch sử, không đổi transaction service.
- Đã có 143 package-info cho 11 module, 62 entity mới/43 enum; tổng 65 bảng/405 cột/137 FK ở source. Không tạo controller/service/repository nghiệp vụ, config module, job hoặc dependency mới.
- Chỉ source/compile/package/archive review; chưa kiểm runtime/PostgreSQL/query plan/load hoặc chạy test. Không gọi full audit/business integration đã hoàn tất.

Xem ARCH-001 v0.11 và register/plan module/entity. Mục 7 giữ làm lịch sử scalar,
không tiếp tục coi các FK còn hoãn sau checkpoint mới.
