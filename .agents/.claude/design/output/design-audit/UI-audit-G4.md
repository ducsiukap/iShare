# Kiểm tra bàn giao UI — nhóm G4 (M06, M12, M14, M15)

Ngày: 2026-12-05. Chỉ ghi chỗ lệch. Không ghi lại các mục đã có ở `review-v0.5/downstream-changes.md` §4 (mục UI) và
`ARCH-001-v0.5-revision-plan.md` §5. Ví dụ các mục đã có: SCR-M12-01 cuộn 20 dòng, dòng đã xóa hiện mờ, sao chỉ ở tab Tuần;
SCR-M14-01 banner chèn mọi bài mới, component dòng Trending Topic/Tag.

**Nguồn:**

- FR (đã chốt): FR-M06 v1.5, FR-M12 v1.1, FR-M14 v1.1, FR-M15 v1.1. Mục HMI (5.11 / 5.14 / 5.9) của cả bốn FR ghi
  "Chưa có", nên đối chiếu theo các yêu cầu chức năng và BR.
- SC: SC-M06, SC-M12, SC-M14, SC-M15 (v1.5, 29/11/2026).
- Bàn giao: `screen-inventory.md` (dựa trên SC 11/11), `flows.md`, `handoff/routes.md`, `handoff/UI-KIT.md`, `DESIGN.md`.
- Artboard (bản sáng, desktop) trong `docs/resources/design/canvas/giao-dien/project/`.

**Màn hình đã kiểm (7):** SCR-M06-01, SCR-M06-02, SCR-M12-01, SCR-M14-01, SCR-M15-01, SCR-M15-02, SCR-M15-03.
Route và guard của `/`, `/search`, `/leaderboard`, `/admin/stats/*` khớp FR. Không thiếu màn hình nào trong inventory:
trang từ chối Admin-only của M15 dùng SCR-SHARED-04 `forbidden`.

**Số lượng:** 22 mục lệch, gồm Thiếu trạng thái 9 · Sai chữ 7 · Lệch luồng 3 · Thừa 2 · Thiếu 1. Có 2 câu hỏi nghiệp vụ.

## Bảng lệch

| # | Màn hình | FR/SC | Loại | Vấn đề | Sửa design thành |
|---|---|---|---|---|---|
| 1 | SCR-M06-02 | FR-M06-02.19, BR-M06-19; SC-M06-002/E22 | Thiếu trạng thái | Không có trạng thái khi truy vấn có chữ đã tải đủ 120 kết quả mà người dùng cuộn tiếp. Artboard `long` chỉ có "Đang tải thêm…" | Thêm trạng thái `end-cap`: hết vòng tải, cuối danh sách hiện đúng câu "Thu hẹp tìm kiếm để có kết quả chính xác hơn" |
| 2 | SCR-M06-02 | FR-M06-02.25, FR-M06-04.13, BR-M06-23; SC-M06-002/E28, SC-M06-003/E24 | Thiếu trạng thái | Artboard `guest` chỉ có công tắc "Tìm kiếm thông minh · Cần đăng nhập". Chưa vẽ cảnh sau khi Guest bấm công tắc đó, cũng chưa vẽ cảnh Guest bấm "Chỉ nội dung đang theo dõi" | Thêm trạng thái `guest-prompt`: lời mời đăng nhập theo mẫu Popover của SCR-M05-01 `guest`. Công tắc và ô chọn vẫn tắt, kết quả full-text giữ nguyên |
| 3 | SCR-M06-02 | FR-M06-02.31, BR-M06-16; SC-M06-002/E9, SC-M06-003/E19 | Thiếu trạng thái | Không có trạng thái khi truy vấn rỗng và không có bộ lọc. Ba cách vào: gửi ô trống; bỏ bộ lọc cuối (nút "Xóa bộ lọc" trên trang Chủ đề); nút "Tìm người và Chủ đề" của SCR-M14-01. Lúc này hệ thống không tìm | Thêm trạng thái `idle`: chỉ có ô tìm và bộ lọc, không danh sách, không số đếm, không gọi tìm (câu chữ xem câu hỏi Q2) |
| 4 | SCR-M06-02 | FR-M06-02.15, BR-M06-18 | Sai chữ | Đoạn trích của bài "Giải phương trình bậc hai" hiện nguyên 204 ký tự, không cắt | Dữ liệu mẫu cắt ở 150 ký tự, lùi về trước từ bị cắt, thêm "…". Không thay việc cắt bằng line-clamp CSS |
| 5 | SCR-M06-02 | FR-M06-02.14, BR-M06-12; SC-M06-002/E11 | Thiếu trạng thái | Không có kết quả nào của tác giả BANNED để thể hiện nhãn "Tài khoản đã bị khóa". SCR-M14-01 `long` đã có nhãn này | Thêm một thẻ kết quả có nhãn "Tài khoản đã bị khóa" cạnh tên, vào `default` hoặc `long` |
| 6 | SCR-M06-02 | FR-M06-02.16–19 (không có số tổng) | Thừa | Đầu trang hiện số tổng "3 bài viết", "0 bài viết", "128 bài viết". FR không có chỉ số này. Với truy vấn có chữ, tập kết quả bị chặn ở 120 nên số tổng dễ hiểu sai | Bỏ số tổng ở đầu kết quả. Số người theo dõi của Chủ đề có căn cứ ở M07 nên giữ |
| 7 | SCR-M12-01 | BR-M12-23, FR-M12-05 | Sai chữ | Câu giới thiệu "Ba người đứng đầu tuần nhận danh hiệu Ngôi sao tuần" sai: người đồng hạng ở hạng cắt đều nhận, nên có thể nhiều hơn 3 người; tuần ít người có điểm thì có thể ít hơn 3 | "Người xếp hạng 1 đến 3 của tuần, kể cả người đồng hạng, nhận danh hiệu Ngôi sao tuần." |
| 8 | SCR-M12-01 `empty` | FR-M12-06.04, BR-M12-22; SC-M12-002/E15 | Sai chữ | "Chưa có ai lớp 12 có điểm trong tuần này": tab Tuần là tuần vừa chốt, không phải tuần đang chạy. Câu gợi ý "chọn Lớp khác" cũng sai khi bộ lọc là Tất cả mà bảng rỗng | "Chưa có ai Lớp 12 có điểm trong tuần 02/11–08/11". Tab Tháng dùng tên tháng. Thêm một biến thể cho bảng rỗng khi lọc Tất cả, không gợi ý đổi Lớp |
| 9 | SCR-M12-01 | FR-M12-08.01; SC-M12-002/E25–E26 | Thiếu trạng thái | Chỉ có `error` cả trang. Thiếu trường hợp cờ Gamification tắt giữa lúc cuộn: lô tiếp bị từ chối, các dòng đã tải vẫn giữ | Thêm trạng thái `load-more-blocked`: giữ các dòng đã tải, cuối danh sách hiện "Hệ thống đang bận, vui lòng thử lại sau" |
| 10 | SCR-M12-01 | FR-M12-06.11, BR-M12-29 | Thừa | Dòng có thêm "· Lớp 11" / "Chưa đặt Lớp". Dòng của người đang xem được tô nền (`me`, `is-rank--me`). Cả hai không có trong danh sách trường của BR-M12-29 | Bỏ Lớp/Khối khỏi dòng. Bỏ prop `me` và lớp `is-rank--me` (artboard và UI-KIT) |
| 11 | SCR-M14-01 `long` (tab Mới nhất) | FR-M14-06.01, FR-M14-06.03, BR-M14-06 | Lệch luồng | Tab Mới nhất có bài nhóm ("· trong CLB Toán", "· trong CLB Văn") và một bài ẩn danh. Bài ẩn danh chỉ có trong nhóm | Thay bằng bài không thuộc nhóm, bỏ bài ẩn danh. Bài nhóm chỉ đặt ở Thịnh hành (nhóm Public), Đang theo dõi (nhóm Public) và tab Nhóm |
| 12 | SCR-M14-01 `empty` | FR-M14-04.11, BR-M14-20; SC-M14-003/E7–E8 | Thiếu trạng thái | Chỉ có câu "Bạn chưa theo dõi ai hoặc Chủ đề nào". Câu này sai khi người xem đã theo dõi nhưng tab chưa có bài | Thêm biến thể "đã theo dõi, chưa có bài", giữ nút dẫn sang trang tìm kiếm |
| 13 | SCR-M14-01 | FR-M14-05.06, FR-M14-05.07, BR-M14-21; SC-M14-004/E5–E8 | Thiếu trạng thái | Không có artboard cho tab Nhóm rỗng, dù inventory có ghi. Có hai trường hợp: chưa tham gia nhóm nào; đã tham gia nhưng chưa có bài | Thêm `empty-group` với hai câu theo hai trường hợp, nút đúng chữ "Khám phá Group" dẫn sang danh sách nhóm |
| 14 | SCR-M14-01 `guest` | FR-M14-05.05, BR-M14-02; SC-M14-004/E10 | Thiếu trạng thái | Lời mời đăng nhập chỉ vẽ cho tab Đang theo dõi, chưa có cho tab Nhóm | Thêm biến thể Guest chọn tab Nhóm: không hiện bài, có Đăng nhập và Đăng ký |
| 15 | SCR-M14-01 `long` | FR-M14-08.02, BR-M14-17 | Sai chữ | Banner ghi "Có 3 bài mới". FR đặt chữ banner là "có bài mới" và chỉ kiểm có hay không có bài mới, không đếm số | "Có bài mới" |
| 16 | SCR-M14-01 `error` | FR-M14-01.07, BR-M14-22 | Sai chữ | Tiêu đề lỗi dùng câu "Hệ thống đang bận, vui lòng thử lại sau", là câu báo khi cờ tính năng tắt. M14 không có cờ, feed luôn mở được. Câu phụ lại ghi "Kiểm tra kết nối" | Dùng một câu lỗi tải chung: "Chưa tải được bảng tin. Kiểm tra kết nối rồi thử lại." kèm nút Thử lại. Bỏ câu cờ tắt |
| 17 | SCR-M15-01/02/03 `empty` | FR-M15-01.11, FR-M15-02.15, FR-M15-03.15; SC-M15-001/E7, SC-M15-002/E7, SC-M15-003/E7 | Lệch luồng | Khi rỗng, cả trang bị thay bằng "Chưa có dữ liệu trong khoảng này" kèm lời khuyên tự đặt ra ("bạn chọn 7 ngày hoặc dài hơn"). FR và SC yêu cầu mọi nhóm và mọi cột trống hiện số 0 | Giữ nguyên bố cục: mọi StatTile và dòng DataTable hiện 0, biểu đồ đủ cột theo giờ với giá trị 0. Bỏ lời khuyên. Chỉ ô tỷ lệ ở mục 18 được ghi "Chưa có dữ liệu" |
| 18 | SCR-M15-02 | FR-M15-02.08, BR-M15-09; SC-M15-002/E8 | Thiếu trạng thái | Không có trạng thái các chỉ số khác có số liệu mà chưa có phản hồi gợi ý Chủ đề nào | Thêm biến thể: ô "Chủ đề gợi ý được giữ lại" ghi "Chưa có dữ liệu" thay phần trăm, các ô khác vẫn có số |
| 19 | SCR-M15-03 | FR-M15-03.03, BR-M15-12, BR-M15-22 | Sai chữ | Bảng "Báo cáo theo lý do" gộp các lý do cùng tên của nhiều loại đối tượng ("Quấy rối/Bắt nạt 4"…) | Tách theo loại đối tượng: "Bài viết – Spam/Quảng cáo", "Bình luận – …", "Người dùng – …", "Nhóm – …". Mỗi loại đủ 8/7/2/4 lý do, có số 0 |
| 20 | SCR-M15-03 | FR-M15-03.05, BR-M15-22 | Thiếu | Biểu đồ "Ban và gỡ ban" không tách ban tạm thời với ban vĩnh viễn. UI-KIT có tách | Biểu đồ có 3 chuỗi: Ban tạm thời, Ban vĩnh viễn, Gỡ ban. Hoặc hai biểu đồ: ban (tạm thời/vĩnh viễn) và gỡ ban |
| 21 | SCR-M15-03 | FR-M15-03.07, FR-M15-03.08, FR-M15-03.15 | Lệch luồng | Bảng khiếu nại ghép "Loại · Kết quả" và chỉ có các dòng khác 0. FR yêu cầu số theo loại (ban, cảnh cáo, bài viết) và số theo kết quả (Chờ xét, Chấp nhận, Từ chối), nhóm rỗng phải hiện 0 | Làm hai bảng: theo loại (3 dòng) và theo kết quả (3 dòng). Hoặc một bảng 3×3 đủ 9 ô, có tổng theo hàng và cột, ô rỗng ghi 0 |
| 22 | SCR-M15-03 | FR-M15-03.01, BR-M15-11 | Sai chữ | Tên ô "Báo cáo đang mở", "Có xử lý", "Bác bỏ" khác tên nhóm trong FR | "Mở", "Đã xử lý – Có xử lý", "Đã xử lý – Bác bỏ" |

## Câu hỏi nghiệp vụ

- **Q1 (SCR-M12-01):** Trước lần chốt tuần (hoặc tháng) đầu tiên của hệ thống, tab Tuần (hoặc Tháng) hiện gì? FR-M12-06.04
  chỉ nói tab hiện "bảng đã chốt của chu kỳ vừa kết thúc"; SC-M12-002 chỉ ghi "không bịa bảng trước lần chốt đầu". Có hai
  cách: (a) dùng chung trạng thái rỗng của bảng; (b) có câu riêng, ví dụ "Bảng tuần đầu tiên sẽ có sau 00:00 thứ Hai".
- **Q2 (SCR-M06-02, mục 3):** Khi truy vấn rỗng và không có bộ lọc, FR-M06-02.31 chỉ nói "không tìm", không quy định
  màn hình hiện câu gì. Có hai cách: (a) để trống, chỉ có ô tìm và bộ lọc; (b) có một dòng hướng dẫn trung tính, ví dụ
  "Nhập từ khóa hoặc chọn Chủ đề, Tag để xem bài".
