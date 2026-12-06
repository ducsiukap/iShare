# Brief sửa design iShare — dùng trên Claude Desktop (Claude Design)

[Vietnamese Doc] Ngày 2026-12-05. Gói này tự đủ: dán/đính kèm nguyên tệp vào Claude Desktop.

## Cách dùng

1. Mở project canvas iShare trên Claude Design (bản gốc design; Figma chỉ là bản lưu).
2. Đính kèm tệp này, rồi dán lời nhắc ở mục "Lời nhắc" bên dưới.
3. Sửa theo đợt (mỗi đợt một nhóm G1–G4), duyệt xong đợt nào thì đẩy sang Figma.
4. Sau khi sửa, cập nhật lại `docs/specs/design/screen-inventory.md`, `flows.md`, `handoff/routes.md`, `handoff/UI-KIT.md` trong repo cho khớp.

## Lời nhắc

> Bạn đang sửa design iShare trên canvas hiện có. Chỉ sửa các chỗ liệt kê trong tệp đính kèm, không thêm phần tử nào không có nguồn FR/SC. Chỉ dùng tokens và component đã chốt trong design system (UI-KIT); cần thêm component thì đề xuất trước. Nội dung hiển thị tiếng Việt, dùng dữ liệu mẫu của SC. Làm theo đợt: bắt đầu từ G1, liệt kê artboard sẽ thêm/sửa, sửa, rồi dừng cho tôi duyệt.

## Quyết định nghiệp vụ đã chốt (2026-12-05)

| # | Câu hỏi | Chốt |
|---|---|---|
| 1 | Chấp nhận đề xuất Mod/Admin nhưng hệ thống từ chối | Hiện "Đề xuất không còn hiệu lực", tắt hai nút |
| 2 | Kích hoạt lại với email không thuộc tài khoản đang vô hiệu hóa | Cùng một câu chung như khi gửi mã thành công (không lộ email) |
| 3 | Độ dài mô tả báo cáo, lời giải thích khiếu nại | Không giới hạn, bỏ bộ đếm |
| 4 | Tài khoản bị ban mở "Khiếu nại của tôi" | Không. Trạng thái khiếu nại lệnh ban hiện trên màn hình tài khoản bị khóa |
| 5 | Lật cảnh cáo/ban do khiếu nại có ghi nhật ký kiểm duyệt | Không; bỏ dòng "Khiếu nại được chấp nhận" khỏi nhật ký |
| 6 | Bảng xếp hạng tuần/tháng trước lần chốt đầu | Dùng trạng thái rỗng chung của bảng |
| 7 | Trang tìm kiếm khi chưa có từ khóa và bộ lọc | Một dòng hướng dẫn: "Nhập từ khóa hoặc chọn Chủ đề, Tag để xem bài" |

Các mục "Câu hỏi nghiệp vụ" bên trong G1–G4 bên dưới đã được trả lời bằng bảng này.

## Thay đổi do kiến trúc v0.5 (đã biết trước)


Gồm danh sách ở mục 5 của kế hoạch v0.5 và các mục mới dưới đây.

| Màn hình / tệp | Thay đổi | Nguồn |
|---|---|---|
| `routes.md` | Thêm `/p/:id/review` (`PostReviewPage`, tác giả xem chỉ đọc bài của mình khi mở từ thông báo/khiếu nại) và `/mod/users/:id` (`ModUserSanctionsPage`) | H22, H39; ARCH §10 A-12 |
| SCR-M01-01/04 | Hộp thoại đồng ý chính sách cho đăng ký Google (`GoogleSignupConsentDialog`) | F-user |
| SCR-M01-05 | Ba câu theo `outcome` của quên mật khẩu (chung, tài khoản Google, tài khoản đang vô hiệu hóa) | H12 |
| SCR-SHARED-05 | Lý do ban, thời gian còn lại, mã ban, nút khiếu nại chỉ khi `canAppeal`, nút OK đăng xuất | H3 |
| SCR-M03-01/02 | Trạng thái "Đang kiểm duyệt" sau khi gửi tới khi có kết quả | C1 |
| SCR-M03-02 | Menu Mod: chọn mức khóa (Không khóa, Khóa bình luận, Khóa toàn bộ) | H23 |
| SCR-M03-04 | Thêm lựa chọn cho poll đang mở | H24 |
| SCR-M04-01 | Dấu "[Bình luận đã bị xóa]", dòng trích dẫn "trả lời [bình luận đã bị xóa]" | H29 |
| SCR-M13-01 | Trạng thái chờ tới 25 giây; "Hệ thống đang bận" khi `AI_UNAVAILABLE` | H32 |
| SCR-M05-01/PostEditor | Tag bị vô hiệu hóa hiện như chữ thường trong ô Tag và trên bài | 3.H giả định |
| SCR-M08-03/04 | Mỗi biện pháp là một lệnh riêng trong vụ; bước ban khi `BAN_REQUIRED`; dấu "yêu cầu ban", "người khác đang giữ" ở hàng chờ | F-administration, H42, H43 |
| `/mod/users/:id` (mới) | Trạng thái ban, danh sách cảnh cáo, gỡ ban, bỏ cảnh cáo AI, tìm theo username | H39 |
| SCR-M11-03 | Nút mở khóa nhóm cho Mod/Admin khi nhóm Bị khóa; trang xem link mời nhóm Private (tên, mô tả) | H38, H39 |
| SCR-M16-04 | Link mời, chuyển quyền Admin nhóm chat, hộp chọn người nhận quyền khi Admin rời | H53 |
| SCR-M12-01 | Cuộn 20 dòng; dòng tài khoản đã xóa hiện mờ; dấu Ngôi sao tuần chỉ ở tab Tuần | H58 |
| SCR-M14-01 | "Có bài mới" tải mọi bài mới hơn bài đầu và chèn lên đầu | H62 |
| SCR-M10-06 | Bộ lọc người làm và loại thao tác | H49 |
| SCR-M07-01 | Nút chấp nhận/từ chối đề xuất vai trò ẩn khi đã chọn hoặc hết hạn | H47 |

Bổ sung từ kế hoạch ARCH v0.5 mục 5:


`screen-inventory.md` dựa trên US 2026-11-02 và SC 2026-11-11, cũ hơn SC v1.5 (2026-11-29). Các chỗ đã biết:

| Màn hình | Sửa |
|---|---|
| SCR-M01-01/04 | Thêm hộp thoại đồng ý chính sách cho đăng ký Google |
| SCR-M01-02 | Bỏ link "Đổi email" |
| SCR-M03-01 | Sửa câu "warned: … không lưu, gửi được" theo FR-M03-04.10 |
| SCR-M03-01/02 | Trạng thái "Đang kiểm duyệt" sau khi gửi (theo C1) |
| SCR-M05-04 | Hộp thoại nhập lý do (tùy chọn), trạng thái đang xử lý và lỗi; định nghĩa cột "Số bài" |
| SCR-M14-01 | Component cho dòng Trending Topic/Tag |
| SCR-M16-02 | Artboard `banned` không khóa ô soạn; "đã bị thu hồi" thay "đã được thu hồi"; `MessageBubble` hiện trạng thái Đã gửi/Đã xem và avatar người đọc; bỏ tin hệ thống không có căn cứ FR |
| UI-KIT | `CommentComposer`/`Comment`: thống nhất props với code (`blockedReason`, `onSubmit`) |


---

## Rà soát bàn giao UI — nhóm G1 (M01, M02, M07, M10)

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

### Bảng lệch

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

### Câu hỏi nghiệp vụ

| # | Câu hỏi | Vì sao hỏi |
|---|---|---|
| 1 | SC-M07-006 E6/E7: khi bấm Chấp nhận mà M10 từ chối (vai trò không còn hợp lệ hoặc tài khoản không ACTIVE), thông báo hiện câu gì và còn bấm lại được không? | SC để ở GAP-SC-M07-003; FR-M07/FR-M10 không nêu câu chữ hay trạng thái sau lần từ chối. |
| 2 | SC-M01-023 E1 / FR-M01-11.10: email nhập ở trang kích hoạt lại không thuộc tài khoản DEACTIVATED thì trang hiện gì (cùng câu "đã gửi mã" hay báo lỗi)? | FR chỉ nói không gửi mã; không nói màn hình hiện gì. Artboard `default` mặc định đã gửi mã. |

---

## Kiểm tra bàn giao UI — nhóm G2 (M03, M04, M05, M13)

Ngày: 2026-12-05. Chỉ ghi **chỗ lệch**. Không ghi lại các mục đã có ở mục 4 "Bàn giao UI" của `review-v0.5/downstream-changes.md` và mục 5 của `ARCH-001-v0.5-revision-plan.md`, gồm: trạng thái "Đang kiểm duyệt" ở SCR-M03-01/02, menu chọn mức khóa của Mod, thêm lựa chọn poll, dấu "[Bình luận đã bị xóa]", chờ 25 giây và "Hệ thống đang bận" ở SCR-M13-01, Tag bị vô hiệu hóa hiện như chữ thường, câu `warned` ở SCR-M03-01, hộp lý do ở SCR-M05-04, route `/p/:id/review`.

**Nguồn đã đối chiếu**

- FR: FR-M03 v1.10, FR-M04 v1.4, FR-M05 v1.7, FR-M13 v1.3 (đều chốt 2026-10-24). Đọc thêm FR-M07-08 và BR-M09-24 ở các chỗ có liên quan.
- SC: SC-M03, SC-M04, SC-M05, SC-M13 v1.5 (2026-11-29).
- Thiết kế: `screen-inventory.md`, `flows.md`, `handoff/routes.md`, `handoff/UI-KIT.md` (Poll, PollEditor, FileDrop, TagInput), `DESIGN.md` (DD-UI-04), artboard canvas `SCR-M03-*`, `SCR-M04-*`, `SCR-M05-*`, `SCR-M13-*`.
- Kiến trúc: ARCH-001 v0.5 §5.5 (`PostScanJob` chạy nền, SSE `post.scan-completed` gửi cho cả lần quét lại).

**Màn hình đã kiểm (13):** SCR-M03-01…05, SCR-M04-01, SCR-M04-02, SCR-M05-01…05, SCR-M13-01.

**Số chỗ lệch: 21.** Thiếu trạng thái: 15 · Thiếu: 2 · Thừa: 2 · Lệch luồng: 2 · Sai chữ: 0 dòng riêng (mục 7 vừa Thiếu vừa Sai chữ, được tính là Thiếu).

FR/SC không thiếu màn hình nào trong danh mục. Các chỗ thiếu đều là trạng thái hoặc biến thể của những màn hình đã có.

### Bảng chỗ lệch

| # | Màn hình | FR/SC | Loại | Vấn đề | Sửa design thành |
|---|---|---|---|---|---|
| 1 | SCR-M03-02 `rejected` (và SCR-M03-01 `rejected`) | FR-M03-05.12, BR-M03-46, BR-M09-24; SC-M03-004 E12 | Thiếu trạng thái | Chỉ có trường hợp Mod từ chối kèm lý do. Chưa có trường hợp AI tự từ chối, cần hiện **nhóm vi phạm AI phát hiện** (ví dụ "Quấy rối") và đường **Khiếu nại** (M09). Không artboard M03 nào có chữ "Khiếu nại" | Thêm biến thể `rejected-ai`: nhãn Bị từ chối, dòng "Nhóm vi phạm: Quấy rối", hai nút Sửa bài và Khiếu nại |
| 2 | SCR-M03-02 (tác giả) | FR-M03-05.07, BR-M03-26; SC-M03-011, SC-M03-017 E5; ARCH §5.5 (SSE sau khi quét lại) | Thiếu trạng thái | Chưa có trạng thái **Bị gắn cờ**: bài Đã đăng được sửa hoặc hiện lại, quét lại cho điểm ≥0.5, nên bài bị ẩn với người khác và chờ Mod xét. Tác giả vẫn xem được bài (FR-M03-07.03) | Thêm `flagged` (góc nhìn tác giả): nhãn trạng thái kiểm duyệt và câu cho biết bài đang chờ Mod xem lại, người khác tạm không thấy |
| 3 | SCR-M03-02 (tác giả) | FR-M03-11.07, 13.05, 16.04, BR-M03-33, BR-M03-36; SC-M03-017 E3 | Thiếu trạng thái | Chưa có trạng thái **Bị Mod ẩn** khi tác giả xem: không sửa, không tự hiện lại, không khôi phục sau khi xóa; chỉ còn đường khiếu nại | Thêm `mod-hidden`: nhãn trạng thái; ẩn Sửa, Hiện lại, Khôi phục; có nút Khiếu nại |
| 4 | SCR-M03-02 menu tác giả | FR-M03-14.07, 14.09, BR-M03-32; SC-M03-021 | Thiếu trạng thái | Menu tác giả chỉ có "Khóa bình luận". Thiếu "Mở khóa bình luận" khi chính tác giả đã khóa, và thiếu trạng thái khi Mod khóa (tác giả không mở hay đổi mức được) | Thêm hai biến thể menu: tự khóa → có "Mở khóa bình luận"; Mod khóa → mục khóa bị tắt, kèm câu "Mod đã khóa bài này" |
| 5 | SCR-M03-02 / SCR-M04-01 `locked` | FR-M03-14.06, 08.13, 14.12, BR-M03-31; FR-M04-04.09, 05.08 | Thiếu trạng thái | Chỉ có trường hợp tác giả khóa bình luận, câu viết cứng "Tác giả đã khóa bình luận của bài này." Chưa có Mod khóa bình luận và **Khóa toàn bộ**: upvote bài và bình luận bị tắt, bình chọn bị tắt, còn Lưu và Báo cáo vẫn dùng được | Thêm `locked-full`; câu chữ đổi theo người khóa (tác giả / Mod); ở bình luận của mình khi bài bị khóa thì tắt Sửa, vẫn cho Xóa |
| 6 | SCR-M03-02 khối Poll | FR-M03-08.04–08.10, BR-M03-15, BR-M03-16; SC-M03-008 | Thiếu trạng thái | Artboard chỉ vẽ poll lúc chưa bình chọn. Chưa có: đã bình chọn (kết quả %), đã đóng (% cho mọi người), bật hiện kết quả trước khi bình chọn. Trạng thái `voted` trong UI-KIT Poll không có thao tác **đổi phiếu / bỏ chọn** khi poll còn mở | Vẽ các trạng thái `voted`, `closed` và `results-visible`; ở `voted` thêm thao tác Đổi phiếu và Bỏ chọn; cập nhật UI-KIT Poll |
| 7 | SCR-M03-02 | FR-M07-08.01, FR-M03 §5.21 | Thiếu + Sai chữ | Công tắc chỉ nằm trong menu của tác giả và có tên "Tắt thông báo bài". FR yêu cầu công tắc có trên **mỗi bài, cho mọi người đã đăng nhập**, tên "Tắt thông báo cho bài này" | Đưa công tắc vào menu "Thao tác với bài viết" của mọi người đã đăng nhập (`default`, `mod`, `owner`); đổi chữ cho đúng FR |
| 8 | SCR-M03-02 xem lại | FR-M03-07.08–07.10, BR-M03-37; SC-M03-018 | Thiếu trạng thái | Route `/p/:id/review` đã có trong danh sách đã biết, nhưng chưa có artboard hay trạng thái: bài chỉ đọc, mở từ thông báo xử lý hoặc từ khiếu nại, kể cả khi bài **Đã xóa hẳn**, không lộ người báo cáo | Thêm trạng thái `review`: không có thanh thao tác, có nhãn trạng thái xử lý, không có thông tin người báo cáo |
| 9 | SCR-M03-02, SCR-M04-01 | FR-M11-14; SC-M11-022 (inventory có ghi) | Thiếu | Danh mục màn hình ghi Group Mod/Owner gỡ bài hoặc bình luận khỏi nhóm, nhưng chưa artboard nào có thao tác này | Thêm biến thể menu `group-mod` có mục "Gỡ khỏi nhóm" (không khiếu nại được) |
| 10 | SCR-M03-01 Chủ đề (UI-KIT TagInput) | FR-M05-02.03, BR-M05-13; SC-M13-005 E3.4 | Lệch luồng | Theo UI-KIT, Chủ đề gợi ý là "chip nét đứt bấm để thêm", tức tác giả phải bấm từng chip mới chọn được. FR quy định tối đa 3 Chủ đề gợi ý **được chọn sẵn**; tác giả bỏ chọn nếu không muốn | Gợi ý đổ thẳng vào ô thành chip đã chọn (có nút bỏ) và có dấu "gợi ý"; sửa mô tả TagInput |
| 11 | SCR-M03-01 Chủ đề | FR-M05-02.05, 02.09–02.11, 02.15; SC-M13-005 E11, E13, E14 | Thiếu trạng thái | Chỉ có trường hợp gợi ý lỗi. Chưa có: tiêu đề cộng nội dung <20 từ → báo nội dung quá ngắn; gợi ý **lỗi thời** sau khi sửa chữ → cảnh báo nhẹ kèm nút gợi ý lại, vẫn gửi được; yêu cầu lần thứ 11 trong 60 giây bị từ chối | Thêm 3 trạng thái trong TagInput: `too-short`, `stale` (có nút "Gợi ý lại"), `rate-limited` |
| 12 | SCR-M03-01 Tệp đính kèm, Tag | FR-M03-02.04–02.09; FR-M05-03.04–03.07 | Thiếu trạng thái | `validation` chỉ vẽ tiêu đề quá dài và thiếu Chủ đề. Chưa vẽ lỗi tệp (sai định dạng, quá 5 MB / 20 MB, quá 10 ảnh / 3 tài liệu) và lỗi Tag (dài hơn 30 ký tự, có ký tự ngoài chữ/số/gạch dưới, không có chữ cái, Tag thứ 6). UI-KIT có trạng thái lỗi nhưng không màn hình nào dùng | Thêm artboard `validation-attach-tag` dùng FileDrop ở trạng thái lỗi (câu nói rõ tệp nào, vì sao) và TagInput ở trạng thái lỗi |
| 13 | SCR-M03-01 | FR-M03-01.13, BR-M03-41; SC-M03-001 E2 | Thiếu trạng thái | flows 3.2 bước 3 ghi "Thiếu mọi nội dung → `validation`", nhưng artboard `validation` vẽ trường hợp **gửi** bài. Chưa có câu báo khi **lưu nháp** mà không có tiêu đề, nội dung, poll và tệp | Thêm câu lỗi cho trường hợp lưu nháp rỗng (ví dụ "Nháp cần ít nhất tiêu đề, nội dung, bình chọn hoặc tệp") |
| 14 | SCR-M03-04 (routes.md) | FR-M03-09.04; SC-M03-009 E | Lệch luồng | routes.md ghi quyền "Người dùng, Mod/Admin". FR chỉ cho **tác giả** đổi hạn, kết thúc và thêm lựa chọn (inventory cũng ghi "chỉ tác giả") | Sửa cột quyền trong routes.md thành "Tác giả bài" |
| 15 | SCR-M03-05 | FR-M03-06 (không quy định) | Thừa | Dòng "bài gửi trước đứng trước" là thứ tự xếp không có nguồn trong FR/SC | Bỏ câu này; nếu muốn giữ thì ghi làm giả định trong DESIGN.md |
| 16 | SCR-M04-01 menu bình luận | FR-M04-04, FR-M04-05, BR-M04-12, BR-M04-20, BR-M04-23; SC-M04-004, SC-M04-005 | Thiếu trạng thái | Nút "Thêm thao tác với bình luận" chưa có artboard ở trạng thái mở. Chưa vẽ: Sửa/Xóa trên bình luận của mình, Báo cáo trên bình luận người khác (bình luận của Admin thì không có), Ẩn cho Mod. Cũng chưa có **chế độ sửa** (trình soạn, đếm từ, Lưu/Hủy, bình luận gốc vẫn có "(đã chỉnh sửa)") | Thêm `menu-own`, `menu-other`, `menu-mod` và `editing` |
| 17 | SCR-M04-01 trả lời | FR-M04-03.01, 03.10, 03.11, 01.16; SC-M04-003 | Thiếu trạng thái | Chưa có trạng thái đang trả lời: trình soạn mở dưới bình luận, có dòng trích, có Hủy. Chưa thể hiện quy tắc dấu "[Bình luận đã bị xóa]" không có nút Trả lời, còn các trả lời trong luồng vẫn trả lời được | Thêm `replying`; trên dấu đã xóa thì bỏ nút Trả lời |
| 18 | SCR-M04-02 | FR-M04-06.02 | Thiếu trạng thái | Chỉ có bình luận bị ẩn (do Mod / AI). Chưa có bình luận **đã bị tác giả xóa** mở từ thông báo kết quả xử lý báo cáo | Thêm `deleted` (chỉ đọc, nhãn Đã xóa) |
| 19 | SCR-M05-02 | FR-M05-08.02, BR-M05-08; SC-M05-006 E | Thiếu trạng thái | Nút "Xóa" giống nhau trên mọi dòng, kể cả Toán học có 128 bài. Chưa có trạng thái từ chối xóa khi Chủ đề còn bài ngoài nháp (kể cả bài đã xóa còn trong 7 ngày) | Tắt "Xóa" kèm gợi ý "Còn bài — dùng Gộp vào…", hoặc thêm câu lỗi vào `validation` |
| 20 | SCR-M05-02 | FR-M05-06…08 | Thừa | Cột "Người theo dõi" không có nguồn ở chức năng quản lý Chủ đề. Số người theo dõi chỉ cần trong câu xem trước khi gộp (FR-M05-07.06) | Bỏ cột này; giữ con số trong hộp thoại Gộp (SCR-M05-03) |
| 21 | SCR-M13-01 / SCR-M03-02 `guest` | FR-M13-07.03; SC-M13-006 E14 | Thiếu trạng thái | Guest vẫn thấy nút "Tóm tắt", nhưng chưa có trạng thái khi Guest bấm: không tạo tóm tắt, báo cần đăng nhập để dùng tính năng | Thêm `guest` cho SCR-M13-01, theo mẫu "Đăng nhập để bình chọn" (Đăng nhập / Đăng ký) |

### Câu hỏi nghiệp vụ

Không có. Mọi chỗ lệch trên đều có câu trả lời trong FR/SC. Chỉ mục 15 (thứ tự hàng chờ duyệt) là FR không nói; cách xử lý là bỏ câu đó, không cần hỏi.

---

## Kiểm tra bàn giao UI — nhóm G3 (M08, M09, M11, M16)

[Vietnamese Doc] — Chỉ ghi chỗ lệch. Không lặp các mục đã có ở `review-v0.5/downstream-changes.md` mục 4 và
`ARCH-001-v0.5-revision-plan.md` mục 5 (ví dụ: biện pháp là lệnh riêng và bước ban khi `BAN_REQUIRED` ở SCR-M08-03/04,
dấu "yêu cầu ban"/"người khác đang giữ" ở hàng chờ, `/mod/users/:id`, nút mở khóa nhóm và trang link mời nhóm Private
ở SCR-M11-03, chuyển quyền Admin nhóm chat ở SCR-M16-04, các sửa SCR-M16-02 đã liệt kê).

### Nguồn và phạm vi

| Nguồn | Phiên bản |
|---|---|
| FR-M08 / FR-M09 / FR-M11 / FR-M16 | 1.7 / 1.2 / 1.3 / 1.0 (2026-10-24, đã chốt) |
| SC-M08, SC-M09, SC-M11, SC-M16 | scenarios v1.5 (tái phân tích 29/11/2026) |
| screen-inventory.md, flows.md, handoff/routes.md, UI-KIT.md, DESIGN.md | 1.0 (2026-11-28) |
| Artboard canvas `docs/resources/design/canvas/giao-dien/project/SCR-M{08,09,11,16}-*` | bản sáng, desktop |
| ARCH-001 §5.15 (administration) | v0.5 |

- Màn hình đã xét: 27 (M08: 6, M09: 4, M11: 11, M16: 6), đọc chữ của mọi artboard sáng.
- Số chỗ lệch: **40** — Thiếu 8 · Thừa 4 · Sai chữ 6 · Thiếu trạng thái 16 · Lệch luồng 6. Câu hỏi nghiệp vụ: 3.

### Chỗ lệch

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

### Câu hỏi nghiệp vụ

| # | Câu hỏi | Vì sao FR/SC chưa trả lời |
|---|---|---|
| Q1 | Có giới hạn độ dài cho mô tả báo cáo và lời giải thích khiếu nại không? Design đang đặt 500 và 1.000 ký tự. | BR-M08-04 và BR-M09-03 chỉ nói tùy chọn hay bắt buộc, không nói độ dài |
| Q2 | Tài khoản BANNED có mở được "Khiếu nại của tôi" (`/appeals`) để theo dõi khiếu nại lệnh ban không? | BR-M09-07 nói tài khoản BANNED "chỉ thấy màn hình tài khoản bị khóa"; FR-M09-02 không loại trừ |
| Q3 | Việc lật cảnh cáo hoặc ban khi chấp nhận khiếu nại có ghi vào nhật ký kiểm duyệt không? | BR-M08-39 không liệt kê; FR-M09 không nói |

---

## Kiểm tra bàn giao UI — nhóm G4 (M06, M12, M14, M15)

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

### Bảng lệch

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

### Câu hỏi nghiệp vụ

- **Q1 (SCR-M12-01):** Trước lần chốt tuần (hoặc tháng) đầu tiên của hệ thống, tab Tuần (hoặc Tháng) hiện gì? FR-M12-06.04
  chỉ nói tab hiện "bảng đã chốt của chu kỳ vừa kết thúc"; SC-M12-002 chỉ ghi "không bịa bảng trước lần chốt đầu". Có hai
  cách: (a) dùng chung trạng thái rỗng của bảng; (b) có câu riêng, ví dụ "Bảng tuần đầu tiên sẽ có sau 00:00 thứ Hai".
- **Q2 (SCR-M06-02, mục 3):** Khi truy vấn rỗng và không có bộ lọc, FR-M06-02.31 chỉ nói "không tìm", không quy định
  màn hình hiện câu gì. Có hai cách: (a) để trống, chỉ có ô tìm và bộ lọc; (b) có một dòng hướng dẫn trung tính, ví dụ
  "Nhập từ khóa hoặc chọn Chủ đề, Tag để xem bài".
