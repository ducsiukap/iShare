# Feedback cho skill `designing-class-diagrams` sau lần chạy thử 8 luồng

Ngày: 2026-12-05. Nguồn: 8 agent chạy song song (M01, M03, M04, M05, M06, M08, M14, M16); 3 feature đã thiết kế chi tiết (M01, M03, M08).

## 1. Số liệu

| Chỉ số | Giá trị |
|---|---|
| Token mỗi agent, bước đọc nguồn + đề xuất luồng | 270k–360k |
| Token mỗi agent, cả quy trình | 520k–560k |
| Thời gian thiết kế chi tiết mỗi feature | 17–23 phút |
| Câu hỏi gửi người dùng ở cổng xác nhận | 2–4 câu mỗi agent, phần lớn trùng nhau giữa các module |
| Đầu ra M08 | 13 tài liệu, 20 sơ đồ |
| Hạn mức 5 giờ | Hết sau 8 lần đọc nguồn + 3 lần bắt đầu thiết kế |

## 2. Vấn đề và đề xuất sửa skill

| # | Vấn đề | Nguyên nhân trong skill | Đề xuất |
|---|---|---|---|
| F1 | Nhiều câu hỏi, người dùng không trả lời kịp | "Present the list ... for confirmation" khiến agent đưa mọi khuyến nghị và giả định vào câu hỏi | Cổng xác nhận chỉ hỏi **danh sách luồng** (tách/gộp, phạm vi). Lựa chọn kỹ thuật và giả định GAP: tự quyết, ghi vào tài liệu, không hỏi. Chỉ hỏi hành vi nghiệp vụ FR/SC chưa quyết, tối đa 1–2 câu |
| F2 | Bỏ qua được cổng khi luồng hiển nhiên | Cổng luôn bắt buộc | Cho phép tự xác nhận khi chỉ có một luồng (M04, M05) hoặc người dùng đã cho danh sách luồng; báo lại danh sách trong kết quả cuối |
| F3 | Đọc nguồn quá rộng | Bước 1 yêu cầu đọc FR, US, SC, ARCH, CD/DB, UI handoff | Đọc theo phạm vi: các SC của luồng (theo mã SC), dòng FR được SC dẫn, mục ARCH của module + §5.5/§6, bảng CD/DB của module. Bỏ US khi SC đã phủ (SC được dựng từ FR + US). Không đọc canvas/code trừ khi cần chọn component |
| F4 | Mâu thuẫn ARCH bị báo lặp ở mọi feature | Mỗi tài liệu tự ghi "proposed ARCH correction" | Ghi vào một sổ chung cho lần chạy (vd `arch-conflicts.md`, mỗi dòng có mã, mục ARCH, nguồn, đề xuất), tài liệu thiết kế chỉ dẫn mã. Khuyến nghị: sửa ARCH trước khi chạy skill trên nhiều module |
| F5 | Tài liệu trùng nội dung | Ba tài liệu cho mỗi biến thể: analysis-design, detail, report | Giữ **detail** làm nguồn duy nhất (gồm phân tích, thiết kế tĩnh, thứ tự gọi, ca kiểm tra); **report** chỉ là trích đoạn nhúng sơ đồ. Gộp analysis-design vào detail |
| F6 | Quá nhiều sơ đồ | Mỗi lệnh một sequence server, cộng sơ đồ chung | Mặc định mỗi biến thể: 1 class client (dùng chung nếu cùng màn hình), 1 class server, 1 sequence client, 1 sequence server cho lệnh chính. Lệnh phụ chỉ vẽ khi khác cấu trúc |
| F7 | Tool render không nhận `npx` | `--mmdc` cần một tệp chạy duy nhất; cả 3 agent tự viết wrapper `.cmd` | Tool tự thử `mmdc`, nếu không có thì dùng `npx -y @mermaid-js/mermaid-cli`; nhận `--mmdc` là một chuỗi lệnh |
| F8 | Kiểm tra tốn kém | "Preview against a dark background" khiến agent chụp headless Chrome mọi SVG; tự kiểm 100+ liên kết | `--check` kiểm luôn liên kết tương đối, anchor và SVG khớp nguồn Mermaid. Bỏ bước xem trước trên nền tối, trừ khi người dùng yêu cầu |
| F9 | Ca kiểm tra liệt kê toàn bộ nhánh SC | "For each tested business path, record ..." | Giữ một bảng ca kiểm tra theo SC (mã, HTTP, ghi, trạng thái UI), không lặp nội dung SC |

## 2a. Đối chiếu với SKILL.md hiện tại (2026-12-05)

SKILL.md đã được sửa trong lúc chạy thử (bên khác đang thử nghiệm): đã thêm "chạy liền khi người dùng đã xác nhận danh sách hoặc cho phép chạy không gián đoạn" (một phần F2), thư mục staging khi chạy lại, tên tệp `analysis-design.md`/`detail.md`/`report.md`, và tool `sync_sequence_steps.py` kèm yêu cầu walkthrough đánh số cho mọi sequence. Yêu cầu walkthrough mới làm tăng thêm token, nên càng cần F5, F6. Chưa áp feedback vào SKILL.md để tránh ghi đè thay đổi của bên kia.

## 3. Thứ tự đề xuất khi dùng skill cho nhiều module

1. Sửa ARCH theo các mâu thuẫn đã biết (đang làm: ARCH v0.5).
2. Người dùng cho danh sách luồng một lần cho tất cả module.
3. Chạy skill theo F1–F9; mỗi agent chỉ báo lại đường dẫn, số sơ đồ, lỗi render, câu hỏi nghiệp vụ còn mở.
