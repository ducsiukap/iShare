# Quy ước của skill designing-ui

[Vietnamese Doc]

Tệp này là quy ước chung cho mọi bước. Bước nào cần quy ước nào sẽ dẫn về mục tương ứng ở đây.

## 1. Nhánh và nguồn

- Làm trên nhánh `docs/ui-design`, tách từ `docs/all-data` (= `main` + `docs/use-case` + `docs/scenario` +
  `docs/entity-class-design`).
- Nguồn chức năng: `docs/specs/fr/`, `docs/specs/us/`, `docs/specs/scenarios/`; trường dữ liệu:
  `.agents/.claude/system_analysis/output/data-model/db/`. Chi tiết: `INPUTS.md`.

## 2. Nơi lưu

```
.agents/.claude/design/
├── output/                         ← tài liệu thiết kế (bản làm việc, được commit)
│   ├── PRODUCT.md                  ← bước 1
│   ├── DESIGN.md                   ← trạng thái quy trình + mọi quyết định thiết kế (từ bước 1, bổ sung dần)
│   ├── moodboard.md                ← bước 2
│   ├── moodboard/                  ← ảnh reference người dùng đưa hoặc tự chụp (đặt tên R-nn-<mô-tả>.png)
│   ├── screen-inventory.md         ← bước 4
│   ├── flows.md                    ← bước 5
│   ├── tokens/                     ← bước 6
│   │   ├── tokens.json             ← nguồn sự thật của tokens (định dạng Design System của Claude Design)
│   │   ├── contrast-pairs.csv      ← các cặp chữ/nền phải đạt tương phản
│   │   ├── tokens.css              ← sinh bằng export_tokens.py (không sửa tay)
│   │   └── tokens.dtcg.json        ← sinh bằng export_tokens.py (không sửa tay)
│   ├── qa/                         ← QA-dot-A.md … QA-dot-E.md (bước 7), QA-final.md (bước 8)
│   └── handoff/                    ← UI-KIT.md, routes.md (bước 9)
└── canvas/                         ← bản sao các canvas Claude Design (để chạy tool và lưu lịch sử)
    ├── kham-pha/project/…          ← canvas "iShare — Khám phá" (bước 3, 5)
    ├── giao-dien/project/…         ← canvas "iShare — Giao diện" (bước 7)
    └── design-system/project/…     ← bản sao các tệp của "iShare Design System" (bước 6)
```

- Bản sao canvas giữ đúng đường dẫn trong canvas (`project/canvas.json`, `project/<artboard>.dc.html`). Khi file tool
  của agent ghi thẳng được vào repo thì dùng `canvas/<tên>/` làm thư mục gốc khi gửi lên canvas; khi không (agent chạy
  trên máy khác repo), viết ở thư mục tạm, gửi lên canvas, rồi chép bản đã gửi về `canvas/<tên>/`.
- Người dùng sửa tay trên canvas → lần sau đọc lại tệp từ canvas trước khi sửa, rồi cập nhật bản sao.
- Sau nghiệm thu (bước 9), bản chốt được chép sang `docs/specs/design/` (giữ cấu trúc `output/`, không chép `canvas/`).
- Ảnh và tệp lớn (> 5 MB) không commit; ghi link.

## 3. Mã và tên

| Mã | Dùng cho | Ví dụ |
|---|---|---|
| `SCR-Mxx-nn` | Màn hình của module Mxx | `SCR-M03-02` (Chi tiết bài viết) |
| `SCR-SHARED-nn` | Khung và màn hình dùng chung | `SCR-SHARED-01` (khung ứng dụng: header, điều hướng) |
| `DD-UI-nn` | Quyết định thiết kế trong `DESIGN.md` | `DD-UI-07` (điều hướng dưới trên mobile) |
| `R-nn` | Reference trong `moodboard.md` | `R-04` |
| `AP-xx` | Anti-pattern (`ANTI-PATTERNS.md`); `AP-P-nn` là điều cần tránh riêng của dự án (từ moodboard) | `AP-03`, `AP-P-02` |
| `QF-xx` | Mục sàn chất lượng (`QUALITY-FLOOR.md`) | `QF-04` |
| `QA-<đợt>-nn` | Lỗi trong báo cáo QA | `QA-B-03`, `QA-F-12` (QA-final) |
| Đợt `A`–`E` | Nhóm màn hình vẽ hi-fi ở bước 7 (chốt ở bước 4) | `A` |

**Tên artboard** (tệp `.dc.html`): `<mã màn hình>--<trạng thái>--<thiết bị>[--dark].dc.html`, ví dụ
`SCR-M03-02--default--desktop.dc.html`, `SCR-M03-02--empty--mobile.dc.html`, `SCR-M03-02--default--desktop--dark.dc.html`
(bản theme tối; không ghi gì là theme sáng). Trạng thái lấy từ mục 4; thiết bị là
`desktop` hoặc `mobile`. Artboard không thuộc màn hình nào (hướng thẩm mỹ, font test, wireframe) đặt tên
tên bắt đầu bằng loại (không bắt đầu bằng `SCR-`), ví dụ `huong-1--chi-tiet-bai--desktop.dc.html` (bước 3),
`font-test.dc.html`, `wf--dang-ky--SCR-M01-01--mobile.dc.html` (bước 5: `wf--<luồng>--<mã màn hình>--<thiết bị>`).
Chỉ dùng chữ không dấu, số, `-`, `.`; không khoảng trắng.

**Tên canvas và design system:** "iShare — Khám phá", "iShare — Giao diện", "iShare Design System". File Figma:
"iShare — UI", một page mỗi đợt.

**Kích thước artboard:** màn hình ứng dụng là trang co giãn (PAGE trong type Design): desktop rộng 1440, mobile rộng
390. Desktop bắt buộc cho mọi màn hình; mobile chỉ khi `PRODUCT.md` mục 3 có hỗ trợ điện thoại, cho màn hình mà
`screen-inventory.md` đánh dấu `mobile`. Bản tối (`--dark`) khi `PRODUCT.md` có dark mode, theo phạm vi chốt ở bước 4
(toàn bộ hay màn hình đại diện).

## 4. Từ vựng trạng thái (slug dùng trong `screen-inventory.md` và tên artboard)

| Slug | Nghĩa | Nguồn thường gặp |
|---|---|---|
| `default` | Có dữ liệu bình thường | Luồng chính SC (M1…) |
| `loading` | Đang tải (skeleton, không spinner che toàn trang) | QF-15 |
| `empty` | Chưa có dữ liệu lần đầu | QF-15 |
| `no-result` | Lọc/tìm không ra kết quả | M06, bộ lọc |
| `error` | Lỗi mạng hoặc máy chủ, có cách thử lại | QF-15 |
| `forbidden` | Không có quyền xem/làm | Nhánh E của SC |
| `not-found` | Nội dung không tồn tại hoặc đã bị xóa hẳn | Nhánh E của SC |
| `long` | Nội dung cực dài: tiêu đề tối đa, tên dài, nhiều tag, công thức/bảng rộng | QF-13, QF-14 |
| `validation` | Form có lỗi nhập | Nhánh E của SC |
| `pending` | Chờ duyệt (bài, thành viên nhóm, yêu cầu) | M03, M08, M11 |
| `rejected` | Bị từ chối | M03, M08 |
| `flagged` | Bị AI/hệ thống gắn cờ | M08, M13 |
| `hidden` | Bị ẩn (tự ẩn hoặc Mod ẩn) | M03, M04, M08 |
| `locked` | Bị khóa (bài, bình luận, nhóm) | M03, M08 |
| `deleted` | Đã xóa mềm / tombstone | M03, M04 |
| `warned` | Tài khoản đang bị cảnh cáo | M08 |
| `banned` | Tài khoản bị ban / màn hình khóa | M01, M08, M09 |
| `maintenance` | Hệ thống bảo trì | M10 |
| `anonymous` | Hiển thị ẩn danh | M11 |
| `owner` / `visitor` | Cùng màn hình nhìn từ chủ sở hữu / người khác | M02 |
| `guest` | Người chưa đăng nhập | ACT-001 |
| `mod` / `admin` | Cùng màn hình nhìn từ Mod / Admin | ACT-003 |
| `expired` | Liên kết, mã hoặc đề xuất đã hết hạn | FR-M01-02, FR-M01-09, FR-M01-11, FR-M10-03 |
| `paused` | Chức năng đang tạm dừng (tạm dừng đăng ký) | FR-M10-11 |
| `submitted` | Đã gửi xong, chờ bước sau ở nơi khác (email, người xét) | FR-M01-09, FR-M08-01, FR-M09-01 |
| `guest-group` | Guest chọn tab Nhóm | SCR-M14-01 (audit 2026-12-05) |
| `empty-following` | Tab Đang theo dõi: đã theo dõi nhưng chưa có bài | SCR-M14-01 (audit 2026-12-05) |
| `empty-group` | Tab Nhóm: chưa tham gia nhóm nào | SCR-M14-01 (audit 2026-12-05) |
| `empty-group-joined` | Tab Nhóm: đã tham gia nhưng các nhóm chưa có bài | SCR-M14-01 (audit 2026-12-05) |
| `trending-topics` | Thịnh hành › Chủ đề: dòng TrendingRow (hạng, tên, điểm) | SCR-M14-01 (audit 2026-12-05) |
| `menu` | Người đọc mở menu: công tắc Tắt thông báo cho bài này (đang tắt) | SCR-M03-02, SCR-M11-03 (audit 2026-12-05) |
| `menu-muted` | Người đọc đã bật Tắt thông báo cho bài này | SCR-M03-02 (audit 2026-12-05) |
| `scanning` | Tác giả vừa gửi, bài đang được kiểm duyệt (C1) | SCR-M03-02 (audit 2026-12-05) |
| `rejected-ai` | Tác giả xem bài bị AI tự từ chối: nhóm vi phạm, Sửa bài, Khiếu nại | SCR-M03-02, SCR-M03-01 (audit 2026-12-05) |
| `mod-hidden` | Tác giả xem bài bị Mod ẩn: không sửa, không hiện lại, chỉ khiếu nại | SCR-M03-02 (audit 2026-12-05) |
| `review` | Chỉ đọc, mở từ thông báo kết quả xử lý hoặc khiếu nại | SCR-M03-02 (audit 2026-12-05) |
| `review-deleted` | Bài đã xóa hẳn, mở từ khiếu nại | SCR-M03-02 (audit 2026-12-05) |
| `owner-self-locked` | Tác giả đã tự khóa bình luận: menu có Mở khóa bình luận | SCR-M03-02 (audit 2026-12-05) |
| `owner-mod-locked` | Mod đã khóa: tác giả không mở khóa hay đổi mức được | SCR-M03-02 (audit 2026-12-05) |
| `locked-full` | Mod khóa toàn bộ: tắt upvote bài và bình luận, tắt bình chọn; vẫn Lưu, Báo cáo | SCR-M03-02, SCR-M04-01 (audit 2026-12-05) |
| `voted` | Đã bình chọn, poll còn mở: xem kết quả, Đổi phiếu, Bỏ chọn | SCR-M03-02 (audit 2026-12-05) |
| `poll-closed` | Poll đã kết thúc: kết quả phần trăm cho mọi người | SCR-M03-02 (audit 2026-12-05) |
| `results-visible` | Chưa bình chọn, tác giả bật hiện kết quả trước khi bình chọn | SCR-M03-02 (audit 2026-12-05) |
| `group-mod` | Owner/Group Mod mở menu: Gỡ khỏi nhóm | SCR-M03-02 (audit 2026-12-05) |
| `tag-disabled` | Phần chữ của Tag đang bị vô hiệu hóa hiện như chữ thường, không thành Tag | SCR-M03-02, SCR-M03-01 (audit 2026-12-05) |
| `menu-own` | Menu trên bình luận của mình: Sửa, Xóa | SCR-M04-01 (audit 2026-12-05) |
| `menu-other` | Menu trên bình luận của người khác: Báo cáo (bình luận của Admin thì không có) | SCR-M04-01 (audit 2026-12-05) |
| `menu-mod` | Mod mở menu bình luận: Ẩn bình luận, Báo cáo | SCR-M04-01 (audit 2026-12-05) |
| `menu-group-mod` | Owner/Group Mod của nhóm mở menu: Gỡ khỏi nhóm (không khiếu nại được) | SCR-M04-01 (audit 2026-12-05) |
| `editing` | Đang sửa bình luận của mình: trình soạn, đếm từ, Lưu, Hủy | SCR-M04-01 (audit 2026-12-05) |
| `replying` | Đang trả lời một bình luận; dấu [Bình luận đã bị xóa] không có nút Trả lời | SCR-M04-01 (audit 2026-12-05) |
| `topic-suggested` | AI gợi ý Chủ đề: tối đa 3 Chủ đề đã chọn sẵn, bỏ chọn được | SCR-M03-01 (audit 2026-12-05) |
| `topic-too-short` | Gợi ý Chủ đề khi tiêu đề và nội dung dưới 20 từ | SCR-M03-01 (audit 2026-12-05) |
| `topic-stale` | Gợi ý Chủ đề đã cũ sau khi sửa chữ: cảnh báo nhẹ, Gợi ý lại, vẫn gửi được | SCR-M03-01 (audit 2026-12-05) |
| `topic-rate-limited` | Yêu cầu gợi ý Chủ đề lần thứ 11 trong 60 giây bị từ chối | SCR-M03-01 (audit 2026-12-05) |
| `validation-attach-tag` | Lỗi tệp đính kèm (định dạng, dung lượng, số lượng) và lỗi Tag | SCR-M03-01 (audit 2026-12-05) |
| `validation-draft` | Lưu nháp khi chưa có tiêu đề, nội dung, bình chọn hay tệp | SCR-M03-01 (audit 2026-12-05) |
| `owner-deleted` | Tab Đã xóa (bài còn hạn khôi phục) | SCR-M02-01 (audit 2026-12-05) |
| `owner-bookmark-empty` | Tab Bookmark chưa có bài | SCR-M02-01 (audit 2026-12-05) |
| `banned-following` | Tài khoản đang bị ban, người xem đang theo dõi (bỏ theo dõi được) | SCR-M02-01 (audit 2026-12-05) |
| `validation-taken` | Username đã có người dùng (kể cả tài khoản đã xóa), thiếu tên hiển thị | SCR-M02-03 (audit 2026-12-05) |
| `validation-name` | Tên hiển thị quá 50 ký tự | SCR-M02-03, SCR-M16-03 (audit 2026-12-05) |
| `validation-chars` | Tên hiển thị có ký tự không được dùng | SCR-M02-03 (audit 2026-12-05) |
| `empty-all` | Tab Tháng, lọc Tất cả, bảng rỗng (không gợi ý đổi Lớp) | SCR-M12-01 (audit 2026-12-05) |
| `before-first-close` | Tab Tuần trước lần chốt tuần đầu tiên: trạng thái rỗng chung (quyết định 2026-12-05 #6) | SCR-M12-01 (audit 2026-12-05) |
| `load-more-blocked` | Cờ Gamification tắt giữa lúc cuộn: giữ các dòng đã tải, lô tiếp bị từ chối | SCR-M12-01 (audit 2026-12-05) |
| `appeal-pending` | Đã gửi khiếu nại lệnh ban, đang chờ xét | SCR-SHARED-05 (audit 2026-12-05) |
| `appeal-rejected` | Khiếu nại lệnh ban bị từ chối | SCR-SHARED-05 (audit 2026-12-05) |
| `appeal-expired` | Hết hạn khiếu nại: ẩn thời gian và nút khiếu nại | SCR-SHARED-05 (audit 2026-12-05) |
| `disable-dialog` | Hộp thoại vô hiệu hóa, lý do không bắt buộc | SCR-M05-04 (audit 2026-12-05) |
| `disable-busy` | Đang vô hiệu hóa | SCR-M05-04 (audit 2026-12-05) |
| `disable-error` | Vô hiệu hóa lỗi | SCR-M05-04 (audit 2026-12-05) |
| `validation-image` | Ảnh bằng chứng sai định dạng, quá 5 MB, quá 3 ảnh | SCR-M08-01 (audit 2026-12-05) |
| `group` | 4 lý do của nhóm (BR-M08-02) | SCR-M08-01 (audit 2026-12-05) |
| `held-by-other` | Mod khác đang giữ: xem chỉ đọc, Nhận xử lý tắt (vụ về chính mình hoặc về Mod khác: SCR-SHARED-04 not-found) | SCR-M08-03 (audit 2026-12-05) |
| `released` | Vụ tự nhả trong lúc đang xem: thao tác bị từ chối, phải nhận lại | SCR-M08-03, SCR-M09-04 (audit 2026-12-05) |
| `concluded` | Đã kết luận: chỉ đọc | SCR-M08-03, SCR-M09-04 (audit 2026-12-05) |
| `flagged-comment` | Bình luận bị AI ẩn chờ xét | SCR-M08-03 (audit 2026-12-05) |
| `target-comment` | Đối tượng là bình luận | SCR-M08-03 (audit 2026-12-05) |
| `target-user` | Đối tượng là người dùng: chỉ Cảnh cáo, Ban | SCR-M08-03 (audit 2026-12-05) |
| `target-group` | Đối tượng là nhóm (Owner là người bị báo cáo): Ẩn nhóm, Khóa nhóm | SCR-M08-03 (audit 2026-12-05) |
| `target-group-locked` | Nhóm đã Bị khóa: chỉ còn Ẩn nhóm | SCR-M08-03 (audit 2026-12-05) |
| `target-anonymous` | Bài ẩn danh hoặc tác giả DEACTIVATED: Mod thấy danh tính thật | SCR-M08-03 (audit 2026-12-05) |
| `ban-required` | Có yêu cầu ban (BAN_REQUIRED): ban trước rồi mới kết luận Có xử lý | SCR-M08-03 (audit 2026-12-05) |
| `ban-active` | Người vi phạm đang có ban hiệu lực: Ban tắt | SCR-M08-03 (audit 2026-12-05) |
| `target-mod` | Người vi phạm là Mod, người xử lý là Mod: Cảnh cáo, Ban tắt | SCR-M08-03, SCR-M10-02 (audit 2026-12-05) |
| `target-admin` | Người vi phạm là Admin: không cảnh cáo, không ban | SCR-M08-03 (audit 2026-12-05) |
| `warn` | Nhập lý do | SCR-M08-04 (audit 2026-12-05) |
| `conclude` | Có xử lý hoặc Bác bỏ, nhập lý do | SCR-M08-04 (audit 2026-12-05) |
| `active` | Không có ban đang hiệu lực | SCR-M08-07 (audit 2026-12-05) |
| `unban-confirm` | Xác nhận gỡ ban | SCR-M08-07 (audit 2026-12-05) |
| `remove-warning-confirm` | Xác nhận bỏ cảnh cáo AI | SCR-M08-07 (audit 2026-12-05) |
| `detail` | Ngăn phải chi tiết một dòng | SCR-M08-06 (audit 2026-12-05) |
| `post` | Gửi khiếu nại bài bị gỡ | SCR-M09-01 (audit 2026-12-05) |
| `ai-rejected` | Một khiếu nại cho cả hai | SCR-M09-01 (audit 2026-12-05) |
| `accepted` | Được chấp nhận, có lý do | SCR-M09-02 (audit 2026-12-05) |
| `by-mod` | Xử lý do Mod khác ra: người ra, lý do, lúc, link Xem thao tác | SCR-M09-04 (audit 2026-12-05) |
| `consequence-group` | Bài thuộc nhóm: Chấp nhận đưa bài qua cổng duyệt của nhóm | SCR-M09-04 (audit 2026-12-05) |
| `consequence-resubmitted` | Tác giả đã gửi lại bài: Chấp nhận chỉ lật cảnh cáo AI | SCR-M09-04 (audit 2026-12-05) |
| `content-deleted` | Nội dung liên quan đã bị xóa hoặc tự ẩn: xem bản lưu | SCR-M09-04 (audit 2026-12-05) |
| `held` | Mod khác đang giữ: chỉ đọc, Nhận xử lý tắt | SCR-M09-04, SCR-M11-10 (audit 2026-12-05) |
| `target-admin-by-root` | ADMIN gốc xem một Admin | SCR-M10-02 (audit 2026-12-05) |
| `validation-empty` | Nội dung trống hoặc chỉ có khoảng trắng | SCR-M10-05, SCR-M16-02 (audit 2026-12-05) |
| `no-feedback` | Có số liệu nhưng chưa có phản hồi gợi ý Chủ đề | SCR-M15-02 (audit 2026-12-05) |
| `answered` | Đề xuất đã chọn: chỉ còn nhãn Đã chấp nhận / Đã từ chối | SCR-M07-01, SCR-M07-02 (audit 2026-12-05) |
| `superseded` | Đề xuất cũ bị đề xuất mới thay: không còn nút, không có nhãn | SCR-M07-01, SCR-M07-02 (audit 2026-12-05) |
| `invalid` | Bấm Chấp nhận nhưng hệ thống từ chối: đề xuất không còn hiệu lực, hai nút tắt | SCR-M07-02 (audit 2026-12-05) |
| `invite-link` | Mở qua lời mời hoặc link mời khi chưa là thành viên: chỉ tên, mô tả (mở không qua lời mời: SCR-SHARED-04 not-found) | SCR-M11-03, SCR-M16-04 (audit 2026-12-05) |
| `locked-owner` | Nhóm bị khóa (Owner): không rời nhóm, không quản trị | SCR-M11-03 (audit 2026-12-05) |
| `owner-last` | Owner là thành viên duy nhất: cảnh báo nhóm bị xóa | SCR-M11-09 (audit 2026-12-05) |
| `recall-menu` | Menu trên tin của mình: Thu hồi (trong 5 phút) | SCR-M16-02 (audit 2026-12-05) |
| `recall-expired` | Quá 5 phút: Thu hồi tắt | SCR-M16-02 (audit 2026-12-05) |
| `senders` | Tin của tài khoản đã xóa và tài khoản đang vô hiệu hóa | SCR-M16-02 (audit 2026-12-05) |
| `deleted-account` | Cuộc trò chuyện 1-1 với tài khoản đã xóa: tin giữ nguyên, không gửi được | SCR-M16-02 (audit 2026-12-05) |
| `removed` | Bị Admin nhóm chat xóa khỏi nhóm (khác với tự rời), chỉ đọc tới lúc đó | SCR-M16-02 (audit 2026-12-05) |
| `validation-long` | Tin dài hơn 1.000 từ | SCR-M16-02 (audit 2026-12-05) |
| `validation-max` | Quá 100 người | SCR-M16-03 (audit 2026-12-05) |
| `validation-user` | Chọn người đang bị ban, vô hiệu hóa hoặc đã xóa | SCR-M16-03, SCR-M16-06 (audit 2026-12-05) |
| `transfer` | Admin nhóm chat chuyển quyền cho một Member | SCR-M16-04 (audit 2026-12-05) |
| `leave-admin` | Admin nhóm chat rời nhóm: chọn người nhận quyền trước | SCR-M16-04 (audit 2026-12-05) |
| `full` | Nhóm chat đã đủ 100 thành viên | SCR-M16-05, SCR-M16-06 (audit 2026-12-05) |
| `member` | Người mở đã là thành viên | SCR-M16-05 (audit 2026-12-05) |
| `google-consent` | Đồng ý chính sách trước khi tạo tài khoản | SCR-M01-01, SCR-M01-04 (audit 2026-12-05) |
| `cooldown` | Chưa đủ 60 giây để gửi lại | SCR-M01-02 (audit 2026-12-05) |
| `used` | Liên kết đã được dùng | SCR-M01-02 (audit 2026-12-05) |
| `replaced` | Liên kết đã bị thay bằng liên kết mới | SCR-M01-02 (audit 2026-12-05) |
| `wrong-credentials` | Sai email hoặc mật khẩu (kể cả email của tài khoản đã xóa) | SCR-M01-04 (audit 2026-12-05) |
| `deactivated` | Tài khoản đang vô hiệu hóa | SCR-M01-04, SCR-M01-05 (audit 2026-12-05) |
| `google` | Email của tài khoản Google | SCR-M01-05, SCR-M01-07 (audit 2026-12-05) |
| `same-password` | Trùng mật khẩu hiện tại | SCR-M01-06 (audit 2026-12-05) |
| `banned-done` | Đặt mật khẩu mới xong khi tài khoản đang bị khóa | SCR-M01-06 (audit 2026-12-05) |
| `validation-new` | Mật khẩu mới trùng mật khẩu hiện tại, nhập lại không khớp | SCR-M01-07 (audit 2026-12-05) |
| `request` | Nhập email để nhận mã | SCR-M01-08 (audit 2026-12-05) |
| `deadline-passed` | Đã quá 14 ngày kể từ lúc vô hiệu hóa | SCR-M01-08 (audit 2026-12-05) |
| `guest-prompt` | Guest bấm Tìm kiếm thông minh hoặc Chỉ nội dung đang theo dõi: mời đăng nhập, công tắc và ô chọn vẫn tắt | SCR-M06-02 (audit 2026-12-05) |
| `idle` | Chưa có từ khóa và bộ lọc: không tìm, chỉ một dòng hướng dẫn | SCR-M06-02 (audit 2026-12-05) |
| `end-cap` | Đã tải đủ 120 kết quả: cuối danh sách gợi ý thu hẹp tìm kiếm | SCR-M06-02 (audit 2026-12-05) |

Cần trạng thái mới: thêm dòng vào bảng này (slug chữ thường, nối bằng `-`) và ghi nguồn. Không đặt slug tùy tiện
trong inventory.

## 5. Hai chế độ làm việc

| | Khám phá (bước 1–5) | Thực thi (bước 6–9) |
|---|---|---|
| Được làm | Đề xuất 2–3 phương án; thử font, màu, bố cục; hỏi nhiều | Áp tokens và component đã chốt lên màn hình |
| Không được làm | Rơi vào anti-pattern; vẽ ngoài màn hình mẫu (bước 3) | Thêm màu, cỡ chữ, khoảng cách, bóng, bo góc, hiệu ứng, phần tử không có trong tokens/component |
| `check_ui.py` | Không truyền `--tokens`: kiểm danh sách cấm | Truyền `--tokens`: kiểm thêm mọi giá trị ngoài tokens (ERROR) |
| Cần cái mới | Cứ đề xuất | Dừng, đề xuất ở cổng; duyệt xong cập nhật tokens/component rồi mới vẽ |

## 6. Nguồn sự thật theo thời gian

| Thứ | Trước bước 6 | Từ bước 6 | Sau khi có code |
|---|---|---|---|
| Chức năng | FR/US/SC | FR/US/SC | FR/US/SC |
| Quyết định thị giác | `DESIGN.md` | `DESIGN.md` + `tokens/tokens.json` | tokens trong repo frontend (sinh từ `tokens.json`) |
| Màn hình | canvas Claude Design | canvas Claude Design | code; canvas để tham chiếu |
| Figma | — | bản lưu từng đợt đã duyệt | bản lưu + Code Connect |

`tokens.json` trong repo và tokens của "iShare Design System" phải giống nhau. Sửa ở repo trước, chạy tool, rồi cập
nhật Design System.

## 7. Trạng thái và phiên bản tài liệu

- `trang_thai`: `Bản nháp` → `Chờ duyệt` (đang ở cổng) → `Đã chốt` (sau nghiệm thu bước 9). Chỉ người dùng chốt.
- `phien_ban`: bắt đầu `0.1`; tăng phần lẻ mỗi lần sửa sau khi đã duyệt một bước; lên `1.0` khi nghiệm thu.
- `steps_completed` trong frontmatter của `DESIGN.md` là nơi duy nhất ghi bước đã duyệt; `dot_da_duyet` ghi các đợt
  hi-fi đã duyệt.

## 8. Ngôn ngữ và nội dung

- Tài liệu: tiếng Việt, có dòng `[Vietnamese Doc]`. Tên token, component, tệp, mã: tiếng Anh/ASCII.
- Nội dung trên giao diện: tiếng Việt chuẩn, có dấu, Unicode NFC. Xưng hô và giọng văn theo `PRODUCT.md`.
- Dữ liệu mẫu: dùng bộ dữ liệu giả lập của SC (ví dụ D-POST, D-POLL, U-LAN, Mod Minh) để màn hình khớp kịch bản; cần
  thêm thì ghi vào mục "Dữ liệu mẫu" của `DESIGN.md` để mọi màn hình dùng chung.
- Tên người mẫu là tên Việt thật thường gặp (không dùng "Nguyễn Văn A", "John Doe"); ảnh đại diện mẫu dùng chữ cái
  đầu hoặc hình minh họa tự vẽ, không dùng ảnh người thật.
