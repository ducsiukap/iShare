# Kiểm tra bàn giao UI — nhóm G3 (M08, M09, M11, M16)

[Vietnamese Doc] — Chỉ ghi chỗ lệch. Không lặp các mục đã có ở `review-v0.5/downstream-changes.md` mục 4 và
`ARCH-001-v0.5-revision-plan.md` mục 5 (ví dụ: biện pháp là lệnh riêng và bước ban khi `BAN_REQUIRED` ở SCR-M08-03/04,
dấu "yêu cầu ban"/"người khác đang giữ" ở hàng chờ, `/mod/users/:id`, nút mở khóa nhóm và trang link mời nhóm Private
ở SCR-M11-03, chuyển quyền Admin nhóm chat ở SCR-M16-04, các sửa SCR-M16-02 đã liệt kê).

## Nguồn và phạm vi

| Nguồn | Phiên bản |
|---|---|
| FR-M08 / FR-M09 / FR-M11 / FR-M16 | 1.7 / 1.2 / 1.3 / 1.0 (2026-10-24, đã chốt) |
| SC-M08, SC-M09, SC-M11, SC-M16 | scenarios v1.5 (tái phân tích 29/11/2026) |
| screen-inventory.md, flows.md, handoff/routes.md, UI-KIT.md, DESIGN.md | 1.0 (2026-11-28) |
| Artboard canvas `docs/resources/design/canvas/giao-dien/project/SCR-M{08,09,11,16}-*` | bản sáng, desktop |
| ARCH-001 §5.15 (administration) | v0.5 |

- Màn hình đã xét: 27 (M08: 6, M09: 4, M11: 11, M16: 6), đọc chữ của mọi artboard sáng.
- Số chỗ lệch: **40** — Thiếu 8 · Thừa 4 · Sai chữ 6 · Thiếu trạng thái 16 · Lệch luồng 6. Câu hỏi nghiệp vụ: 3.

## Chỗ lệch

| # | Màn hình | FR/SC | Loại | Vấn đề | Sửa design thành |
|---|---|---|---|---|---|
| 1 | SCR-M08-01 | FR-M08-01.09–.12, .15, .16, .20; SC-M08-001 E9–E16 | Thiếu trạng thái | Chỉ có `validation` "Khác thiếu mô tả". Chưa có các trường hợp bị từ chối: tự báo cáo mình, đã báo cáo trong vụ đang Mở, đối tượng của Admin, đối tượng không còn hiển thị hoặc là bài trong nhóm Private mà người báo cáo không là thành viên, ảnh thứ 4, ảnh trên 5MB, ảnh sai định dạng | Thêm trạng thái `forbidden` có câu theo từng lý do; báo lỗi ảnh ngay tại FileDrop |
| 2 | SCR-M08-01 | BR-M08-02; SC-M08-001 E3–E5 | Thiếu trạng thái | Chỉ vẽ báo cáo bài viết. Danh sách lý do khác nhau theo loại: bình luận 7, người dùng 2, nhóm 4 | Ghi bảng lý do theo loại vào UI-KIT hoặc inventory, và vẽ thêm một artboard cho nhóm hoặc người dùng |
| 3 | SCR-M08-01, SCR-M09-01 | BR-M08-04, BR-M09-03 | Thừa | Bộ đếm "0/500 ký tự" (mô tả báo cáo) và "…/1.000 ký tự" (lời giải thích khiếu nại): FR và SC không đặt giới hạn độ dài | Bỏ bộ đếm, hoặc chốt theo câu hỏi Q1 |
| 4 | SCR-M08-03 `forbidden` | FR-M08-02.02, 03.02, 04.01; SC-M08-003 E1 | Lệch luồng | Vụ người khác đang giữ thì trang báo "Không có quyền" và không cho xem. FR chỉ chặn Nhận xử lý và các thao tác. Vụ về chính mình hoặc về Mod khác thì bị ẩn hẳn (ARCH: 404), không phải "Không có quyền" | Trạng thái `held`: xem chi tiết chỉ đọc, nút Nhận xử lý tắt, hiện "Đang giữ: <tên>". Vụ bị ẩn dùng not-found của SCR-SHARED-04 |
| 5 | SCR-M08-03 | FR-M08-04.01 | Thiếu | Bảng "Các báo cáo trong vụ" có người báo cáo, lý do, mô tả, lúc nhưng không có ảnh bằng chứng | Thêm ô ảnh bằng chứng (xem lớn được) |
| 6 | SCR-M08-03 | FR-M08-03.04, 03.05, 05.08; SC-M08-004 E5, E20; SC-M08-005 E2, E10 | Thiếu trạng thái | Chưa có trạng thái vụ tự nhả trong lúc đang xem (thao tác bị từ chối, phải nhận lại) và vụ đã kết luận chỉ đọc (kết luận, lý do, người kết luận, lúc). Nhật ký và lịch sử vụ cần trạng thái này | Thêm `released` và `concluded` |
| 7 | SCR-M08-03 | FR-M08-04.06, 04.10, 06.02, 10.06, 18.01–.09; SC-M08-004 E7, E11, E12; SC-M08-013, SC-M08-014 | Thiếu trạng thái | Chỉ vẽ vụ về bài viết. Còn thiếu: vụ về nhóm (Owner là người bị báo cáo; có Ẩn nhóm, Khóa nhóm; nhóm đã Bị khóa thì chỉ còn Ẩn), vụ về người dùng (chỉ Cảnh cáo, Ban), vụ về bình luận (Ẩn bình luận), bài ẩn danh hoặc tác giả DEACTIVATED (hiện danh tính thật) | Thêm biến thể theo loại đối tượng |
| 8 | SCR-M08-03 `flagged` | FR-M08-07.01–.05; SC-M08-006 E2–E4, E11; SC-M08-004 E28 | Lệch luồng | Trạng thái `flagged` chỉ còn Giữ/Ẩn nội dung, mất khu Biện pháp và nút Kết luận. FR cho Mod quyết có cảnh cáo hay không (điểm 0,5–<0,9) rồi mới kết luận vụ. Bình luận bị AI ẩn (Không vi phạm hoặc Vi phạm) chưa có biến thể | Đặt Giữ/Ẩn thành một biện pháp trong khu Biện pháp, cạnh Cảnh cáo tác giả và hai nút Kết luận; thêm biến thể bình luận bị AI ẩn |
| 9 | SCR-M08-03/04 | FR-M08-10.08, 10.09, 14.09, 14.10, 14.13; BR-M08-52; SC-M08-010 E4–E7; SC-M08-008 E7, E8 | Thiếu trạng thái | Chưa có trạng thái: người vi phạm đang có ban hiệu lực (Ban bị từ chối; muốn ban vĩnh viễn phải gỡ ban trước), người vi phạm là Mod khi người xử lý là Mod, người vi phạm là Admin | Tắt Cảnh cáo/Ban theo điều kiện, kèm một dòng giải thích |
| 10 | SCR-M08-04 | FR-M08-05.01, 05.09, 10.01, 10.04; SC-M08-005, SC-M08-008 | Thiếu trạng thái | Hộp nhập lý do mới vẽ cho Ban. Chưa có biến thể Cảnh cáo (tác giả hoặc người báo cáo ác ý) và Kết luận Có xử lý / Bác bỏ | Thêm hai biến thể |
| 11 | SCR-M08-05 | FR-M08-11.04, BR-M08-54, BR-M08-31 | Thiếu | Cột Trạng thái thiếu "Đã bỏ" (cảnh cáo AI bị Mod bỏ). Câu ở mức HEAVY thiếu ý "không có tên trên bảng xếp hạng" | Thêm trạng thái "Đã bỏ" và câu về bảng xếp hạng |
| 12 | SCR-M08-06 `mod` | FR-M08-17.02, 17.04; BR-M08-41 | Lệch luồng | Mod thấy bộ lọc Người làm có tên Mod khác và AI, và xem theo dòng thao tác. FR quy định Mod xem danh sách các vụ chính mình đã xử lý | Bỏ bộ lọc Người làm khi là Mod; hiện danh sách vụ (mã vụ, đối tượng, kết luận, lúc) |
| 13 | SCR-M08-06 | BR-M08-39, FR-M08-16.04, 16.05 | Thiếu | Bộ lọc Thao tác thiếu: Bỏ cảnh cáo AI, Ẩn/Khóa/Mở khóa nhóm, Vô hiệu hóa/Kích hoạt lại Tag, Đổi Topic/Tag. Chưa có dòng của người làm đã xóa tài khoản ("[Người dùng đã xóa]", vẫn tra được bằng username) | Thêm các mục lọc và một dòng mẫu cho người làm đã xóa |
| 14 | SCR-M08-06 | — | Thừa | Bộ lọc Thời gian (Hôm nay / 7 / 30 ngày) và dòng "Khiếu nại được chấp nhận" không có nguồn (BR-M08-39 không liệt kê lật do khiếu nại) | Bỏ, hoặc chốt theo câu hỏi Q3 |
| 15 | SCR-M08-06 → chi tiết | FR-M08-17.03; SC-M08-016 E2 | Thiếu | Có câu "Chọn một dòng để xem chi tiết kết luận" nhưng không có artboard hay đường dẫn chi tiết. SCR-M09-04 cũng chưa có lối xem thao tác của Mod khác | Thêm ngăn phải chi tiết dòng nhật ký; thêm link "Xem thao tác" trong khối "Xử lý bị khiếu nại" của SCR-M09-04 |
| 16 | SCR-M09-01 `forbidden` | FR-M09-01.09, .14, .15, .18, .21, .23; SC-M09-001 E11–E18 | Thiếu trạng thái | Chỉ có trường hợp hết hạn. Chưa có: đã khiếu nại (chờ xét hoặc đã kết luận), xử lý đã bị lật, loại không khiếu nại được, người mở không phải người bị xử lý, tài khoản BANNED khiếu nại xử lý khác lệnh ban, khiếu nại riêng cảnh cáo AI đi kèm bài bị AI từ chối | Dùng một trạng thái `forbidden` có câu theo từng lý do |
| 17 | SCR-M09-01 | FR-M09-01.19, 01.20; BR-M09-24; SC-M09-001 E3, E4 | Thiếu trạng thái | Chưa có biến thể khiếu nại bài bị gỡ, và khiếu nại gộp bài bị AI từ chối kèm cảnh cáo AI (khối "Xử lý" phải nêu cả hai) | Thêm biến thể `post` và `ai-rejected` |
| 18 | SCR-M09-01 (routes.md) | FR-M09-01.04, 01.05; BR-M09-07, 08 | Lệch luồng | routes.md ghi `/appeals/new` cho "Người bị xử lý" nhưng không nêu guard: tài khoản BANNED chỉ vào `/banned` và `/appeals/new?ref=<lệnh ban hiện hành>`; Guest mở link trong email thì qua đăng nhập rồi quay lại trang khiếu nại | Ghi guard và đường quay lại sau đăng nhập vào routes.md và flows.md |
| 19 | SCR-M09-02 | FR-M09-02.01, 02.02; SC-M09-002 E1 | Thiếu trạng thái | Có `pending`, `rejected`; chưa có `accepted` (kết luận Chấp nhận kèm lý do). Chi tiết không hiện ảnh bằng chứng đã gửi | Thêm `accepted` và ô ảnh bằng chứng |
| 20 | SCR-M09-03 `admin` | BR-M09-12, BR-M09-13, FR-M09-03.09 | Thừa | Nhãn "Chờ xét · chỉ Admin" cho khiếu nại do Mod gửi. FR không có dấu riêng và nói rõ không có bước chuyển hay đánh dấu | Bỏ nhãn, chỉ hiện "Chờ xét" |
| 21 | SCR-M09-04 | FR-M09-06.01–.04 | Thiếu | Không hiện ảnh bằng chứng. Chỉ vẽ xử lý do AI ra; chưa có biến thể xử lý do Mod/Admin ra (người ra, lý do, lúc) và biến thể nội dung đã xóa hoặc tự ẩn | Thêm ô ảnh và biến thể "do Mod/Admin" |
| 22 | SCR-M09-04 `pending` | FR-M09-04.01 | Sai chữ | Nút "Nhận xét"; FR dùng "Nhận xử lý" (giống SCR-M08-03) | Đổi thành "Nhận xử lý" |
| 23 | SCR-M09-04 | FR-M09-04.02, 04.05, 04.06, 06.08; SC-M09-004 E1, E2; SC-M09-005 E36–E38 | Thiếu trạng thái | Chưa có: người khác đang giữ (chỉ đọc), đã kết luận (chỉ đọc), tự nhả trong lúc đang xem. `forbidden` chỉ nói về xử lý của chính mình; khiếu nại do Mod gửi bị ẩn với Mod (ARCH: 404) | Thêm `held`, `concluded`, `released`; khiếu nại do Mod gửi dùng not-found |
| 24 | SCR-M09-04 | FR-M09-08.14, 08.18; SC-M09-005 E22–E28 | Sai chữ | Lựa chọn "Chấp nhận — lật cảnh cáo và đăng lại bài" sai với bài trong nhóm (đi qua cổng duyệt của nhóm) và với bài tác giả đã gửi lại (chỉ lật cảnh cáo) | Ghi "Chấp nhận", thêm dòng nêu hệ quả theo từng trường hợp |
| 25 | SCR-M11-01 `error` | FR-M11-17.02, 17.07; SC-M11-004 E2 | Lệch luồng | Khi cờ Group tắt, design (và flows.md 3.5 #1) thay cả danh sách bằng "Hệ thống đang bận…". FR quy định danh sách vẫn hiện; chỉ báo bận khi mở nhóm hoặc thao tác | Danh sách vẫn hiện; báo bận khi bấm Tạo nhóm hoặc mở nhóm (SCR-M11-03 `error`); `error` của danh sách chỉ dùng cho lỗi tải |
| 26 | SCR-M11-01 | FR-M11-03.02, 03.16 | Sai chữ | Thẻ "CLB Hóa · Private · Gửi yêu cầu": nhóm Private mà người xem chưa tham gia không được có trong danh sách. Thẻ có số thành viên, trong khi FR chỉ nêu tên, mô tả, chế độ | Nhóm Private chỉ hiện khi đã tham gia (nút "Đã tham gia"); bỏ số thành viên hoặc ghi nguồn |
| 27 | SCR-M11-02 | FR-M11-01.03; SC-M11-001 E1, E7 | Thiếu trạng thái | Chưa có trạng thái đã tạo đủ 5 nhóm trong 24 giờ, và trạng thái cờ Group tắt khi bấm Tạo | Thêm `forbidden` (giới hạn 5 nhóm) và `error` (Hệ thống đang bận…) |
| 28 | SCR-M11-03 | FR-M08-01.01, FR-M11-10.01; SC-M08-001 E5, SC-M11-017 | Thiếu | Menu "Thêm thao tác với nhóm" chưa định nghĩa nội dung. Không artboard nào có Báo cáo nhóm và Rời nhóm, nên chưa có lối vào SCR-M08-01 cho nhóm và SCR-M11-09 | Vẽ menu mở: Báo cáo (ẩn khi Owner là chính người xem hoặc là Admin) và Rời nhóm (cho thành viên) |
| 29 | SCR-M11-03 `locked` | FR-M11-16.04, 16.08, 16.09 | Sai chữ | Câu "…Bạn vẫn rời nhóm được" sai với Owner (Owner không rời được khi nhóm Bị khóa). Danh sách việc bị chặn thiếu bình chọn poll và tham gia nhóm | Câu theo vai trò; thêm poll và tham gia vào danh sách |
| 30 | SCR-M11-05/06/10/11 | FR-M11-16.07; SC-M11-010…016, 019–022 (E "Bị khóa") | Thiếu trạng thái | Chỉ SCR-M11-08 có `locked`. Các màn quản lý (duyệt yêu cầu, duyệt bài, chặn và bỏ chặn, bổ nhiệm và giáng, kick) chưa có trạng thái nhóm bị khóa | Thêm `locked` (nút tắt, dải thông báo), hoặc ghi một quy tắc chung trong UI-KIT |
| 31 | SCR-M11-03 (khối "Về nhóm") | FR-M11-03.04 | Thừa | Khối "Về nhóm" hiện công tắc Duyệt bài trước và Đăng ẩn danh cho cả Guest và người ngoài nhóm, không có nguồn | Ẩn hai dòng này với người ngoài nhóm |
| 32 | SCR-M11-09 `owner` | FR-M11-10.06, 16.08; SC-M11-017 E4–E6 | Thiếu trạng thái | Hộp chọn người kế nhiệm gộp luôn câu "nếu là thành viên cuối, nhóm sẽ bị xóa". FR cần trạng thái riêng khi Owner là thành viên duy nhất (cảnh báo xóa, nút Xác nhận/Thôi), và trường hợp Owner rời khi nhóm Bị khóa bị từ chối | Tách thành `owner-last` và `locked` |
| 33 | SCR-M11-10 | FR-M11-13.02–.04, 13.13; SC-M11-020, SC-M11-021 E3, E5 | Thiếu | Không có bước Nhận bài để giữ, không có dấu người khác đang giữ, không có tự nhả sau 30 phút. Group Mod không được xét bài của chính mình | Thêm nút Nhận, nhãn "Đang giữ: <tên>", trạng thái `held`; tắt thao tác trên bài của chính mình |
| 34 | SCR-M16-01 | FR-M16-03.06; DEC-220 | Sai chữ | Mỗi dòng hiện số tin chưa đọc ("5"). FR chỉ đánh dấu cuộc có tin chưa đọc; số trên biểu tượng là số cuộc | Thay số bằng dấu chưa đọc (chấm hoặc chữ đậm) |
| 35 | SCR-M16-02 `empty` | FR-M16-03.07 | Lệch luồng | Cuộc 1-1 chưa có tin ("Phạm Ngọc Lan · Chưa có tin nhắn") đã có trong hộp thư | Chỉ đưa vào hộp thư sau khi gửi tin đầu tiên |
| 36 | SCR-M16-02 | FR-M16-06.01–.06; SC-M16-005 | Thiếu | Không artboard nào có thao tác Thu hồi trên tin của mình (trong 5 phút) hay trạng thái quá hạn thu hồi | Thêm menu trên tin của mình và trạng thái quá hạn |
| 37 | SCR-M16-02 | FR-M16-04.07, 04.11, 05.11–.13, 14.03; flows.md 3.7 #4 | Thiếu trạng thái | `validation` chỉ có giới hạn 30 tin/60 giây. Thiếu: tin trống, tin quá 1.000 từ, 1-1 với tài khoản đã xóa (không gửi được), người gửi "[Người dùng đã xóa]" và "Tài khoản tạm thời vô hiệu hoá", thành viên bị xóa (khác với tự rời) | Thêm các trạng thái và nội dung mẫu này |
| 38 | SCR-M16-03, SCR-M16-06 | FR-M16-02.05, 02.07, 02.09, 08.05, 08.09 | Thiếu trạng thái | Chỉ có "dưới 3 người" và "người đã trong nhóm". Thiếu: quá 100 người, tên trống hoặc quá 100 ký tự, chọn người bị ban, vô hiệu hóa hoặc đã xóa, nhóm đã đủ 100 | Thêm `validation` cho từng trường hợp |
| 39 | SCR-M16-05 | FR-M16-16.01; FR-M16-08.11, BR-M16-29 | Sai chữ | Nút "Tham gia nhóm chat"; FR chốt "Xin gia nhập". Dòng "5 thành viên" không có nguồn. `not-found` ghi "Link mời đã bị thay…" trong khi link không thay hay thu hồi được | Đổi nút thành "Xin gia nhập"; bỏ số thành viên; `not-found` ghi "Nội dung không tồn tại" và "Nhóm chat không còn" |
| 40 | SCR-M16-05 | FR-M16-16.02, 16.05, 16.06; SC-M16-009 E2, E3 | Thiếu trạng thái | Thiếu: Guest phải đăng nhập rồi quay lại, nhóm đã đủ 100, đã có yêu cầu đang chờ, người mở đã là thành viên | Thêm các trạng thái này; ghi guard Guest vào routes.md |

## Câu hỏi nghiệp vụ

| # | Câu hỏi | Vì sao FR/SC chưa trả lời |
|---|---|---|
| Q1 | Có giới hạn độ dài cho mô tả báo cáo và lời giải thích khiếu nại không? Design đang đặt 500 và 1.000 ký tự. | BR-M08-04 và BR-M09-03 chỉ nói tùy chọn hay bắt buộc, không nói độ dài |
| Q2 | Tài khoản BANNED có mở được "Khiếu nại của tôi" (`/appeals`) để theo dõi khiếu nại lệnh ban không? | BR-M09-07 nói tài khoản BANNED "chỉ thấy màn hình tài khoản bị khóa"; FR-M09-02 không loại trừ |
| Q3 | Việc lật cảnh cáo hoặc ban khi chấp nhận khiếu nại có ghi vào nhật ký kiểm duyệt không? | BR-M08-39 không liệt kê; FR-M09 không nói |
