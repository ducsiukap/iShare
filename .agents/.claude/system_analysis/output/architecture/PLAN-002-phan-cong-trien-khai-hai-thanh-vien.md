# Phân công triển khai iShare cho hai thành viên


[Vietnamese Doc] — Ngày 06/12/2026. Trạng thái: phương án phân công để nhóm áp dụng và review; chưa phải bằng chứng đã hoàn tất code hoặc phê duyệt nghiệp vụ nguồn. Tên TV1/TV2 theo ảnh phân công người dùng cung cấp, chưa gán tên cá nhân.

Phân công toàn bộ FE/BE và đặc tả phục vụ code theo 11 module nghiệp vụ + common của ADR hiện hành. TV1 phụ trách user, post, group, discovery, notification; TV2 phụ trách topic, interaction, chat, administration, ai, statistics. Common và workflow chia theo trách nhiệm có đầu mối cụ thể tại mục 5. Cách chia ưu tiên trọn module, cân theo rủi ro và khối lượng dự kiến, không cân theo số module hoặc số màn hình.

## 1. Phạm vi và căn cứ

Phạm vi gồm 160 scenario, 64 tác vụ AUT và 84 nhóm RULE hiện công bố cho M01–M16, cộng công việc tích hợp/kiểm chứng cần thiết để chạy các hành trình. Đây không phải 308 chức năng độc lập. Mã BA giữ nguyên để truy vết; owner code được ánh xạ lại. Nhánh E là tiêu chí của luồng, không tự tạo một module/ticket riêng cho mỗi nhánh. Không triển khai các tính năng ngoài FR chỉ vì sơ đồ có thể mở rộng.

Đầu ra hiện có cho báo cáo là tám chức năng đại diện, 20 biến thể, sáu common. Chức năng “gán chủ đề và thẻ vào bài” trong ảnh được thay bằng **quản lý vô hiệu hóa/kích hoạt lại Tag** theo yêu cầu hiện tại. Gán Topic/Tag vẫn thuộc phạm vi toàn dự án, nhưng không là chức năng báo cáo thay thế đó.

Mỗi dòng phụ lục A có nguồn scenario, FR, US và tài liệu phân tích–thiết kế liên quan. Phụ lục B kiểm kê AUT. Phụ lục C giữ RULE và người chủ trì áp dụng. Các nguồn phân tích chưa duyệt/GAP không tự được phê duyệt bởi tài liệu phân công này.

### 1.1 Thứ tự nguồn

1. Yêu cầu người dùng hiện tại: hai người, cân tải, ưu tiên trọn module, đổi chức năng Tag như trên.
2. FR quyết định nghiệp vụ; SC/US mô tả hành vi/ngoại lệ theo baseline và trạng thái nguồn. Khi xung đột phải ghi vấn đề và xử lý đúng phạm vi; không tự sửa FR.
3. ADR-001/002/003 và ARCH-001 v0.11 quyết định ownership, giao tiếp và đích code. Q&A cập nhật thay nội dung cũ khác biệt.
4. EC/CD/DB-CODE-MODULES quyết định góc nhìn owner dữ liệu; UI handoff/artboard quyết định giao diện hiện hành.
5. Class-design Gemini là tài liệu tái sử dụng. Chưa được mặc định đúng ADR hiện hành hoặc đã được hiện thực.

### 1.2 Nguồn chính

- [ADR-001: 11 module nghiệp vụ + common; ownership/chiều phụ thuộc](../adr/ADR-001-chia-module-he-thong.md)
- [ADR-002: bốn layer logic và package hỗ trợ](../adr/ADR-002-four-layer-backend-modules.md)
- [ADR-003: Q&A hiện hành và checkpoint source](../adr/ADR-003-backend-implementation-decisions.md)
- [ARCH-001 v0.11: §5.1–5.19, §7 và ownership](ARCH-001-kien-truc-va-skeleton.md)
- [EC-CODE-MODULES](../data-model/ec/EC-CODE-MODULES.md)
- [CD-CODE-MODULES](../data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES](../data-model/db/DB-CODE-MODULES.md)
- [Screen inventory](../../../../../docs/specs/design/screen-inventory.md)
- [Routes](../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT](../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN](../../../../../docs/specs/design/DESIGN.md)
- [Tiến độ class-design Gemini; không phải tiến độ code](../../../../.gemini/system_analysis/output/class-design/PROGRESS.md)
- [README backend: giới hạn source/runtime](../../../../../source/backend/README.md)
- [QA scenario 29/11: trạng thái/GAP tại mốc lịch sử](../../../../../docs/specs/scenarios/QA-M01-M16-2026-11-29-v1.5.md)

### 1.3 Trạng thái triển khai làm baseline

ARCH v0.11/ADR-003 ghi nhận package/entity đã có ở source; common có nhiều core kỹ thuật và audit references. README backend vẫn phân biệt source/compile với runtime chưa nghiệm thu. Không giao làm lại entity/core đã có; mỗi owner rà phần còn thiếu trong use case, query, API, FE và tích hợp. Điểm mục 3 là ước lượng phần hoàn thiện hành trình, chưa phải đo residual effort từng file. Không lấy “đã có tài liệu” hoặc “đã có entity” làm trạng thái “Done”.

## 2. So sánh với phân công tám chức năng ban đầu

| Chức năng báo cáo | Theo ảnh sau khi sửa Tag | Chủ trì code trong phương án này | Hệ quả |
|---|---|---|---|
| Đăng ký tài khoản | TV1 | TV1 — user | Giữ nguyên; mở rộng toàn user |
| Tạo và đăng bài | TV1 | TV1 — post | Giữ nguyên; gồm cả bài nhóm và vòng đời nội dung |
| Bình luận và trả lời | TV2 | TV1 — post | Chuyển một chức năng để post có một owner; TV2 bàn giao tài liệu/code hiện có và review nghiệp vụ |
| Vô hiệu hóa/kích hoạt lại Tag | TV2 | TV2 — topic | Giữ TV2; thay đúng chức năng gán thẻ trong ảnh |
| Tìm kiếm | TV1 | TV1 — discovery | Giữ nguyên |
| Thịnh hành | TV1 | TV1 — discovery | Giữ nguyên, gồm job Topic/Tag |
| Xử lý báo cáo | TV2 | TV2 — administration | Giữ nguyên; mở rộng chế tài, khiếu nại và quản trị |
| Gửi/quản lý tin nhắn | TV2 | TV2 — chat | Giữ nguyên; mở rộng quản trị nhóm chat, receipt và recovery |

Đây là phân công code, không tự đổi người thuyết trình/đứng tên phần báo cáo hoặc tác giả commit. Nếu báo cáo vẫn chia bốn chức năng mỗi người như ảnh, TV2 tiếp tục chuẩn bị và trình bày bình luận, đồng bộ kỹ thuật với owner post TV1. Công việc biên tập báo cáo không được tính là phần code bằng nhau trong bảng điểm này.

### 2.1 Phương án đã cân nhắc

| Phương án | Ưu điểm | Giá phải trả | Kết luận |
|---|---|---|---|
| Giữ tuyệt đối 4/4 chức năng cũ | Không cần bàn giao bình luận | Hai owner cùng post/repository/policy/scan; tăng xung đột và chi phí integration; số chức năng không phản ánh độ khó | Không chọn làm mặc định |
| Trọn module với một chuyển giao bình luận | Ranh giới sửa file và trách nhiệm rõ; TV1 nối post–group, TV2 nối moderation–ai–reward | Cần bàn giao bình luận; TV1 nhận nhiều chức năng báo cáo hơn nhưng TV2 nhận nhiều nghiệp vụ ngoài báo cáo | Chọn cho code |
| Chia FE cho một người, BE cho một người | Giảm chồng file cùng tầng | Không bám phân công chức năng hiện tại; mọi luồng chờ bàn giao FE/BE; khó sở hữu đầu–cuối | Không chọn |

## 3. Cân bằng theo độ phức tạp

Đơn vị là điểm tương đối lập kế hoạch, do phân tích phạm vi tạo ra, không phải ngày công, story point đã hiệu chỉnh hoặc số liệu năng suất. Giả định hai người có thời lượng và năng lực nền tương đương; chưa có dữ liệu tiến độ/kinh nghiệm từng người. Điểm bao gồm đặc tả gọn, FE/BE, query, xử lý lỗi và kiểm chứng riêng module; phần kiểm chứng liên module chỉ tính ở gói tích hợp, tránh tính hai lần. Không tính lại toàn bộ việc sinh sơ đồ/báo cáo đã có.

Đánh giá theo số nhóm hành vi độc lập, độ sâu trạng thái/quyền, concurrency/transaction, job/provider/realtime và chi phí truy vấn ghép dữ liệu. Module có nhiều nhánh lỗi, đảo ngược xử lý hoặc phục hồi job được xếp cao hơn module CRUD đơn giản. Các phân rã dưới đây công khai cơ sở ước lượng để nhóm hiệu chỉnh, không phải độ khó đã đo bằng code.

| Module | Chủ trì | Điểm | Phân rã điểm | Yếu tố phức tạp |
|---|---|---:|---|---|
| `user` | TV1 | 20 | Đăng ký 5; auth/session/OAuth 5; mật khẩu 3; vòng đời tài khoản 4; hồ sơ/chính sách 3 | nhiều trạng thái tài khoản, refresh xoay vòng và OAuth popup |
| `post` | TV1 | 32 | Soạn/gửi/sửa/quét 8; đọc/lịch sử/vòng đời 6; bình luận 7; poll/tệp 5; upvote/mention/embedding 6 | nhiều chiều trạng thái, quyền nhóm, cạnh tranh ghi, job và tương tác |
| `group` | TV1 | 20 | Danh sách/cấu hình 4; gia nhập/thành viên 7; duyệt/gỡ nội dung 5; kế nhiệm/trạng thái 4 | Private, nhiều vai trò, claim, kế nhiệm và policy đảo chiều |
| `discovery` | TV1 | 24 | Tìm kiếm 9; feed/banner bài mới 6; Trending 5; mention/lịch sử client 4 | xếp hạng, cursor/snapshot và ghép service owner theo lô |
| `notification` | TV1 | 16 | Đọc/mute 4; người nhận/template 4; email/gộp upvote 4; realtime/popup/badge 4 | nhiều người nhận, quyền nội dung, email retry và reconnect |
| `topic` | TV2 | 12 | Danh mục/gộp/xóa 5; phân loại/gợi ý/feedback 4; disable/enable Tag 3 | gộp dữ liệu, chuẩn hóa Tag, feedback và audit |
| `interaction` | TV2 | 8 | Follow/danh sách/số đếm 4; Bookmark 3; dọn/chuyển quan hệ 1 | quyền đọc, unique/idempotency và tác động gộp/xóa |
| `chat` | TV2 | 22 | Tin/lịch sử/receipt 8; quản trị nhóm chat 7; link/yêu cầu 3; phục hồi/quyền thành viên 4 | cutoff thành viên cũ, giới hạn thành viên, mốc đọc và realtime |
| `administration` | TV2 | 32 | Report/duyệt hệ thống 10; chế tài 7; khiếu nại 9; vai trò/config/banner/log 6 | quyền theo ngữ cảnh, đảo xử lý, claim và giao dịch xuyên module |
| `ai` | TV2 | 14 | Adapter/ngân sách retry 4; moderation/embedding 4; suggestion/summary 4; log 2 | provider lỗi, phiên bản nội dung, retry bền và cache lỗi thời |
| `statistics` | TV2 | 16 | Điểm/huy hiệu 5; leaderboard/chốt kỳ 5; dashboard/chỉ số 6 | trừ/hoàn đúng lần, lịch UTC+7, cohort và batch đọc owner |


| Hạng mục | TV1 | TV2 |
|---|---:|---:|
| Các module nghiệp vụ | 112 | 104 |
| Phần common được giao | 8 | 8 |
| Chủ trì workflow/API xuyên module | 6 | 6 |
| Kiểm chứng tích hợp và bàn giao | 6 | 6 |
| **Tổng điểm dự kiến** | **132** | **124** |
| **Tỷ trọng** | **51,6%** | **48,4%** |

![Tải triển khai dự kiến theo điểm tương đối](diagrams/PLAN-002-can-bang-cong-viec.svg)

Chênh lệch 8 điểm, bằng 6,25% so với trung bình 128 điểm/người. Đây là cân bằng ban đầu hợp lý theo mô hình, không bảo đảm thực tế cân bằng. Không suy thời hạn hay ngày bàn giao từ 132/124. Số SC/AUT ở phụ lục không dùng làm trọng số vì nhiều SC là các góc nhìn của cùng một implementation.

Sau hai lát cắt đầu có chạy tích hợp, mỗi người ghi số giờ thực, phần còn lại và blocker theo module. Ước lượng lại khi hợp đồng thay đổi hoặc độ lệch tải dự báo vượt 15% trung bình; đây là ngưỡng quản lý đề xuất. Ưu tiên chuyển một gói con có ranh giới rõ, vẫn giữ một module owner; không chia ngẫu nhiên các entity/controller. Ví dụ TV2 hỗ trợ đặc tả/FE bình luận hoặc TV1 hỗ trợ màn hình dashboard sau khi chốt query contract. Chỉ ghi chuyển việc thật vào bảng phân công, không tự đổi chủ sở hữu dữ liệu.

## 4. Phạm vi FE và BE theo module

| Module/feature FE | Chủ trì | Phạm vi BA | Phối hợp |
|---|---|---|---|
| `user` | TV1 | M01; M02:001,003,004 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì |
| `post` | TV1 | M03 trừ chủ trì 006; toàn M04; M12:001; phần M01/M13 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 |
| `group` | TV1 | M11:001–022 | post/user/notification (TV1); administration (TV2); workflow Group TV1 |
| `discovery` | TV1 | M06; M14; M05 Trending; M01 gợi ý mention | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch |
| `notification` | TV1 | M07 trừ Follow và quyết định vai trò; tác động các module | nhận kết quả từ caller; quyết định vai trò gọi administration (TV2), số chưa đọc gọi chat (TV2) |
| `topic` | TV2 | M05 trừ Trending; phần M13:005 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 |
| `interaction` | TV2 | M02:002,005–007; M07:001,002 | user/post/notification (TV1); topic (TV2); workflow Interaction TV2 |
| `chat` | TV2 | M16:001–015 và AUT | user/notification (TV1); common SSE; workflow Chat TV2 |
| `administration` | TV2 | M08–M10; M03:006; M07:006; M13:007 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 |
| `ai` | TV2 | M13 provider/cache/log; không sở hữu quyết định kiểm duyệt | post/discovery (TV1), topic/administration (TV2); API người dùng do module gọi cung cấp |
| `statistics` | TV2 | M12 reward; M15; M13:008 | user/post/notification (TV1); administration/topic/ai (TV2); workflow Reward TV2 |


Mỗi owner chịu trọn controller/service.interfaces/service.impl/repository/entity liên quan use case, DTO/mapper/error và feature FE tương ứng. Repository chỉ truy vấn bảng owner; không bypass bằng JPA association/native SQL. Các entity đã có được tái sử dụng và chỉnh khi có căn cứ. Common/shared FE được phân ở mục 5; không mặc định cả hai cùng sửa mọi file.

Trang ghép không quyết định ownership: ProfilePage TV1 ghép follower/Bookmark TV2 và reward TV2 qua API; PostDetail TV1 dùng ReportDialog TV2, BookmarkToggle TV2, mute TV1; GroupHeader TV1 có thể gọi hành động mở khóa thuộc administration TV2. Route /admin/stats thuộc statistics TV2, không administration chỉ vì URL. Group Chat thuộc chat, không group.

## 5. Công việc chung có đầu mối

### 5.1 Common và shared FE

| Gói | Chủ trì | Phạm vi và ranh giới sửa |
|---|---|---|
| C1 Security/session integration | TV1 | Nối JWT/principal/AccountGate với user; phần common.security được giao; refresh ở FE. Không đổi envelope đã chốt |
| C2 SSE integration | TV1 | Endpoint stream có auth, parser/reconnect chung, state toàn ứng dụng; tái sử dụng SSE core; không viết lại transport |
| C3 API client/routing composition | TV1 | shared API/auth và AppGate/layout tích hợp. TV2 cung cấp feature API/hook và yêu cầu lỗi có cấu trúc |
| C4 Audit/config/provider boundary | TV2 | Đầu mối common config, AuditCommand/Query, SMTP/Cloudinary, time/claim/rate-limit contract; rà và hoàn thiện theo use case, không làm lại core |
| C5 UI kit/token chung | TV2 | Giữ handoff và component dùng chung; feature owner xây component riêng. Đổi API component chung cần thống nhất caller trước |
| C6 Build/OpenAPI/type integration | TV2 | Đầu mối build/schema API contract/type dùng chung; TV1 sở hữu cấu hình frontend app. Không tự thêm dependency hoặc đổi namespace/stack |

TV2 là đầu mối bảo trì common tổng thể; TV1 có vùng sửa được giao C1–C2, không phải tự do sửa toàn common. Hai người phân file cụ thể trước khi cùng mở gói; mỗi PR có một người chủ trì và người kia review, không sửa cùng file đồng thời. Shared AppGate chỉ xử lý lỗi toàn hệ thống; feature owner xử lý lỗi nghiệp vụ theo contract hiện hành, không so chuỗi message.

### 5.2 Workflow

| Nhóm | Chủ trì | Service owner phối hợp |
|---|---|---|
| Account | TV1 | user/notification/group TV1; interaction TV2 |
| Content | TV1 | post/notification/group TV1; ai/topic/statistics/administration TV2 |
| Group | TV1 | group/post/notification TV1; moderation TV2 khi có quyết định |
| Topic | TV2 | topic/interaction TV2; post read/validation TV1 |
| Interaction | TV2 | interaction TV2; notification/user/post TV1 |
| Chat | TV2 | chat TV2; notification/user và SSE endpoint TV1 |
| Moderation | TV2 | administration/ai/statistics TV2; user/post/group/notification TV1 |
| Reward | TV2 | statistics TV2; user/post/notification TV1 |

Workflow không có bảng riêng/feature FE riêng và module không import workflow. Mỗi HTTP method/path chỉ một handler. Chủ trì workflow chịu thứ tự gọi, giao dịch các ghi bắt buộc và side effect sau commit; owner service chịu luật và dữ liệu nội bộ. Không event bus/@Async/outbox/broker. Lỗi audit và transaction của audit do từng caller quyết định từ yêu cầu, không mặc định mọi audit đều cùng transaction hoặc đều được bỏ lỗi.

### 5.3 Hợp đồng phải bàn giao trước khi code caller

| Nhà cung cấp | Consumer | Hợp đồng tối thiểu | Chủ trì nghiệm thu |
|---|---|---|---|
| user TV1 | Mọi module | UserSummary batch, restriction, session/gate, đổi trạng thái/role/points theo quyền caller | TV1 |
| post/group TV1 | administration TV2 | Đọc review đúng ngữ cảnh, claim/kết luận duyệt, hide/restore, policy nhóm, trạng thái tính điểm | TV2 cho Moderation; TV1 cho service owner |
| ai TV2 | post/discovery TV1, topic TV2 | Input/output moderation/vector/suggestion/summary, AI off/failure, retry budget/version/log policy | TV2 |
| topic TV2 | post/discovery TV1 | Danh mục batch, gán/chốt phân loại, suggest/feedback, trạng thái Tag | TV2 |
| interaction TV2 | user/post/discovery/notification TV1 | FollowCounts, danh sách theo dõi, Bookmark, batch membership/trạng thái và dọn/chuyển | TV2 |
| statistics TV2 | Content TV1, Moderation TV2 | Delta/trừ/hoàn đúng lần; badge mới; dữ liệu reward; không ghi thẳng bảng user/post | TV2 |
| notification TV1 | Chat/Moderation/Reward/Interaction TV2 | Payload kết quả, người nhận, template, enqueue, mute/chat badge và thời điểm push | TV1 |
| owner read APIs | discovery TV1, statistics TV2 | Batch/paging/filter/order đủ để không N+1 và không tải toàn DB vào RAM; thuật toán cursor rõ | Caller lead phối hợp owner |

Mỗi contract cần chữ ký/DTO typed, authorization/context, lỗi và payload, transaction participation, idempotency, giới hạn batch/cursor và ví dụ request/response. Caller không code dựa vào method name trong diagram cũ khi chưa đối chiếu ADR.

## 6. Tài liệu và định nghĩa hoàn thành

### 6.1 Hai mức tài liệu

- Tám chức năng báo cáo: tái sử dụng analysis-design/detail/report và Mermaid/SVG đã có; owner mới rà nội dung sai baseline trước khi code. Không tự sửa/xóa bộ Gemini trong công việc phân công này.
- Các chức năng còn lại: một implementation-spec gọn theo hành trình, không cần report.md hoặc toàn bộ UML. Bắt buộc scope/trace, actor/permission, FE state/event, API/service contract, entity/query/write, transaction/concurrency, job/side effect và ca kiểm chứng. Có thể thêm sequence cho hành trình khó; không vẽ mọi getter.

### 6.2 Những khác biệt phải xử lý trước khi dùng output cũ

| Vấn đề | Đích hiện hành | Chủ trì |
|---|---|---|
| Google idToken FE gửi trực tiếp | Popup OAuth qua backend, callback/postMessage kiểm origin/source | TV1 user |
| ProblemDetail/mã lỗi chuỗi trên wire | Envelope code số HTTP; body lỗi endpoint chốt riêng, không tự thêm businessCode/so message | TV1 shared; cả hai feature owner |
| Query xuyên module của search/stats | Service owner batch; không ngoại lệ SQL/repository | TV1 discovery + TV2 statistics và provider owners |
| AuditService cũ | AuditCommandService/AuditQueryService common; caller policy riêng | TV2 common; cả hai caller |
| Toggle upvote | PUT/DELETE hoặc trạng thái đích rõ theo API Contract; chỉ delta thực | TV1 post + TV2 statistics |
| Entity Trending kế thừa | Entity độc lập MapsId/OneToOne theo quyết định hiện hành | TV1 discovery |
| Retry/job trong diagram cũ | Phiên bản/lần thử bền; AI ngoài tx ghi, áp kết quả kiểm lại; không retry chồng | TV1 Content + TV2 ai |

### 6.3 Nghiệm thu một luồng

1. Có source SC/AUT/RULE và trạng thái GAP; không đổi yêu cầu ngầm. GAP nghiệp vụ thật sự chặn thì ghi blocker đúng nhánh, tiếp tục phần độc lập.
2. FE/BE cùng chạy với contract thật, permission/ownership/feature flag đúng; main và ngoại lệ quan trọng cho kết quả UI/DB đúng.
3. Kiểm chứng transaction/rollback hoặc committed non-2xx, concurrency/idempotency với luồng có ghi; job có retry/restart/state recheck; SSE sau commit và tải lại DB khi gián đoạn.
4. Query đọc đúng owner, có batch/paging; đo và rà truy vấn khi có rủi ro, không dùng compile để kết luận N+1/schema đúng.
5. Thực hiện các kiểm tra được phép theo chỉ đạo dự án tại thời điểm triển khai. Quyết định hiện có hoãn backend tests/runtime không bị tài liệu này tự ghi đè; owner cần ghi phần chưa nghiệm thu thay vì đánh Done. Frontend theo workflow lint/test/build/manual hiện hành khi được triển khai.
6. Người kia review contract, nguồn và thay đổi; lưu lệnh/kết quả thật cùng giới hạn. Review không tính lại toàn bộ điểm code cho người review.

## 7. Thứ tự triển khai và cân tải thực tế

| Mốc | TV1 | TV2 | Điều kiện nối |
|---|---|---|---|
| A. Rà baseline/contract | user/auth và post read; common security/SSE | topic, ai, interaction; common audit/provider | Thống nhất DTO/error/owner APIs và các lệch ADR; chưa đổi chức năng theo suy đoán |
| B. Lát cắt đầu | Đăng ký/đăng nhập; tạo/đọc bài với classification | Tag disable/enable; ai/topic service; chat read/send skeleton thực khi đến scope | Contract có dữ liệu thật; ghi effort/remaining để hiệu chỉnh |
| C. Nội dung và quyết định | Bình luận, group policy/join/queue, notification | Report/sanction/appeal, points/badge, chat receipt/admin | Content/Moderation/Chat dùng service đã thống nhất; tx/SSE được rà |
| D. Khám phá và hoàn thiện | Search/feed/Trending, vòng đời user/post, notification delivery | Leaderboard/dashboard, role/config/banner/audit, AI summary/metrics | Owner batch APIs đủ; không lách SQL xuyên module |
| E. Tích hợp toàn hành trình | Lead Account/Content/Group; shared app/notification | Lead Topic/Interaction/Chat/Moderation/Reward | Cả hai rà chéo, ghi residual gaps/runtime và bàn giao |

Đây là thứ tự phụ thuộc, không phải lịch theo tuần hoặc deadline đã cam kết. Có thể làm các gói độc lập song song, không tạo service giả/SQL bypass để che thiếu dependency.

Tình huống phối hợp bắt buộc: đăng bài nhóm → quét → duyệt; upvote → điểm/badge → thông báo; báo cáo → biện pháp → khiếu nại/hoàn điểm; ban/vô hiệu hóa Owner → kế nhiệm; gộp/xóa Topic → Follow/feed; gửi/đọc/thu hồi tin → mute/badge; mất kết nối sau commit; query Private/ẩn danh/DELETED. Chủ trì theo workflow, người còn lại cung cấp owner service và review kết quả.

## 8. Bàn giao bình luận và giữ phạm vi báo cáo

TV2 chuyển cho TV1 danh sách source/branch/file đang làm, trạng thái chưa xong, SC-M04 coverage và quyết định đã chốt. Nếu chỉ mới có tài liệu thì ghi rõ không có code cần chuyển. TV1 đối chiếu với Post/Comment entity và Content workflow, nhận trách nhiệm sửa tiếp, không làm lại hoặc xóa công việc cũ. TV2 review lần đầu phần bình luận và có thể giữ trách nhiệm trình bày trong báo cáo theo ảnh. Không thay author Git hoặc thêm chữ ký agent.

## Phụ lục A. Danh mục 160 scenario và chủ trì code

Một dòng = một SC nguồn, không phải một task độc lập. “Module chủ trì” là nơi dẫn phần hành vi chính; cột phối hợp chỉ các hợp đồng cần cho hành trình, không chuyển ownership. Nguồn mở bằng anchor SC; FR/US theo module BA; cột thiết kế là tài liệu liên quan để tra cứu, **không chứng minh đã phủ đủ SC**. TV1/TV2 ở mỗi dòng là người chịu trách nhiệm kéo hành trình đến tích hợp, không tự viết thay service người kia.

| SC nguồn | Hành trình | Module chủ trì | Người | Hợp đồng phối hợp | Yêu cầu và thiết kế |
|---|---|---|---|---|---|
| [SC-M01-001](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-001) | Đăng ký và hoàn tất tài khoản iShare | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-007](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-007) | Đăng nhập và hoàn tất điều kiện để truy cập iShare | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-014](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-014) | Đăng xuất chủ động trên thiết bị hiện tại | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-017](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-017) | Đổi mật khẩu khi đã đăng nhập | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-018](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-018) | Lấy lại mật khẩu tài khoản email ACTIVE | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-022](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-022) | Vô hiệu hóa tài khoản của chính mình | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-023](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-023) | Kích hoạt lại tài khoản bằng mã email | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-025](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-025) | Mod/Admin xem bài ẩn và danh tính tác giả DEACTIVATED | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-034](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-034) | Nhắc một tài khoản trong nội dung đang soạn | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-037](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-037) | Xem trang chính sách công khai | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M01-039](../../../../../docs/specs/scenarios/M01/SC-M01.md#sc-m01-039) | Đồng ý phiên bản chính sách mới | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M01.md) / [US](../../../../../docs/specs/us/US-M01.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M01-account-registration) |
| [SC-M02-001](../../../../../docs/specs/scenarios/M02/SC-M02.md#sc-m02-001) | Xem trang hồ sơ và nội dung theo ngữ cảnh người xem | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M02.md) / [US](../../../../../docs/specs/us/US-M02.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M02-002](../../../../../docs/specs/scenarios/M02/SC-M02.md#sc-m02-002) | Xem danh sách người theo dõi hoặc đang theo dõi | `interaction` | TV2 | user/post/notification (TV1); topic (TV2); workflow Interaction TV2 | [FR](../../../../../docs/specs/fr/FR-M02.md) / [US](../../../../../docs/specs/us/US-M02.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M02-003](../../../../../docs/specs/scenarios/M02/SC-M02.md#sc-m02-003) | Sửa và lưu thông tin hồ sơ của mình | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M02.md) / [US](../../../../../docs/specs/us/US-M02.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M02-004](../../../../../docs/specs/scenarios/M02/SC-M02.md#sc-m02-004) | Đổi avatar của mình | `user` | TV1 | notification (TV1), group (TV1), interaction (TV2), common; workflow Account do TV1 chủ trì | [FR](../../../../../docs/specs/fr/FR-M02.md) / [US](../../../../../docs/specs/us/US-M02.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M02-005](../../../../../docs/specs/scenarios/M02/SC-M02.md#sc-m02-005) | Lưu bài viết để đọc lại | `interaction` | TV2 | user/post/notification (TV1); topic (TV2); workflow Interaction TV2 | [FR](../../../../../docs/specs/fr/FR-M02.md) / [US](../../../../../docs/specs/us/US-M02.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M02-006](../../../../../docs/specs/scenarios/M02/SC-M02.md#sc-m02-006) | Bỏ lưu bài khỏi danh sách cá nhân | `interaction` | TV2 | user/post/notification (TV1); topic (TV2); workflow Interaction TV2 | [FR](../../../../../docs/specs/fr/FR-M02.md) / [US](../../../../../docs/specs/us/US-M02.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M02-007](../../../../../docs/specs/scenarios/M02/SC-M02.md#sc-m02-007) | Xem danh sách Bookmark riêng tư của mình | `interaction` | TV2 | user/post/notification (TV1); topic (TV2); workflow Interaction TV2 | [FR](../../../../../docs/specs/fr/FR-M02.md) / [US](../../../../../docs/specs/us/US-M02.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M03-001](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-001) | Soạn và lưu bài nháp | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-004](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-004) | Gửi hoặc gửi lại bài để đăng theo chính sách | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-006](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-006) | Duyệt bài đang nằm trong hàng chờ Mod hệ thống | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-007](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-007) | Đọc bài viết và kết quả poll được phép | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-008](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-008) | Ghi, đổi hoặc bỏ phiếu poll của mình | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-009](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-009) | Đổi hạn kết thúc của poll đang mở | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-011](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-011) | Sửa và lưu phiên bản bài đã gửi của mình | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-012](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-012) | Xem các phiên bản lịch sử sửa bài | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-013](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-013) | Tự ẩn bài đang đăng của mình | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-014](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-014) | Đặt mức khóa cho bài viết | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-015](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-015) | Xóa mềm bài của mình | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-016](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-016) | Khôi phục bài đã xóa trong thời hạn | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-017](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-017) | Hiện lại bài đã tự ẩn | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-018](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-018) | Xem lại bài từ ngữ cảnh xử lý hoặc khiếu nại liên quan | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-019](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-019) | Kết thúc poll ngay | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-020](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-020) | Thêm lựa chọn vào poll đang mở của bài đã gửi | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M03-021](../../../../../docs/specs/scenarios/M03/SC-M03.md#sc-m03-021) | Mở khóa hoặc hạ mức khóa bài viết | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M03.md) / [US](../../../../../docs/specs/us/US-M03.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post) |
| [SC-M04-001](../../../../../docs/specs/scenarios/M04/SC-M04.md#sc-m04-001) | Đọc và sắp xếp luồng bình luận của bài | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M04.md) / [US](../../../../../docs/specs/us/US-M04.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply) |
| [SC-M04-002](../../../../../docs/specs/scenarios/M04/SC-M04.md#sc-m04-002) | Viết và gửi bình luận gốc dưới bài | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M04.md) / [US](../../../../../docs/specs/us/US-M04.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply) |
| [SC-M04-003](../../../../../docs/specs/scenarios/M04/SC-M04.md#sc-m04-003) | Trả lời bình luận trong luồng hai cấp | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M04.md) / [US](../../../../../docs/specs/us/US-M04.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply) |
| [SC-M04-004](../../../../../docs/specs/scenarios/M04/SC-M04.md#sc-m04-004) | Sửa nội dung bình luận của mình | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M04.md) / [US](../../../../../docs/specs/us/US-M04.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply) |
| [SC-M04-005](../../../../../docs/specs/scenarios/M04/SC-M04.md#sc-m04-005) | Xóa bình luận của mình khỏi luồng người dùng | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M04.md) / [US](../../../../../docs/specs/us/US-M04.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply) |
| [SC-M04-006](../../../../../docs/specs/scenarios/M04/SC-M04.md#sc-m04-006) | Xem lại nội dung bình luận mình đã bị xử lý | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M04.md) / [US](../../../../../docs/specs/us/US-M04.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply) |
| [SC-M05-001](../../../../../docs/specs/scenarios/M05/SC-M05.md#sc-m05-001) | Gán và chốt Topic cho bài viết của mình | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M05.md) / [US](../../../../../docs/specs/us/US-M05.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-002](../../../../../docs/specs/scenarios/M05/SC-M05.md#sc-m05-002) | Gắn và chốt Tag tự do cho bài viết của mình | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M05.md) / [US](../../../../../docs/specs/us/US-M05.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-003](../../../../../docs/specs/scenarios/M05/SC-M05.md#sc-m05-003) | Xem danh mục và nhãn phân loại Topic, Tag | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M05.md) / [US](../../../../../docs/specs/us/US-M05.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-004](../../../../../docs/specs/scenarios/M05/SC-M05.md#sc-m05-004) | Thêm Topic mới vào danh mục hệ thống | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M05.md) / [US](../../../../../docs/specs/us/US-M05.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-005](../../../../../docs/specs/scenarios/M05/SC-M05.md#sc-m05-005) | Gộp Topic nguồn vào Topic đích | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M05.md) / [US](../../../../../docs/specs/us/US-M05.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-006](../../../../../docs/specs/scenarios/M05/SC-M05.md#sc-m05-006) | Xóa Topic không có bài viết ngoài nháp | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M05.md) / [US](../../../../../docs/specs/us/US-M05.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-007](../../../../../docs/specs/scenarios/M05/SC-M05.md#sc-m05-007) | Vô hiệu hóa Tag trong tình huống khủng hoảng | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M05.md) / [US](../../../../../docs/specs/us/US-M05.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-008](../../../../../docs/specs/scenarios/M05/SC-M05.md#sc-m05-008) | Kích hoạt lại Tag đã vô hiệu hóa | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M05.md) / [US](../../../../../docs/specs/us/US-M05.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-009](../../../../../docs/specs/scenarios/M05/SC-M05.md#sc-m05-009) | Đổi Topic và Tag trên bài viết của người khác | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M05.md) / [US](../../../../../docs/specs/us/US-M05.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M06-001](../../../../../docs/specs/scenarios/M06/SC-M06.md#sc-m06-001) | Tra cứu nhanh tên thực thể khi gõ | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M06.md) / [US](../../../../../docs/specs/us/US-M06.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search) |
| [SC-M06-002](../../../../../docs/specs/scenarios/M06/SC-M06.md#sc-m06-002) | Gửi truy vấn và khai thác trang kết quả tìm kiếm | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M06.md) / [US](../../../../../docs/specs/us/US-M06.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search) |
| [SC-M06-003](../../../../../docs/specs/scenarios/M06/SC-M06.md#sc-m06-003) | Lọc, sắp xếp và xem bài theo Topic hoặc Tag | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M06.md) / [US](../../../../../docs/specs/us/US-M06.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search) |
| [SC-M06-004](../../../../../docs/specs/scenarios/M06/SC-M06.md#sc-m06-004) | Xem lịch sử tìm kiếm trên trình duyệt | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M06.md) / [US](../../../../../docs/specs/us/US-M06.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search) |
| [SC-M06-005](../../../../../docs/specs/scenarios/M06/SC-M06.md#sc-m06-005) | Gửi lại truy vấn được chọn từ lịch sử | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M06.md) / [US](../../../../../docs/specs/us/US-M06.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search) |
| [SC-M06-006](../../../../../docs/specs/scenarios/M06/SC-M06.md#sc-m06-006) | Xóa toàn bộ lịch sử tìm kiếm trên trình duyệt | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M06.md) / [US](../../../../../docs/specs/us/US-M06.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search) |
| [SC-M07-001](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-001) | Theo dõi người dùng hoặc Topic | `interaction` | TV2 | user/post/notification (TV1); topic (TV2); workflow Interaction TV2 | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M07-002](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-002) | Bỏ theo dõi người dùng hoặc Topic | `interaction` | TV2 | user/post/notification (TV1); topic (TV2); workflow Interaction TV2 | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M07-003](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-003) | Xem chuông và danh sách thông báo của mình | `notification` | TV1 | nhận kết quả từ caller; quyết định vai trò gọi administration (TV2), số chưa đọc gọi chat (TV2) | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M07-004](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-004) | Đọc một thông báo và mở nội dung liên quan | `notification` | TV1 | nhận kết quả từ caller; quyết định vai trò gọi administration (TV2), số chưa đọc gọi chat (TV2) | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M07-005](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-005) | Đánh dấu tất cả thông báo của mình đã đọc | `notification` | TV1 | nhận kết quả từ caller; quyết định vai trò gọi administration (TV2), số chưa đọc gọi chat (TV2) | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M07-006](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-006) | Phản hồi đề xuất làm Mod hoặc Admin | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M07-007](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-007) | Kiểm tra số cuộc trò chuyện chưa đọc và mở hộp thư | `notification` | TV1 | nhận kết quả từ caller; quyết định vai trò gọi administration (TV2), số chưa đọc gọi chat (TV2) | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M07-008](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-008) | Bật hoặc tắt nhận thông báo tương tác theo bài | `notification` | TV1 | nhận kết quả từ caller; quyết định vai trò gọi administration (TV2), số chưa đọc gọi chat (TV2) | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M07-009](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-009) | Bật hoặc tắt popup riêng của một cuộc trò chuyện | `notification` | TV1 | nhận kết quả từ caller; quyết định vai trò gọi administration (TV2), số chưa đọc gọi chat (TV2) | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M07-010](../../../../../docs/specs/scenarios/M07/SC-M07.md#sc-m07-010) | Bật hoặc tắt popup toàn bộ Chat | `notification` | TV1 | nhận kết quả từ caller; quyết định vai trò gọi administration (TV2), số chưa đọc gọi chat (TV2) | [FR](../../../../../docs/specs/fr/FR-M07.md) / [US](../../../../../docs/specs/us/US-M07.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M08-001](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-001) | Gửi báo cáo vi phạm một đối tượng | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-002](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-002) | Tra cứu hàng chờ và điều tra chi tiết vụ | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-003](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-003) | Nhận quyền xử lý duy nhất của một vụ | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-004](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-004) | Giải quyết hoàn chỉnh một vụ báo cáo | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-005](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-005) | Kết luận một vụ đang giữ | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-006](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-006) | Xét và quyết định nội dung đang chờ sau AI | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-007](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-007) | Ẩn một bài viết hoặc bình luận vi phạm trong vụ | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-008](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-008) | Cảnh cáo người vi phạm được xác định trong vụ | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-009](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-009) | Bỏ một cảnh cáo do AI ra | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-010](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-010) | Ban người vi phạm trong vụ theo quyết định con người | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-011](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-011) | Gỡ sớm một ban đang hiệu lực | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-012](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-012) | Xem mức cảnh cáo và hạn thử thách được phép | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-013](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-013) | Ẩn nhóm vi phạm và toàn bộ nội dung của nhóm | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-014](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-014) | Khóa hoạt động một nhóm vi phạm | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-015](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-015) | Mở khóa nhóm để hoạt động theo quyền thông thường | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M08-016](../../../../../docs/specs/scenarios/M08/SC-M08.md#sc-m08-016) | Tra cứu nhật ký kiểm duyệt trong phạm vi được phép | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M08.md) / [US](../../../../../docs/specs/us/US-M08.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M08-report-handling) |
| [SC-M09-001](../../../../../docs/specs/scenarios/M09/SC-M09.md#sc-m09-001) | Gửi khiếu nại về một lần xử lý của mình | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M09.md) / [US](../../../../../docs/specs/us/US-M09.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M09-002](../../../../../docs/specs/scenarios/M09/SC-M09.md#sc-m09-002) | Xem hồ sơ khiếu nại và nội dung liên quan của mình | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M09.md) / [US](../../../../../docs/specs/us/US-M09.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M09-003](../../../../../docs/specs/scenarios/M09/SC-M09.md#sc-m09-003) | Tra cứu hàng chờ và căn cứ của một khiếu nại | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M09.md) / [US](../../../../../docs/specs/us/US-M09.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M09-004](../../../../../docs/specs/scenarios/M09/SC-M09.md#sc-m09-004) | Nhận quyền xử lý duy nhất một khiếu nại | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M09.md) / [US](../../../../../docs/specs/us/US-M09.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M09-005](../../../../../docs/specs/scenarios/M09/SC-M09.md#sc-m09-005) | Giải quyết hoàn chỉnh một khiếu nại | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M09.md) / [US](../../../../../docs/specs/us/US-M09.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M09-006](../../../../../docs/specs/scenarios/M09/SC-M09.md#sc-m09-006) | Kết luận một khiếu nại đang giữ và thi hành hệ quả | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M09.md) / [US](../../../../../docs/specs/us/US-M09.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-001](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-001) | Tra cứu người dùng và thao tác quản trị áp dụng | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-002](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-002) | Gửi đề xuất nhận vai trò Mod | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-003](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-003) | Gửi đề xuất nhận vai trò Admin | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-004](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-004) | Trả lời một đề xuất nhận vai trò của mình | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-005](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-005) | Giáng cấp một Mod về User | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-006](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-006) | Thu hồi vai trò Admin của một Admin khác | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-007](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-007) | Tự từ chức vai trò sau xác nhận | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-008](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-008) | Điều chỉnh AI tổng hoặc một phạm vi AI riêng | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-009](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-009) | Bật hoặc tắt chế độ bảo trì | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-010](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-010) | Bật hoặc tắt tạm dừng đăng ký mới | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-011](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-011) | Bật hoặc tắt cờ Group, Chat hoặc Gamification | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-012](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-012) | Đặt mới hoặc sửa nội dung banner toàn trang | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-013](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-013) | Gỡ banner cho toàn hệ thống | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-014](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-014) | Xem và đóng riêng banner hiện tại | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M10-015](../../../../../docs/specs/scenarios/M10/SC-M10.md#sc-m10-015) | Tra cứu nhật ký thao tác Admin theo tiêu chí | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M10.md) / [US](../../../../../docs/specs/us/US-M10.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-001](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-001) | Tạo một nhóm và trở thành Owner đầu tiên | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-002](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-002) | Sửa thông tin và cài đặt một nhóm | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-003](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-003) | Xóa mềm một nhóm do mình làm Owner | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-004](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-004) | Xem danh sách các nhóm được phép xuất hiện | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-005](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-005) | Mở trang nhóm hoặc đọc nội dung nhóm theo quyền | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-006](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-006) | Xem danh sách thành viên kèm vai trò nhóm | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-007](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-007) | Tham gia nhóm hoặc gửi yêu cầu gia nhập theo cổng nhóm | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-008](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-008) | Rút yêu cầu tham gia đang chờ của mình | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-009](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-009) | Mời người khác đến nhóm bằng link chung hoặc lời mời | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-010](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-010) | Xét một yêu cầu tham gia nhóm | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-011](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-011) | Chặn một người gửi yêu cầu tham gia nhóm | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-012](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-012) | Xem danh sách người bị chặn tham gia nhóm | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-013](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-013) | Bỏ chặn một người khỏi danh sách chặn tham gia | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-014](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-014) | Bổ nhiệm một thành viên làm Group Mod | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-015](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-015) | Giáng một thành viên từ Group Mod về Member | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-016](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-016) | Kick một thành viên thuộc thẩm quyền khỏi nhóm | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-017](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-017) | Tự rời nhóm, bảo toàn nội dung và kế nhiệm khi cần | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-018](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-018) | Gửi bài mới hoặc gửi lại bài bị từ chối vào nhóm | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-019](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-019) | Tra cứu hàng chờ duyệt riêng của một nhóm | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-020](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-020) | Nhận giữ một bài chờ nhóm duyệt để xử lý | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-021](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-021) | Kết luận một bài đang chờ nhóm duyệt | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M11-022](../../../../../docs/specs/scenarios/M11/SC-M11.md#sc-m11-022) | Gỡ một bài hoặc bình luận khỏi nhóm theo quyền nhóm | `group` | TV1 | post/user/notification (TV1); administration (TV2); workflow Group TV1 | [FR](../../../../../docs/specs/fr/FR-M11.md) / [US](../../../../../docs/specs/us/US-M11.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M12-001](../../../../../docs/specs/scenarios/M12/SC-M12.md#sc-m12-001) | Đánh giá nội dung bằng upvote hoặc rút đánh giá của mình | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M12.md) / [US](../../../../../docs/specs/us/US-M12.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M12-002](../../../../../docs/specs/scenarios/M12/SC-M12.md#sc-m12-002) | Tra cứu bảng xếp hạng theo chu kỳ và Lớp/Khối | `statistics` | TV2 | user/post/notification (TV1); administration/topic/ai (TV2); workflow Reward TV2 | [FR](../../../../../docs/specs/fr/FR-M12.md) / [US](../../../../../docs/specs/us/US-M12.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M12-003](../../../../../docs/specs/scenarios/M12/SC-M12.md#sc-m12-003) | Xem điểm và thành tích được công bố qua hồ sơ | `statistics` | TV2 | user/post/notification (TV1); administration/topic/ai (TV2); workflow Reward TV2 | [FR](../../../../../docs/specs/fr/FR-M12.md) / [US](../../../../../docs/specs/us/US-M12.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M13-001](../../../../../docs/specs/scenarios/M13/SC-M13.md#sc-m13-001) | Gửi bài qua cổng kiểm duyệt và nhận kết quả tiếp nhận hoặc công bố | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M13.md) / [US](../../../../../docs/specs/us/US-M13.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M13-002](../../../../../docs/specs/scenarios/M13/SC-M13.md#sc-m13-002) | Lưu bản sửa bài đã đăng và nhận trạng thái sau quét lại | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M13.md) / [US](../../../../../docs/specs/us/US-M13.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M13-003](../../../../../docs/specs/scenarios/M13/SC-M13.md#sc-m13-003) | Hiện lại bài Tự ẩn và nhận trạng thái sau cổng quét lại | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M13.md) / [US](../../../../../docs/specs/us/US-M13.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M13-004](../../../../../docs/specs/scenarios/M13/SC-M13.md#sc-m13-004) | Tìm bài viết và nhận danh sách phù hợp theo quyền xem | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M13.md) / [US](../../../../../docs/specs/us/US-M13.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M13-005](../../../../../docs/specs/scenarios/M13/SC-M13.md#sc-m13-005) | Lấy gợi ý và hoàn tất lựa chọn Topic cho bản soạn | `topic` | TV2 | post/notification (TV1); ai/interaction (TV2); workflow Topic TV2 | [FR](../../../../../docs/specs/fr/FR-M13.md) / [US](../../../../../docs/specs/us/US-M13.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M13-006](../../../../../docs/specs/scenarios/M13/SC-M13.md#sc-m13-006) | Yêu cầu và xem tóm tắt bài viết | `post` | TV1 | topic/ai/statistics/administration (TV2); group/discovery/notification (TV1); workflow Content TV1 | [FR](../../../../../docs/specs/fr/FR-M13.md) / [US](../../../../../docs/specs/us/US-M13.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M13-007](../../../../../docs/specs/scenarios/M13/SC-M13.md#sc-m13-007) | Xem căn cứ nhật ký AI trong khiếu nại bài bị tự từ chối | `administration` | TV2 | user/post/group/notification (TV1); ai/statistics (TV2); common audit; workflow Moderation TV2 | [FR](../../../../../docs/specs/fr/FR-M13.md) / [US](../../../../../docs/specs/us/US-M13.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M13-008](../../../../../docs/specs/scenarios/M13/SC-M13.md#sc-m13-008) | Xem tỷ lệ Topic gợi ý được giữ lại theo khoảng thời gian | `statistics` | TV2 | user/post/notification (TV1); administration/topic/ai (TV2); workflow Reward TV2 | [FR](../../../../../docs/specs/fr/FR-M13.md) / [US](../../../../../docs/specs/us/US-M13.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M14-001](../../../../../docs/specs/scenarios/M14/SC-M14.md#sc-m14-001) | Đọc danh sách bài thịnh hành và tải tiếp trong một lượt Trending | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M14.md) / [US](../../../../../docs/specs/us/US-M14.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery) |
| [SC-M14-002](../../../../../docs/specs/scenarios/M14/SC-M14.md#sc-m14-002) | Khám phá danh sách Topic hoặc Tag thịnh hành đến hết các mục | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M14.md) / [US](../../../../../docs/specs/us/US-M14.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery) |
| [SC-M14-003](../../../../../docs/specs/scenarios/M14/SC-M14.md#sc-m14-003) | Đọc bài từ người dùng và Topic chính mình đang theo dõi | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M14.md) / [US](../../../../../docs/specs/us/US-M14.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery) |
| [SC-M14-004](../../../../../docs/specs/scenarios/M14/SC-M14.md#sc-m14-004) | Đọc bài từ mọi nhóm chính mình đang tham gia | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M14.md) / [US](../../../../../docs/specs/us/US-M14.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery) |
| [SC-M14-005](../../../../../docs/specs/scenarios/M14/SC-M14.md#sc-m14-005) | Đọc dòng bài mới toàn site ngoài nhóm | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M14.md) / [US](../../../../../docs/specs/us/US-M14.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery) |
| [SC-M14-006](../../../../../docs/specs/scenarios/M14/SC-M14.md#sc-m14-006) | Nhận toàn bộ bài mới qua banner và tiếp tục tại chỗ đang đọc | `discovery` | TV1 | user/post/group/notification (TV1); topic/interaction/ai (TV2); chỉ đọc owner qua service batch | [FR](../../../../../docs/specs/fr/FR-M14.md) / [US](../../../../../docs/specs/us/US-M14.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery) |
| [SC-M15-001](../../../../../docs/specs/scenarios/M15/SC-M15.md#sc-m15-001) | Xem thống kê người dùng | `statistics` | TV2 | user/post/notification (TV1); administration/topic/ai (TV2); workflow Reward TV2 | [FR](../../../../../docs/specs/fr/FR-M15.md) / [US](../../../../../docs/specs/us/US-M15.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M15-002](../../../../../docs/specs/scenarios/M15/SC-M15.md#sc-m15-002) | Xem thống kê nội dung | `statistics` | TV2 | user/post/notification (TV1); administration/topic/ai (TV2); workflow Reward TV2 | [FR](../../../../../docs/specs/fr/FR-M15.md) / [US](../../../../../docs/specs/us/US-M15.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M15-003](../../../../../docs/specs/scenarios/M15/SC-M15.md#sc-m15-003) | Xem thống kê kiểm duyệt | `statistics` | TV2 | user/post/notification (TV1); administration/topic/ai (TV2); workflow Reward TV2 | [FR](../../../../../docs/specs/fr/FR-M15.md) / [US](../../../../../docs/specs/us/US-M15.md); Chưa có bộ riêng; xem ARCH/CD/DB owner |
| [SC-M16-001](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-001) | Bắt đầu hoặc mở lại trò chuyện 1-1 | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-002](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-002) | Xem hộp thư Chat | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-003](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-003) | Xem cuộc trò chuyện và lịch sử | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-004](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-004) | Gửi tin nhắn văn bản | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-005](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-005) | Thu hồi tin nhắn của mình | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-006](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-006) | Tạo nhóm chat | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-007](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-007) | Thêm hoặc đề nghị thêm thành viên | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-008](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-008) | Lấy link mời nhóm chat | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-009](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-009) | Xin gia nhập qua link mời | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-010](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-010) | Duyệt người chờ vào nhóm chat | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-011](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-011) | Bật hoặc tắt duyệt thành viên mới | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-012](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-012) | Xóa Member khỏi nhóm chat | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-013](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-013) | Đổi tên nhóm chat | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-014](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-014) | Chuyển quyền Admin nhóm chat | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |
| [SC-M16-015](../../../../../docs/specs/scenarios/M16/SC-M16.md#sc-m16-015) | Rời nhóm chat | `chat` | TV2 | user/notification (TV1); common SSE; workflow Chat TV2 | [FR](../../../../../docs/specs/fr/FR-M16.md) / [US](../../../../../docs/specs/us/US-M16.md); [Bộ thiết kế liên quan](../../../../.gemini/system_analysis/output/class-design/M16-messaging) |

## Phụ lục B. Danh mục 64 tác vụ tự động

ID nguồn không đổi. Có tác vụ là bước nội bộ hoặc guard lúc đọc/ghi, không mặc định mỗi AUT thành một job. Các mục trùng nghiệp vụ được ghi phối hợp, không nhân đôi code hoặc điểm.

| Nguồn US | Tác vụ | Owner chính | Điều phối và phối hợp |
|---|---|---|---|
| [AUT-M01-001](../../../../../docs/specs/us/US-M01.md) | Duy trì phiên trên từng thiết bị | `user` / TV1 | user (TV1); phiên/refresh |
| [AUT-M01-002](../../../../../docs/specs/us/US-M01.md) | Xóa dữ liệu khi hết hạn vô hiệu hóa | `user` / TV1 | Account TV1; interaction TV2 + group/notification TV1 + common |
| [AUT-M01-003](../../../../../docs/specs/us/US-M01.md) | Cảnh báo trước khi tự xóa | `user` / TV1 | Account TV1; notification TV1 xếp email |
| [AUT-M01-004](../../../../../docs/specs/us/US-M01.md) | Hết hạn ban tạm thời | `administration` / TV2 | Moderation TV2; user/notification TV1; cùng hợp đồng hết ban M08-008 |
| [AUT-M01-005](../../../../../docs/specs/us/US-M01.md) | Thông báo nhắc tên khi công khai nội dung | `post` / TV1 | Content TV1; discovery gợi ý, notification giao |
| [AUT-M02-001](../../../../../docs/specs/us/US-M02.md) | Xóa avatar cũ sau khi đặt ảnh mới | `user` / TV1 | user TV1; common file storage TV2 |
| [AUT-M02-002](../../../../../docs/specs/us/US-M02.md) | Phản ánh tổng điểm tức thời trên hồ sơ | `statistics` / TV2 | statistics TV2 cung cấp; user TV1 hiển thị |
| [AUT-M02-003](../../../../../docs/specs/us/US-M02.md) | Xóa bookmark khi nội dung không còn được giữ | `interaction` / TV2 | interaction TV2; Content/Account TV1 kích hoạt |
| [AUT-M03-001](../../../../../docs/specs/us/US-M03.md) | Quét nội dung mới gửi và quét lại | `post` / TV1 | Content TV1; ai/administration/statistics TV2, notification TV1 |
| [AUT-M03-002](../../../../../docs/specs/us/US-M03.md) | Đóng poll khi đến hạn | `post` / TV1 | Content TV1; PollCloseJob; notification TV1 |
| [AUT-M03-003](../../../../../docs/specs/us/US-M03.md) | Gắn cờ Đã xóa hẳn khi hết hạn khôi phục | `post` / TV1 | Content TV1; statistics/interaction TV2 |
| [AUT-M03-004](../../../../../docs/specs/us/US-M03.md) | Phát sự kiện poll kết thúc | `post` / TV1 | Content TV1; notification TV1 |
| [AUT-M04-001](../../../../../docs/specs/us/US-M04.md) | Điều chỉnh dấu luồng và số bình luận theo trạng thái | `post` / TV1 | post TV1; cập nhật cấu trúc và số đếm |
| [AUT-M05-001](../../../../../docs/specs/us/US-M05.md) | Tính và cung cấp Trending Topic/Tag | `discovery` / TV1 | discovery TV1; topic/post/interaction service owner |
| [AUT-M05-002](../../../../../docs/specs/us/US-M05.md) | Ghi và bảo toàn phản hồi gợi ý | `topic` / TV2 | topic TV2; post TV1 gọi lúc chốt |
| [AUT-M05-003](../../../../../docs/specs/us/US-M05.md) | Ghi nhật ký kiểm duyệt phân loại | `topic` / TV2 | topic TV2; common audit TV2 |
| [AUT-M05-004](../../../../../docs/specs/us/US-M05.md) | Đánh dấu gợi ý Topic lỗi thời | `topic` / TV2 | topic TV2; post TV1 báo nội dung đổi |
| [AUT-M06-001](../../../../../docs/specs/us/US-M06.md) | Cập nhật lịch sử truy vấn của trình duyệt | `discovery` / TV1 | FE discovery TV1 |
| [AUT-M06-002](../../../../../docs/specs/us/US-M06.md) | Xóa lịch sử khi đăng xuất | `discovery` / TV1 | FE discovery TV1; logout user TV1 |
| [AUT-M07-001](../../../../../docs/specs/us/US-M07.md) | Tạo thông báo từ sự kiện nghiệp vụ | `notification` / TV1 | notification TV1; caller cấp kết quả đúng quyền |
| [AUT-M07-002](../../../../../docs/specs/us/US-M07.md) | Gộp upvote trong cửa sổ cố định 5 phút | `notification` / TV1 | notification TV1; caller cấp kết quả đúng quyền |
| [AUT-M07-003](../../../../../docs/specs/us/US-M07.md) | Đẩy thông báo đã lưu tới các thiết bị mở ứng dụng | `notification` / TV1 | notification TV1; caller cấp kết quả đúng quyền |
| [AUT-M07-004](../../../../../docs/specs/us/US-M07.md) | Đưa email sự kiện vào hàng đợi | `notification` / TV1 | notification TV1; caller cấp kết quả đúng quyền |
| [AUT-M07-005](../../../../../docs/specs/us/US-M07.md) | Gửi hàng đợi email và thử lại có giới hạn | `notification` / TV1 | notification TV1; caller cấp kết quả đúng quyền |
| [AUT-M07-006](../../../../../docs/specs/us/US-M07.md) | Báo bài mới cho người theo dõi tác giả | `notification` / TV1 | notification TV1; caller cấp kết quả đúng quyền |
| [AUT-M07-007](../../../../../docs/specs/us/US-M07.md) | Phản ánh vòng đời đề xuất vai trò trên thông báo | `notification` / TV1 | notification TV1; caller cấp kết quả đúng quyền |
| [AUT-M07-008](../../../../../docs/specs/us/US-M07.md) | Báo tin nhắn mới bằng popup và chỉ báo riêng | `notification` / TV1 | notification TV1; caller cấp kết quả đúng quyền |
| [AUT-M07-009](../../../../../docs/specs/us/US-M07.md) | Bỏ mute riêng khi thành viên rời nhóm chat | `notification` / TV1 | notification TV1; caller cấp kết quả đúng quyền |
| [AUT-M08-001](../../../../../docs/specs/us/US-M08.md) | Tự nhả quyền giữ vụ khi không thao tác | `administration` / TV2 | report TV2; claim common TV2 |
| [AUT-M08-002](../../../../../docs/specs/us/US-M08.md) | Quét luồng bình luận và áp nhánh nội dung | `post` / TV1 | Content TV1; ai/administration/statistics TV2 |
| [AUT-M08-003](../../../../../docs/specs/us/US-M08.md) | Áp nhánh cảnh cáo trên kết quả AI | `administration` / TV2 | sanction TV2; user TV1 |
| [AUT-M08-004](../../../../../docs/specs/us/US-M08.md) | Đưa mục AI và yêu cầu ban vào vụ | `administration` / TV2 | report TV2; Content TV1 cung cấp finding |
| [AUT-M08-005](../../../../../docs/specs/us/US-M08.md) | Giảm mức khi hết thử thách | `administration` / TV2 | sanction TV2; user TV1 |
| [AUT-M08-006](../../../../../docs/specs/us/US-M08.md) | Ghi nhật ký kiểm duyệt bất biến | `administration` / TV2 | caller administration TV2; common audit TV2 |
| [AUT-M08-007](../../../../../docs/specs/us/US-M08.md) | Phát thông báo đúng người nhận và mức thông tin | `administration` / TV2 | Moderation TV2; notification TV1 |
| [AUT-M08-008](../../../../../docs/specs/us/US-M08.md) | Kết thúc ban tạm thời đến hạn | `administration` / TV2 | Moderation TV2; user/notification TV1; không tạo cơ chế hết ban thứ hai |
| [AUT-M09-001](../../../../../docs/specs/us/US-M09.md) | Tạo thông báo gộp AI từ chối bài và cảnh cáo | `administration` / TV2 | appeal TV2; notification TV1 |
| [AUT-M09-002](../../../../../docs/specs/us/US-M09.md) | Tự nhả khiếu nại khi người giữ không thao tác | `administration` / TV2 | appeal TV2; common claim TV2 |
| [AUT-M09-003](../../../../../docs/specs/us/US-M09.md) | Phát thông báo kết luận khiếu nại | `administration` / TV2 | appeal TV2; notification TV1 |
| [AUT-M10-001](../../../../../docs/specs/us/US-M10.md) | Khởi tạo tài khoản gốc và cấu hình | `administration` / TV2 | TV2 điều phối baseline seed; user root/policy TV1, common config TV2; không chuyển ownership |
| [AUT-M10-002](../../../../../docs/specs/us/US-M10.md) | Hết hiệu lực đề xuất đúng hạn | `administration` / TV2 | system TV2; kiểm hiệu lực khi đọc/ghi, không mặc định job |
| [AUT-M10-003](../../../../../docs/specs/us/US-M10.md) | Thu hồi vai trò Mod do ban | `administration` / TV2 | sanction/system TV2; user TV1 đổi role |
| [AUT-M10-004](../../../../../docs/specs/us/US-M10.md) | Ghi nhật ký thao tác Admin và thay đổi vai trò | `administration` / TV2 | caller TV2; common audit TV2 |
| [AUT-M11-001](../../../../../docs/specs/us/US-M11.md) | Chấp nhận yêu cầu khi nhóm chuyển thành vào ngay | `group` / TV1 | Group TV1; notification TV1 |
| [AUT-M11-002](../../../../../docs/specs/us/US-M11.md) | Kế nhiệm khi Owner mất quyền ngoài ý muốn | `group` / TV1 | Group TV1; Account/Moderation caller TV1/TV2 |
| [AUT-M11-003](../../../../../docs/specs/us/US-M11.md) | Tự nhả bài chờ duyệt sau 30 phút | `group` / TV1 | Group TV1; post TV1 và common claim TV2 |
| [AUT-M11-004](../../../../../docs/specs/us/US-M11.md) | Tiếp tục bài nhóm sau chấp nhận khiếu nại AI | `administration` / TV2 | Moderation TV2 quyết định; post/group/notification TV1 thi hành |
| [AUT-M11-005](../../../../../docs/specs/us/US-M11.md) | Phát sự kiện nhóm và trạng thái bài cho owner thông báo | `group` / TV1 | Group/Content TV1; ai TV2 khi cần |
| [AUT-M11-006](../../../../../docs/specs/us/US-M11.md) | Áp kết quả kiểm duyệt nhóm từ M08 | `group` / TV1 | group TV1 thi hành; administration TV2 quyết định |
| [AUT-M12-001](../../../../../docs/specs/us/US-M12.md) | Trừ hoặc giữ điểm theo nguyên nhân nội dung mất đi | `statistics` / TV2 | statistics TV2; post/user TV1; workflow theo nguyên nhân Content TV1 hoặc Moderation TV2 |
| [AUT-M12-002](../../../../../docs/specs/us/US-M12.md) | Hoàn điểm bài theo khiếu nại được chấp nhận | `statistics` / TV2 | Reward/Moderation TV2; post/user TV1 |
| [AUT-M12-003](../../../../../docs/specs/us/US-M12.md) | Trao huy hiệu theo tổng điểm | `statistics` / TV2 | statistics TV2; user/notification TV1 |
| [AUT-M12-004](../../../../../docs/specs/us/US-M12.md) | Tính bảng toàn thời gian mỗi 60 phút | `statistics` / TV2 | statistics TV2; owner batch APIs |
| [AUT-M12-005](../../../../../docs/specs/us/US-M12.md) | Chốt tuần, tháng và trao Ngôi sao tuần | `statistics` / TV2 | Reward TV2; notification TV1 |
| [AUT-M12-006](../../../../../docs/specs/us/US-M12.md) | Phát sự kiện thông báo upvote và thành tích | `statistics` / TV2 | Reward TV2; notification TV1 |
| [AUT-M13-001](../../../../../docs/specs/us/US-M13.md) | Kích hoạt embedding theo vòng đời bài | `post` / TV1 | post TV1 quản marker/job/version; ai TV2 trả vector |
| [AUT-M13-002](../../../../../docs/specs/us/US-M13.md) | Đưa bài vào hàng tạo bù và tạo bù embedding | `post` / TV1 | post TV1 quản tạo bù; ai TV2; chỉ một ngân sách retry |
| [AUT-M13-003](../../../../../docs/specs/us/US-M13.md) | Ghi nhật ký quyết định AI theo lời gọi | `ai` / TV2 | ai TV2 ghi log theo loại lời gọi |
| [AUT-M13-004](../../../../../docs/specs/us/US-M13.md) | Bỏ tóm tắt hết hạn hoặc lỗi thời | `ai` / TV2 | ai TV2 vô hiệu hóa cache; post TV1 báo thay đổi |
| [AUT-M14-001](../../../../../docs/specs/us/US-M14.md) | Tính lại danh sách Trending Post | `discovery` / TV1 | discovery TV1; dữ liệu đọc qua service owner |
| [AUT-M14-002](../../../../../docs/specs/us/US-M14.md) | Kiểm tra và báo bài mới của tab thời gian | `discovery` / TV1 | discovery TV1; polling/banner FE |
| [AUT-M16-001](../../../../../docs/specs/us/US-M16.md) | Xử lý Admin nhóm chat không thể khôi phục | `chat` / TV2 | Chat TV2; user TV1 cung cấp trạng thái |
| [AUT-M16-002](../../../../../docs/specs/us/US-M16.md) | Giao và cập nhật tin/receipt thời gian thực | `chat` / TV2 | Chat TV2; notification TV1 + common SSE TV1 |
| [AUT-M16-003](../../../../../docs/specs/us/US-M16.md) | Ghi nhận đọc theo trạng thái cửa sổ và vị trí | `chat` / TV2 | Chat TV2; common SSE TV1, popup/badge notification TV1 |

## Phụ lục C. Danh mục 84 nhóm quy tắc

RULE không là luồng độc lập. Chủ trì dưới đây chịu trách nhiệm phối hợp áp dụng theo BA source; mỗi endpoint/service liên quan vẫn phải thi hành quy tắc. Các RULE xuyên module được review bởi cả hai, không thể chỉ cài ở một màn hình rồi coi toàn dự án đã phủ.

| Nguồn US | Nhóm quy tắc | Chủ trì áp dụng và phối hợp |
|---|---|---|
| [RULE-M01-001](../../../../../docs/specs/us/US-M01.md) | Hiển thị nội dung và danh tính theo trạng thái | TV1; user/post/discovery phối hợp TV2 administration |
| [RULE-M01-002](../../../../../docs/specs/us/US-M01.md) | Định danh dùng chung với hồ sơ M02 | TV1; user/post/discovery phối hợp TV2 administration |
| [RULE-M01-003](../../../../../docs/specs/us/US-M01.md) | Nội dung, phiên bản và phạm vi chính sách | TV1; user/post/discovery phối hợp TV2 administration |
| [RULE-M01-004](../../../../../docs/specs/us/US-M01.md) | Đồng bộ trạng thái từ kiểm duyệt và khiếu nại | TV1; user/post/discovery phối hợp TV2 administration |
| [RULE-M01-005](../../../../../docs/specs/us/US-M01.md) | Công tắc bảo trì và tạm dừng đăng ký | TV1; user/post/discovery phối hợp TV2 administration |
| [RULE-M02-001](../../../../../docs/specs/us/US-M02.md) | Phân biệt chủ hồ sơ và người xem | TV1 user; TV2 interaction/statistics |
| [RULE-M02-002](../../../../../docs/specs/us/US-M02.md) | Lọc và đếm mạng lưới theo dõi | TV1 user; TV2 interaction/statistics |
| [RULE-M02-003](../../../../../docs/specs/us/US-M02.md) | Lớp/Khối và thông tin hồ sơ dùng chung | TV1 user; TV2 interaction/statistics |
| [RULE-M03-001](../../../../../docs/specs/us/US-M03.md) | Ba chiều trạng thái và quyền xem bài | TV1 post; TV2 administration/topic/ai |
| [RULE-M03-002](../../../../../docs/specs/us/US-M03.md) | Quyền thao tác, giới hạn và hạn chế tác giả | TV1 post; TV2 administration/topic/ai |
| [RULE-M03-003](../../../../../docs/specs/us/US-M03.md) | Kết quả poll và cách tính phần trăm | TV1 post; TV2 administration/topic/ai |
| [RULE-M03-004](../../../../../docs/specs/us/US-M03.md) | Tác động của mức khóa tới tương tác | TV1 post; TV2 administration/topic/ai |
| [RULE-M03-005](../../../../../docs/specs/us/US-M03.md) | Giao tiếp phiên bản, công bố và quyết định liên module | TV1 post; TV2 administration/topic/ai |
| [RULE-M04-001](../../../../../docs/specs/us/US-M04.md) | Nội dung luồng, trích dẫn và danh tính | TV1 post; TV2 ai/administration |
| [RULE-M04-002](../../../../../docs/specs/us/US-M04.md) | Điều kiện quyền xem và thao tác | TV1 post; TV2 ai/administration |
| [RULE-M04-003](../../../../../docs/specs/us/US-M04.md) | Ranh giới AI, phản ứng và sự kiện | TV1 post; TV2 ai/administration |
| [RULE-M04-004](../../../../../docs/specs/us/US-M04.md) | Giữ dữ liệu và phạm vi xử lý kiểm duyệt | TV1 post; TV2 ai/administration |
| [RULE-M05-001](../../../../../docs/specs/us/US-M05.md) | Danh mục phẳng và danh tính Topic/Tag | TV2 topic; TV1 discovery/post |
| [RULE-M05-002](../../../../../docs/specs/us/US-M05.md) | Tag vô hiệu hóa và khả năng hiển thị | TV2 topic; TV1 discovery/post |
| [RULE-M05-003](../../../../../docs/specs/us/US-M05.md) | Owner quyền và tác động liên module | TV2 topic; TV1 discovery/post |
| [RULE-M05-004](../../../../../docs/specs/us/US-M05.md) | Đầu vào và quyền quyết định của gợi ý AI | TV2 topic; TV1 discovery/post |
| [RULE-M06-001](../../../../../docs/specs/us/US-M06.md) | Quyền và khả năng xuất hiện | TV1 discovery; TV2 owner APIs/ai |
| [RULE-M06-002](../../../../../docs/specs/us/US-M06.md) | Lựa chọn cách tìm và giới hạn AI | TV1 discovery; TV2 owner APIs/ai |
| [RULE-M06-003](../../../../../docs/specs/us/US-M06.md) | Trang chung, đoạn trích và tải thêm | TV1 discovery; TV2 owner APIs/ai |
| [RULE-M07-001](../../../../../docs/specs/us/US-M07.md) | Kênh, người nhận và quyền tạo thông báo | TV1 notification; TV2 interaction/chat/administration |
| [RULE-M07-002](../../../../../docs/specs/us/US-M07.md) | Lưu, đọc và mở thông báo | TV1 notification; TV2 interaction/chat/administration |
| [RULE-M07-003](../../../../../docs/specs/us/US-M07.md) | Quan hệ theo dõi và vòng đời | TV1 notification; TV2 interaction/chat/administration |
| [RULE-M07-004](../../../../../docs/specs/us/US-M07.md) | Hiệu lực popup Chat và số cuộc chưa đọc | TV1 notification; TV2 interaction/chat/administration |
| [RULE-M07-005](../../../../../docs/specs/us/US-M07.md) | Hiệu lực tắt thông báo theo bài | TV1 notification; TV2 interaction/chat/administration |
| [RULE-M08-001](../../../../../docs/specs/us/US-M08.md) | Thẩm quyền theo vai trò và đối tượng | TV2 administration; TV1 user/post/group/notification |
| [RULE-M08-002](../../../../../docs/specs/us/US-M08.md) | Báo cáo, vụ và ưu tiên | TV2 administration; TV1 user/post/group/notification |
| [RULE-M08-003](../../../../../docs/specs/us/US-M08.md) | Quyền giữ vụ, dữ liệu tố cáo và chỉ số tham khảo | TV2 administration; TV1 user/post/group/notification |
| [RULE-M08-004](../../../../../docs/specs/us/US-M08.md) | AI có giới hạn, nhánh nội dung độc lập chế tài | TV2 administration; TV1 user/post/group/notification |
| [RULE-M08-005](../../../../../docs/specs/us/US-M08.md) | Chính sách chế tài, thời gian và đảo ngược | TV2 administration; TV1 user/post/group/notification |
| [RULE-M08-006](../../../../../docs/specs/us/US-M08.md) | Ẩn nội dung, xử lý nhóm và ranh giới module | TV2 administration; TV1 user/post/group/notification |
| [RULE-M09-001](../../../../../docs/specs/us/US-M09.md) | Điều kiện, lối vào và hạn gửi | TV2 administration; TV1 post/user/group/notification |
| [RULE-M09-002](../../../../../docs/specs/us/US-M09.md) | Phạm vi người xét, hàng chờ và quyền giữ | TV2 administration; TV1 post/user/group/notification |
| [RULE-M09-003](../../../../../docs/specs/us/US-M09.md) | Thi hành Chấp nhận, xử lý đi kèm và chống lật lặp | TV2 administration; TV1 post/user/group/notification |
| [RULE-M09-004](../../../../../docs/specs/us/US-M09.md) | Hồ sơ, riêng tư, nội dung và giới hạn chính sách | TV2 administration; TV1 post/user/group/notification |
| [RULE-M10-001](../../../../../docs/specs/us/US-M10.md) | Vai trò, quyền Admin và dấu gốc | TV2 administration/common; TV1 gate/user/notification |
| [RULE-M10-002](../../../../../docs/specs/us/US-M10.md) | Vòng đời và điều kiện đề xuất | TV2 administration/common; TV1 gate/user/notification |
| [RULE-M10-003](../../../../../docs/specs/us/US-M10.md) | Phạm vi cấu hình và hiệu lực theo thời điểm | TV2 administration/common; TV1 gate/user/notification |
| [RULE-M10-004](../../../../../docs/specs/us/US-M10.md) | Thi hành cờ tính năng theo module | TV2 administration/common; TV1 gate/user/notification |
| [RULE-M10-005](../../../../../docs/specs/us/US-M10.md) | Nội dung và phạm vi đóng banner | TV2 administration/common; TV1 gate/user/notification |
| [RULE-M10-006](../../../../../docs/specs/us/US-M10.md) | Nhật ký bất biến và dữ liệu hiển thị | TV2 administration/common; TV1 gate/user/notification |
| [RULE-M11-001](../../../../../docs/specs/us/US-M11.md) | Vai trò nhóm và giới hạn tạo | TV1 group/post; TV2 administration |
| [RULE-M11-002](../../../../../docs/specs/us/US-M11.md) | Các lớp xem, Private, feed và ẩn danh | TV1 group/post; TV2 administration |
| [RULE-M11-003](../../../../../docs/specs/us/US-M11.md) | Tham gia, yêu cầu, mời và chặn | TV1 group/post; TV2 administration |
| [RULE-M11-004](../../../../../docs/specs/us/US-M11.md) | Cổng bài nhóm và Owner/Admin | TV1 group/post; TV2 administration |
| [RULE-M11-005](../../../../../docs/specs/us/US-M11.md) | Vòng đời nội dung, rời/kick/gỡ/xóa và điểm | TV1 group/post; TV2 administration |
| [RULE-M11-006](../../../../../docs/specs/us/US-M11.md) | Nhóm Khóa/Ẩn và cờ tính năng | TV1 group/post; TV2 administration |
| [RULE-M12-001](../../../../../docs/specs/us/US-M12.md) | Phản ứng và quyền tương tác | TV2 statistics; TV1 post/user/notification |
| [RULE-M12-002](../../../../../docs/specs/us/US-M12.md) | Tổng điểm và nguyên nhân trừ/hoàn | TV2 statistics; TV1 post/user/notification |
| [RULE-M12-003](../../../../../docs/specs/us/US-M12.md) | Điểm chu kỳ và mốc lịch | TV2 statistics; TV1 post/user/notification |
| [RULE-M12-004](../../../../../docs/specs/us/US-M12.md) | Hạng, bộ lọc và trạng thái tài khoản | TV2 statistics; TV1 post/user/notification |
| [RULE-M12-005](../../../../../docs/specs/us/US-M12.md) | Thành tích, phạm vi công bố và nhãn ban | TV2 statistics; TV1 post/user/notification |
| [RULE-M12-006](../../../../../docs/specs/us/US-M12.md) | Cờ tính năng và giới hạn quyền quản trị | TV2 statistics; TV1 post/user/notification |
| [RULE-M13-001](../../../../../docs/specs/us/US-M13.md) | Ranh giới và chính sách lời gọi AI | TV2 ai/topic/statistics; TV1 post/discovery |
| [RULE-M13-002](../../../../../docs/specs/us/US-M13.md) | Dữ liệu chấm và ngưỡng dùng chung | TV2 ai/topic/statistics; TV1 post/discovery |
| [RULE-M13-003](../../../../../docs/specs/us/US-M13.md) | Embedding bài, truy vấn và tạo bù | TV2 ai/topic/statistics; TV1 post/discovery |
| [RULE-M13-004](../../../../../docs/specs/us/US-M13.md) | Điều kiện và vòng đời tóm tắt | TV2 ai/topic/statistics; TV1 post/discovery |
| [RULE-M13-005](../../../../../docs/specs/us/US-M13.md) | Phạm vi log và quyền khai thác | TV2 ai/topic/statistics; TV1 post/discovery |
| [RULE-M13-006](../../../../../docs/specs/us/US-M13.md) | Chỉ số Topic và phạm vi thời gian | TV2 ai/topic/statistics; TV1 post/discovery |
| [RULE-M14-001](../../../../../docs/specs/us/US-M14.md) | Trang chủ và quyền theo tab | TV1 discovery; TV2 batch owner APIs |
| [RULE-M14-002](../../../../../docs/specs/us/US-M14.md) | Tập bài và thứ tự của từng tab | TV1 discovery; TV2 batch owner APIs |
| [RULE-M14-003](../../../../../docs/specs/us/US-M14.md) | Điểm Trending Post và ranh giới với Topic/Tag | TV1 discovery; TV2 batch owner APIs |
| [RULE-M14-004](../../../../../docs/specs/us/US-M14.md) | Phân trang, lượt xem và banner | TV1 discovery; TV2 batch owner APIs |
| [RULE-M14-005](../../../../../docs/specs/us/US-M14.md) | Cờ tính năng và quyền tương tác của owner | TV1 discovery; TV2 batch owner APIs |
| [RULE-M14-006](../../../../../docs/specs/us/US-M14.md) | Điều kiện bài, trạng thái tác giả và chuyển Private | TV1 discovery; TV2 batch owner APIs |
| [RULE-M15-001](../../../../../docs/specs/us/US-M15.md) | Quyền xem, phạm vi đọc và giới hạn MS1 | TV2 statistics; TV1 batch owner APIs |
| [RULE-M15-002](../../../../../docs/specs/us/US-M15.md) | Khoảng lịch, thời điểm nghiệp vụ và độ hạt | TV2 statistics; TV1 batch owner APIs |
| [RULE-M15-003](../../../../../docs/specs/us/US-M15.md) | Cohort và phân nhóm tài khoản | TV2 statistics; TV1 batch owner APIs |
| [RULE-M15-004](../../../../../docs/specs/us/US-M15.md) | Cohort bài, Topic hiện tại và xu hướng nội dung | TV2 statistics; TV1 batch owner APIs |
| [RULE-M15-005](../../../../../docs/specs/us/US-M15.md) | Đơn vị báo cáo và danh mục lý do | TV2 statistics; TV1 batch owner APIs |
| [RULE-M15-006](../../../../../docs/specs/us/US-M15.md) | Lịch sử xử lý và cohort khiếu nại | TV2 statistics; TV1 batch owner APIs |
| [RULE-M15-007](../../../../../docs/specs/us/US-M15.md) | Tỷ lệ Topic và giá trị không có dữ liệu | TV2 statistics; TV1 batch owner APIs |
| [RULE-M16-001](../../../../../docs/specs/us/US-M16.md) | Cổng tài khoản, cờ Chat và quyền cuộc | TV2 chat; TV1 user/notification/SSE |
| [RULE-M16-002](../../../../../docs/specs/us/US-M16.md) | Tài khoản đích, tư cách và danh tính | TV2 chat; TV1 user/notification/SSE |
| [RULE-M16-003](../../../../../docs/specs/us/US-M16.md) | Hộp thư, lịch sử và dữ liệu được thấy | TV2 chat; TV1 user/notification/SSE |
| [RULE-M16-004](../../../../../docs/specs/us/US-M16.md) | Nội dung, cửa sổ gửi và thu hồi | TV2 chat; TV1 user/notification/SSE |
| [RULE-M16-005](../../../../../docs/specs/us/US-M16.md) | Mốc đọc, receipt và giao tiếp M07 | TV2 chat; TV1 user/notification/SSE |
| [RULE-M16-006](../../../../../docs/specs/us/US-M16.md) | Tạo nhóm, thêm người và link mời | TV2 chat; TV1 user/notification/SSE |
| [RULE-M16-007](../../../../../docs/specs/us/US-M16.md) | Vai trò, rời nhóm và Admin không thể khôi phục | TV2 chat; TV1 user/notification/SSE |
| [RULE-M16-008](../../../../../docs/specs/us/US-M16.md) | Hàng chờ khi tắt duyệt | TV2 chat; TV1 user/notification/SSE |

## Phụ lục D. Kiểm kê và giới hạn

| BA | SC | AUT | RULE |
|---|---:|---:|---:|
| M01 | 11 | 5 | 5 |
| M02 | 7 | 3 | 3 |
| M03 | 17 | 4 | 5 |
| M04 | 6 | 1 | 4 |
| M05 | 9 | 4 | 4 |
| M06 | 6 | 2 | 3 |
| M07 | 10 | 9 | 5 |
| M08 | 16 | 8 | 6 |
| M09 | 6 | 3 | 4 |
| M10 | 15 | 4 | 6 |
| M11 | 22 | 6 | 6 |
| M12 | 3 | 6 | 6 |
| M13 | 8 | 4 | 6 |
| M14 | 6 | 2 | 6 |
| M15 | 3 | 0 | 7 |
| M16 | 15 | 3 | 8 |
| **Tổng** | **160** | **64** | **84** |


Danh mục được trích từ checkout hiện tại, không suy ra chỉ từ 51 UC chọn trên US-overview. FR-M09-05 đã bỏ không được hồi sinh thành chức năng “chuyển Admin”. Các FR embedded như attachment/poll/AI/retention được giữ qua scope owner và AUT/RULE, không bị bỏ vì không có SC riêng. Bảng phân công chưa xác nhận nội dung mọi nhánh E hoặc mọi API trong class-design phù hợp ADR; đó là đầu việc rà contract của module owner. Chưa khảo sát năng suất thực tế từng người, chưa lập deadline hoặc chạy kiểm thử dự án trong lượt lập tài liệu này.


## Phụ lục E. Liên kết trực tiếp 20 bộ thiết kế và sáu common

Các liên kết là đầu vào tái sử dụng cho owner code mới; không đồng nghĩa mọi hợp đồng cũ còn đúng ADR. Giữ file tại chỗ để tránh làm hỏng liên kết và lịch sử; việc chuyển nhóm ở đây là phân công trách nhiệm.

| Luồng hoặc phần chung | Phân tích và thiết kế | Detail | Report |
|---|---|---|---|
| M01_email-registration | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_email-registration/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_email-registration/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_email-registration/report.md) |
| M01_google-registration | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_google-registration/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_google-registration/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_google-registration/report.md) |
| M01_common | Trong detail chung | [detail.md](../../../../.gemini/system_analysis/output/class-design/M01-account-registration/M01_common/detail.md) | Dùng lại trong report biến thể |
| M03_non-group-post | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/report.md) |
| M03_group-post | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_group-post/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_group-post/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_group-post/report.md) |
| M03_common | Trong detail chung | [detail.md](../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md) | Dùng lại trong report biến thể |
| M04-comment-and-reply | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/report.md) |
| M05-tag-enable-disable | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable/report.md) |
| M06_autocomplete | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_autocomplete/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_autocomplete/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_autocomplete/report.md) |
| M06_query-search | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_query-search/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_query-search/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_query-search/report.md) |
| M06_filter-browse | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_filter-browse/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_filter-browse/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_filter-browse/report.md) |
| M06_search-history | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_search-history/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_search-history/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_search-history/report.md) |
| M06_common | Trong detail chung | [detail.md](../../../../.gemini/system_analysis/output/class-design/M06-learning-content-search/M06_common/detail.md) | Dùng lại trong report biến thể |
| M08_post-report | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report/report.md) |
| M08_comment-report | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report/report.md) |
| M08_user-report | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_user-report/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_user-report/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_user-report/report.md) |
| M08_group-report | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report/report.md) |
| M08_common | Trong detail chung | [detail.md](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_common/detail.md) | Dùng lại trong report biến thể |
| M14_trending-posts | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_trending-posts/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_trending-posts/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_trending-posts/report.md) |
| M14_trending-topics-tags | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_trending-topics-tags/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_trending-topics-tags/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_trending-topics-tags/report.md) |
| M14_post-trending-job | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_post-trending-job/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_post-trending-job/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_post-trending-job/report.md) |
| M14_topic-tag-trending-job | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_topic-tag-trending-job/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_topic-tag-trending-job/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_topic-tag-trending-job/report.md) |
| M14_common | Trong detail chung | [detail.md](../../../../.gemini/system_analysis/output/class-design/M14-trending-discovery/M14_common/detail.md) | Dùng lại trong report biến thể |
| M16_send-message | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message/report.md) |
| M16_recall-message | [analysis-design.md](../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/analysis-design.md) | [detail.md](../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/detail.md) | [report.md](../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message/report.md) |
| M16_common | Trong detail chung | [detail.md](../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_common/detail.md) | Dùng lại trong report biến thể |
