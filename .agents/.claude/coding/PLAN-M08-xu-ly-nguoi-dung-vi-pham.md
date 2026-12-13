# Kế hoạch — M08: xử lý người dùng vi phạm (báo cáo tài khoản → cảnh cáo → ban)

[Vietnamese Doc] Trạng thái 2026-12-13: B1–B7 và F1–F4 đã làm xong, chưa commit; người dùng đã chốt phạm vi (làm theo thiết kế M08-report-handling, thêm `POST /reports` cho tài khoản, FR chưa sửa). Bám bộ thiết kế
`.agents/.claude/system_analysis/output/class-design-parallel-8/M08-report-handling/` (M08_common, M08_user-report:
`M08-03-user-report.md`, `M08-03-user-report-warn.md`, `-detail.md`) và FR-M08-05, -10, -12, -13, -14, ARCH-001 §5.15.

## 1. Phạm vi

**Làm (luồng của thiết kế M08-03):**
1. Hàng chờ vụ báo cáo tài khoản, chi tiết vụ, nhận và nhả vụ (FR-M08-02, 03, 04).
2. Cảnh cáo và leo thang 0 → LIGHT → MEDIUM → HEAVY, yêu cầu ban khi đang HEAVY (FR-M08-10, BR-M08-28..30, 36, 46).
3. Ban sau yêu cầu ban: 30 ngày, 90 ngày, vĩnh viễn theo số lần đã bị ban (FR-M08-14, BR-M08-34, 52).
4. Kết luận vụ: Có xử lý hoặc Bác bỏ (FR-M08-05).
5. Job hết hạn: giảm bậc khi hết thử thách, hết hạn ban tạm (FR-M08-12, `SanctionExpiryJob`).
6. Nhật ký kiểm duyệt của từng thao tác (FR-M08-16), nhật ký thao tác trong vụ cho người nhận sau.
7. Frontend: SCR-M08-02 (`ModReportsPage`), SCR-M08-03 (`ModReportCasePage`), SCR-M08-04 (hộp thoại xử lý).

**Chưa làm (để đợt sau, chốt ở mục 6):** báo cáo bài viết, bình luận, nhóm; AI tự cảnh cáo (FR-M08-09, 11); gỡ ban (FR-M08-15);
ban chủ động không qua cảnh cáo; xem mức cảnh cáo của mình (FR-M08-13); xem nhật ký (FR-M08-17); khiếu nại (M09).

## 2. Hiện trạng code

| Phần | Có sẵn | Thiếu |
|---|---|---|
| `administration` entity, enum | `ReportCase`, `Report`, `Warning`, `Ban`, đủ enum | repository (chỉ có `BanRepository`), service, controller (chỉ có `/me/ban`) |
| `user` | `UserWarningStatus` (số lần, hạn thử thách, hạn ban), `UserRestrictionService` (hạn ban, thử thách), `SessionService.revokeAll` | khóa dòng `user_warning_statuses` để cộng/giảm số lần; thu hồi vai trò Mod khi bị ban (`REVOKE_MOD_ON_BAN` chỉ có loại log) |
| `common` | `ClaimRules` (30 phút), `AuditCommandService`, `ModerationActionType`, `RequestGateFilter` chặn tài khoản `BANNED` | — |
| `notification` | `WARNING_ISSUED`, `BANNED`, `UNBANNED`, email `BANNED` | hàm tạo thông báo cảnh cáo và ban, đẩy SSE |
| `workflow` | mẫu `DeactivationWorkflowImpl` (giao dịch rồi đẩy sau commit) | `ModerationWorkflowService`, `SanctionExpiryJob` |
| Frontend | route và `guard: MODERATOR` đã khai báo, `BannedPage` | `ModReportsPage`, `ModReportCasePage`, `ModUserSanctionsPage` là trang tạm; `api.ts` mới có banner và `/me/ban` |

## 3. Quy tắc đã chốt (giữ đúng thiết kế)

- Ngưỡng chặn từ 5 lần: cảnh cáo khi đang HEAVY không ghi gì, vụ được đánh dấu yêu cầu ban và trả `409 BAN_REQUIRED` (cờ vẫn được commit).
- Thử thách LIGHT 7 ngày, MEDIUM 10 ngày, HEAVY 15 ngày; hết hạn giảm một bậc (HEAVY → MEDIUM 4 lần, MEDIUM → LIGHT 2 lần, LIGHT → sạch). Giảm bậc tính lúc đọc (`decay`) và bằng job.
- Ban theo số lần đã bị ban: 0 → 30 ngày, 1 → 90 ngày, từ 2 → vĩnh viễn; không ban chồng khi đang có ban hiệu lực.
- Khóa theo thứ tự cố định: `report_cases` rồi `user_warning_statuses`, để cảnh cáo và ban đồng thời không bế tắc.
- Mod không cảnh cáo hoặc ban Mod hay Admin; Admin xử lý được Mod (ghi thêm nhật ký Admin); không ai xử lý Admin.
- Kết luận Có xử lý khi vụ có yêu cầu ban mà chưa ban: `409 BAN_REQUEST_PENDING`, không ghi gì. Bác bỏ vẫn được.
- Kết luận chỉ cảm ơn người báo cáo, không gửi kết quả. Người nhận vụ sau thấy nhật ký thao tác kèm tên người làm.
- Ban Mod: thu hồi vai trò Mod (`REVOKE_MOD_ON_BAN`), thu hồi phiên, đóng luồng SSE, gửi thông báo và email `BANNED`.

## 4. Backend — các gói công việc

| # | Gói | Nội dung chính | Test |
|---|---|---|---|
| B1 | Nền | `SanctionPolicy` thuần (`levelFor`, `probationFor`, `nextBanTerm`, `decay`, `isAtCeiling`); repository `ReportCase` (khóa bi quan), `Report`, `Warning`, `Ban`; dịch vụ của `user` để khóa và ghi trạng thái cảnh cáo, thu hồi vai trò Mod | đơn vị theo bảng BR-29/30/34 (mọi mốc, ranh giới ngày) |
| B2 | Hàng chờ, chi tiết, nhận vụ | `GET /mod/reports?targetType=USER`, `GET /mod/reports/{id}`, `POST …/claim`; nhãn người giữ, `Yêu cầu ban`, danh sách người báo cáo, lịch sử xử lý trước đó của người bị báo cáo, nhật ký thao tác trong vụ; tự nhả sau 30 phút | đơn vị + tích hợp (phân trang, quyền Mod/Admin, người khác đang giữ) |
| B3 | Cảnh cáo | `POST …/warnings` `{subjectUserId, reason}`: chọn người bị cảnh cáo (tài khoản bị báo cáo hoặc người báo cáo ác ý), `decay` trước khi cộng, ghi `Warning`, cập nhật `UserWarningStatus`, `409 BAN_REQUIRED`, thông báo `WARNING_ISSUED`, nhật ký | tích hợp: cờ yêu cầu ban commit cùng `409`, đồng thời nhiều Mod, ma trận quyền |
| B4 | Ban | `POST …/bans`: tính hạn, kiểm không ban chồng, ghi `Ban`, `setBanDeadline`, thu hồi phiên và vai trò Mod, thông báo và email `BANNED`, nhật ký | tích hợp: người bị ban gọi API nhận 403 và `/me/ban`; hạn 30/90/vĩnh viễn |
| B5 | Kết luận | `POST …/conclude` `{conclusion, reason}`, `409 BAN_REQUEST_PENDING`, chuyển `RESOLVED`, cảm ơn người báo cáo | tích hợp: các nhánh kết luận |
| B6 | `SanctionExpiryJob` | giảm bậc khi hết thử thách, đặt ban tạm hết hạn và xóa hạn ban; chạy lại không ghi trùng | tích hợp + đồng hồ giả |
| B7 | Tạo báo cáo tài khoản | `POST /reports` cho đích USER (lý do, mô tả, chặn trùng, giới hạn tần suất) — để có vụ mà xử lý; không có thì dùng dữ liệu mẫu | đơn vị + tích hợp |

Giao dịch: `ModerationWorkflowServiceImpl` dùng `TransactionTemplate` để trả `409` mà vẫn commit cờ; thông báo, email, SSE đẩy sau commit
và không làm hỏng kết quả đã commit.

## 5. Frontend — các gói công việc

| # | Gói | Nội dung |
|---|---|---|
| F1 | `types.ts`, `api.ts` | `CaseRow`, `CaseView`, `SubjectView`, `AllowedActions`, hook hàng chờ, chi tiết, nhận vụ, cảnh cáo, ban, kết luận |
| F2 | `ModReportsPage` | bảng vụ, lọc loại đích, phân trang, nhãn người giữ và `Yêu cầu ban`, các trạng thái trống, lỗi, đang tải |
| F3 | `ModReportCasePage` + thành phần | `CaseTargetPreview`, `CaseReportsTable`, `CaseActionLog`, `CaseHistoryTable`, `CaseActionPanel`, `CaseDecisionDialog` (Cảnh cáo, Ban, Kết luận, lý do bắt buộc); xử lý `BAN_REQUIRED` bằng tải lại vụ và mở bước Ban |
| F4 | Kiểm | Vitest cho logic nhánh (quyền nút, lỗi `BAN_REQUIRED`/`BAN_REQUEST_PENDING`), chạy thật trên Chrome với tài khoản Mod và người báo cáo |

## 6. Cần bạn quyết

1. **Phạm vi.** Đề xuất đúng mục 1: luồng báo cáo tài khoản → cảnh cáo → ban → kết luận. Gỡ ban, xem mức cảnh cáo của mình và xem nhật ký để đợt sau. Đồng ý không?
2. **Tạo báo cáo (B7).** Làm `POST /reports` cho đích tài khoản (không kèm ảnh bằng chứng, ảnh để đợt báo cáo bài viết), hay chỉ tạo dữ liệu mẫu bằng SQL cho vụ cần xử lý? Đề xuất: làm B7, vì có đường thật để thử từ phía người báo cáo.
3. **Cập nhật FR-M08.** Thiết kế đã khác FR ở 5 điểm (ngưỡng 5, `BAN_REQUEST_PENDING`, giảm bậc lúc đọc, nhật ký thao tác trong vụ, không báo kết quả cho người báo cáo; xem `arch-conflicts.md`). Code theo thiết kế; việc sửa FR-M08 làm riêng ở worktree report. Đồng ý?

## 7. Thứ tự và điểm dừng

B1 → B2 (kiểm, báo cáo) → B3, B4, B5 (kiểm, báo cáo) → B6 → F1..F4 → chạy thật bằng Chrome → dọn dữ liệu thử, `db.sh promote administration`
(và `user` nếu cần) → commit theo từng phần.

Rủi ro đã biết: cảnh cáo và ban đồng thời (đã có thứ tự khóa); đồng hồ múi giờ khi tính ngày thử thách (dùng `Clock`, tính theo
24 giờ, không theo lịch); luật ArchUnit — `administration` không đọc bảng của `user`, phải qua dịch vụ của `user`.
