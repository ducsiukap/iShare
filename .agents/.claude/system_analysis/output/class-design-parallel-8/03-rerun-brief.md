# Brief chạy lại class design — song song với việc sửa UI

[Vietnamese Doc] Ngày 2026-12-05. Dùng cho agent chạy skill `designing-class-diagrams` trong khi UI đang được sửa trên Claude Desktop. Mọi quyết định dưới đây đã được người dùng chốt; agent không hỏi lại.

## 1. Nguồn và thứ tự ưu tiên

| Ưu tiên | Nguồn | Ghi chú |
|---|---|---|
| 1 | FR `docs/specs/fr/FR-Mxx.md` (đã chốt) | Luật nghiệp vụ |
| 2 | SC `docs/specs/scenarios/Mxx/SC-Mxx.md` (v1.5) | Hành vi actor, thời điểm, ngoại lệ |
| 3 | ARCH-001 **v0.5** `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | Module, service, job, HTTP, quy ước. Đọc mục của module + §5.1–5.7, §5.19–5.20, §6 |
| 4 | Kế hoạch v0.5 `.../architecture/ARCH-001-v0.5-revision-plan.md` (mục 1, 2, 3.H) | Lý do các thay đổi |
| 5 | Thay đổi DB/CD chưa áp `.../architecture/review-v0.5/downstream-changes.md` §1–2 | Thiết kế theo **trạng thái sau thay đổi** (cột/bảng mới), ghi rõ "chờ cập nhật DB" |
| 6 | DB-Mxx/CD-Mxx `.../data-model/` | Phần không bị §5 thay đổi |
| 7 | UI: **đang được sửa**. Dùng `docs/specs/design/` (screen-inventory, routes, UI-KIT) **cộng** các chỗ sửa trong `.agents/.claude/design/output/design-audit/UI-FIX-BRIEF-for-Claude-Desktop.md` | Màn hình, trạng thái, chữ hiển thị theo brief sửa, không theo artboard cũ khi hai bên lệch |

Khi SC lệch ARCH v0.5: theo SC, ghi vào sổ chung `class-design-parallel-8/arch-conflicts.md` (một dòng: mã, mục ARCH, bước SC, đề xuất), không lặp trong từng tài liệu.

## 2. Quyết định đã chốt (không hỏi lại)

- Gradle, Spring Boot 4.2.0, package `vn.ishare`. Không event, không `@Async`, không message broker.
- Việc chạy lâu dùng job đọc trạng thái DB: `PostScanJob` 5 giây (gồm quét lại khi sửa), `CommentScanJob` 30 giây, `EmbeddingJob` 1 phút; job hết hạn/vòng đời mỗi phút. Gửi bài trả "Chờ duyệt/Đang kiểm duyệt" ngay, kết quả qua SSE. Gợi ý Topic và embedding truy vấn tìm kiếm vẫn đồng bộ.
- Entity import được xuyên module để **đọc**; **ghi** chỉ qua service của module sở hữu. SQL chỉ đọc xuyên module được dùng.
- Cổng chặn kiểm vai trò hiện tại từ DB (cho `/mod/**`, `/admin/**`) và phiên `sid` còn hiệu lực.
- Mã lỗi: dùng mã chung, chỉ thêm mã riêng khi frontend phải xử lý khác. Màn hình xử lý lỗi trước, `AppGate` chỉ xử lý mã toàn hệ thống.
- Giới hạn tần suất do FR chốt đếm từ DB khi có dữ liệu; còn lại đếm trong bộ nhớ.
- Lựa chọn kỹ thuật: tự quyết và ghi giả định. Chỉ hỏi hành vi nghiệp vụ FR/SC chưa quyết (gom lại cuối báo cáo, không dừng giữa chừng).

## 3. Danh sách luồng (đã xác nhận, chạy không dừng ở cổng)

| Feature | Thư mục | Luồng | Việc |
|---|---|---|---|
| M01 Đăng ký | `M01-account-registration/` | email, Google, common | **Rà lại** theo ARCH v0.5 (cổng chặn, bảo trì cho request ẩn danh, mã lỗi tối giản). Sửa chỗ lệch |
| M03 Tạo và đăng bài | `M03-create-and-publish-post/` | ngoài nhóm, trong nhóm, common | **Làm lại phần gửi và quét**: quét qua `PostScanJob`, kết quả qua SSE; trạng thái quét lại khi sửa |
| M08 Xử lý báo cáo | `M08-report-handling/` | bài, bình luận, tài khoản, nhóm, common | **Rà lại** theo ARCH v0.5 §5.15 và UI brief G3 (vụ do người khác giữ xem chỉ đọc, biến thể theo loại đối tượng) |
| M04 Bình luận và trả lời | `M04-comment-and-reply/` | một luồng (gốc và trả lời là nhánh) | Mới. Quét luồng qua `CommentScanJob`, không quét lúc đăng |
| M05 Vô hiệu hóa/kích hoạt lại Tag | `M05-tag-enable-disable/` | một luồng, hai lệnh | Mới. Lý do tùy chọn ở cả hai lệnh; Admin ghi cả hai log |
| M06 Tìm kiếm | `M06-learning-content-search/` | gợi ý khi gõ, tìm theo truy vấn, duyệt theo bộ lọc, lịch sử (chỉ client), common | Mới. Truy vấn toàn khoảng trắng coi là rỗng; trang rỗng hiện dòng hướng dẫn |
| M14 Thịnh hành | `M14-trending-discovery/` | xem bài, xem Topic/Tag, job điểm bài, job điểm Topic/Tag, common | Mới. Khóa xếp cuối bằng `id`; snapshot giữ 3 lần tính |
| M16 Tin nhắn | `M16-messaging/` | gửi, thu hồi, common; không tách 1-1/nhóm | Mới. Mốc đọc phía người nhận ngoài phạm vi; người ngoài 404, thành viên cũ 403 |

Thư mục gốc: `.agents/.claude/system_analysis/output/class-design-parallel-8/`. Không ghi vào `class-design/` (bên khác đang dùng). Không commit.

## 4. Quy tắc tiết kiệm (theo `02-skill-feedback.md`)

- Đọc theo phạm vi: SC của luồng (theo mã SC), dòng FR được SC dẫn, mục ARCH của module. Không đọc US khi SC đã phủ; không đọc canvas/code.
- Sơ đồ mặc định mỗi biến thể: 1 class client (dùng chung khi cùng màn hình), 1 class server, 1 sequence client, 1 sequence server cho lệnh chính; lệnh phụ chỉ vẽ khi khác cấu trúc.
- Render: `python .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <thư mục> --mmdc <wrapper>`; wrapper có sẵn tại `C:\Users\admin\AppData\Local\Temp\claude\s\692945640547\scratchpad\mmdc.cmd` (gọi `npx -y @mermaid-js/mermaid-cli`), tạo lại nếu mất. Chạy `--check`; không chụp xem trước trên nền tối.
- Báo cáo cuối ≤ 10 dòng: đường dẫn, số sơ đồ, lỗi render, câu hỏi nghiệp vụ còn mở.

## 5. Lời nhắc dán cho agent

> Chạy skill `designing-class-diagrams` cho feature `<Mxx>` theo `.agents/.claude/system_analysis/output/class-design-parallel-8/03-rerun-brief.md`. Danh sách luồng đã xác nhận ở mục 3, quyết định ở mục 2 — không dừng ở cổng xác nhận, không hỏi lại lựa chọn kỹ thuật. Ghi output vào thư mục của feature trong `class-design-parallel-8/`, mâu thuẫn ARCH vào `arch-conflicts.md`. Không commit.

Chạy song song tối đa 3–4 feature một lúc để tránh hết hạn mức 5 giờ (mỗi feature khoảng 300–500k token).
