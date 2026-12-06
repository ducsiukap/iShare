# Rà soát bàn giao UI — nhóm G1 (M01, M02, M07, M10)

Ngày: 2026-12-05. Chỉ ghi chỗ lệch. Không lặp lại các mục đã có ở `review-v0.5/downstream-changes.md` §4 và `ARCH-001-v0.5-revision-plan.md` §5
(ví dụ: hộp thoại đồng ý chính sách khi đăng ký Google, bỏ "Đổi email", ba câu theo outcome ở SCR-M01-05, SCR-SHARED-05,
`/mod/users/:id`, bộ lọc SCR-M10-06, ẩn nút đề xuất ở SCR-M07-01).

**Nguồn**

| Nguồn | Phiên bản |
|---|---|
| FR-M01 / FR-M02 / FR-M07 / FR-M10 | 1.10 / 1.6 / 1.5 / 1.4 (đã chốt, 2026-10-24) |
| SC-M01, SC-M02, SC-M07, SC-M10 | skill 1.5, 2026-11-29 |
| screen-inventory.md, flows.md, handoff/routes.md | bản hiện tại (inventory dựa trên SC 2026-11-11) |
| Artboard | `docs/resources/design/canvas/giao-dien/project/SCR-M01-*`, `SCR-M02-*`, `SCR-M07-*`, `SCR-M10-*` (bản sáng) |

**Màn hình đã kiểm (22):** SCR-M01-01…10, SCR-M02-01…03, SCR-M07-01…03, SCR-M10-01…06; thêm chỗ FR-M07 đặt lên
SCR-M03-02 và SCR-M16-01/02.

**Đếm:** 22 lệch — Thiếu 3 · Thừa 6 · Sai chữ 2 · Thiếu trạng thái 10 · Lệch luồng 1. Màn hình FR/SC đòi mà
inventory không có: 0 (ngoài mục đã biết).

## Bảng lệch

| # | Màn hình | FR/SC | Loại | Vấn đề | Sửa design thành |
|---|---|---|---|---|---|
| 1 | SCR-M02-01 `guest`; SCR-M02-02 `guest` | FR-M02-01.27; SC-M02-001 E11.2 | Thừa | Guest vẫn thấy nút "Nhắn tin" trên hồ sơ. | Bỏ "Nhắn tin" ở mọi artboard Guest; giữ "Theo dõi" (bấm thì yêu cầu đăng nhập, SC-M07-001 E8). |
| 2 | SCR-M02-01 `banned` (người xem có phiên) | FR-M02-01.26; SC-M02-001 E5.1; SC-M07-002 E2 | Thiếu | Người đăng nhập xem hồ sơ BANNED không thấy "Nhắn tin"; FR-M02-01.26 không loại trừ BANNED. Người đang theo dõi cũng mất nút bỏ theo dõi. | Hiện "Nhắn tin"; nếu đang theo dõi thì hiện "Đang theo dõi" (bỏ theo dõi được); không hiện "Theo dõi" mới (SC-M07-001 E7). |
| 3 | SCR-M02-01 `not-found` | FR-M02-01.11, .21; BR-M02-15 | Thừa | Dòng phụ "Tài khoản này đã ngừng hoạt động hoặc username đã đổi." để lộ lý do (vô hiệu hóa/đổi tên); FR chỉ cho hiện "người dùng không tồn tại". | Chỉ giữ "Người dùng không tồn tại" và nút về trang chủ; bỏ dòng nêu lý do. |
| 4 | SCR-M02-01 `owner` | SC-M02-001 E8.3; SC-M02-007 E5; FR-M02-01.08 | Thiếu trạng thái | Không có artboard tab "Đã xóa" (bài đã xóa còn hạn, lối khôi phục của M03) và tab Bookmark rỗng. | Thêm `owner-deleted` (danh sách bài đã xóa) và `owner-bookmark-empty`. |
| 5 | SCR-M02-03 | FR-M02-04.01…07 | Thừa | Nút "Gỡ ảnh" không có nguồn: FR chỉ có đặt ảnh mới, không có gỡ avatar về mặc định. | Bỏ "Gỡ ảnh"; chỉ giữ "Chọn ảnh". |
| 6 | SCR-M02-03 `validation` | SC-M02-003 E8, E9, E10; FR-M02-03.01 (đổi username/display_name theo FR-M01-03) | Thiếu trạng thái | Chỉ có username sai dạng, bio quá dài, ảnh sai loại. Thiếu username đã có người dùng (kể cả DELETED), display_name rỗng/>50 ký tự, display_name có ký tự không cho phép. | Thêm ba câu lỗi tại ô (có thể dùng lại câu của SCR-M01-03 `validation`). |
| 7 | SCR-M07-01 | FR-M07-06 (trigger), FR-M07-06.03 | Sai chữ | Nút ở ngăn chuông ghi "Đánh dấu đã đọc". | Đổi thành "Đánh dấu tất cả đã đọc" như FR và như SCR-M07-02. |
| 8 | SCR-M07-01, SCR-M07-02 | BR-M07-20; SC-M07-006 M4, E1, E3, E5, E8, E10 | Thiếu trạng thái | Chỉ có còn hạn (Chấp nhận/Từ chối) và "Đã hết hạn". Thiếu: đã chọn (hiện lựa chọn "Đã chấp nhận"/"Đã từ chối"), và đề xuất bị bản mới thay (không còn lựa chọn, không gắn nhãn "Đã hết hạn"). Bổ sung cho mục H47 đã biết (H47 chỉ nói ẩn nút). | Thêm `answered` (nhãn lựa chọn đã chọn) và `superseded` (dòng không còn nút, không nhãn hết hạn) cho cả ngăn và trang. |
| 9 | SCR-M07-02 `expired` | FR-M07-02.31; SC-M07-006 E4 | Thừa | Câu "Nếu muốn làm Mod, bạn liên hệ Admin để được đề xuất lại." không có nguồn; FR không có kênh liên hệ Admin. | Chỉ giữ "Đề xuất này đã hết hạn" (và nhãn "Đã hết hạn" trên dòng). |
| 10 | SCR-M03-02 (mọi người đã đăng nhập) | FR-M07-08.01…05; SC-M07-008 | Thiếu | Công tắc tắt thông báo bài chỉ có trong menu `owner` và ghi "Tắt thông báo bài". FR đòi công tắc trên mỗi bài cho mọi người đã đăng nhập. | Đưa công tắc "Tắt thông báo cho bài này" ra cho mọi người đã đăng nhập (artboard `default`, `mod`), có trạng thái bật/tắt; sửa chữ ở `owner`. |
| 11 | SCR-M16-01/02 | FR-M07-09 (trigger), FR-M07-09.03–.04 | Sai chữ | Công tắc toàn bộ ghi "Bật hoặc tắt popup tin nhắn"; công tắc từng cuộc ghi "Tắt popup của cuộc này". FR gọi là "Tắt thông báo cho toàn bộ Chat" và tắt thông báo cuộc trò chuyện. | Đổi nhãn (cả chữ hiện và `aria-label`) thành "Tắt thông báo cho toàn bộ Chat" và "Tắt thông báo cuộc trò chuyện này". |
| 12 | SCR-M01-02 | FR-M01-02.05, .06, .07; SC-M01-001 E9, E10, E44 | Thiếu trạng thái | Chỉ có link quá 1 giờ. Thiếu: gửi lại khi chưa đủ 60 giây, link đã dùng, link đã bị thay bằng link mới. | Thêm trạng thái chờ 60 giây ở nút "Gửi lại email" (đếm ngược như SCR-M01-08) và trạng thái link đã dùng/bị thay. |
| 13 | SCR-M01-04 | FR-M01-05.02–.04, .19; FR-M01-09.15; SC-M01-007 E1, E3, E4, E5 | Thiếu trạng thái | Inventory mô tả các nhánh nhưng artboard chỉ có `validation` và email chỉ dùng Google. Thiếu: sai email/mật khẩu; DEACTIVATED (báo và dẫn sang `/reactivate`); DELETED; bảo trì với tài khoản không phải ADMIN. | Thêm 4 trạng thái lỗi trên trang đăng nhập (DEACTIVATED có nút sang trang kích hoạt lại). |
| 14 | SCR-M01-05 `banned` | FR-M01-09.13, .16; SC-M01-018 E10 | Lệch luồng | Artboard `banned` của trang Quên mật khẩu hiện "Đã đổi mật khẩu" và nút sang màn hình bị khóa. Ở bước nhập email, tài khoản BANNED phải nhận cùng câu "Liên kết đã được gửi, vui lòng kiểm tra email của bạn"; kết quả đổi xong thuộc SCR-M01-06. | Bỏ `banned` ở SCR-M01-05; thêm trạng thái thành công cho tài khoản BANNED ở SCR-M01-06 (đổi xong → SCR-SHARED-05). |
| 15 | SCR-M01-06 `validation` | FR-M01-09.08, .09; SC-M01-018 E5, E6 | Thiếu trạng thái | Chỉ có hai mật khẩu không khớp. Thiếu: ngoài 8–64 ký tự, trùng mật khẩu hiện tại. | Thêm hai câu lỗi tại ô mật khẩu mới. |
| 16 | SCR-M01-07 | FR-M01-08.06, .03, .09; SC-M01-017 E2, E4, E6 | Thiếu trạng thái | Không có artboard tài khoản Google (không có mục đổi mật khẩu). `validation` thiếu nhập lại không khớp và mật khẩu mới trùng mật khẩu hiện tại. | Thêm `google` (ẩn mục Đổi mật khẩu, "Cách đăng nhập: Google"); thêm hai câu lỗi. |
| 17 | SCR-M01-08 | FR-M01-11.05; SC-M01-023 E2 | Thiếu trạng thái | Không có trạng thái đã quá 14 ngày (tài khoản không kích hoạt lại được). `expired` chỉ nói mã hết hạn. | Thêm trạng thái hết thời hạn kích hoạt lại, không có nút gửi mã. |
| 18 | SCR-M10-01 | FR-M10-01.03–.05 | Thừa | Bảng có cột Email, Tham gia và bộ lọc Trạng thái; FR chỉ cho username, tên hiển thị, vai trò, trạng thái và lọc theo vai trò. Hiện email của mọi người dùng cho Admin là dữ liệu không có nguồn. | Bỏ cột Email, Tham gia và bộ lọc Trạng thái; giữ ô tìm username/tên hiển thị, lọc vai trò, nhãn "gốc". |
| 19 | SCR-M10-02 | FR-M10-01 (không có) | Thừa | Khối "Lịch sử vai trò" không có nguồn trong FR/SC. | Bỏ khối này. |
| 20 | SCR-M10-02 | FR-M10-01.01, .06; SC-M10-001 E2, E3; SC-M10-005; SC-M10-006 | Thiếu trạng thái | Không có artboard đích là MODERATOR (nút "Giáng cấp", "Xem thao tác" mở nhật ký kiểm duyệt lọc theo Mod) và ADMIN gốc xem một Admin (nút "Thu hồi Admin" dùng được). | Thêm `target-mod` và `target-admin-by-root`. |
| 21 | SCR-M10-02 `pending` | FR-M10-02.05, .08; SC-M10-002 E1 | Thiếu | Khi đang có đề xuất chờ, ngăn chỉ hiện thông tin, không còn nút gửi đề xuất mới; FR cho gửi lại và bản cũ chuyển Hết hiệu lực. | Giữ nút "Đề xuất làm Mod" (gửi lại) kèm câu bản cũ sẽ hết hiệu lực. |
| 22 | SCR-M10-05 `validation` | FR-M10-13.05; SC-M10-012 E5, E6 | Thiếu trạng thái | Chỉ có quá 200 ký tự. Thiếu nội dung trống hoặc chỉ khoảng trắng. | Thêm câu lỗi nội dung trống (hoặc nút Đặt/Thay banner bị khóa khi trống sau khi cắt khoảng trắng). |

Ghi chú: route và guard của 22 màn hình khớp `routes.md`/`flows.md` §1; không thấy lệch.

## Câu hỏi nghiệp vụ

| # | Câu hỏi | Vì sao hỏi |
|---|---|---|
| 1 | SC-M07-006 E6/E7: khi bấm Chấp nhận mà M10 từ chối (vai trò không còn hợp lệ hoặc tài khoản không ACTIVE), thông báo hiện câu gì và còn bấm lại được không? | SC để ở GAP-SC-M07-003; FR-M07/FR-M10 không nêu câu chữ hay trạng thái sau lần từ chối. |
| 2 | SC-M01-023 E1 / FR-M01-11.10: email nhập ở trang kích hoạt lại không thuộc tài khoản DEACTIVATED thì trang hiện gì (cùng câu "đã gửi mã" hay báo lỗi)? | FR chỉ nói không gửi mã; không nói màn hình hiện gì. Artboard `default` mặc định đã gửi mã. |
