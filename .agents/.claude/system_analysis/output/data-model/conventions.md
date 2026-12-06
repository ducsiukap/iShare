# Quy ước mô hình dữ liệu đã xác nhận

<!-- [Vietnamese Doc] Mẫu của tệp `.agents/.claude/system_analysis/output/data-model/conventions.md`.
     Tệp này chỉ ghi những quy ước người dùng ĐÃ xác nhận ở cổng. Giá trị ở đây thắng giá trị mặc định trong
     `.agent-instructions/skills/analyzing-entity-classes/input/CONVENTIONS.md` (mục 4).
     Quy ước chưa có dòng ở đây thì chưa được xác nhận: skill phải trình ở cổng trước khi dùng cho cả dự án.
     Không sửa một dòng đã xác nhận; quy ước đổi thì thêm dòng mới ghi rõ thay cho dòng nào, và rà lại các tài liệu
     đã chốt bị ảnh hưởng. -->

| Mã | Về việc gì | Giá trị đã xác nhận | Xác nhận ở | Ngày |
|---|---|---|---|---|
| QU-01 | Tên lớp | PascalCase, tiếng Anh, số ít | Người dùng chốt khi dựng skill | 2026-11-15 |
| QU-02 | Thuộc tính định danh | Tên `id`, kiểu `long`; chỉ lớp không kế thừa (lớp liên kết cũng có id riêng); register chưa có quyết định nào về kiểu định danh | Người dùng xác nhận trước khi làm CD-M01 | 2026-11-20 |
| QU-03 | Tên thuộc tính | camelCase, tiếng Anh | Người dùng chốt khi dựng skill | 2026-11-15 |
| QU-04 | Kiểu thuộc tính (Java) | Chữ: `String` (kể cả nội dung giàu định dạng JSON của Tiptap). Số nguyên: `int` (đếm, thứ tự, ngưỡng nhỏ), `long` (id, số có thể rất lớn). Số thực (điểm, tỷ lệ): `double`. Đúng/sai: `boolean`. Thời điểm: `Instant` (lưu UTC, tính mốc và hiển thị theo giờ Việt Nam, DEC-127). Ngày không giờ (mốc đầu tuần, tháng; ngày đạt) cũng ghi `Instant` là mốc 00:00 giờ Việt Nam, không dùng `LocalDate`, cho thống nhất (người dùng chọn khi trả lời CD-M12 Q-01, 2026-11-20). Tập giá trị cố định nguồn liệt kê đủ: kiểu liệt kê (enum) PascalCase, giá trị HOA_GẠCH_DƯỚI. Mở rộng: vector embedding `float[]` (pgvector); số liệu thống kê đếm theo nhóm `Map<K, Integer>` (K là kiểu liệt kê hoặc kiểu của nhóm); xu hướng theo thời gian `Map<Instant, Integer>` (mốc đầu mỗi giờ, ngày hoặc tháng → số lượng). Tool báo WARN "kiểu lạ" cho `float[]`, `Map<…>`: giữ lại, lý do QU-04 | Người dùng xác nhận trước khi làm CD-M01 | 2026-11-20 |
| QU-05 | Thuộc tính đối tượng | camelCase. Một đối tượng: tên lớp thành phần (`client : Client`). Danh sách: kiểu **`List<X>`** (thay ký pháp `X[]` của phương pháp), tên số nhiều (`postTopics : List<PostTopic>`). Hai thuộc tính cùng kiểu trong một lớp thì đặt theo vai trò trong FR (`author`, `lockedBy`), không đánh số; không trùng tên thuộc tính đã có. `check_cd.py`, `merge_cd.py` chấp nhận `List<X>` | Người dùng xác nhận trước khi làm CD-M01 | 2026-11-20 |
| QU-06 | Tên bảng | snake_case của tên lớp, số nhiều (`PostTopic` → `post_topics`) | Người dùng chốt khi dựng skill | 2026-11-15 |
| QU-07 | Tên cột | snake_case của tên thuộc tính | Người dùng chốt khi dựng skill | 2026-11-15 |
| QU-08 | Tên khóa ngoại | snake_case, kết thúc bằng `_id`; cách ghép tên: (chờ xác nhận ở cổng bước 1, DB-Mxx) | Người dùng chốt snake_case khi dựng skill | 2026-11-15 |
| QU-09 | Kiểu cột (PostgreSQL) | `long` → `bigint` (mọi id và khóa ngoại); `int` → `integer`; `double` → `double precision`; `boolean` → `boolean`; `Instant` → `timestamptz`; `String` nguồn nêu độ dài tối đa bằng ký tự → `varchar(n)` đúng số đó, còn lại → `text` (kể cả chuỗi JSON của Tiptap và đầu ra thô của AI: `text`, không dùng `jsonb`); kiểu liệt kê → `varchar(30)` kèm giá trị cho phép ở Ghi chú. Mở rộng cho kiểu QU-04: `float[]` → `vector(1536)` của pgvector (DEC-095, QA-168); `Map<…>` → `jsonb` | Người dùng xác nhận ở DB-M01 Q-02 | 2026-11-22 |
| QU-10 | Sơ đồ | Mã PlantUML do tool `gen_puml.py` sinh từ các bảng; không viết tay, không sửa tay | Cổng bước 1, EC-M05 | 2026-11-16 |
| QU-11 | Bội số | Viết `1`, `0..1`, `0..*`, `1..*`, hoặc khoảng cụ thể (`1..3`) khi quy tắc nghiệp vụ nêu số | Cổng bước 1, EC-M05 | 2026-11-16 |
| QU-10 | Sơ đồ (thay dòng QU-10 ngày 2026-11-16) | Tool sinh mã PlantUML từ các bảng vào tệp riêng `diagrams/<mã tài liệu>.puml` cạnh tài liệu, render thành `diagrams/<mã tài liệu>.png`; tài liệu chỉ nhúng ảnh PNG kèm liên kết tới tệp `.puml`, không chép mã PlantUML; không viết tay, không sửa tay | Góp ý của người dùng sau lần chạy thử EC-M05 | 2026-11-17 |
| QU-08 | Tên khóa ngoại (bổ sung dòng QU-08 ngày 2026-11-15: cách ghép tên) | (1) Thuộc tính đối tượng một đối tượng ở bảng chứa khóa ngoại → tên thuộc tính + `_id` (`Post.author` → `posts.author_id`); (2) thuộc tính danh sách ở phía 1 → tên lớp phía 1 + `_id` (`User.magicLinks` → `magic_links.user_id`); (3) quan hệ của bảng với chính nó hoặc hai khóa cùng trỏ một bảng → tên theo vai trò (`parent_comment_id`, `replied_to_id`, `holder_id`, `concluded_by_id`); (4) quan hệ 1-1 và cha–con → tên bảng được tham chiếu ở số ít + `_id` (`profiles.user_id`, `topic_trending_stats.topic_id`) | Người dùng xác nhận ở DB-M01 Q-01 | 2026-11-22 |
| QU-12 | Thuộc tính dẫn xuất ở thiết kế CSDL (bước 5) | Xét từng thuộc tính: (1) có phải dẫn xuất không; (2) nếu có — không lưu mà tính lại mỗi lần cần thì có đảm bảo ra đúng giá trị lúc nó được tạo, và các lần sau không đổi so với giá trị đó không. Đảm bảo (hoặc giá trị vốn là trạng thái hiện tại, tính lại luôn đúng) → loại. Không đảm bảo (kết quả lần tính định kỳ, bản chụp lúc xử lý, giá trị phụ thuộc ngưỡng tạm thời sẽ chỉnh) → giữ, ghi ở mục 5.3 kèm `DD-Mxx-nn`. Hiệu năng (bộ đếm, chỉ mục tìm kiếm) không là lý do giữ ở lược đồ logic; để cho thiết kế vật lý | Người dùng nêu khi trả lời QA-DB (câu 6–12) | 2026-11-22 |
| QU-13 | Triển khai từng phần entity audit và bổ sung FK | Cho phép tạo AdminLog/ModerationLog ở common với cột không phải FK trước. Toàn bộ FK giữ trong backlog, không thay bằng ID-only hay entity giả. Khi triển khai entity đích, phải bổ sung association audit liên quan trong cùng đợt và cập nhật checklist dưới đây. Đây là ngoại lệ triển khai từng phần cho audit, không đổi lược đồ logic đã chốt. | Người dùng yêu cầu sau review audit bước 1 | 2026-12-05 |

## QU-13 - Checklist FK audit khi triển khai entity khác

**Trạng thái source sau bước 5 (2026-12-06):** 18 association/FK đã được ánh xạ
(11 AdminLog, 7 ModerationLog), gồm config_switch_id. DTO ghi/đọc/filter,
MapStruct và reference adapter đã nhận/lưu/trả/lọc toàn bộ ID tương ứng.
Đã compile; **chưa kiểm schema/FK, insert/query hoặc transaction trên PostgreSQL**.
Không tự backfill actor/target của các dòng log cũ.

Khi tạo/sửa một entity đích, bắt buộc kiểm bảng dưới, thêm quan hệ còn thiếu
vào common.entity.AdminLog/ModerationLog, rồi cập nhật dòng tương ứng trong cùng
đợt thay đổi. Không chờ đến một đợt audit riêng để ghi nhớ lại các FK đã đủ đích.

| Entity đích / owner | AdminLog | ModerationLog | Trạng thái triển khai |
|---|---|---|---|
| User / user | actor_id, target_user_id | actor_id, target_user_id | Đã ánh xạ source; schema chưa kiểm |
| Post / post | post_id | post_id | Đã ánh xạ source; schema chưa kiểm |
| Comment / post | comment_id | comment_id | Đã ánh xạ source; schema chưa kiểm |
| Group / group | group_id | group_id | Đã ánh xạ source; schema chưa kiểm |
| Tag / topic | tag_id | tag_id | Đã ánh xạ source; schema chưa kiểm |
| ReportCase / administration | report_case_id | report_case_id | Đã ánh xạ source; schema chưa kiểm |
| Topic / topic | topic_id | — | Đã ánh xạ source; schema chưa kiểm |
| Appeal / administration | appeal_id | — | Đã ánh xạ source; schema chưa kiểm |
| Banner / administration | banner_id | — | Đã ánh xạ source; schema chưa kiểm |
| ConfigSwitch / common | config_switch_id | — | Đã ánh xạ source; schema chưa kiểm |

Quy tắc bắt buộc:

1. Dùng đúng association JPA/Hibernate và tên cột từ
   [DB-CODE-common](db/diagrams/DB-CODE-common.puml); các FK audit hiện được thiết kế nullable.
   Không tự đổi full schema/ownership, tạo entity rỗng hoặc dùng Long để thay
   association FK đã chốt.
2. Theo quyết định quan hệ mới: audit chỉ tham chiếu một chiều từ log tới đích;
   không thêm collection/reference ngược cho AdminLog/ModerationLog. Lazy, không cascade/orphanRemoval. Không đọc repository/bảng của owner khác
   để làm giàu log; DTO/service vẫn trao đổi ID và scalar.
3. Chỉ đánh dấu một dòng hoàn tất khi association/column/FK đã được ánh xạ đầy
   đủ trong các entity audit liên quan. Ghi riêng bằng chứng compile/schema:
   compile không chứng minh Hibernate đã tạo FK đúng trên PostgreSQL.
4. Cột thêm sau không tự có actor/target cho log cũ. Chỉ backfill khi có nguồn
   dữ liệu xác định và phương án được duyệt; không đoán ID, suy từ reason hoặc
   giả vờ lịch sử đã đầy đủ. Không dùng API sửa audit để làm backfill.
5. Không nhận rồi bỏ actor/target/context ID. Khi bổ sung association mới phải
   cập nhật đồng thời DTO/validation/constructor/reference adapter/mapper/filter/view.
   Hiện bước 5 đã thực hiện đủ 18 FK; DTO dùng ID nullable, ID có mặt phải dương.
   MapStruct giữ strict source/target. Reference không kiểm quyền/tồn tại; module
   gọi chịu trách nhiệm. Không thể phục dựng identity của log cũ bằng mapping mới.
6. Retention/xóa cứng của owner phải xét FK audit giữ lại. Không tự thêm cascade
   delete/SET NULL hoặc cơ chế xóa log để làm cho việc xóa owner chạy được.
7. @Immutable/updatable=false ở mapping không phải chống sửa/xóa trực tiếp ở DB;
   repository là boundary nội bộ, không đưa CRUD edit/delete ra service/API.
8. Cách gọi log và phối hợp transaction/retry/lỗi vẫn do module sử dụng quyết
   định. QU-13 không đặt transaction nghiệp vụ, event bus hay audit cleanup job.

Nguồn triển khai:
[Audit core plan](../architecture/2026-12-05-common-audit-five-step-plan.md).


## Quyết định triển khai quan hệ sau Q&A module entity

Các quyết định mới thay diễn giải cũ có liên quan, không đổi bảng/cột DB:

- PK độc lập dùng Long/IDENTITY; không sequence riêng. Ba trending dùng PK=FK,
  entity độc lập với MapsId + OneToOne hai chiều, không kế thừa JPA JOINED.
- Quan hệ entity hai chiều trừ AdminLog/ModerationLog một chiều; AiDecisionLog
  không thuộc ngoại lệ. Không cascade xuyên module, không orphan removal mặc định.
- Giữ List theo CD, không OrderColumn mặc định, helper đồng bộ hai phía; không
  association trong toString/equals/hashCode, mặc định identity equality.
- Chưa bytecode enhancement; LAZY không là bằng chứng không SELECT phụ/N+1.
- Trạng thái source không thay thế kiểm PostgreSQL/schema/query/runtime.
