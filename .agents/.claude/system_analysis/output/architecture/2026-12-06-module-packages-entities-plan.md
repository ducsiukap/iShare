# Plan dựng package module và ánh xạ entity — triển khai tuần tự

<!-- [Vietnamese Doc] Theo yêu cầu người dùng; trạng thái: chờ review plan. -->

> **Hướng dẫn thực thi:** dùng superpowers:executing-plans, thực hiện tuần tự ngay trong workspace hiện tại. Sau mỗi bước chính, dừng để người dùng review; chỉ tiếp tục khi có yêu cầu rõ ràng. Không tự commit/push, tạo/chạy test hoặc khởi động backend/DB/provider.

**Mục tiêu:** tạo cấu trúc package cho 11 module và triển khai đầy đủ entity theo thiết kế DB đã chốt, bao gồm quan hệ hai chiều; AdminLog/ModerationLog là ngoại lệ một chiều.

**Kiến trúc:** một modular monolith, một main và một Gradle project, namespace vn.ishare. Các layer controller/service/repository/entity được tách theo trách nhiệm, có package hỗ trợ riêng. Quan hệ entity được phép xuyên module; quyền gọi service và quyền đọc/ghi dữ liệu vẫn theo owner.

**Công nghệ giữ nguyên:** Java 25, Spring Boot 4.2.0, Jakarta Persistence/Hibernate, PostgreSQL, Lombok chọn lọc, MapStruct cho phần audit hiện có. Không thêm thư viện hay cấu hình module theo suy đoán.

**Trạng thái khảo sát ngày 2026-12-06:** source/backend/src/main/java/vn/ishare chỉ có common; đã có ConfigSwitch, AdminLog, ModerationLog. Hai entity audit hiện scalar-only, các FK còn hoãn. Git status tại thời điểm lập plan sạch. Đây là ghi nhận tại thời điểm khảo sát, phải kiểm lại trước khi thực thi.

## 1. Căn cứ và cách giải quyết khác biệt

Đường dẫn dưới đây tính từ thư mục chứa plan:

- [ARCH-001](ARCH-001-kien-truc-va-skeleton.md), đặc biệt §5.1–5.4, §5.7 và phụ lục ownership.
- [ADR-001](../adr/ADR-001-chia-module-he-thong.md).
- [ADR-002](../adr/ADR-002-four-layer-backend-modules.md).
- [ADR-003](../adr/ADR-003-backend-implementation-decisions.md).
- [EC-CODE-MODULES](../data-model/ec/EC-CODE-MODULES.md).
- [CD-CODE-MODULES](../data-model/cd/CD-CODE-MODULES.md).
- [DB-CODE-MODULES](../data-model/db/DB-CODE-MODULES.md).
- Sơ đồ theo owner: ../data-model/db/diagrams/DB-CODE-<module>.puml và ../data-model/cd/diagrams/CD-CODE-<module>.puml.
- [Convention, gồm QU-13 audit](../data-model/conventions.md).
- [README backend](../../../../../source/backend/README.md).

Quyết định mới của người dùng được ưu tiên so với câu cũ “hai chiều khi cần”:

1. Quan hệ thực sự giữa các entity thông thường được ánh xạ hai chiều, kể cả xuyên module và quan hệ tự tham chiếu.
2. Ngoại lệ chỉ gồm AdminLog và ModerationLog: log tham chiếu một chiều tới entity đích, phía đích không có collection/reference ngược tới hai loại log.
3. AiDecisionLog không tự được hưởng ngoại lệ chỉ vì có chữ Log trong tên.
4. Hai chiều trong object không tạo FK thứ hai, bảng nối thứ hai hay quyền truy cập owner mới.
5. Nếu DB và CD khác nhau về cardinality/khóa/kế thừa, ghi rõ khác biệt và dừng phần bị ảnh hưởng để review; không âm thầm sửa thiết kế hoặc chọn annotation theo tiện lợi.

## 2. Phạm vi, loại trừ và đánh đổi

### Có triển khai

- Package module, package của các tầng và các package hỗ trợ đã chốt.
- Entity cho các bảng còn hiệu lực; enum/value mapping cần trực tiếp cho entity.
- Mapping cột, khóa, constraint đã thiết kế, FK, owning/inverse side, helper đồng bộ quan hệ.
- Hoàn thiện FK audit và các điều chỉnh DTO/mapper/service audit hiện hữu bắt buộc để không bỏ mất dữ liệu tham chiếu.
- Tài liệu ownership, ma trận mapping và checklist kiểm chứng chưa chạy.

### Không triển khai

- Controller/API, service nghiệp vụ, repository mới, mapper/DTO nghiệp vụ mới, job, workflow hay provider integration.
- Cấu hình riêng từng module, datasource/transaction manager/Security chain mới, migration framework, cache hay retry mới.
- JWT/OAuth/AccountGate, stream endpoint, tích hợp SSE/mail/rate limit nghiệp vụ.
- Seed dữ liệu demo, gọi DB thật, tự cài Docker hoặc thay đổi schema đang chạy.
- Lớp thống kê/dẫn xuất không còn bảng, chỉ để “đủ số lớp CD”.
- Test mới, chỉnh test cũ, chạy test hoặc lấy kết quả test lịch sử làm bằng chứng cho mapping mới.

### Phương án được chọn

Khởi tạo package bằng package-info.java, triển khai scalar trước rồi hoàn tất toàn bộ đồ thị quan hệ. Cách này cho điểm review rõ và không cần entity giả; đổi lại trạng thái trung gian CHƯA là mô hình persistence hoàn chỉnh, tuyệt đối không chạy ứng dụng trên DB ở bước scalar.

Tạo entity hoàn chỉnh theo từng module sẽ có lát cắt nhỏ hơn nhưng đồ thị FK có vòng và phụ thuộc ngược so với service, dễ sinh stub/ID tạm hoặc kéo cả module khác vào. Không dùng cách đó trong plan này. Không tách thành Gradle subproject.

Ánh xạ hai chiều tăng khả năng điều hướng nhưng tăng đồ thị phụ thuộc, chi phí đồng bộ collection và nguy cơ lazy load. LAZY và helper không bảo đảm hết N+1, SQL dư hoặc mất cập nhật đồng thời. Những kiểm chứng đó phải làm khi có truy vấn/transaction thực tế và khi người dùng cho phép test.

## 3. Danh mục file và ownership dự kiến

Gốc Java: source/backend/src/main/java/vn/ishare.

Mỗi module có package-info.java ở package gốc và các package:
controller; service; service.interfaces; service.impl; repository; entity; dto; dto.request; dto.response; mapper; enums; exception.

Package-info.java mô tả trách nhiệm bằng Javadoc, không đăng ký Spring bean và không tự áp annotation nullability cho toàn cây khi chưa khảo sát. Package chưa có lớp dùng file này để được Git theo dõi. Không tạo class/interface rỗng, .gitkeep hoặc config rỗng.

Chỉ module thực sự cần entity/enum mới có các class tương ứng. Không tạo workflow vì đợt này không có điều phối. Không đổi namespace theo các ví dụ com.ishare cũ.

| Module | Entity dự kiến: mỗi tên là <module>/entity/<Tên>.java | Số bảng |
|---|---|---:|
| user | LoginSession, MagicLink, PolicyConsent, PolicyVersion, Profile, ReactivationCode, User, UserWarningStatus | 8 |
| ai | AiDecisionLog, PostSummary | 2 |
| topic | ChosenTopic, PostTag, PostTopic, SuggestedTopic, Tag, Topic, TopicSuggestion, TopicSuggestionFeedback | 8 |
| post | Comment, Mention, Poll, PollOption, PollSelection, Post, PostAttachment, PostRevision, Upvote | 9 |
| group | Group, GroupJoinBlock, GroupJoinRequest, GroupMember | 4 |
| interaction | Bookmark, Follow | 2 |
| chat | ChatJoinRequest, ChatMemberProposal, Conversation, ConversationMember, Message | 5 |
| administration | Appeal, AppealEvidence, Ban, Banner, BannerDismissal, Proposal, Report, ReportCase, ReportEvidence, Warning | 10 |
| discovery | PostTrendingStat, TagTrendingStat, TopicTrendingStat | 3 |
| statistics | Badge, EarnedBadge, EarnedTitle, Leaderboard, LeaderboardEntry | 5 |
| notification | CountedUpvoter, MutedConversation, MutedPost, Notification, NotificationEmail, NotificationSetting | 6 |
| common, đã có | AdminLog, ConfigSwitch, ModerationLog | 3 |
| **Tổng mục tiêu** | **62 entity mới + 3 entity hiện có, cần đối chiếu lại ở bước 1** | **65** |

Tài liệu DB ghi baseline 405 cột, 65 PK, 137 FK (47 nội bộ/90 xuyên module). Dùng để đối chiếu sau khi lọc đúng thiết kế cuối, không coi bộ đếm là đủ chứng minh mapping đúng. Không đếm lại các dòng lặp trong phụ lục hoặc entity ngoại lai chỉ xuất hiện để minh họa FK.

File sửa ngoài entity:
- common DTO/mapper/command/query/specification hiện có: chỉ phần tương ứng FK audit ở bước 5.
- source/backend/README.md.
- ARCH-001, ADR-002/003 và conventions.md: đồng bộ quyết định quan hệ, không thiết kế lại DB.
- Cùng thư mục plan: 2026-12-06-module-entity-mapping-register.md, tạo tại bước 1, theo dõi danh mục và tình trạng.

## 4. Quy tắc mapping bắt buộc

### Khóa, cột và kiểu

- Tên entity/bảng/cột/FK/unique bám tài liệu; quote identifier reserved khi thật sự cần, không bật global quoting.
- Generation strategy phải xác minh từ thiết kế; không mặc định IDENTITY cho khóa PK=FK hoặc đặt thêm ID.
- Instant cho mốc thời gian, đúng nullability/precision/length; enum STRING và đúng tập giá trị.
- Không thêm BaseEntity, version, timestamp, soft-delete column hoặc SQL default chỉ vì tiện.
- Không bật @SQLDelete/filter/soft-delete toàn cục: đợt này ánh xạ trường trạng thái đã có, hành vi xóa thuộc module triển khai sau.
- Không lưu thuộc tính dẫn xuất thành cột nếu DB đã loại; không tạo lại 9 bảng đã loại.
- Post.embedding cần float[] và mapping vector(1536) theo thư viện Hibernate Vector hiện có. Không gọi OpenAI hoặc tự tạo extension.
- Nội dung Tiptap/JSON, enum và các kiểu đặc biệt phải theo convention; không đổi text thành jsonb hoặc ngược lại theo suy đoán.
- Ba bảng trending có PK đồng thời FK: đối chiếu thiết kế kế thừa CD với DB trước khi chọn mapping. Không thêm ID sinh riêng, không tự đổi sang JPA JOINED làm owner Post/Tag/Topic đổi mô hình đa hình. Ghi lựa chọn có căn cứ ở bước 1; khác biệt cần quyết định thì dừng review.

### Quan hệ hai chiều

- 1–N: FK ở @ManyToOne + @JoinColumn; phía @OneToMany dùng mappedBy trỏ đúng tên Java field.
- 1–1: duy nhất một phía ghi FK, phía còn lại mappedBy; constraint unique theo thiết kế. Shared-PK dùng mapping phù hợp đã duyệt.
- Bảng liên kết có entity riêng giữ nguyên entity và PK/cột của nó; không thay bằng @ManyToMany để bỏ bảng nghiệp vụ.
- Nhiều FK tới cùng một entity phải có tên field và inverse riêng (actor/target, sender/recipient...). Không gộp collection.
- Quan hệ tự tham chiếu dùng parent/children hoặc vai trò được thiết kế; không helper đệ quy gọi qua lại vô hạn.
- JoinColumn chỉ có một nguồn ghi; không giữ đồng thời field ID writable và association writable cho cùng cột.
- Entity quan hệ xuyên module không cho phép controller/service đi xuyên association để đọc/ghi dữ liệu owner khác.

### Đồng bộ và định danh

- Không Lombok @Data, @Setter toàn lớp, @ToString/@EqualsAndHashCode bao gồm association.
- Constructor JPA protected; không final entity hoặc method cản proxy khi cần proxy. Không public setter ID/collection.
- Chỉ cung cấp helper theo quan hệ đã có: addX/removeX/changeX (tên cụ thể chốt trong register).
- Helper phải idempotent khi thêm lại cùng đối tượng; chuyển owner xử lý cả phía cũ/mới; tránh vòng gọi helper giữa hai phía.
- FK bắt buộc không được flush trong trạng thái tách rời trái constraint. Remove không mặc nhiên xóa entity; định nghĩa rõ thao tác chuyển, từ chối hoặc xóa do service owner quyết định.
- Collection khởi tạo rỗng và mutation đi qua helper; không expose collection mutable cho caller sửa một phía. Collection view không là cam kết không lazy-load.
- Ưu tiên giữ identity equality mặc định nếu không có nhu cầu so sánh khác instance. Nếu cần equals/hashCode, quyết định tường minh theo từng loại khóa, proxy-safe, hash ổn định trước/sau persist; không gộp hai entity transient chỉ vì id cùng null.
- Chọn Set/List theo ngữ nghĩa, không dùng Set để chữa N+1. Không tự thêm @OrderColumn hoặc sorting có thể sinh UPDATE/cost không có trong thiết kế.

### Fetch, cascade và SQL

- Khai báo LAZY có chủ đích; đặc biệt to-one không để EAGER mặc định ngoài ý muốn.
- Inverse OneToOne nullable/PK chung phải ghi giới hạn lazy theo phiên bản Hibernate thực tế. Không hứa annotation LAZY luôn loại SELECT, không tự bật bytecode enhancement ở bước entity.
- Cascade mặc định rỗng; orphanRemoval=false. Không cascade xuyên module, không cascade từ log; không CascadeType.ALL/REMOVE hàng loạt.
- Không thêm @BatchSize, default_batch_fetch_size, eager graph hay fetch join toàn cục theo suy đoán. Query/service sau này quyết định fetch plan/projection; pagination fetch collection cần đánh giá riêng.
- Không entity serialization qua API; không getter/toString/helper tính toán tự đi toàn đồ thị. Helper đồng bộ collection có thể phải load collection: ghi nhận thay vì tuyên bố zero-SQL.
- Đồng bộ object không chống concurrent lost update; transaction, locking/version và bulk DML context do module quyết định sau.

### Audit một chiều

AdminLog/ModerationLog chỉ có association tới đích, không inverse log fields ở User/Post/.../ConfigSwitch. Giữ append-only và Clock hiện có; không thêm transaction/retry/async vào audit service. Dòng audit cũ không tự có FK; không backfill giả.

## 5. Các bước thực hiện và điểm dừng review

### Bước 1 — Lập register entity, cột và quan hệ

**Tạo:** architecture/2026-12-06-module-entity-mapping-register.md (cùng thư mục plan).

- [ ] Ghi trạng thái git, danh sách source hiện hữu; giữ mọi thay đổi của người dùng.
- [ ] Đọc DB-CODE/EC-CODE/CD-CODE theo từng owner; lọc 65 bảng cuối và 9 bảng đã loại.
- [ ] Mỗi entity có path, table, PK strategy, enum path, field/cột/type/nullability/default/constraint và nguồn mục/diagram.
- [ ] Mỗi quan hệ có mã duy nhất, owner FK, field Java, inverse field, mappedBy, cardinality, nullable, fetch, cascade, helper và trạng thái.
- [ ] Phân biệt 137 FK dự kiến với inverse fields bổ sung; lập 18 dòng audit theo QU-13.
- [ ] Đối chiếu enum cần persistence; tái sử dụng enum common, không tạo toàn bộ enum chỉ vì xuất hiện trong phụ lục.
- [ ] Liệt kê điểm cần quyết định: trending inheritance/shared PK, OneToOne lazy, quan hệ đa đích, cycle, unique/constraint chưa rõ.
- [ ] Chốt quy tắc identity/collection/helper theo từng quan hệ để bước code không phải đoán.
- [ ] Chỉ đánh dấu register “sẵn sàng” khi không còn khác biệt mapping chưa quyết định.

**Review:** người dùng xem ownership, mapping đặc biệt và các khác biệt. Chưa tạo Java hoặc thay thiết kế nguồn.
**DỪNG — chờ review bước 1; câu hỏi hoặc im lặng không là chấp thuận.**

### Bước 2 — Dựng package của 11 module

**Tạo:** các package-info.java theo mục 3. **Không sửa:** common runtime hoặc build.gradle.

- [x] Tạo package gốc và các tầng/support packages đã liệt kê cho đủ 11 module.
- [x] Viết Javadoc về owner và trách nhiệm; repository/entity nội bộ, service public qua hợp đồng.
- [x] Không tạo config/security/job/integration/workflow rỗng.
- [x] Kiểm danh sách path, tránh vô tình tạo thư mục com.ishare hoặc build subproject.
- [x] Chạy compileJava offline và git diff --check; ghi số package/file thực tế.

**Review:** cây thư mục và nội dung package contract. Không có bean/API/schema mới.
**DỪNG — chờ review bước 2.**

### Bước 3 — Triển khai scalar và enum cần cho 62 entity

**Tạo:** <module>/entity/<Tên>.java, <module>/enums/<Enum>.java theo register đã duyệt.

Thứ tự làm việc trong bước: user/topic/post/group; interaction/chat; administration; ai/discovery/statistics/notification. Đây là thứ tự tổ chức file, không phải thứ tự dependency service hay chạy schema.

- [x] Mỗi entity ánh xạ scalar/PK theo register, constructor JPA và getter có chọn lọc.
- [x] Chưa đưa FK thành Long tạm, chưa tạo association tới class giả.
- [x] Với PK=FK, chỉ dựng phần khóa đúng register, chưa sinh thêm khóa hoặc generator tạm.
- [x] Enum giữ đúng tên/giá trị và module; import common khi đúng ownership.
- [x] Mapping vector và kiểu đặc biệt theo register; không cài extension hay đổi DB.
- [x] Không constructor có nghiệp vụ giả hoặc giá trị mặc định làm che trường thiếu. Constructor tạo mới đầy đủ được bổ sung khi quan hệ đã có.
- [x] Kiểm 62 file mới và 3 entity cũ, trường bị loại không bị tạo lại.
- [x] compileJava offline, git diff --check; ghi trạng thái “scalar-only, chưa dùng persistence”.

**Review:** tất cả thuộc tính, kiểu, enum, PK. Không chạy application/context/DDL; thiếu FK ở điểm dừng này là staging có chủ đích.
**DỪNG — chờ review bước 3.**

### Bước 4 — Hoàn tất đồ thị quan hệ hai chiều ngoài audit

**Sửa:** entity vừa tạo và ConfigSwitch chỉ khi quan hệ ngoài audit thực sự yêu cầu; cập nhật register.

- [x] Thực hiện từng mã quan hệ: owning side và inverse side trong cùng gói sửa.
- [x] Quan hệ không theo chiều phụ thuộc service vẫn được xử lý đúng association đã chốt.
- [x] Bổ sung helper, ràng buộc detach/reparent và collection/identity theo mục 4.
- [x] Hoàn thiện PK=FK/trending theo quyết định bước 1; rà unique và tự tham chiếu.
- [x] Hoàn thiện constructor/creation API cần cho entity, không thêm service/repository.
- [x] Review thủ công mỗi FK: một nguồn ghi, mappedBy đúng, không join table thừa, không EAGER/cascade ngoài register.
- [x] Kiểm đối tượng mới chưa có ID, thao tác lặp, chuyển owner, nullable/required; chỉ source review, không chạy test.
- [x] QU-13: entity đích ở bước 3 mới là scalar staging; chưa được báo “hoàn tất” ở bước 4 nếu thiếu audit FK. Bước 5 là phần hoàn tất ngay sau review bước này, không trì hoãn tới triển khai nghiệp vụ.
- [x] compileJava offline và git diff --check. Ghi rõ “quan hệ ngoài audit hoàn tất ở source; audit FK chờ bước 5”.

**Review:** register 2 phía, helper và rủi ro lazy/SQL theo từng loại quan hệ.
**DỪNG — chờ review bước 4.**

### Bước 5 — Hoàn thiện 18 FK audit và hợp đồng đang có

**Sửa các file hiện hữu:**
- common/entity/AdminLog.java, ModerationLog.java.
- common/dto/audit/AdminEntry.java, ModerationEntry.java, AdminLogQuery.java, ModerationLogQuery.java, AdminLogView.java, ModerationLogView.java, AuditContracts.java khi cần.
- common/mapper/AdminLogMapper.java, ModerationLogMapper.java.
- common/service/impl/AuditCommandServiceImpl.java, AuditQueryServiceImpl.java.
- common/repository/specification/AuditLogSpecifications.java.
- Common service interfaces chỉ sửa chữ ký khi hợp đồng thật sự đổi.
- conventions.md checklist QU-13.

- [x] Bổ sung FK cả ConfigSwitch và các entity mới theo 18 dòng register, một chiều log -> đích, nullable theo DB.
- [x] Không thêm collection audit ngược và không cascade; giữ immutable/updatable=false nơi thiết kế yêu cầu.
- [x] Input/View/Query dùng ID scalar cho dữ liệu tham chiếu, không trả entity.
- [x] Bổ sung validation và mapping toàn bộ ID đã nhận; không nhận rồi bỏ, không bịa identity mặc định.
- [x] Ghi association qua reference adapter/getReference phù hợp, không mở repository của module đích để làm giàu log. Reference không là bằng chứng tài khoản tồn tại/được phép thao tác.
- [x] Đọc ID/filter theo đúng FK; tránh dereference hiển thị gây N+1 và owner bypass. Chính sách quyền của module gọi vẫn để sau.
- [x] Giữ Clock/append-only/transaction semantics đã có; không tự thêm REQUIRES_NEW, catch-and-ignore hoặc sau-commit hook.
- [x] Rà MapStruct strict mapping và constructor thay đổi; ghi contract migration cho caller tương lai.
- [x] Không backfill scalar log cũ và không xóa log để vượt FK.
- [x] Cập nhật QU-13: “đã ánh xạ source” riêng với “chưa kiểm chứng schema”. compileJava offline và git diff --check.

**Review:** đủ 18 FK, hình dạng DTO, không mất ID và không mở API audit.
**DỪNG — chờ review bước 5.**

### Bước 6 — Rà soát toàn hệ thống và bàn giao

**Sửa:** README backend, register, các mục liên quan ARCH/ADR/conventions; không sửa DB logic hoặc render lại mọi diagram nếu không đổi nội dung.

- [x] Đối chiếu 65 bảng/405 cột/65 PK/137 FK baseline; mọi chênh lệch phải có nguồn, không thêm cho khớp số.
- [x] Xác nhận 9 bảng bị loại vẫn không có entity persistence, 62 entity mới không bị đếm lặp từ sơ đồ tham chiếu.
- [x] Rà mỗi quan hệ hai chiều; audit duy nhất theo ngoại lệ người dùng; AiDecisionLog không bị bỏ inverse theo tên.
- [x] Rà mutable collection, getter, constructor, equality/toString, generator, cascade/orphanRemoval, fetch và soft-delete.
- [x] Không phát sinh controller/service/repository nghiệp vụ, config module, scheduling, new dependency hoặc thay namespace.
- [x] Đồng bộ các câu cũ “chỉ hai chiều khi cần” thành quyết định mới có phạm vi rõ; giữ nguyên boundary service/owner.
- [x] Chạy compileJava bootJar offline và git diff --check; kiểm JAR không có .env, fixtures hay test libraries. Không dùng clean build vì sẽ kích hoạt test.
- [x] Bàn giao danh sách file, register trạng thái, rủi ro mapping và backlog truy vấn/transaction/runtime.
- [x] Không tuyên bố Hibernate startup/schema/N+1/cascade runtime đạt khi chưa chạy kiểm chứng.

**DỪNG — chờ review tổng thể; không tự chuyển sang nghiệp vụ.**

## 6. Lệnh kiểm tra được phép khi thực thi

Từ source/backend, dùng JDK 25:

~~~powershell
.\gradlew.bat compileJava --offline
.\gradlew.bat compileJava bootJar --offline
git diff --check
~~~

Chỉ dùng lệnh phù hợp ở bước tương ứng. Compile/bootJar không chạy test và không khởi động Spring. Không chạy build, test, integrationTest, bootRun, schema export hoặc lệnh DB. Nếu thiếu dependency offline, báo đúng nguyên nhân, không dùng test/mock để thay bằng chứng.

## 7. Review focus và nghiệm thu hoãn

| Tình huống | Source review tại bước | Khi được phép test/tích hợp sau này |
|---|---|---|
| Add/reparent/remove, transient ID, detached/proxy, quan hệ FK bắt buộc | 1, 4 | Hai phía đúng trong memory; flush/reload đúng; không UPDATE/null sai |
| OneToOne nullable/shared PK, nhiều collection, page query | 1, 4 | Đếm SELECT; fetch plan/projection phù hợp; không phân trang sai |
| toString/equals/DTO mapping trên đồ thị vòng | 3–5 | Không recursion, lazy load ngoài ý muốn hoặc LazyInitializationException |
| Xóa/gỡ quan hệ xuyên module và tới audit | 4–5 | Không xóa lan; FK/retention đúng; orphan không tự bị xóa |
| vector, reserved identifier, enum, unique, FK, schema legacy | 1, 3–6 | PostgreSQL cô lập có extension; kiểm schema và insert/update thật |

Các phép thử này CHƯA được tạo/chạy theo chỉ đạo người dùng. Query N+1, SQL do dirty checking, xung đột đồng thời, bulk DML và retention thuộc backlog tích hợp module; cấu hình entity không thay thế kiểm chứng.

## 8. Cách bàn giao sau từng bước

Mỗi lần dừng phải ghi:
1. File tạo/sửa, hành vi/mapping được bổ sung và phạm vi còn staging.
2. Lệnh đã chạy, kết quả thật và giới hạn bằng chứng.
3. Danh sách cụ thể để người dùng review.
4. Trạng thái: đạt source/compile, chưa đạt hoặc bị chặn ở đâu.
5. “Dừng tại bước N, chờ yêu cầu tiếp tục.”

Nếu review yêu cầu sửa, chỉ sửa bước hiện tại và bàn giao lại. Không tự chuyển bước khi người dùng chỉ hỏi giải thích. Không đánh dấu mọi việc “đã hoàn thành” chỉ vì compile thành công.

**Lượt lập plan:** chỉ tạo tài liệu này; chưa tạo package/entity, chưa sửa common, chưa chạy compile/test/DB, chưa commit/push.

## Bằng chứng thực hiện bước 2 — 2026-12-06

- Bước 1 đã được người dùng review; lượt này chỉ thực hiện bước 2.
- Đã tạo 143 file package-info.java: 11 module, mỗi module 13 package (gốc, controller, service, service.interfaces, service.impl, repository, entity, dto, dto.request, dto.response, mapper, enums, exception).
- Mỗi file có Javadoc trách nhiệm và package declaration đúng đường dẫn vn.ishare; không thêm annotation/bean/class/interface giả. Quyền nội bộ repository/entity là quy ước kiến trúc, chưa phải ràng buộc truy cập được compiler tự cưỡng chế.
- Kiểm kê file thực tế: cả 11 module đều có 13 package-info.java và không có file khác. Đã kiểm package declaration khớp đường dẫn của từng file.
- Từ source/backend: .\gradlew.bat compileJava --offline — BUILD SUCCESSFUL, task compileJava thực sự chạy; không có task test.
- git diff --check đạt với thay đổi tracked; file source mới còn untracked, không coi lệnh này là bằng chứng kiểm nội dung toàn bộ file mới. Namespace và danh mục file mới đã được kiểm riêng.
- common runtime, build.gradle, main, cấu hình môi trường và DB không thay đổi. Không tạo entity, API, repository/service nghiệp vụ, config/security/job/integration/workflow.
- Không chạy test/backend/DB/provider, không commit/push. Hai tài liệu plan/register untracked từ các lượt trước được giữ nguyên (plan được cập nhật tiến độ tại đây).
- Trạng thái: bước 2 đạt source/compile, chờ review. Dừng ở bước 2; không thực hiện bước 3 trước yêu cầu tiếp theo.

## Quyết định bổ sung sau Q&A bước 1

Năm lựa chọn đã được người dùng chốt; mục này thay các chỉ dẫn cũ coi chúng là câu hỏi chưa quyết định:

- PK độc lập: Long + GenerationType.IDENTITY, không sequence riêng. PK=FK không tự sinh ID.
- Ba entity trending độc lập, @MapsId + OneToOne hai chiều; không extends Post/Tag/Topic, không JOINED. Đồng bộ CD từ kế thừa sang association, giữ DB.
- Người triển khai xác định field ngược theo vai trò, giữ tên CD khi phù hợp, kiểm trùng tên và trình review cùng mapping.
- Chưa thêm bytecode enhancement; LAZY có giới hạn, chưa cam kết zero extra SELECT/N+1.
- List theo CD, không OrderColumn mặc định; helper đồng bộ hai phía; không association trong toString/equals/hashCode, mặc định identity equality.

Chi tiết tại register §2. Đồng bộ CD nguồn thuộc công việc tài liệu tiếp theo, chưa thực hiện trong lượt ghi Q&A. Không tự chạy bước 3 do người dùng vừa xác nhận lựa chọn, không tạo/chạy test hoặc commit.

## Bằng chứng thực hiện bước 3 — 2026-12-06

- Người dùng yêu cầu bước 3 sau khi chốt 5 lựa chọn Q&A; chỉ triển khai scalar/enum.
- Đã tạo 62 entity mới và 43 enum, ánh xạ 258 field scalar/PK. Giữ nguyên 3 entity common.
- 59 PK độc lập mới dùng Long + IDENTITY. Ba entity trending độc lập dùng Long id ánh xạ cột post_id/tag_id/topic_id, không GeneratedValue; association @MapsId bổ sung ở bước 4, không có field FK Long tạm.
- Cột nullable dùng wrapper Integer/Double/Boolean khi CD ghi primitive, giữ đúng NULL của DB; field ID Long nullable trước persist. Tiptap/raw AI giữ String/text, timestamp Instant/timestamptz.
- Post.embedding dùng float[], @JdbcTypeCode(SqlTypes.VECTOR), @Array(length=1536), columnDefinition vector(1536); Hibernate Vector có sẵn. Chưa cài hay kiểm extension.
- Enum STRING, giá trị theo CD §2.2. UserRole và GradeLevel thuộc user, các module khác import cùng enum; không tạo duplicate hoặc đưa tất cả vào common.
- Constructor JPA protected + getter chọn theo field; không Data/Setter/ToString, không extends entity cho trending, không business constructor/default/clock hook/cascade/association.
- Đối chiếu source với 11 DB-CODE-<owner>.puml: đủ field scalar/PK, không dư/thiếu, không trùng Column; kiểm kê 62/43 loại package-info khỏi số class. Script đối chiếu ban đầu đếm nhầm package-info, đã sửa bộ lọc và đối chiếu lại đạt; đây là kiểm source, không test backend.
- compileJava --offline: BUILD SUCCESSFUL, task compileJava thực sự chạy, không task test. git diff --check đạt cho tracked diff; file Java mới còn untracked đã kiểm whitespace riêng.
- README có cảnh báo scalar staging. Không chạy backend/DB/test, không entity graph validation/runtime/schema/load/provider, không commit/push.
- Trạng thái: đạt phạm vi scalar/source/compile, CHƯA là persistence model hoàn chỉnh. DỪNG TẠI BƯỚC 3, chờ người dùng review trước bước 4.

## Bằng chứng thực hiện bước 4 — 2026-12-06

- Người dùng đã review bước 3 và yêu cầu bước tiếp theo; lượt này chỉ thực hiện bước 4.
- Đã ánh xạ 119 FK ngoài audit: 104 cặp ManyToOne/OneToMany và 15 cặp OneToOne, đủ 119 owning JoinColumn và 119 inverse mappedBy. Ba PK=FK trending dùng MapsId; 59 IDENTITY mới giữ nguyên.
- Constructor public nhận scalar và các owning references; kiểm non-null và quan hệ đích trước khi gắn. Constructor JPA protected vẫn giữ. Không thêm setter ID/scalar hàng loạt hoặc tự tạo trạng thái nghiệp vụ.
- Helper owning change<Field> và inverse addTo/removeFrom hoặc change<Field> cập nhật cả hai phía. Quan hệ required không được detach về null; OneToOne không giành đối tượng đã được giữ. Khóa shared-PK đã xác định không cho đổi sang owner có ID khác.
- Inverse collections trả unmodifiable view. link/unlink public cần để entity ở module khác đồng bộ; có guard kiểm owning reference và đối tượng thực trong collection, không là API nghiệp vụ công khai. Caller phải dùng helper owning/điểm vào add/remove, không dùng link/unlink để bỏ qua owner.
- Helper so sánh reference hoặc ID không-null theo đúng loại entity, không override equals/hashCode. Hai transient object có null ID vẫn khác nhau. Không trộn nhiều detached instance cho cùng bản ghi trong một đồ thị; ID matching không thay merge/locking.
- Fetch LAZY; cascade mặc định none; orphanRemoval mặc định false; không EAGER, ManyToMany/join-table mới, OrderColumn hoặc bytecode enhancement. Không audit inverse ở entity đích. AiDecisionLog có quan hệ hai chiều như yêu cầu.
- Đổi tên inverse đề xuất leaderboardEntrysByUser thành leaderboardEntriesByUser; các tên còn lại theo register đã được giao xác định.
- Đối chiếu từng FK với source: nullability/unique, tên JoinColumn, mappedBy, owner/inverse type và helper; không trùng field. Không có field ID writable phụ cho FK; ba MapsId là trường hợp chia sẻ cột theo JPA.
- Lần compile đầu thất bại vì thao tác thay import chèn sai vị trí package; đã xác minh và khôi phục import. Compile sau sửa import đạt; sau khi siết guard unlink, compileJava --offline chạy lại và BUILD SUCCESSFUL. Không task test.
- Helper có thể load toàn bộ inverse collection để đồng bộ/kiểm tra. OneToOne inverse vẫn có thể SELECT phụ; không tuyên bố zero-SQL/N+1. Các thao tác cần managed graph và transaction của use case; lỗi persistence phải rollback và không tiếp tục dùng graph đã lỗi. Không bổ sung version/locking/business cycle rules.
- README/register cập nhật bước 4. Các mô tả CD cũ về kế thừa trending vẫn cần đồng bộ ở bước bàn giao tài liệu; quyết định mới tại register §2 ưu tiên. Không render/sửa tay sơ đồ.
- 18 FK audit và các DTO/mapper/query của audit chưa sửa, chờ bước 5. common, build.gradle, runtime config giữ nguyên.
- Không chạy test/backend/DB/provider, kiểm schema Hibernate, đo SQL/N+1/concurrency hay commit/push.
- Trạng thái: source và compile cho quan hệ ngoài audit đạt; schema/runtime và audit vẫn chưa hoàn tất. DỪNG TẠI BƯỚC 4, chờ review trước bước 5.

## Bằng chứng thực hiện bước 5 — 2026-12-06

- Người dùng đã review bước 4 và yêu cầu bước tiếp theo; chỉ thực hiện bước 5.
- AdminLog ánh xạ 11 FK, ModerationLog 7 FK đúng nullable của DB, gồm ConfigSwitch. ManyToOne LAZY một chiều, JoinColumn updatable=false, không cascade/orphan removal hoặc inverse collection ở đích; giữ Immutable và API append-only.
- AdminEntry/ModerationEntry, Query/View mở rộng đủ ID nullable tương ứng. Có ID thì phải dương; giữ kiểm action/reason/bySystem cũ. Null không bị đổi thành actor/target giả. Query giữ AND, false filter, UTC [from,to), page=0/size=20 mặc định, size tối đa 100.
- MapStruct giữ ERROR cả source/target và thêm constructor injection. AuditReferenceMapper dùng EntityManager.getReference theo kiểu; đọc ID proxy bằng internal identifier, không gọi getter hiển thị/foreign repository/find. Không thêm service transaction, retry, event hoặc callback.
- AuditLogSpecifications thêm đủ 18 bộ lọc reference ID theo path cố định. Không explicit join/display enrichment; SQL thực tế và tối ưu FK path vẫn chưa được kiểm trên DB.
- Đã đọc generated mapper: mọi ID đầu vào gọi converter reference, mọi ID đầu ra đi qua identifier; constructor nhận đủ association, không silently discard.
- Đối chiếu 65 entity/405 unique columns với DB-CODE theo owner đạt; kiểm 18 association, DTO/mapper/filter/end-to-end source và không inverse audit đạt. Không kiểm runtime/schema/SQL.
- compileJava --offline lần cuối BUILD SUCCESSFUL, task compileJava chạy, không task test. git diff --check và kiểm whitespace source mới riêng.
- Cập nhật QU-13: từng owner đã ánh xạ source, schema/FK PostgreSQL chưa kiểm. Không thay nguồn DB logic, đoán/backfill ID log cũ hoặc thêm retention/delete cascade.
- Contract migration: method AuditCommandService/AuditQueryService giữ chữ ký; record constructors thêm ID nullable và entity constructors thêm association. Caller tạo DTO bằng builder để chọn đúng reference, không dựa constructor scalar cũ. Không sửa test cũ theo chỉ đạo chưa test.
- Adapter phụ thuộc JPA EntityManager; bootstrap fixture không datasource khi được yêu cầu cập nhật test sau này cần cô lập/mock đúng phần JPA, không dùng principal/reference giả trong production.
- README có checkpoint hiện tại và ví dụ gọi. Không thay auth/CORS, Clock, datasource, dependencies hoặc nghiệp vụ của owner. Các thay đổi CD/ARCH tổng thể để bước 6, không tự thực hiện.
- Trạng thái: bước 5 đạt source/compile; chưa đủ bằng chứng persistence/schema/performance. DỪNG TẠI BƯỚC 5, chờ review trước bước 6.


## Bằng chứng thực hiện bước 6 — 2026-12-06

- Bước 5 đã được người dùng review; chỉ thực hiện rà soát/đồng bộ/bàn giao bước 6.
- Đối chiếu source với bảng DB cuối đạt 65 bảng/405 cột/65 PK/137 FK; 119 inverse mapping, 3 MapsId, 62 IDENTITY tổng (59 mới + 3 common). Không tạo lại chín bảng bị loại.
- Kiểm source không cascade/EAGER/orphan removal, OrderColumn, Data/Setter/ToString hoặc global soft-delete; không audit inverse tại đích, AiDecisionLog vẫn hai chiều. Không phát sinh lớp nghiệp vụ/config/job/dependency.
- Independent read-only final review không tìm lỗi source nghiêm trọng/quan trọng trong mapping/helper/constructor/shared PK/audit; reviewer không chạy code/test/DB.
- Đã bỏ Javadoc audit pending lỗi thời; không thay mapping/hành vi trong bước 6.
- ARCH-001 v0.11, ADR-002/003 và README đồng bộ với implementation. CD v0.3 giữ phần 1–9/diagram gốc là lịch sử, thêm mục 10 quyết định runtime thay kế thừa trending và field một phía.
- Bổ sung generator tài liệu CD tools/gen_trending_mapping.py, sinh Puml từ bảng 10.1 và render PNG bằng PlantUML local; đã xem ảnh, cardinality 1/0..1 và MapsId đúng bảng. Không sửa tay Puml, không gửi ra dịch vụ. Đây là tài liệu cần để hiện thực hóa lựa chọn Q&A MapsId, không thêm tool/dependency runtime.
- Lệnh render Java đầu tiên lỗi quote -D trên PowerShell; đã quote lại và render exit 0. Không liên quan lỗi source/mapping.
- compileJava bootJar --offline BUILD SUCCESSFUL (không task test). JAR có 65 entity/48 enum; không .env, fixture paths hoặc test libraries.
- git diff --check và kiểm whitespace source mới đạt; .env vẫn ignored. Không đổi build.gradle, runtime YAML, Security hoặc cấu hình module.
- Handoff và manifest file tại 2026-12-06-module-entities-handoff.md; register ghi source complete riêng với runtime unverified.
- Không chạy test, Hibernate metadata, backend/DB/provider, SQL/query-plan/N+1, concurrency/load; không commit/push.
- Trạng thái: phạm vi package/entity và audit reference đã triển khai ở source, nghiệm thu runtime còn mở. DỪNG TẠI BƯỚC 6, chờ review tổng thể, không tự chuyển module nghiệp vụ.
