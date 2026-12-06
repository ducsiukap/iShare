<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh cho M04 — Bình luận và trả lời bình luận. -->

# M04 — Bình luận và trả lời bình luận — Kết quả phân tích và thiết kế tĩnh

Tài liệu này thực hiện pha phân tích và pha thiết kế tĩnh cho tính năng **M04 — Bình luận và trả lời bình luận** theo phương pháp `/designing-class-diagrams`, thống nhất một hành trình đơn (single-flow) bao phủ đầy đủ 6 kịch bản nghiệp vụ của `SC-M04.md` (`SC-M04-001` đến `SC-M04-006`) cùng cơ chế quét AI bất đồng bộ theo tốc độ luồng (`CommentScanJob`, `ARCH-001` v0.5 §5.5, §5.11, §5.20).

- **Cấu trúc tính năng đã chốt:** Hành trình đơn đặt tại thư mục gốc `M04-comment-and-reply/`. Bình luận gốc (`SC-M04-002`) và trả lời hai cấp (`SC-M04-003`) là hai nhánh cùng chia sẻ trình soạn tối giản `UC-M04-007` và cùng nằm trong không gian tương tác `SCR-M04-01` (nhúng trong `SCR-M03-02`), đi liền với đọc/sắp xếp (`SC-M04-001`), sửa (`SC-M04-004`), xóa mềm (`SC-M04-005`) và xem lại chỉ đọc của tác giả (`SC-M04-006`, `SCR-M04-02`).
- **Tài liệu cùng bộ:**
  - Chi tiết triển khai, hợp đồng API và sơ đồ tuần tự đầy đủ: [detail.md](detail.md)
  - Báo cáo thiết kế (Mục 5.4): [report.md](report.md)

### Nguồn đầu vào và trạng thái phê duyệt

| Tài liệu | Phiên bản / Mốc | Ngày | Trạng thái phê duyệt (giữ nguyên theo nguồn) |
|---|---|---|---|
| `docs/specs/fr/FR-M04.md` | 1.4 (`DEC-271`, `QA-477`, `ISS-415`, `OPEN-012`) | 2026-10-24 | **Đã chốt** |
| `docs/specs/fr/FR-M08.md` (mục `FR-M08-08`, `BR-M08-20..22`) | 1.7 | 2026-10-24 | **Đã chốt** |
| `docs/specs/us/US-M04.md` | skill 2.3 | 2026-11-24 | **Chờ duyệt** |
| `docs/specs/scenarios/M04/SC-M04.md` | skill 1.5 | 2026-11-29 | **Đang soạn** (chưa duyệt nội dung cuối) |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | 0.5 | 2026-12-05 | **Bản thiết kế v0.5 — chờ duyệt triển khai** |
| `.agents/.claude/system_analysis/output/architecture/review-v0.5/downstream-changes.md` | v0.5 | 2026-12-05 | **Danh mục thay đổi chờ áp dụng** |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-M04.md` | 1.0 (front matter; bảng đầu ghi nhầm `Bản nháp 0.1` — `downstream-changes.md` §2) | 2026-11-20 | **Đã chốt** (front matter v1.0) |
| `.agents/.claude/system_analysis/output/data-model/db/DB-M04.md` | 1.0 | 2026-11-22 | **Đã chốt** |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-M03.md` & `db/DB-M03.md` | 1.0 | 2026-11-20 / 22 | **Đã chốt** (còn phụ thuộc delta v0.5 ở `downstream-changes.md`) |
| `docs/specs/design/screen-inventory.md` & `handoff/routes.md` | 1.1 | 2026-12-05 | **Đã chốt** |
| `docs/specs/design/handoff/UI-KIT.md` & `DESIGN.md` | 1.2 / 1.3 | 2026-12-05 | **Đã chốt** |
| Local artboards `docs/resources/design/canvas/giao-dien/project/SCR-M04-01--*.dc.html` (17 sáng + 1 tối) & `SCR-M04-02--*.dc.html` (4 sáng + 1 tối) | Audit 2026-12-05 | 2026-12-05 | **Đã chốt** (bản sao canvas nguồn sự thật) |
| `source/frontend/src/shared/api.ts`, `auth.ts`, `sse.ts`, `features/post/routes.tsx` | Hiện hành | — | **Mã nguồn skeleton hiện hành** |

### Phạm vi UC / SC bao phủ

| UC | Kịch bản (`SC`) | Vai trò tác nhân | Điểm kích hoạt và kết quả nghiệp vụ |
|---|---|---|---|
| `UC-M04-001` | `SC-M04-001` (M1–M2, E1–E18) | Guest (`ACT-001`), User (`ACT-002`), Mod/Admin (`ACT-003`) | Mở khu bình luận dưới bài viết `/p/:id` hoặc đổi tiêu chí sắp xếp (`Top` mặc định / `Mới nhất` / `Cũ nhất`); nhận luồng 2 cấp, trả lời cũ→mới, dòng trích dẫn hiện tại 1 dòng, dấu `[Bình luận đã bị xóa]`, dòng `"trả lời [bình luận đã bị xóa]"`, nhãn `(đã chỉnh sửa)` và số bình luận bình thường. |
| `UC-M04-002` + `UC-M04-007` | `SC-M04-002` (M1–M4, E1–E12) | User (`ACT-002`), Mod/Admin (`ACT-003`) | Nhập nội dung ≤ 1.000 từ trên trình soạn tối giản (7 định dạng `BR-M04-01`, không tệp đính kèm) và gửi bình luận gốc; lưu `modState = NORMAL`, hiển thị ngay không quét AI trước, đồng bộ `@mention` và gửi thông báo. |
| `UC-M04-003` + `UC-M04-007` | `SC-M04-003` (M1–M4, E1–E18) | User (`ACT-002`), Mod/Admin (`ACT-003`) | Bấm `Trả lời` trên bình luận gốc hoặc trả lời đang hiển thị bình thường; giữ luồng 2 cấp (`parentComment` = gốc, `repliedTo` = đích cụ thể); dòng trích tự động không tính vào độ dài 1.000 từ; lưu và hiển thị ngay không quét trước. |
| `UC-M04-004` + `UC-M04-007` | `SC-M04-004` (M1–M4, E1–E16) | Tác giả bình luận (`ACT-002` / `ACT-003`) | Sửa nội dung bình luận của chính mình không giới hạn thời gian/số lần (kể cả khi `HEAVY`, từ chối khi bài khóa, bình luận đã xóa/bị ẩn hoặc rời nhóm Private); ghi `editedAt`, hiện `(đã chỉnh sửa)`, không lưu lịch sử sửa, không quét AI ngay khi sửa. |
| `UC-M04-005` | `SC-M04-005` (M1–M2, E1–E11) | Tác giả bình luận (`ACT-002` / `ACT-003`) | Xóa bình luận của chính mình (trực tiếp không qua hộp thoại xác nhận; cho phép cả khi bài khóa và/hoặc `HEAVY`, từ chối khi đã xóa/bị ẩn hoặc rời nhóm Private); gắn `deletedAt`, giữ nguyên `content`, để lại dấu `[Bình luận đã bị xóa]` nếu gốc còn trả lời bình thường hoặc bỏ dấu khi không còn trả lời bình thường, trừ điểm upvote của bình luận. |
| `UC-M04-006` | `SC-M04-006` (M1–M2, E1–E6) | Tác giả bình luận (`ACT-002` / `ACT-003`) | Mở đường xem lại chỉ đọc `/c/:id` từ thông báo `"Bình luận của bạn đã bị ẩn"`, thông báo kết quả xử lý báo cáo hoặc khiếu nại cảnh cáo/ban của mình; hiển thị nội dung chỉ đọc kèm trạng thái/lý do xử lý được phép, ẩn tuyệt đối thông tin người báo cáo. |
| Hệ thống nền (`FR-M08-08`) | `CommentScanJob` (`ARCH-001` §5.20) | Hệ thống (`@Scheduled` 30s `fixedDelay`) | Quét AI bất đồng bộ các bình luận chưa quét với nội dung hiện tại trong luồng có tốc độ trả lời đạt ngưỡng trượt (`BR-M08-20`, ngưỡng tạm `TBD-M08-04`: 10 trả lời / 5 phút); ẩn nội dung ≥ 0,5, tự cảnh cáo + trừ điểm ở ≥ 0,9, mở/gộp vụ AI ở 0,5–< 0,9, gửi `COMMENT_HIDDEN`. |

---

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

Đi dọc từng kịch bản trong `SC-M04.md`, toàn bộ tương tác của người dùng xoay quanh **hai lớp biên logic chính** (tương ứng hai màn hình bàn giao `SCR-M04-01` nhúng trong `SCR-M03-02` và `SCR-M04-02` độc lập), cùng hai lối chuyển hướng hệ thống dùng chung (`SCR-SHARED-04` khi lỗi quyền/không tìm thấy, lời mời đăng nhập khi Guest tương tác):

1. **Đọc và sắp xếp luồng bình luận (`SC-M04-001` M1–M2, E1–E18):**
   - Người xem (User, Guest hoặc Mod/Admin) mở trang chi tiết bài viết `/p/:id` (`SCR-M03-02`), cuộn tới hoặc mở khu bình luận → chạm lớp biên logic **`PostDetailCommentBoundary`** (`SCR-M04-01`).
   - Nếu không có quyền xem bài (`E1`, `E17`), toàn bộ trang bài viết chuyển sang lớp biên lỗi chung (`SCR-SHARED-04`), không lộ luồng hay nội dung bình luận.
   - Khi được xem bài (`M2`, `E2`–`E16`, `E18`), `PostDetailCommentBoundary` hiển thị tổng số bình luận bình thường, bộ chọn sắp xếp (`Top` mặc định / `Mới nhất` / `Cũ nhất`), danh sách bình luận gốc kèm các trả lời cấp hai, dấu thay thế `[Bình luận đã bị xóa]`, dòng trích dẫn và nhãn `(đã chỉnh sửa)`. Chọn đổi tiêu chí sắp xếp (`E2`–`E4`, `E14`–`E16`) tái sử dụng chính `PostDetailCommentBoundary`.
2. **Viết bình luận gốc (`SC-M04-002` M1–M4, E1–E12):**
   - Tái sử dụng **`PostDetailCommentBoundary`**: vùng trình soạn gốc nằm ngay đầu khu bình luận (dưới thanh tiêu đề và bộ chọn sắp xếp).
   - Nếu là Guest (`E12`), vùng trình soạn đổi sang khối lời mời đăng nhập; nếu bài khóa (`E1`, `E5`), đổi sang thông báo khóa; nếu `HEAVY` (`E2`, `E6`), đổi sang cảnh báo kèm nút `"Khiếu nại cảnh cáo này"`.
   - Khi đủ điều kiện (`M2`–`M4`), tác giả soạn bằng trình soạn tối giản (`UC-M04-007`), nhận cảnh báo đếm từ tức thì khi vượt 1.000 từ (`E10`), bấm `Gửi` và thấy bình luận gốc mới xuất hiện ngay ở trạng thái bình thường, không đợi quét AI.
3. **Trả lời bình luận trong luồng hai cấp (`SC-M04-003` M1–M4, E1–E18):**
   - Tái sử dụng **`PostDetailCommentBoundary`**: người dùng bấm `Trả lời` trên một bình luận gốc (`M1`) hoặc một trả lời đang hiển thị bình thường (`E1`, `E2`, kể cả khi gốc đang là dấu `[Bình luận đã bị xóa]`).
   - Lớp biên mở khung soạn trả lời inline ngay dưới bình luận đích kèm dòng trích dẫn đích và nút `Hủy`, không chuyển trang hay mở hộp thoại mới. Dấu `[Bình luận đã bị xóa]` không có nút `Trả lời` (`E3`). Khi bấm `Gửi` (`M3`–`M4`), trả lời mới được chèn vào cuối danh sách trả lời cấp hai của cùng bình luận gốc.
4. **Sửa nội dung bình luận của mình (`SC-M04-004` M1–M4, E1–E16):**
   - Tái sử dụng **`PostDetailCommentBoundary`**: tác giả mở menu `…` trên chính bình luận của mình (`M1`), chọn `Sửa bình luận` → nội dung của mục bình luận đó chuyển sang chế độ soạn inline với cùng trình soạn tối giản (`UC-M04-007`), nạp sẵn nội dung hiện tại, hiển thị bộ đếm từ, nút `Hủy` và `Lưu`.
   - Khi lưu thành công (`M4`), mục bình luận quay lại chế độ đọc với nội dung mới và nhãn `(đã chỉnh sửa)`; mọi trả lời khác đang trích dẫn nó dùng nội dung mới ngay ở lần dựng lại (`SC-M04-001/E8`).
5. **Xóa bình luận của mình (`SC-M04-005` M1–M2, E1–E11):**
   - Tái sử dụng **`PostDetailCommentBoundary`**: tác giả mở menu `…` trên bình luận của mình và chọn `Xóa bình luận` (`M1`). Theo `SC-M04`, `screen-inventory.md` và `UI-KIT.md`, thao tác này **không mở hộp thoại xác nhận** mà gửi lệnh xóa ngay.
   - Sau khi hệ thống gắn cờ xóa (`M2`, `E5`–`E9`), `PostDetailCommentBoundary` cập nhật ngay tại chỗ: gốc còn trả lời → hiện `[Bình luận đã bị xóa]` và cập nhật dòng trích của trả lời trỏ nó thành `"trả lời [bình luận đã bị xóa]"`; gốc không còn trả lời hoặc xóa trả lời cuối cùng → gỡ hẳn khỏi luồng hiển thị; giảm số đếm bình luận.
6. **Xem lại bình luận đã bị xử lý của mình (`SC-M04-006` M1–M2, E1–E6):**
   - Tác giả mở liên kết từ thông báo `"Bình luận của bạn đã bị ẩn"` (`M1`), thông báo kết quả xử lý báo cáo (`E1`) hoặc trang chi tiết khiếu nại cảnh cáo/ban của mình (`E2`) → đi tới trang độc lập `/c/:id`, tương ứng lớp biên logic **`CommentReviewBoundary`** (`SCR-M04-02`).
   - Nếu không phải tác giả (`E3`, `E6`), Guest (`E5`) hoặc không có ngữ cảnh thông báo/khiếu nại hợp lệ về đúng bình luận đó (`E4`), hệ thống từ chối truy cập và hiển thị trạng thái lỗi không có quyền/không tìm thấy.

### 1.2 Danh sách đầu vào, đầu ra và nút gửi trên lớp biên

| Mã SC và bước/nhánh, nguồn US/FR | Lớp biên logic | Thành phần / thuộc tính biên | Vai trò (`in`, `out`, `sub`) | Dữ liệu hiển thị hoặc thao tác kích hoạt |
|---|---|---|---|---|
| `SC-M04-001/M1–M2, E10, E12`; `FR-M04-01.10`, `BR-M04-18` | `PostDetailCommentBoundary` | Tiêu đề số lượng bình luận (`N bình luận` / `Bình luận` khi rỗng) | `out` | Hiển thị tổng số bình luận gốc + trả lời đang hiển thị bình thường (không tính dấu thay thế và bình luận bị ẩn); đồng bộ với thanh thao tác bài viết. |
| `SC-M04-001/E2–E4, E14–E16`; `FR-M04-01.03–04`, `BR-M04-05` | `PostDetailCommentBoundary` | Bộ chọn sắp xếp (`Top` / `Mới nhất` / `Cũ nhất`) | `in`, `sub` | Ghi nhận tiêu chí sắp xếp bình luận gốc (mặc định `Top`), kích hoạt `A01` đọc lại danh sách luồng; trả lời trong từng luồng giữ nguyên thứ tự cũ→mới. |
| `SC-M04-001/M2, E5–E12, E18`; `FR-M04-01.01, .06–.09, .15–.17` | `PostDetailCommentBoundary` | Danh sách luồng bình luận hai cấp (gốc + danh sách trả lời) | `out` | Hiển thị avatar, tên tác giả (hoặc tên thay thế `DEACTIVATED`/`DELETED` theo M01), nhãn `Tác giả` nếu trùng tác giả bài, thời điểm đăng, nhãn `(đã chỉnh sửa)`, nội dung định dạng + KaTeX, hoặc dấu `[Bình luận đã bị xóa]` (không thao tác); trên mỗi trả lời hiển thị dòng trích dẫn 1 dòng `Tên: phần đầu…` hoặc `trả lời [bình luận đã bị xóa]`. |
| `SC-M04-001/E12`; `FR-M04-01.01, .15` | `PostDetailCommentBoundary` | Trạng thái trống (`Chưa có bình luận`) | `out` | Hiển thị khi bài không có bình luận bình thường và không có dấu thay thế hợp lệ nào. |
| `SC-M04-001/M2`; `ARCH-001` §6.4 | `PostDetailCommentBoundary` | Nút / vùng tải thêm bình luận gốc theo con trỏ | `sub` | Kích hoạt `A01` với `cursor = nextCursor` để nối tiếp các luồng bình luận gốc tiếp theo. |
| `SC-M04-002/M1–M2, E1–E4, E12`; `FR-M04-02.05–.08` | `PostDetailCommentBoundary` | Khối trạng thái chặn tạo bình luận (Guest / Khóa bình luận / Khóa toàn bộ / Cảnh cáo `HEAVY` / Nhóm chặn) | `out`, `sub` | Thay thế ô soạn gốc bằng câu giải thích theo `PostDetail.commentPermission`; Guest có nút `Đăng nhập`, `Đăng ký`; `HEAVY` có nút `Khiếu nại cảnh cáo này` (`DD-UI-44`). |
| `SC-M04-002/M2–M3, E9–E10`; `FR-M04-02.03–.04, .09–.11`, `BR-M04-01`, `BR-M04-19` | `PostDetailCommentBoundary` | Ô soạn bình luận gốc + thanh công cụ 7 định dạng tối giản (in đậm, in nghiêng, code trong dòng, LaTeX, liên kết, nhắc tên, trích dẫn; không tệp đính kèm) | `in` | Nhận nội dung định dạng (JSON Tiptap) cho bình luận gốc; hỗ trợ gõ `@` kích hoạt gợi ý nhắc tên (`M01`/`discovery`, ngoài sở hữu M04). |
| `SC-M04-002/E10`, `SC-M04-003/E14, E17`, `SC-M04-004/E13`; `BR-M04-19` | `PostDetailCommentBoundary` | Bộ đếm từ (`N/1.000 từ`) và dòng lỗi validation tại chỗ | `out` | Đếm số từ trên phần chữ người đọc thấy (gồm khối trích dẫn tự gõ, không tính dòng trích tự động khi trả lời); cảnh báo ngay khi `> 1.000` từ và khi gửi nội dung trống/vượt ngưỡng, giữ nguyên văn bản đã nhập. |
| `SC-M04-002/M3–M4`; `FR-M04-02.01–.02` | `PostDetailCommentBoundary` | Nút `Gửi` (trình soạn gốc) | `sub` | Kích hoạt `A02` tạo bình luận gốc mới (`replyToCommentId = null`). |
| `SC-M04-003/M1–M2, E1–E3`; `FR-M04-03.01, .10–.11` | `PostDetailCommentBoundary` | Nút `Trả lời` trên từng bình luận bình thường | `sub` | Mở trình soạn trả lời inline cho bình luận đích đã chọn (ẩn trên dấu `[Bình luận đã bị xóa]`, khi bài khóa, hoặc khi `HEAVY`; Guest bấm nhận từ chối/mời đăng nhập). |
| `SC-M04-003/M2–M3, E1–E2, E13–E17`; `FR-M04-03.05, .12–.13`, `BR-M04-04` | `PostDetailCommentBoundary` | Thanh trích dẫn đang trả lời (`Trả lời <tên đích>` + nút `Hủy`), ô soạn trả lời tối giản, bộ đếm từ và nút `Gửi` | `in`, `out`, `sub` | Hiển thị ngữ cảnh đích đang trả lời (không tính vào thân/độ dài), cho phép hủy soạn trả lời hoặc kích hoạt `A03` tạo trả lời cấp hai (`replyToCommentId = targetId`). |
| `SC-M04-004/M1, E1–E5`, `SC-M04-005/M1, E1–E4, E8`; `FR-M04-04.07–.10`, `FR-M04-05.05–.10` | `PostDetailCommentBoundary` | Menu `…` trên từng bình luận bình thường (`Sửa bình luận`, `Xóa bình luận` cho chính tác giả; các mục báo cáo/ẩn/gỡ thuộc M08/M11) | `sub` | `Sửa bình luận` (tắt khi bài khóa) chuyển mục sang chế độ sửa inline; `Xóa bình luận` (vẫn bật khi bài khóa hoặc `HEAVY`) kích hoạt ngay `A05` xóa mềm không hộp thoại xác nhận. |
| `SC-M04-004/M2–M4, E12–E13`; `FR-M04-04.01–.06, .12–.13` | `PostDetailCommentBoundary` | Ô soạn sửa inline nạp sẵn nội dung hiện tại, bộ đếm từ, dòng ghi chú `(đã chỉnh sửa)`, nút `Hủy` và `Lưu` | `in`, `out`, `sub` | Cho phép tác giả sửa nội dung không giới hạn thời gian/số lần; `Hủy` đóng sửa không ghi; `Lưu` kích hoạt `A04` cập nhật nội dung và `editedAt`. |
| `SC-M04-006/M1–M2, E1–E2`; `FR-M04-06.01–.04`, `BR-M04-22` | `CommentReviewBoundary` | Tiêu đề trang chỉ đọc, tên bài viết chứa bình luận, nhãn trạng thái (`Bị ẩn` / `Đã xóa`), mô tả xử lý/kết quả, lý do xử lý được phép (không có dữ liệu người báo cáo), thời điểm xử lý/xóa, và khối nội dung bình luận chỉ đọc | `out` | Kết quả từ `A06` đọc chi tiết bình luận đã bị xử lý cho đúng tác giả trong ngữ cảnh thông báo/khiếu nại hợp lệ; không hiển thị bất kỳ thao tác sửa, xóa, khôi phục hay khiếu nại bình luận. |
| `SC-M04-006/E3–E6`; `FR-M04-06.05` | `CommentReviewBoundary` | Trạng thái lỗi không có quyền / không tìm thấy và nút `Về trang chủ` | `out`, `sub` | Hiển thị khi người mở không phải tác giả, chưa đăng nhập, hoặc không có ngữ cảnh thông báo/khiếu nại hợp lệ. |

### 1.3 Các thao tác suy ra và chủ sở hữu logic

Theo phương pháp `analysis.md`, mỗi thao tác đọc/ghi được gán chủ sở hữu logic theo thứ tự ưu tiên: thực thể được trả về / bị biến đổi trạng thái, thực thể đầu vào nhỏ nhất bao phủ toàn bộ dữ liệu, và giao phối hợp xuyên thực thể/ngữ cảnh cho lớp điều phối use case.

| Mã và tên thao tác logic | Tác nhân / Kích hoạt | Đầu vào và nguồn | Đầu ra hoặc thay đổi trạng thái nghiệp vụ | Chủ sở hữu logic và lý do |
|---|---|---|---|---|
| `A01` `listComments` | Mở `SCR-M04-01`, đổi sắp xếp (`Top`/`Mới nhất`/`Cũ nhất`), hoặc tải thêm | `postId` (route `/p/:id`), `sort` (`SegmentedControl`, mặc định `TOP`), `cursor?` (tải thêm), `viewerId?` (phiên, null nếu Guest) | Kiểm tra quyền xem bài `Post`; trả trang luồng bình luận gốc kèm danh sách trả lời cũ→mới, dấu `[Bình luận đã bị xóa]`, dòng trích dẫn 1 dòng (hoặc `trả lời [bình luận đã bị xóa]`), nhãn `(đã chỉnh sửa)`, tên/avatar đã ẩn danh hóa theo trạng thái `User`, cờ quyền thao tác theo người xem và `nextCursor`. Không sửa dữ liệu. | `Comment` (tập hợp theo `Post`) — thực thể được trả về; cần phối hợp kiểm quyền xem với `Post` và `Group`, cùng tra cứu tên/trạng thái tác giả `User` và đếm `Upvote`. |
| `A02` `createRootComment` | Bấm `Gửi` trên trình soạn gốc (`SC-M04-002`) | `postId` (route), `authorId` (phiên), `content` (JSON Tiptap từ trình soạn gốc) | Kiểm tra phiên, bài tồn tại/hiển thị, quyền nhóm, bài không khóa, tác giả không `HEAVY`, nội dung không rỗng và ≤ 1.000 từ; tạo mới 1 `Comment` (`parentComment = null`, `repliedTo = null`, `modState = NORMAL`, `publishedAt = now`, không quét AI trước); đồng bộ `Mention`; tạo thông báo `NEW_COMMENT`/`MENTION`; tăng số bình luận bài lên 1. | `Comment` sở hữu bất biến tạo và nội dung bình luận; use case điều phối xuyên thực thể (`Post`, `User`, `Group`, `Mention`, `Notification`). |
| `A03` `createReply` | Bấm `Gửi` trên trình soạn trả lời inline (`SC-M04-003`) | `postId` (route), `authorId` (phiên), `replyToCommentId` (ID bình luận đích người dùng bấm `Trả lời`), `content` (JSON Tiptap từ trình soạn trả lời) | Kiểm tra toàn bộ điều kiện của `A02` cộng thêm: bình luận đích thuộc cùng `postId`, chưa xóa và `modState = NORMAL` (`FR-M04-03.10`); chuẩn hóa luồng 2 cấp: nếu đích là gốc thì `parentComment = target`, nếu đích là trả lời thì `parentComment = target.parentComment`, luôn giữ `repliedTo = target` (`BR-M04-03`); lưu `Comment` (`modState = NORMAL`), đồng bộ `Mention`, tạo thông báo `REPLY`/`NEW_COMMENT`/`MENTION`; tăng số bình luận bài lên 1. | `Comment` sở hữu bất biến luồng 2 cấp (`parentComment`, `repliedTo`) và nội dung; use case điều phối quyền bài/nhóm/cảnh cáo và thông báo. |
| `A04` `editComment` | Bấm `Lưu` trong chế độ sửa inline (`SC-M04-004`) | `commentId` (ID mục đang sửa), `authorId` (phiên), `content` (JSON Tiptap mới) | Kiểm tra đúng tác giả, chưa xóa, `modState = NORMAL`, bài không khóa (`NONE`), quyền nhóm (`canEditOwnContent` — chặn nếu rời nhóm Private, cho phép nếu rời nhóm Public), nội dung không rỗng và ≤ 1.000 từ (cho phép cả khi `HEAVY`, không giới hạn thời gian/số lần); cập nhật `content` và `editedAt = now`, giữ nguyên `publishedAt`, `parentComment`, `repliedTo`, `modState` (dẫn xuất `isEdited = true`, `isScannedCurrent = false`); đồng bộ `Mention` và gửi `MENTION` cho người mới được nhắc; không lưu lịch sử sửa, không quét AI ngay. | `Comment` sở hữu bất biến sửa nội dung và chuyển mốc `editedAt`; use case phối hợp đồng bộ `Mention` và thông báo nhắc tên mới. |
| `A05` `deleteComment` | Chọn `Xóa bình luận` trong menu `…` (`SC-M04-005`) | `commentId` (ID mục cần xóa), `authorId` (phiên) | Kiểm tra đúng tác giả, chưa xóa (`deletedAt == null`), `modState = NORMAL`, quyền nhóm (`canEditOwnContent`, chặn rời nhóm Private); **cho phép** cả khi bài đang khóa hoặc tác giả `HEAVY`; gắn `deletedAt = now` và **giữ nguyên `content`** (`FR-M04-05.07`); đánh dấu trừ điểm upvote của bình luận (trạng thái cuối, một lần); tính lại trạng thái hiển thị luồng (giữ dấu `[Bình luận đã bị xóa]` nếu gốc còn trả lời bình thường, hoặc gỡ dấu nếu không còn) và số bình luận bài. | `Comment` sở hữu trạng thái xóa mềm giữ dữ liệu; use case điều phối trừ điểm với module gamification (`PointsService`). |
| `A06` `getCommentForAuthorReview` | Mở `/c/:id` từ thông báo xử lý hoặc khiếu nại (`SC-M04-006`) | `commentId` (route `/c/:id`), `viewerId` (phiên) | Kiểm tra phiên, đúng `viewerId == comment.authorId`, và tồn tại ngữ cảnh thông báo (`COMMENT_HIDDEN` / `REPORT_RESULT`) hoặc khiếu nại cảnh cáo/ban của chính tác giả liên kết tới `commentId` (`FR-M04-06.01–.05`, `SC-M04-006/E4`); trả nội dung `Comment` chỉ đọc (kể cả khi `HIDDEN` hoặc đã xóa), trạng thái và thông tin kết quả/lý do xử lý được phép, **không trả** danh tính/lý do chọn/mô tả/bằng chứng của người báo cáo. | Use case điều phối xem lại (`ContentWorkflow`) vì phải kiểm chéo `Comment` với ngữ cảnh `Notification` và `ReportCase`/`Appeal` mà không phá ranh giới tầng. |
| `A07` `scanHotThreads` | Hệ thống định kỳ (`CommentScanJob`, 30 giây `fixedDelay`) | Không có đầu vào người dùng; ngưỡng tốc độ trượt (tạm 10 trả lời / 5 phút, `TBD-M08-04`), công tắc `AI_ENABLED && AI_MODERATION` | Chọn các luồng có tốc độ trả lời đạt ngưỡng và còn bình luận bình thường chưa quét với nội dung hiện tại (trừ tác giả `ADMIN`); gọi AI ngoài giao dịch; trong giao dịch riêng kiểm tra lại trạng thái mới nhất rồi áp kết quả theo băng điểm (`< 0,5` giữ nguyên + đặt `scannedAt`; `0,5–< 0,9` ẩn + mở/thêm mục AI vào vụ + gửi `COMMENT_HIDDEN`; `≥ 0,9` ẩn + tự cảnh cáo/đánh dấu yêu cầu ban nếu `HEAVY`/mục AI nếu Mod + trừ điểm + gửi `COMMENT_HIDDEN`; lỗi giữ nguyên, ghi nhật ký AI). | Use case điều phối nền (`CommentScanJob` + `CommentScanService`) phối hợp `Comment`, `AiService`, `AiFindingsService`, `PointsService` và `NotificationService`. |

### 1.4 Biểu đồ lớp phân tích

Biểu đồ lớp phân tích chỉ thể hiện các lớp biên logic, thực thể nghiệp vụ (kể cả `User`, `Post`, `Upvote`, `Mention`, `Group`), kiểu liệt kê miền và bội số quan hệ khớp `CD-M04` (`R-M04-01..05`) và `CD-M03` (`R-M03-05..06`), không pha tên framework hay kiểu kỹ thuật triển khai.

```mermaid
classDiagram
    class PostDetailCommentBoundary {
        <<boundary>>
        +commentCount
        +sortOrder
        +composerContent
        +composerWordCount
        +composerBlockedReason
        +replyTargetComment
        +editingComment
        +openCommentSection()
        +changeSort(sortOrder)
        +loadMoreComments()
        +submitRootComment()
        +openReplyComposer(targetComment)
        +submitReply()
        +openEditComposer(comment)
        +saveEdit()
        +deleteComment(comment)
    }

    class CommentReviewBoundary {
        <<boundary>>
        +postTitle
        +reviewStatus
        +actionSummary
        +moderationReason
        +actionTimestamp
        +commentContent
        +openProcessedComment(commentId)
    }

    class Comment {
        <<entity>>
        +id
        +content
        +publishedAt
        +editedAt
        +modState : CommentModState
        +deletedAt
        +scannedAt
        +isRemovedFromGroup
        +isPointsDeducted
        +isDeleted()
        +isEdited()
        +isVisible()
        +isScannedCurrent()
        +upvoteCount()
        +replyRate()
        +createRoot(post, author, content)
        +createReply(post, author, root, target, content)
        +editContent(content, now)
        +markDeleted(now)
        +applyScanResult(score, now)
    }

    class Post {
        <<entity>>
        +id
        +title
        +publishState : PublishState
        +modState : ModState
        +lockLevel : LockLevel
        +lockedBy : LockedBy
        +isRemovedFromGroup
        +isPubliclyVisible()
        +commentCount()
    }

    class User {
        <<entity>>
        +id
        +username
        +displayName
        +avatarUrl
        +role : UserRole
        +status : AccountStatus
        +warningLevel : WarningLevel
        +canComment()
    }

    class Group {
        <<entity>>
        +id
        +name
        +privacy : GroupPrivacy
        +modState : GroupModState
        +canView(viewer)
        +canComment(viewer)
        +canEditOwnContent(author)
    }

    class Upvote {
        <<entity>>
        +id
        +createdAt
    }

    class Mention {
        <<entity>>
        +id
        +createdAt
    }

    class CommentModState {
        <<enumeration>>
        NORMAL
        HIDDEN
    }

    class LockLevel {
        <<enumeration>>
        NONE
        COMMENT_LOCKED
        FULLY_LOCKED
    }

    PostDetailCommentBoundary ..> Post : reads context
    PostDetailCommentBoundary ..> Comment : lists and mutates
    CommentReviewBoundary ..> Comment : reads own processed

    Post "1" o-- "0..*" Comment : R-M04-01 comments
    Comment "0..*" o-- "1" User : R-M04-02 author
    Comment "0..1" o-- "0..*" Comment : R-M04-03 replies
    Comment "0..*" o-- "0..1" Comment : R-M04-04 repliedTo
    Comment "0..1" o-- "0..*" Upvote : R-M04-05 upvotes
    Comment "0..1" o-- "0..*" Mention : mentions
    Mention "0..*" --> "1" User : mentionedUser
    Post "0..*" o-- "1" User : R-M03-05 author
    Group "0..1" o-- "0..*" Post : R-M03-06 posts
    Comment --> CommentModState
    Post --> LockLevel
```

![Biểu đồ lớp phân tích — M04 Bình luận và trả lời bình luận](diagrams/analysis-classes.svg)

---

## 2. Kết quả thiết kế tĩnh

### 2.1 Thành phần màn hình và các trạng thái giao diện

Hai màn hình của M04 được thiết kế theo bàn giao UI hiện hành (`screen-inventory.md` v1.1, `routes.md` v1.1, `UI-KIT.md` v1.2, `DESIGN.md` v1.3) và đối chiếu trực tiếp với toàn bộ artboard cục bộ `SCR-M04-01--*.dc.html` và `SCR-M04-02--*.dc.html`.

#### Màn hình 1: `SCR-M04-01` — Khu bình luận (nhúng trong `SCR-M03-02`, route `/p/:id`, neo `#c-{id}`)

- **Khung và bố cục:** Nằm cuối vùng nội dung chính của `PostDetailPage` (`UserLayout` → `AppHeader · NavBar · PageLayout` ba cột; `DESIGN.md` `DD-UI-08`, `DD-UI-40`).
- **Quyết định thiết kế áp dụng:** `DD-UI-11` (Upvote bình luận cỡ nhỏ trơn, nét dày khi chưa bấm, tô đặc khi đã bấm), `DD-UI-12` (avatar tròn 28px cạnh tên tác giả ở cả gốc và trả lời), `DD-UI-37` (ô soạn tự giãn 3→10 dòng rồi cuộn trong ô, không có tay kéo), `DD-UI-44` (cảnh báo `HEAVY` có nút `"Khiếu nại cảnh cáo này"` mở `/appeals/new`), `DD-UI-45` (CSS `is-*`, không Tailwind).
- **Đối chiếu sai lệch nguồn đã phát hiện và quyết định xử lý:**
  1. **`UI-KIT.md` vs Artboard `SCR-M04-01--validation` và `SC-M04-002/E10`:** `UI-KIT.md` ghi khi vượt 1.000 từ thì nút `Gửi` tắt; tuy nhiên artboard bàn giao `SCR-M04-01--validation--desktop.dc.html` giữ nút `Gửi` không bị `disabled` và hiện `.is-field__error` *"Bình luận dài hơn 1.000 từ. Bạn rút gọn còn tối đa 1.000 từ rồi gửi lại."*, khớp trực tiếp với `SC-M04-002/E10.3–E10.4`, `SC-M04-003/E14.3–E14.4`, `SC-M04-004/E13.3–E13.4` (tác giả thử bấm `Gửi`/`Lưu` khi đang vượt ngưỡng → hệ thống từ chối và giữ nguyên văn bản). **Quyết định:** Theo SC và artboard — cảnh báo bộ đếm `danger` ngay lúc gõ, giữ nút `Gửi`/`Lưu` bấm được để người dùng nhận phản hồi từ chối tại chỗ mà không mất chữ (client chặn gửi kèm lỗi tại chỗ, backend vẫn kiểm tra lại và trả `400 VALIDATION_FAILED`).
  2. **Artboard `SCR-M04-01--replying` vs `UI-KIT.md` `CommentComposer.replyTo`:** Artboard hiện dòng trích trên ô soạn trả lời là `"Trả lời Hà Thu"` + nút `Hủy`, còn `UI-KIT.md` mô tả `replyTo: {name, excerpt}` (`"Trả lời Trần Minh Đức: …"`). **Quyết định:** Truyền `replyTo: { id, authorName, excerpt }` để hỗ trợ hiển thị tên tác giả đích (và đoạn trích ngắn 1 dòng nếu cần), tuyệt đối không chép vào thân trả lời (`FR-M04-03.13`).
  3. **Xóa bình luận không hộp thoại xác nhận:** `screen-inventory.md` và `UI-KIT.md` đều chốt xóa bình luận không hỏi lại theo `SC-M04`. **Quyết định:** Bấm `Xóa bình luận` gửi `DELETE /api/v1/comments/{id}` trực tiếp; không thêm `Dialog` xác nhận.

| Trạng thái màn hình | Nguồn (Đã bàn giao / Đề xuất suy ra) | Sự kiện đi vào | Control / nội dung thay đổi trên giao diện | Lối ra (thành công / thử lại / hủy) |
|---|---|---|---|---|
| `default` | **Đã bàn giao** (`SCR-M04-01--default`) | User có phiên mở bài `/p/:id` được phép bình luận, có ≥ 1 bình luận | `<h2>N bình luận</h2>`, `SegmentedControl` (`Top` đang chọn / `Mới nhất` / `Cũ nhất`), `CommentComposer` gốc (`0/1.000 từ`, 7 nút `EditorToolbar`, nút `Gửi`), danh sách `Comment` cấp 1 & cấp 2 kèm `UpvoteButton`, `Trả lời`, menu `…`, nhãn `Tác giả`, nhãn `(đã chỉnh sửa)`, dòng trích dẫn `.is-quote`. | Gửi gốc → thêm bình luận vào luồng; bấm `Trả lời` → `replying`; mở `…` → `menu-*`; đổi sắp xếp → tải lại. |
| `loading` | **Đã bàn giao** (`SCR-M04-01--loading`) | Đang gọi `GET /api/v1/posts/{id}/comments` lần đầu hoặc khi đổi `sort` | Vùng danh sách hiện `"Đang tải bình luận…"` (ẩn cho trình đọc màn hình, `aria-busy="true"`) và 3 cụm `Skeleton` (`is-skel--avatar` + 3 `is-skel--line`). | Thành công có dữ liệu → `default`; rỗng → `empty`; lỗi tải → `error` (đề xuất). |
| `empty` | **Đã bàn giao** (`SCR-M04-01--empty`) | `GET /comments` trả `items = []` và `commentCount = 0` | Tiêu đề đổi thành `<h2>Bình luận</h2>` (ẩn `SegmentedControl`), giữ `CommentComposer` (nếu có quyền), hiện `EmptyState` (`"Chưa có bình luận"`, `"Bạn chia sẻ cách giải hoặc góp ý của mình ở ô bên trên nhé."`). | Gửi bình luận gốc đầu tiên thành công → `default` (`1 bình luận`). |
| `guest` | **Đã bàn giao** (`SCR-M04-01--guest`) | `ACT-001` (Guest) mở bài công khai | Thay ô soạn gốc bằng khối `"Đăng nhập để bình luận và trả lời."` kèm nút `Đăng ký` (`/register`) và `Đăng nhập` (`/login?next=…`). Nút `Trả lời` và `Upvote` trên bình luận vẫn hiển thị; bấm vào bị từ chối / mở lời mời đăng nhập (`SC-M04-003/E18`, không tự động đăng nhập thay người dùng). | Đổi sắp xếp → tải lại công khai; bấm `Đăng nhập`/`Đăng ký` → chuyển trang auth. |
| `locked` | **Đã bàn giao** (`SCR-M04-01--locked`) | `post.lockLevel == COMMENT_LOCKED` | Thay ô soạn gốc bằng thông báo `"Tác giả đã khóa bình luận của bài này."` (hoặc `"Mod đã khóa bình luận của bài này."` nếu `lockedBy == MOD`). Ẩn nút `Trả lời` trên mọi bình luận; giữ nguyên `UpvoteButton`; trong `menu-own`: `Sửa bình luận` bị `disabled`, `Xóa bình luận` vẫn bật. | Vẫn đọc/sắp xếp, upvote, xóa bình luận của mình (`SC-M04-005/E8`). |
| `locked-full` | **Đã bàn giao** (`SCR-M04-01--locked-full`) | `post.lockLevel == FULLY_LOCKED` | Thay ô soạn gốc bằng `"Mod đã khóa toàn bộ bài này."`. Ẩn nút `Trả lời`; tắt (`disabled`) mọi `UpvoteButton`; trong `menu-own`: `Sửa bình luận` bị `disabled`, `Xóa bình luận` vẫn bật (`FR-M04-05.08`). | Vẫn đọc/sắp xếp, báo cáo, xóa bình luận của mình. |
| `warned` | **Đã bàn giao** (`SCR-M04-01--warned`) | Tài khoản người xem ở mức cảnh cáo `HEAVY` (`commentPermission == RESTRICTED_HEAVY`) | Thay ô soạn gốc bằng `InlineAlert` (`tone="warning"`): tiêu đề `"Bạn chưa viết được bình luận mới"`, mô tả quyền vẫn sửa/xóa bình luận cũ, nút `"Khiếu nại cảnh cáo này"` (`DD-UI-44`). Ẩn nút `Trả lời`; vẫn giữ menu `…` cho bình luận của mình (`Sửa`, `Xóa` đều bật nếu bài không khóa). | Bấm `Khiếu nại cảnh cáo này` → `/appeals/new?ref=…`; sửa/xóa bình luận cũ bình thường (`SC-M04-004/E11`, `SC-M04-005/E8`). |
| `deleted` / `hidden` | **Đã bàn giao** (`SCR-M04-01--deleted`, `SCR-M04-01--hidden`) | Bình luận gốc đã xóa hoặc `modState == HIDDEN` nhưng còn ≥ 1 trả lời bình thường | Vị trí gốc hiện `.is-comment__body.is-muted` chứa đúng chuỗi `"[Bình luận đã bị xóa]"` (không avatar, không tên, không upvote, không nút `Trả lời`, không menu `…`). Các trả lời trỏ tới gốc này đổi dòng `.is-quote` thành `"trả lời [bình luận đã bị xóa]"`; trả lời trỏ tới trả lời bình thường khác giữ dòng trích bình thường. `commentCount` không tính dấu này. | Người dùng vẫn bấm `Trả lời` trên các trả lời bình thường trong cùng luồng (`SC-M04-003/E2`). |
| `replying` | **Đã bàn giao** (`SCR-M04-01--replying`) | User có quyền bấm `Trả lời` trên bình luận gốc hoặc trả lời bình thường | Hiện thanh `.is-quote` `"Trả lời <tên đích>"` + nút `Hủy` và `CommentComposer` (`mode="reply"`, `Viết trả lời`, `0/1.000 từ`, nút `Gửi`) ngay dưới bình luận đích. | Bấm `Hủy` → đóng ô trả lời về `default`; bấm `Gửi` hợp lệ → tạo trả lời cấp 2, đóng ô và chèn trả lời vào cuối luồng gốc. |
| `editing` | **Đã bàn giao** (`SCR-M04-01--editing`) | Tác giả chọn `Sửa bình luận` trong `menu-own` | Thay phần thân bình luận đó bằng `CommentComposer` nạp sẵn nội dung hiện tại, 7 nút `EditorToolbar`, bộ đếm `N/1.000 từ`, nút `Hủy`, nút `Lưu`, kèm dòng ghi chú `"Lưu xong, bình luận hiện thêm “(đã chỉnh sửa)”."`. | Bấm `Hủy` → hủy thay đổi cục bộ về `default`; bấm `Lưu` hợp lệ → cập nhật nội dung, hiện `(đã chỉnh sửa)` và đóng sửa. |
| `validation` | **Đã bàn giao** (`SCR-M04-01--validation`) | Đang soạn/sửa vượt 1.000 từ hoặc bấm `Gửi`/`Lưu` với nội dung rỗng/chỉ khoảng trắng/> 1.000 từ | Bộ đếm từ đổi màu `danger` (`1.012/1.000 từ`), hiện `.is-field__error` ngay dưới ô soạn (`"Bình luận dài hơn 1.000 từ. Bạn rút gọn còn tối đa 1.000 từ rồi gửi lại."` hoặc `"Nội dung bình luận không được để trống."`); giữ nguyên toàn bộ chữ đang soạn. | Rút gọn về ≤ 1.000 từ / nhập chữ hợp lệ rồi bấm `Gửi`/`Lưu` lại → thoát `validation`. |
| `menu-own` / `menu-other` / `menu-mod` / `menu-group-mod` | **Đã bàn giao** (`SCR-M04-01--menu-*`) | Bấm nút `…` (`IconButton`) trên một bình luận bình thường | Mở `Menu` ngữ cảnh: của mình → `Sửa bình luận` (tắt nếu bài khóa), `Xóa bình luận`; người khác → `Báo cáo` (ẩn nếu tác giả là Admin); Mod/Admin → `Ẩn bình luận`, `Báo cáo`; Owner/Group Mod → `Gỡ khỏi nhóm`, `Báo cáo`. | Chọn mục → kích hoạt thao tác tương ứng; nhấn `Esc`/bấm ngoài → đóng menu. |
| `long` | **Đã bàn giao** (`SCR-M04-01--long`) | Bình luận dài nhiều đoạn, tên tác giả dài, có nhãn `(đã chỉnh sửa)` và nhiều luồng | Ô soạn giãn tối đa 10 dòng rồi cuộn trong ô (`DD-UI-37`); dòng trích dẫn cắt 1 dòng bằng `text-overflow: ellipsis` (`FR-M04-01.17`, không ấn định số ký tự cố định — `NOTE-M04-03`); cuộn tải thêm qua `nextCursor`. | — |
| `submitting` / `submit-error` / `list-error` | **Đề xuất suy ra** (từ `ARCH-001` §6.5 & `UI-KIT` `Button`/`Toast`/`InlineAlert`) | Đang chờ phản hồi `POST`/`PATCH`/`DELETE`, lỗi mạng hoặc lỗi trạng thái đồng thời (`403`/`404`/`409`/`5xx`) | Khi gửi: nút `Gửi`/`Lưu` đặt `busy = true` (`aria-busy`), khóa bấm lặp. Khi lỗi nghiệp vụ/mạng: giữ nguyên nội dung trong trình soạn, hiện `InlineAlert` hoặc `Toast` (`tone="danger"`, không tự ẩn); nếu `409`/`404` đích đã xóa/ẩn hoặc bài vừa bị khóa thì làm mới lại query bài và bình luận. | Người dùng sửa/thử lại hoặc đóng lỗi sau khi trạng thái bài được đồng bộ. |
| `group-blocked` | **Đề xuất suy ra** (từ `SC-M04-002/E4, E8`, `SC-M04-003/E8, E12`, `FR-M11-03.07`, `FR-M11-16.04`) | Bài thuộc nhóm đang bị khóa (`GROUP_LOCKED`) hoặc người xem không có quyền bình luận trong nhóm | Thay ô soạn gốc bằng khối thông báo tương tự `locked` (dựa trên `PostDetail.commentPermission = GROUP_LOCKED \| GROUP_FORBIDDEN`), ẩn nút `Trả lời`. | Chỉ đọc luồng bình luận đã có (nếu còn quyền xem bài). |

#### Màn hình 2: `SCR-M04-02` — Xem lại bình luận đã bị xử lý (chỉ đọc, route `/c/:id`)

- **Khung và bố cục:** `CommentReviewPage` nằm trong `UserLayout` (`AppHeader · NavBar · PageLayout --two`, guard `auth` — `routes.md`, `features/post/routes.tsx`).
- **Component chính:** `PageHeader`, `SectionCard`, `StatusLabel`, `DescriptionList`, `Comment` (chỉ đọc, không thanh hành động), `ErrorState`.

| Trạng thái màn hình | Nguồn (Đã bàn giao / Đề xuất suy ra) | Sự kiện đi vào | Control / nội dung thay đổi trên giao diện | Lối ra |
|---|---|---|---|---|
| `default` | **Đã bàn giao** (`SCR-M04-02--default`) | Tác giả mở `/c/:id` từ thông báo kết quả xử lý báo cáo (Mod ẩn bình luận) | `<h1>Bình luận đã bị xử lý</h1>`, phụ đề `"Chỉ đọc · bình luận trong bài “…”"`, `StatusLabel` (`tone="danger"` `"Bị ẩn"`), `DescriptionList` (`Xử lý`, `Lý do`, `Lúc`), khối `Comment` chỉ đọc, ghi chú `"Bình luận bị ẩn không khiếu nại được. Bạn vẫn xem lại nội dung tại đây."`. Không lộ bất kỳ thông tin nào của người báo cáo. | Điều hướng qua `NavBar` hoặc mở lại bài viết. |
| `hidden` | **Đã bàn giao** (`SCR-M04-02--hidden`) | Tác giả mở `/c/:id` từ thông báo `"Bình luận của bạn đã bị ẩn"` (AI ẩn) | Như `default` nhưng `DescriptionList` chỉ gồm `Xử lý: Bình luận của bạn đã bị ẩn` và `Lúc: …` (không có lý do thủ công của Mod). | Điều hướng qua `NavBar`. |
| `deleted` | **Đã bàn giao** (`SCR-M04-02--deleted`) | Tác giả mở `/c/:id` từ thông báo kết quả xử lý báo cáo hoặc khiếu nại khi bình luận đã bị tác giả xóa trước đó | `StatusLabel` (trung tính `"Đã xóa"`), `DescriptionList` (`Kết quả xử lý báo cáo`, `Xóa lúc`), khối `Comment` chỉ đọc, ghi chú `"Bình luận đã xóa không hiện trong bài; bạn chỉ xem lại được tại đây."`. | Điều hướng qua `NavBar`. |
| `forbidden` | **Đã bàn giao** (`SCR-M04-02--forbidden`) | API trả `403 FORBIDDEN` hoặc `404 NOT_FOUND` (khác tác giả, hoặc không có ngữ cảnh thông báo/khiếu nại hợp lệ — `SC-M04-006/E3, E4, E6`) | `ErrorState` (`kind="forbidden"`): `"Không có quyền"`, `"Bạn không xem được nội dung này"`, `"Chỉ người viết bình luận xem lại được bình luận đã bị xử lý."`, nút `Về trang chủ` (`is-btn--text-primary`). | Bấm `Về trang chủ` → `/`. |
| `loading` / `error` | **Đề xuất suy ra** (từ `UI-KIT` `Skeleton` / `ErrorState`) | Đang gọi `GET /api/v1/comments/{id}` hoặc lỗi mạng/5xx | `Skeleton` trong `SectionCard` khi tải; `ErrorState` (`kind="error"`) kèm nút `Thử lại` khi lỗi kỹ thuật. | Tải thành công → `default`/`hidden`/`deleted`; `Thử lại` gọi lại query. |

### 2.2 Các lớp và thuộc tính cụ thể phía Client

Ánh xạ lớp biên logic sang kiến trúc React + TypeScript + TanStack Query của `source/frontend` (`ARCH-001` §7.5.3):
- `PostDetailCommentBoundary` tách thành trang chủ quản `PostDetailPage` (`/p/:id`), khối vùng bình luận `CommentSection`, mục hiển thị từng bình luận `CommentItem` (bọc component trình bày `shared/ui/Comment`), và trình soạn tối giản `CommentComposer` (gồm `EditorToolbar` Tiptap 7 định dạng + KaTeX + `@mention` gợi ý từ `discovery/mentionSource`).
- `CommentReviewBoundary` ánh xạ trực tiếp sang `CommentReviewPage` (`/c/:id`).
- Mọi lời gọi HTTP đi qua `features/post/api.ts` → `shared/api.ts` (`apiFetch`).

#### Bảng A — Thành phần và thuộc tính hiển thị phía Client

| Lớp biên và trang / component cha | Thành phần hoặc thuộc tính hiển thị, kiểu | Liên kết dữ liệu và điều kiện hiển thị | Sự kiện, callback và đích gọi |
|---|---|---|---|
| `PostDetailCommentBoundary` → `PostDetailPage` | `commentSectionProps: { postId: number, postAuthorId: number, commentCount: number, lockLevel: LockLevel, lockedBy: LockedBy \| null, commentPermission: CommentPermission }` | Lấy từ `usePost(postId)` (`GET /api/v1/posts/{id}`); chỉ render `CommentSection` khi bài tải thành công và người xem có quyền xem. | Nhận đồng bộ `commentCount` khi `["post", "detail", postId]` được invalidate sau tạo/xóa bình luận. |
| `PostDetailCommentBoundary` → `CommentSection` | `headingText: string` (`"${commentCount} bình luận"` hoặc `"Bình luận"` khi 0) | Render trong `<h2>`; khi `commentCount === 0` và danh sách rỗng thì ẩn `SegmentedControl`. | Chỉ hiển thị (`out`). |
| `PostDetailCommentBoundary` → `CommentSection` | `sortControl: SegmentedControl` (`options: ['TOP', 'NEWEST', 'OLDEST']`, `value: CommentSort`) | Hiển thị khi có ít nhất 1 luồng bình luận (hoặc đang tải lại sau đổi sort). | `onChange(nextSort)` → cập nhật state `sort`, kích hoạt `useComments(postId, nextSort)` (`GET /posts/{id}/comments?sort=…`). |
| `PostDetailCommentBoundary` → `CommentSection` | `rootComposerOrNotice: CommentComposer \| InlineAlert \| GuestPromptBlock` | Nếu `status === 'guest'` → khối mời đăng nhập; nếu `commentPermission === 'RESTRICTED_HEAVY'` → `InlineAlert` (`tone="warning"`) + nút `"Khiếu nại cảnh cáo này"`; nếu `lockLevel !== 'NONE'` hoặc `GROUP_*` → dòng thông báo khóa; nếu `ALLOWED` → `CommentComposer` (`mode="comment"`). | `onSubmit(contentJson)` → `createCommentMutation.mutate({ postId, replyToCommentId: null, content: contentJson })`; Guest nút `Đăng nhập` → `/login?next=/p/${postId}`. |
| `PostDetailCommentBoundary` → `CommentSection` | `threadList: CommentItem[]` + `Skeleton` (`loading`) + `EmptyState` (`empty`) + `Button` (`"Tải thêm bình luận"`) | Dữ liệu từ `commentsQuery.data.pages.flatMap(p => p.items)`. Nút tải thêm hiện khi `commentsQuery.hasNextPage`. | `onClick` nút tải thêm → `commentsQuery.fetchNextPage()`. |
| `PostDetailCommentBoundary` → `CommentItem` | `placeholderNode: "[Bình luận đã bị xóa]"` (`is-comment--removed`) | Chỉ hiển thị khi `comment.placeholder === true` (gốc đã xóa/bị ẩn còn trả lời bình thường); ẩn avatar, tên, thời điểm, upvote, nút `Trả lời`, menu `…`. | Không có sự kiện tương tác. |
| `PostDetailCommentBoundary` → `CommentItem` | `authorAvatar: Avatar`, `authorLink: Link \| span`, `authorPostBadge: StatusLabel ("Tác giả")`, `publishedAtLabel: string`, `editedLabel: "(đã chỉnh sửa)"`, `bodyProse: CommentBodyRenderer` | Hiển thị khi `!comment.placeholder`. Tên/avatar lấy từ `comment.author` (`PublicAuthor`: đã ẩn danh hóa khi `DEACTIVATED`/`DELETED`, tắt link khi `!profileLinkable`). `editedLabel` hiện khi `comment.edited === true`. | Click `authorLink` (khi `profileLinkable`) → `/u/${comment.author.username}`. |
| `PostDetailCommentBoundary` → `CommentItem` | `replyQuoteLine: string` (`"${repliedTo.authorName}: ${repliedTo.excerpt}"` hoặc `"trả lời [bình luận đã bị xóa]"`) | Chỉ hiển thị ở cấp 2 (`level === 2`, khi `comment.repliedTo !== null`); cắt 1 dòng bằng CSS ellipsis. | Chỉ hiển thị (`out`). |
| `PostDetailCommentBoundary` → `CommentItem` | `upvoteBtn: UpvoteButton`, `replyBtn: Button ("Trả lời")`, `moreMenu: Menu` (`Sửa bình luận`, `Xóa bình luận`, …) | `upvoteBtn` tắt khi `comment.own \|\| lockLevel === 'FULLY_LOCKED'`; `replyBtn` hiện khi `!comment.placeholder && (status === 'guest' \|\| commentPermission === 'ALLOWED')`; `Sửa bình luận` trong `menu-own` tắt khi `lockLevel !== 'NONE'`; `Xóa bình luận` bật khi `comment.canDelete`. | `replyBtn.onClick` → Guest mở lời mời đăng nhập, User gọi `onStartReply(comment)`; `Sửa bình luận` → `onStartEdit(comment)`; `Xóa bình luận` → `onDelete(comment.id)` trực tiếp không xác nhận. |
| `PostDetailCommentBoundary` → `CommentComposer` | `replyBanner: { authorName: string, onCancel }` + `toolbar: EditorToolbar (7 formats)` + `editorSurface: TiptapEditor` + `wordCounter: "${wordCount}/1.000 từ"` + `fieldError: string \| null` + `cancelBtn?` + `submitBtn ("Gửi" \| "Lưu")` | `replyBanner` hiện khi `mode === 'reply'`; `cancelBtn` hiện khi `mode === 'reply' \|\| mode === 'edit'`; `wordCounter` đổi class `is-tone-danger` khi `wordCount > 1000`; `submitBtn` đặt `busy={isPending}` khi đang gọi API. | `onUpdate` cập nhật `contentJson` & `wordCount`; `onSubmit` kiểm rỗng / `> 1000` từ → hiện `fieldError` giữ nguyên chữ, hợp lệ thì gọi callback cha; `onCancel` gọi callback đóng khung. |
| `CommentReviewBoundary` → `CommentReviewPage` | `pageHeader`, `statusBadge: StatusLabel`, `metaList: DescriptionList`, `readonlyComment: Comment`, `noticeText: string`, `errorState: ErrorState` | Dữ liệu từ `useComment(commentId)` (`GET /api/v1/comments/{id}`). Khi `403`/`404` → `ErrorState` (`kind="forbidden"`). | Nút `Về trang chủ` trên `ErrorState` → `navigate('/')`. |

#### Bảng B — Thuộc tính và trạng thái ẩn phía Client

| Lớp sở hữu | Thuộc tính ẩn, kiểu và tùy chọn | Giá trị khởi tạo và nguồn | Cập nhật hoặc đặt lại | Nơi tiêu thụ, lan truyền hoặc ánh xạ request |
|---|---|---|---|---|
| `PostDetailPage` | `postId: number` | Phân tích từ `useParams().id` (route `/p/:id`). | Đổi khi URL `:id` thay đổi. | Truyền xuống `usePost(postId)` và `CommentSection(postId)`. |
| `PostDetailPage` | `hashCommentId: number \| null` | Phân tích từ `location.hash` dạng `#c-{id}` (`routes.md`). | Đặt lại `null` sau khi cuộn tới phần tử `#c-{id}`. | Cuộn và làm nổi bật bình luận tương ứng trong `CommentSection`. |
| `CommentSection` | `sort: CommentSort` (`'TOP' \| 'NEWEST' \| 'OLDEST'`) | `'TOP'` (`FR-M04-01.03`). | Cập nhật khi người xem chọn `SegmentedControl`; đặt lại `'TOP'` khi đổi `postId`. | Query key `["post", "comments", postId, sort]` → `GET /api/v1/posts/{postId}/comments?sort={sort}&cursor=…`. |
| `CommentSection` | `replyingTo: { commentId: number, rootId: number, authorName: string, excerpt: string } \| null` | `null`. | Đặt khi bấm `Trả lời` trên 1 bình luận bình thường (đóng `editingCommentId` nếu đang mở); đặt lại `null` khi bấm `Hủy`, gửi thành công, hoặc đổi `postId`. | Xác định bình luận nào gắn `CommentComposer(mode="reply")` bên dưới; ánh xạ `replyToCommentId = replyingTo.commentId` vào body `POST /api/v1/posts/{postId}/comments`. |
| `CommentSection` | `editingCommentId: number \| null` | `null`. | Đặt khi chọn `Sửa bình luận` trong `menu-own` (đóng `replyingTo` nếu đang mở); đặt lại `null` khi bấm `Hủy`, lưu thành công, hoặc đổi `postId`. | Chuyển `CommentItem` tương ứng sang chế độ `editing`; ánh xạ path `PATCH /api/v1/comments/{editingCommentId}`. |
| `CommentSection` | `deletingCommentId: number \| null` | `null`. | Đặt bằng `commentId` ngay trước `deleteCommentMutation.mutate(id)`; đặt lại `null` trong `onSettled`. | Khóa thao tác lặp trên bình luận đang xóa (`busy`), tránh gửi 2 lệnh `DELETE` trùng nhau. |
| `CommentSection` | `guestAuthPromptOpen: boolean` | `false`. | Đặt `true` khi Guest bấm `Trả lời` trên bình luận hoặc khi mutation gặp `401 UNAUTHENTICATED` (giữ bản nháp — `ARCH-001` §6.5 Q5); đặt `false` khi đóng/đăng nhập xong. | Điều khiển hộp thoại lời mời đăng nhập không làm mất văn bản đang soạn. |
| `CommentComposer` | `contentJson: string` | `""` (với `comment`/`reply`) hoặc `initialContent` (với `edit`). | Cập nhật mỗi khi Tiptap `onUpdate`; chỉ xóa về `""` khi `onSubmit` trả thành công (tuyệt đối **giữ nguyên** khi lỗi validation, lỗi mạng hoặc `401` — `BR-M04-19`). | Ánh xạ trường `content` trong JSON body `POST /posts/{id}/comments` và `PATCH /comments/{id}`. |
| `CommentComposer` | `wordCount: number` | Đếm từ `initialContent` (`0` khi tạo mới). | Tính lại tức thì theo hàm đếm từ trên phần chữ nhìn thấy (không tính dòng trích dẫn tự động, có tính khối trích dẫn tác giả tự gõ — `BR-M04-19`). | Hiển thị `wordCounter`, tô `danger` khi `> 1000`, và kiểm tra chặn trước khi gửi. |
| `CommentComposer` | `clientError: string \| null` | `null`. | Đặt khi submit rỗng/`> 1000` từ hoặc nhận `ApiError` (`VALIDATION_FAILED` / lỗi nghiệp vụ); xóa về `null` khi người dùng sửa nội dung hợp lệ. | Render `.is-field__error` hoặc `InlineAlert` ngay trong khung soạn. |
| `CommentReviewPage` | `commentId: number` | Phân tích từ `useParams().id` (route `/c/:id`). | Đổi khi URL `:id` thay đổi. | Query key `["post", "comment-review", commentId]` → `GET /api/v1/comments/{commentId}`. |
| `shared/auth` (`useSession`) | `accessToken: string \| null`, `sessionState: SessionState` | `null` / `'loading'`, nạp qua `bootstrapSession()`. | Cập nhật khi đăng nhập, `refreshOnce()`, hoặc `clearSession()`. | `apiFetch` tự động gắn header `Authorization: Bearer` và thử `refreshOnce()` một lần khi gặp `401 TOKEN_EXPIRED`. |

### 2.3 Các lớp, phương thức và truy xuất dữ liệu phía Server

Thiết kế backend tuân thủ nghiêm ngặt phân tầng `ARCH-001` v0.5 §5.1–§5.5, §5.11, §5.19–§5.20:
- **Ranh giới tầng:** `post` (tầng 4) chỉ phụ thuộc `common` (tầng 1), `user` (tầng 2), `ai` (tầng 2), `topic` (tầng 3) và dùng SPI đảo chiều `GroupPostPolicy` do `group` (tầng 5) triển khai. Mọi lệnh ghi liên module (`POST /posts/{id}/comments`, `PATCH /comments/{id}`, `DELETE /comments/{id}`) và đường đọc xem lại cần kiểm ngữ cảnh thông báo/khiếu nại (`GET /comments/{id}` — xem mục SC–ARCH bên dưới) đi qua `workflow` (`ContentWorkflowController` → `ContentWorkflowService`).
- **Tách đọc thuần và lệnh liên module:**
  - `CommentController` (`post.controller`): phục vụ `GET /api/v1/posts/{id}/comments` (đọc luồng 2 cấp, chỉ dùng tầng ≤ 4 và SPI `GroupPostPolicy`).
  - `ContentWorkflowController` (`workflow.controller`): phục vụ `POST /api/v1/posts/{id}/comments`, `PATCH /api/v1/comments/{id}`, `DELETE /api/v1/comments/{id}`, và `GET /api/v1/comments/{id}` (xem lại chỉ đọc của tác giả `SCR-M04-02`, cần đối chiếu ngữ cảnh `notification` tầng 7 / `administration` tầng 6).
  - `CommentScanJob` (`workflow.service.impl`): `@Scheduled(fixedDelay = 30_000)` gọi `CommentScanService` (chọn luồng và gọi `AiService.scan` ngoài giao dịch) rồi dùng `TransactionTemplate` gọi `ContentWorkflowService.applyCommentScan(...)` và đẩy SSE sau commit.

#### Danh mục lớp theo module, package và layer

| Module, package và layer | Lớp hoặc hợp đồng, lớp triển khai | Trách nhiệm |
|---|---|---|
| `common` · `vn.ishare.common.controller` (L1 `controller`) | `RequestGateFilter`, `ApiExceptionHandler`, `ProblemAuthenticationEntryPoint`, `ProblemWriter` | Cổng chặn chung mọi request (kiểm bảo trì, phiên `sid`, vai trò DB hiện hành, `BANNED`/`ONBOARDING`/`POLICY_CONSENT` qua `AccountGate`); `@RestControllerAdvice` ánh xạ `BusinessException`, `AccessDeniedException`, `MethodArgumentNotValidException` sang RFC 9457 `application/problem+json`. |
| `common` · `vn.ishare.common.service` (L1 `service`) | `AccountGate` (SPI, `user.service.impl.AccountGateImpl`), `FeatureSwitchService` / `FeatureSwitchServiceImpl`, `SseService` / `SseServiceImpl`, `Cursors` | Đọc công tắc `GROUP_ENABLED` (`requireOn` bỏ qua `ADMIN`), `AI_ENABLED && AI_MODERATION` (`isAiOn`), mã hóa/giải mã cursor mờ đục, đẩy SSE sau commit. |
| `user` · `vn.ishare.user.service` (L2 `service`) | `UserQueryService` / `UserQueryServiceImpl` | Cung cấp `findSummaries(ids)` (tránh N+1), `publicAuthor(summary, viewer)` (thay tên/avatar cho `DEACTIVATED`/`DELETED`), `getRestriction(userId)` (`canComment()` chặn `HEAVY`/`BANNED`, tự so `probationEndsAt <= now`). |
| `ai` · `vn.ishare.ai.service` (L2 `service`) | `AiService` / `AiServiceImpl`, `OpenAiClient` | `isAvailable(MODERATION)` và `scan(ScanInput, AiSubject)` ngoài giao dịch (timeout 5s, retry 1 lần sau 2s, ghi `ai_decision_logs` mỗi bình luận trừ `AI_OFF`). |
| `post` · `vn.ishare.post.controller` (L4 `controller`) | `CommentController` + DTO (`CommentView`, `ReplyQuoteView`, `CommentListQuery`) | Tiếp nhận `GET /api/v1/posts/{id}/comments?sort=top\|newest\|oldest&cursor=`, kiểm tra cờ `GROUP_ENABLED` nếu bài thuộc nhóm, ủy quyền `CommentService.list(...)`. |
| `post` · `vn.ishare.post.service` (L4 `service`) | `CommentService` / `CommentServiceImpl`, `CommentScanService` / `CommentScanServiceImpl`, `PostQueryService` / `PostQueryServiceImpl`, `PostModerationService` / `PostModerationServiceImpl`, `MentionService` / `MentionServiceImpl`, `GroupPostPolicy` (SPI), `ContentDocument`, `PostErrorCode` | Nghiệp vụ CRUD bình luận 2 cấp, kiểm khóa/quyền/cảnh cáo/đếm từ trên `ContentDocument.plainText`, đồng bộ bảng `mentions`, chọn luồng vượt ngưỡng và áp kết quả quét AI với kiểm tra trạng thái chống ghi đè kết quả cũ. |
| `post` · `vn.ishare.post.repository` (L4 `repository`) | `CommentRepository`, `PostRepository`, `MentionRepository`, `UpvoteRepository` (Spring Data JPA interfaces) | Truy vấn phân trang keyset cho gốc (`Top`/`Newest`/`Oldest`), tải theo lô trả lời và bình luận đích trích dẫn, đếm `commentCount`, đếm tốc độ trả lời cửa sổ trượt, khóa hàng/cập nhật có điều kiện khi sửa/xóa/quét/trừ điểm. |
| `post` · `vn.ishare.post.entity` (L4 `entity`) | `Comment`, `Post`, `Mention`, `Upvote`, `CommentModState`, `LockLevel`, `LockedBy` | Thực thể JPA ánh xạ trực tiếp bảng `comments`, `posts`, `mentions`, `upvotes` và các phương thức miền bảo toàn bất biến (`createRoot`, `createReply`, `edit`, `markDeleted`, `hideByAi`, `markScanned`). |
| `group` · `vn.ishare.group.service.impl` (L5 `service`) | `GroupPostPolicyImpl` (triển khai `post.service.interfaces.GroupPostPolicy`) | Kiểm `canView`, `canComment`, `canEditOwnContent` (chặn rời nhóm Private, cho phép rời nhóm Public, chặn tạo mới khi nhóm `LOCKED`) dựa trên `groups` và `group_members`. |
| `administration` · `vn.ishare.administration.service` (L6 `service`) | `AiFindingsService` / `AiFindingsServiceImpl`, `CommentReviewContextService` *(đề xuất thiết kế)* | Xử lý kết quả quét AI bình luận (`0,5–< 0,9`: mở/thêm mục AI vào `report_cases`; `≥ 0,9`: `warnByAi` cho `USER`, `is_ban_requested` nếu `HEAVY`, mục AI cho Admin nếu tác giả là `MODERATOR`); cung cấp thông tin vụ/khiếu nại đã ẩn dữ liệu người báo cáo cho `SCR-M04-02`. |
| `statistics` · `vn.ishare.statistics.service` (L7 `service`) | `PointsService` / `PointsServiceImpl` | `deductForContent(ContentKind.COMMENT, commentId, authorId)` — gọi `PostModerationService.markPointsDeducted` có điều kiện và trừ đúng `upvoteCount * 1` điểm (trạng thái cuối, chống trừ hai lần). |
| `notification` · `vn.ishare.notification.service` (L7 `service`) | `NotificationService` / `NotificationServiceImpl`, `NotificationQueryService`, `MuteService` | Lưu thông báo (`NEW_COMMENT`, `REPLY`, `MENTION`, `COMMENT_HIDDEN`, `WARNING_ISSUED`), kiểm `isPostMuted` (không chặn `MENTION`), kiểm sự tồn tại thông báo xử lý cho đường xem lại `SCR-M04-02`, đẩy SSE sau commit. |
| `workflow` · `vn.ishare.workflow` (Điều phối) | `ContentWorkflowController`, `ContentWorkflowService` / `ContentWorkflowServiceImpl`, `CommentScanJob` | Điểm vào duy nhất cho `POST /posts/{id}/comments`, `PATCH /comments/{id}`, `DELETE /comments/{id}`, `GET /comments/{id}` và job 30s `CommentScanJob`; quản lý ranh giới `@Transactional` / `TransactionTemplate` và đẩy SSE sau commit. |

#### Ánh xạ thao tác phân tích sang phương thức Backend và truy xuất dữ liệu

| Thao tác phân tích | Lớp khai báo và phương thức | Đầu vào có kiểu và nguồn | Kiểu trả về và ý nghĩa | Mục đích, nơi gọi, truy vấn/khóa và lỗi chính |
|---|---|---|---|---|
| `A01` | `CommentController.list(postId, sort, cursor)` → `CommentService.list(postId, sort, viewerId, cursor)` | `long postId` (path), `CommentSort sort` (query, mặc định `TOP`), `Long viewerId` (`CurrentUser.viewerIdOrNull()`), `String cursor` (query, nullable) | `CursorPage<CommentView>` (`items`, `nextCursor`) | Gọi `PostRepository.findById(postId)` + `PostQueryService.canView(postId, viewerId)` (nếu bài thuộc nhóm: kiểm `FeatureSwitchService.requireOn(GROUP_ENABLED, currentUser)`). Truy vấn gốc hiển thị hoặc còn ≥ 1 trả lời bình thường bằng `CommentRepository.findRootPageByTop/Newest/Oldest(...)` (limit `size + 1`), tải theo lô trả lời `findVisibleRepliesByParentIds(rootIds)` (xếp `publishedAt ASC, id ASC`), tải đích trích dẫn `findAllById(repliedToIds)`, tải `UpvoteRepository` (số upvote + đã upvote của `viewerId`), tải tác giả theo lô `UserQueryService.findSummaries(authorIds)` + `publicAuthor`. Lỗi: `404 NOT_FOUND` (không thấy bài), `403 FEATURE_DISABLED` (cờ Group tắt với non-Admin), `400 VALIDATION_FAILED` (cursor sai định dạng). |
| `A02` / `A03` | `ContentWorkflowController.createComment(postId, req)` → `ContentWorkflowService.createComment(authorId, postId, req)` → `CommentService.create(authorId, postId, replyToCommentId, content)` | `long authorId` (`CurrentUser.require().id()`), `long postId` (path), `Long replyToCommentId` (body, `null` = gốc, khác `null` = trả lời), `String content` (body, JSON Tiptap) | `CommentCreatedResponse` (`comment: CommentView`, `commentCount: int`) *(đề xuất thiết kế)* | Không `@Transactional` ở điểm vào workflow; mở giao dịch qua `TransactionTemplate`: (1) tải `Post`, kiểm `GROUP_ENABLED` nếu có `groupId`, kiểm `canView`, `lockLevel == NONE` → `403 POST_LOCKED`, `UserQueryService.getRestriction(authorId).canComment()` → `403 COMMENTING_RESTRICTED`, `GroupPostPolicy.canComment` → `403 FORBIDDEN`; (2) nếu `replyToCommentId != null`, tải đích qua `CommentRepository.findById(replyToCommentId)`, kiểm thuộc cùng `postId`, `!target.isDeleted()`, `target.getModState() == NORMAL` → `404`/`409 CONFLICT`, tính `parent = target.isRoot() ? target : target.getParentComment()`; (3) kiểm `ContentDocument.plainText(content)` không rỗng & `wordCount <= 1000` → `400 VALIDATION_FAILED`; (4) `CommentRepository.save(Comment.createRoot/createReply(...))` với `modState = NORMAL`, **không gọi AI**; (5) `MentionService.sync(COMMENT, commentId, authorId, content)` → tập `newMentionedIds`; (6) `NotificationService.notify(...)` (`NEW_COMMENT` cho tác giả bài nếu không mute & khác `authorId`, `REPLY` cho tác giả đích nếu không mute & khác `authorId`, `MENTION` luôn gửi trừ chính `authorId`). Sau commit: đẩy SSE `notification.created` + `notification.unread-count`. |
| `A04` | `ContentWorkflowController.editComment(commentId, req)` → `ContentWorkflowService.editComment(authorId, commentId, content)` → `CommentService.edit(authorId, commentId, content)` | `long authorId` (principal), `long commentId` (path), `String content` (body, JSON Tiptap) | `CommentView` (kèm `edited = true`, `editedAt`) | Trong giao dịch: `CommentRepository.findByIdForUpdate(commentId)` (khóa hàng chống xung đột sửa/xóa/quét đồng thời); kiểm tồn tại (`404`), kiểm `comment.authorId == authorId` (`403 FORBIDDEN`), kiểm `!isDeleted() && modState == NORMAL` (`409 CONFLICT`), tải `Post`, kiểm `GROUP_ENABLED` nếu bài nhóm, kiểm `post.lockLevel == NONE` (`403 POST_LOCKED`), kiểm `GroupPostPolicy.canEditOwnContent(authorId, groupId)` (`403 FORBIDDEN` khi rời nhóm Private); **không** chặn `HEAVY`; kiểm rỗng & `≤ 1000` từ (`400 VALIDATION_FAILED`); gọi `comment.edit(content, clock.instant())` (đặt `editedAt = now`, dẫn xuất `isScannedCurrent()` tự thành `false`, giữ `publishedAt`/`modState`/vị trí); gọi `MentionService.sync` → thông báo `MENTION` cho người mới được nhắc. Sau commit đẩy SSE thông báo nếu có mention mới. |
| `A05` | `ContentWorkflowController.deleteComment(commentId)` → `ContentWorkflowService.deleteComment(authorId, commentId)` → `CommentService.delete(authorId, commentId)` | `long authorId` (principal), `long commentId` (path) | `CommentDeletedResponse` (`commentId`, `retainedAsPlaceholder: boolean`, `rootPlaceholderRemoved: boolean`, `commentCount: int`) *(đề xuất thiết kế; hoặc `200`/`204` theo §6.2)* | Trong giao dịch: `CommentRepository.findByIdForUpdate(commentId)`; kiểm tồn tại (`404`), `authorId` (`403`), `!isDeleted()` (`409 CONFLICT`), `modState == NORMAL` (`409 CONFLICT`), kiểm `GROUP_ENABLED` và `GroupPostPolicy.canEditOwnContent` nếu bài nhóm (`403 FORBIDDEN`); **không** chặn `post.lockLevel` hay `HEAVY` (`FR-M04-05.08–.09`); gọi `comment.markDeleted(clock.instant())` (giữ nguyên `content`); kiểm tra xem còn trả lời hiển thị bình thường không để xác định `retainedAsPlaceholder` / `rootPlaceholderRemoved`; gọi `PointsService.deductForContent(COMMENT, commentId, authorId)` (cập nhật có điều kiện `is_points_deducted = true` qua `PostModerationService.markPointsDeducted`, chống trừ hai lần). |
| `A06` | `ContentWorkflowController.getCommentForReview(commentId)` → `ContentWorkflowService.getCommentForAuthorReview(viewerId, commentId)` | `long viewerId` (principal), `long commentId` (path) | `CommentAuthorReviewView` (`commentId`, `postId`, `postTitle`, `content`, `publishedAt`, `modState`, `deletedAt`, `reviewContextKind`, `actionSummary`, `moderationReason`, `actionAt`) | Giao dịch chỉ đọc (`@Transactional(readOnly = true)`): tải `Comment` + `Post`; kiểm `comment.authorId == viewerId` (`403 FORBIDDEN`); kiểm `comment.modState == HIDDEN \|\| comment.isDeleted()` và đối chiếu qua `NotificationQueryService.hasAuthorReviewNotification(viewerId, commentId)` hoặc `CommentReviewContextService.findAuthorReviewContext(viewerId, commentId)` (từ `report_cases` / `appeals` thuộc chính tác giả) → nếu không có ngữ cảnh hợp lệ trả `403 FORBIDDEN` (`SC-M04-006/E4`). Tuyệt đối chỉ map lý do xử lý công khai cho người vi phạm, **không đọc/trả** bất kỳ trường nào của `reports` (người báo cáo, lý do chọn, mô tả, bằng chứng). |
| `A07` | `CommentScanJob.runOnce()` → `CommentScanService.pickThreads(BATCH)` → `CommentScanService.callAi(candidate)` → `ContentWorkflowService.applyCommentScan(candidate, call)` | Lịch `@Scheduled(fixedDelay = 30_000)`; `BATCH` (đề xuất: 20 luồng/lượt) | `void` (ghi DB + đẩy SSE sau commit cho từng ứng viên đã xử lý) | Không đặt `@Transactional` trên `runOnce()`. Kiểm `AiService.isAvailable(MODERATION)` trước. `pickThreads` chạy truy vấn có chỉ mục tìm gốc có số trả lời trong cửa sổ 5 phút `>= 10` (`TBD-M08-04`) và lấy các bình luận (gốc + trả lời) bình thường, chưa xóa, `scannedAt == null \|\| scannedAt < editedAt`, loại tác giả `ADMIN`. Gọi `AiService.scan` **ngoài giao dịch**. Mở `TransactionTemplate` áp từng kết quả: khóa hàng `findByIdForUpdate`, kiểm lại `deletedAt == null && modState == NORMAL && Objects.equals(editedAt, snap.editedAt)` và vai trò DB hiện tại của tác giả `!= ADMIN`; cập nhật `scannedAt`, ẩn khi `>= 0.5`, gọi `AiFindingsService.apply`, `PointsService.deductForContent` (chỉ khi `>= 0.9`), `NotificationService.notify(COMMENT_HIDDEN)` trong cùng giao dịch. Sau commit đẩy SSE thông báo. |

### 2.4 Thực thể, ánh xạ CD/DB, giả định và phụ thuộc chờ cập nhật

#### Ánh xạ thực thể `Comment` (`CD-M04` v1.0 ↔ `DB-M04` v1.0 ↔ `vn.ishare.post.entity.Comment`)

| Thuộc tính `CD-M04` | Cột `DB-M04` (`comments`) | Kiểu Java / SQL | Tính chất và ghi chú triển khai |
|---|---|---|---|
| `id` | `id` (PK) | `Long` / `bigint` | `@Id @GeneratedValue(strategy = IDENTITY)` (`ARCH-001` §5.4). |
| `content` | `content` (`NOT NULL`) | `String` / `text` | Chuỗi JSON Tiptap tối giản (`BR-M04-01`, `≤ 1.000` từ phần chữ nhìn thấy); giữ nguyên vĩnh viễn khi xóa mềm (`BR-M04-21`). |
| `publishedAt` | `published_at` (`NOT NULL`) | `Instant` / `timestamptz` | Đặt từ `Clock.instant()` khi tạo; bất biến khi sửa (`FR-M04-04.03`). |
| `editedAt` | `edited_at` (`NULL`) | `Instant` / `timestamptz` | `null` khi chưa sửa; cập nhật `clock.instant()` mỗi lần sửa, ghi đè mốc cũ (`FR-M04-04.02`). |
| `modState` | `mod_state` (`NOT NULL`) | `CommentModState` / `varchar(30)` | `@Enumerated(EnumType.STRING)`: `NORMAL`, `HIDDEN`. Luôn khởi tạo `NORMAL` (`FR-M04-02.02`). |
| `deletedAt` | `deleted_at` (`NULL`) | `Instant` / `timestamptz` | `null` khi chưa xóa; đặt một lần khi tác giả xóa mềm, không khôi phục (`FR-M04-05.04`, `.06`). |
| `scannedAt` | `scanned_at` (`NULL`) | `Instant` / `timestamptz` | `null` khi chưa quét AI; đặt `clock.instant()` khi quét AI thành công cho nội dung hiện tại (`FR-M08-08.08`). |
| `isRemovedFromGroup` | `is_removed_from_group` (`NOT NULL`) | `boolean` / `boolean` | Mặc định `false`; Owner/Group Mod đặt `true` khi gỡ khỏi nhóm (`BR-M11-30`). |
| `isPointsDeducted` | `is_points_deducted` (`NOT NULL`) | `boolean` / `boolean` | Mặc định `false`; cập nhật có điều kiện sang `true` khi trừ điểm (trạng thái cuối, không có hoàn điểm vì bình luận không có khiếu nại). |
| `post` (`R-M04-01`) | `post_id` (FK → `posts.id`, `NOT NULL`) | `@ManyToOne(fetch = LAZY) Post` / `bigint` | Quan hệ nội bộ trong module `post`. |
| `author` (`R-M04-02`) | `author_id` (FK → `users.id`, `NOT NULL`) | `Long authorId` / `bigint` | FK xuyên module sang `user` lưu bằng `Long` (`ARCH-001` §5.4 mục 4); đọc tên/trạng thái qua `UserQueryService` hoặc JPQL join chỉ đọc. |
| `replies` (`R-M04-03`) | `parent_comment_id` (FK → `comments.id`, `NULL`) | `@ManyToOne(fetch = LAZY) Comment parentComment` / `bigint` | `null` ở bình luận gốc; ở trả lời luôn trỏ tới bình luận gốc (bảo đảm luồng 2 cấp). |
| `repliedTo` (`R-M04-04`) | `replied_to_id` (FK → `comments.id`, `NULL`) | `@ManyToOne(fetch = LAZY) Comment repliedTo` / `bigint` | `null` ở bình luận gốc; ở trả lời trỏ đích cụ thể (gốc hoặc trả lời khác cùng luồng) để dựng dòng trích dẫn lúc đọc. |
| `isDeleted`, `isEdited`, `isVisible`, `isScannedCurrent`, `upvoteCount`, `replyRate` | **Đã loại khỏi bảng** (`DB-M04` §5.1) | Phương thức dẫn xuất / truy vấn | `isDeleted = (deletedAt != null)`; `isEdited = (editedAt != null)`; `isVisible = (deletedAt == null && modState == NORMAL && !isRemovedFromGroup)`; `isScannedCurrent = (scannedAt != null && (editedAt == null \|\| !scannedAt.isBefore(editedAt)))`; `upvoteCount` đếm từ `upvotes`; `replyRate` đếm trả lời theo `parent_comment_id` trong cửa sổ trượt. |

> **Lưu ý về `ARCH-001` §5.11 đối với `is_scanned_current`:** `ARCH-001` §5.11 dòng 837 ghi mô tả ngắn *"cập nhật `edited_at`, bỏ `is_scanned_current`"*. Theo `DB-M04` §5.1, `is_scanned_current` là thuộc tính dẫn xuất (không có cột vật lý); do đó chỉ cần cập nhật `edited_at = now` là biểu thức dẫn xuất `scanned_at IS NOT NULL AND (edited_at IS NULL OR scanned_at >= edited_at)` tự động trở về `false` mà không cần sửa `scanned_at` hay thêm cột.

#### Tham chiếu sơ đồ lớp chi tiết và báo cáo

- Biểu đồ lớp phía Client đầy đủ (thuộc tính hiển thị + trạng thái ẩn nằm trong từng lớp UML): xem [detail.md — Biểu đồ lớp phía Client](detail.md#12-biểu-đồ-lớp-phía-client) (`diagrams/client-classes.svg`); phiên bản cô đọng theo 3 tầng cho báo cáo xem [report.md — 5.4.2](report.md#542-biểu-đồ-lớp) (`diagrams/M04-comment-report-client-classes.svg`).
- Biểu đồ lớp phía Server hợp nhất theo 4 layer và phân tầng module: xem [detail.md — Biểu đồ lớp phía Server](detail.md#13-biểu-đồ-lớp-phía-server) (`diagrams/server-classes.svg`); phiên bản cô đọng theo tầng cho báo cáo xem [report.md — 5.4.2](report.md#542-biểu-đồ-lớp) (`diagrams/M04-comment-report-server-classes.svg`).

#### Giả định triển khai theo SC NOTE / TBD và phụ thuộc chờ cập nhật DB/CD/ARCH

| Mã nguồn / Phụ thuộc | Mô tả khoảng trống hoặc sai lệch | Quyết định thiết kế áp dụng và hành vi chịu ảnh hưởng |
|---|---|---|
| `NOTE-M04-01` | Câu chữ HMI chính thức của nhãn trạng thái trên đường xem lại `SCR-M04-02` chưa chốt trong FR. | Dùng đúng câu chữ đã chốt trên artboard `SCR-M04-02` (`"Bị ẩn"`, `"Đã xóa"`, `"Bình luận bị ẩn không khiếu nại được. Bạn vẫn xem lại nội dung tại đây."`), đi qua khóa i18n để dễ chỉnh. |
| `NOTE-M04-02` | Phân biệt hai chuỗi thay thế bắt buộc: gốc là `"[Bình luận đã bị xóa]"`, dòng trích dẫn là `"trả lời [bình luận đã bị xóa]"`. | Khớp tuyệt đối với `FR-M04-01.07–.08` và `downstream-changes.md` §4 (`H29`): backend trả cờ `placeholder: true` (với `content: null`) và `repliedTo: { deleted: true }`; frontend dựng đúng hai chuỗi qua khóa i18n tương ứng. |
| `NOTE-M04-03` | Cách cắt dòng trích dẫn 1 dòng và hành vi lỗi mạng không được định nghĩa số ký tự cứng trong FR. | Backend trích phần đầu văn bản thuần (ví dụ ≤ 200 ký tự để tránh payload lớn, đánh dấu `(đề xuất thiết kế)`), frontend cắt vừa 1 dòng bằng CSS `white-space: nowrap; overflow: hidden; text-overflow: ellipsis` không cố định số ký tự; lỗi mạng giữ nguyên nội dung trong trình soạn và hiện `Toast`/`InlineAlert`, không tự động gửi lại ngầm tránh nhân đôi bình luận. |
| `TBD-M08-04` | Ngưỡng tốc độ kích hoạt quét AI luồng bình luận chưa chốt chính thức (giá trị tạm: **10 trả lời trong 5 phút**). | Khai báo hằng số có tên (`REPLY_RATE_THRESHOLD = 10`, `REPLY_RATE_WINDOW = Duration.ofMinutes(5)`) trong `CommentScanServiceImpl` theo `DEC-090` để dễ hiệu chỉnh khi chốt. |
| **Phụ thuộc chỉ mục DB** (`ARCH-001` §5.21, `DB-M04`) | `DB-M04` v1.0 chưa định nghĩa chỉ mục cho truy vấn phân trang bình luận và job quét tốc độ 30 giây. | Cần bổ sung trong migration chỉ mục (`ARCH-001` §5.21): `idx_comments_post_parent_pub(post_id, parent_comment_id, published_at, id)`, `idx_comments_parent_pub(parent_comment_id, published_at) WHERE parent_comment_id IS NOT NULL`, và `idx_comments_unscanned(parent_comment_id, scanned_at, edited_at) WHERE deleted_at IS NULL AND mod_state = 'NORMAL'`. |
| **Phụ thuộc `CD-M04` & `downstream-changes.md` §2** | Bảng đầu `CD-M04.md` ghi `"Bản nháp 0.1"` lệch front matter `"Đã chốt 1.0"`; `DB-M03` còn chờ các cột v0.5 (`rescan_requested_at`, `inactive_tag_text`) dù M04 chỉ đọc `posts.lock_level`, `posts.locked_by`, `posts.publish_state`, `posts.mod_state`, `posts.group_id`. | Không chặn M04; ghi nhận để đồng bộ trong đợt cập nhật `CD-M04` và `DB-M03`. |
| **Xung đột SC–ARCH #1 (`SC-M04-006/E4` vs `ARCH-001` §5.11)** | `ARCH-001` §5.11 liệt kê `GET /api/v1/comments/{id}` (`SCR-M04-02`) thuộc `post` (tầng 4), nhưng `SC-M04-006/M2, E1, E2, E4` và `SCR-M04-02` yêu cầu kiểm tra sự tồn tại ngữ cảnh thông báo (`notification`, tầng 7) hoặc khiếu nại/vụ báo cáo (`administration`, tầng 6) và hiển thị lý do/kết quả xử lý. `post` tầng 4 không được import tầng 6–7 (`ARCH-001` §5.2). | **Quyết định theo SC + tuân thủ §5.2:** Chuyển đường `GET /api/v1/comments/{id}` vào `ContentWorkflowController` → `ContentWorkflowService.getCommentForAuthorReview(...)` (lớp `workflow` nằm trên `post`, `administration`, `notification`) và đề xuất bổ sung `CommentReviewContextService` (tại `administration`) cùng `NotificationQueryService.hasAuthorReviewNotification` (tại `notification`) vào `ARCH-001` §5.15, §5.17, §5.19. |
| **Lệch nội bộ ARCH #2 (`ARCH-001` §5.11 dòng 837 vs dòng 838 & §5.20)** | Dòng 837 của `ARCH-001` §5.11 còn giữ cụm từ v0.4 *"trả kết quả cho workflow (thông báo, mention, đếm tốc độ)"* trên `CommentService.create`, trong khi dòng 838 và §5.5/§5.20 đã chốt v0.5 là request đăng bình luận **không làm gì** cho đếm tốc độ hay quét AI (`CommentScanJob` 30s tự truy vấn DB). | **Quyết định theo ARCH v0.5 §5.5, §5.11 dòng 838, §5.20:** Request `POST /posts/{id}/comments` chỉ lưu bình luận, đồng bộ mention và gửi thông báo; bỏ cụm *"đếm tốc độ"* khỏi hợp đồng đồng bộ của `create` và giao hoàn toàn cho `CommentScanJob`. |
