<!-- [Vietnamese Doc] Kết quả phân tích và thiết kế tĩnh — biến thể vụ báo cáo bình luận. Bản nháp. -->

# M08-02 — Xử lý vụ báo cáo bình luận: kết quả phân tích và thiết kế tĩnh

**Biến thể đã xác nhận.** Vụ có `targetType = COMMENT`. Biến thể tách riêng vì những điểm sau:
- M04 sở hữu `Comment.modState`, chỉ có hai giá trị NORMAL và HIDDEN, không có trạng thái gắn cờ.
- Bình luận bị AI ẩn với điểm 0,5 đến dưới 0,9 cần Mod xét. Xét “Không vi phạm” thì bình luận hiện lại. Xét “Vi phạm” thì bình luận giữ ẩn và tác giả bị trừ điểm (DEC-241).
- Thông báo cho tác giả về việc ẩn bình luận không kèm đường khiếu nại (FR-05.11).

**Nguồn.**
- FR-M08 v1.7 (Đã chốt): FR-02 đến FR-07, FR-08.05, FR-10, FR-14.
- US-M08 (Chờ duyệt): UC-M08-007, 008, 009, 011.
- SC-M08 v1.5 (Đang soạn): SC-004 E7, E14, E16; SC-005 E4; SC-006 E2–E5; SC-007 E1. Các stage chung theo SC-002, SC-003, SC-008, SC-010.
- Mô hình: CD-M04 v1.0, CD/DB-M08 v1.0. Kiến trúc: ARCH-001 v0.5.

[Chi tiết dùng chung](../M08_common/detail.md) · [Detail triển khai](detail.md) · [Report](report.md)

## Đường đi từ điều khiển tới dữ liệu

| Sự kiện | Trường ẩn, điều khiển và kết quả |
|---|---|
| Chọn vụ bình luận | Hàng chờ trả CaseRow.id và targetType. Trang lấy caseId từ route, chỉ dùng quyền và trạng thái do CaseView hiện tại trả về. |
| Ẩn bình luận hoặc xét lại bình luận do AI ẩn ở mức trung bình | CaseActionPanel.onOpen chọn lệnh. CaseDecisionDialog giữ draft (caseId, mode, subjectId, reason) theo selection; Hủy xóa draft mà không gọi backend. |
| Xác nhận – SC-M08-004 E7/E14/E16, SC-M08-006/007 | Server giải đích từ vụ được khóa, kiểm actor và người giữ, gọi PostModerationService. Dữ liệu Comment.modState chỉ đổi trong giao dịch đã kiểm quyền. |
| Sau commit | Đọc lại CaseView để hiện lịch sử lệnh và hành động còn hợp lệ. Ẩn bình luận không mở quyền khiếu nại nội dung. Cảnh cáo hoặc ban riêng vẫn có quyền khiếu nại. |

[Trạng thái do handoff bàn giao và các khác biệt nguồn](../M08_common/detail.md#bàn-giao-đã-đối-chiếu-ngày-06122026).

## 1. Kết quả phân tích

### 1.1 Thứ tự màn hình và lớp biên logic

| Bước SC | Màn hình hoặc hộp thoại | Lớp biên logic | Dùng lại |
|---|---|---|---|
| SC-004 E7.1–E7.2, E14.1–E14.2, E16.1–E16.2 | SCR-M08-02, chọn vụ về C81 ngay từ đầu | `QueueView` | Chung |
| E7.3–E7.4, E14.3–E14.4, E16.3–E16.4 | SCR-M08-03 có nút Nhận xử lý; vùng đích hiện bình luận và bài chứa nó | `CaseView` | Chung |
| E7.5 | SCR-M08-04, chế độ ẩn nội dung | `DecisionDialog` | Chung |
| E14.5, E16.5, SC-006 E2.3–E5.3 | SCR-M08-04, chế độ xét: Không vi phạm hoặc Vi phạm | `DecisionDialog` | Chung |
| E14.7 | SCR-M08-04, chế độ cảnh cáo (lựa chọn tách riêng) | `DecisionDialog` | Chung |
| E7.7, E14.9, E16.7 | SCR-M08-04, chế độ kết luận | `DecisionDialog` | Chung |

### 1.2 Phần nhập, hiển thị và nút gửi

Các dòng của hàng chờ, báo cáo, lịch sử, nhận giữ, cảnh cáo, ban và kết luận giống [biến thể bài](../M08_post-report/analysis-design.md#12-phần-nhập-hiển-thị-và-nút-gửi). Dòng riêng của bình luận:

| SC, FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| SC-004 E7.4; FR-04.02/09 | `CaseView` | Nội dung bình luận (hoặc bản lưu nếu đã xóa), bài chứa nó, `modState`, tác giả | `out` | A02 |
| SC-006 E2.2; FR-07.06, FR-04.09 | `CaseView` | Nhãn “AI ẩn, chờ xét”, nhóm vi phạm và điểm của mục AI | `out` | A02 (`pendingReview`, `scanScore`) |
| SC-004 E7.5; FR-06.02 | `CaseView` | Nút Ẩn bình luận | `sub` | Mở `DecisionDialog` chế độ ẩn nội dung |
| SC-004 E14.5, E16.5 | `CaseView` | Nút Xét bình luận | `sub` | Mở `DecisionDialog` chế độ xét |
| SC-006 E2.3, E3.3 | `DecisionDialog` | Không vi phạm hoặc Vi phạm | `in` | `violating`. Gửi A05. |

### 1.3 Thao tác dẫn xuất và owner

| Mã và tên logic | Kích hoạt | Input và nguồn | Output hoặc đổi trạng thái | Owner và lý do |
|---|---|---|---|---|
| A01 `listCases` (chung) | Mở hàng chờ | actor, lọc `COMMENT` | Trang vụ được thấy | Use case |
| A02 `viewCase` (chung + bình luận) | Mở chi tiết | actor, `caseId` | Bình luận, bài chứa nó, trạng thái chờ xét, mục AI | Use case. M04 cung cấp nội dung. |
| A03 `claimCase` (chung) | Nhận xử lý | actor, `caseId` | Người giữ | `ReportCase` |
| A04 `hideContent` (bình luận) | Ẩn bình luận | actor, `caseId`, lý do | `Comment.modState = HIDDEN`; nhật ký; trừ điểm; yêu cầu ban nếu tác giả HEAVY (A5) | `Comment` (M04). M12 sở hữu điểm. |
| A05 `reviewFlaggedContent` (bình luận) | Xét bình luận AI ẩn | actor, `caseId`, `violating`, lý do | Không vi phạm: HIDDEN → NORMAL. Vi phạm: giữ HIDDEN, ghi dấu `HIDE_CONTENT` (A1), trừ điểm, yêu cầu ban nếu tác giả HEAVY (SC-006 E5) | `Comment` (M04). Dấu đã xét nằm ở nhật ký của common. |
| A06 `warnPerson` (chung) | Cảnh cáo | actor, `caseId`, `userId`, lý do. Nội dung liên quan là bình luận khi cảnh cáo tác giả. | `Warning` hoặc cờ yêu cầu ban | `Warning`, `ReportCase` |
| A07 `banPerson` (chung) | Ban | actor, `caseId`, `kind`, lý do | `Ban`, BANNED | `Ban`, M01 |
| A09 `concludeCase` (chung) | Kết luận | actor, `caseId`, kết luận, lý do | Vụ RESOLVED; tác giả nhận chi tiết không có đường khiếu nại nếu biện pháp chỉ là ẩn bình luận | `ReportCase` |

### 1.4 Sơ đồ lớp phân tích

Biến thể dùng [sơ đồ phân tích dùng chung](../M08_common/detail.md#sơ-đồ-phân-tích-dùng-chung). Đích là `ReportCase "0..*" --> "0..1" Comment` (R-M08-05). Mục do AI tạo là một `Report` với `isAiCreated = true` và `scanScore` (BR-49, BR-51).

![Sơ đồ lớp phân tích dùng chung M08](../M08_common/diagrams/M08-00-analysis-classes.svg)

## 2. Kết quả thiết kế tĩnh

### 2.1 Bố cục màn hình

| Màn hình | Vùng | Dữ liệu | Điều kiện | Gửi |
|---|---|---|---|---|
| SCR-M08-03, cột trái | `CaseTargetPreview` với thành phần `Comment` của UI Kit: nội dung, tiêu đề bài chứa bình luận, `StatusLabel` cho `modState`, nhãn “AI ẩn, chờ xét” và điểm khi `pendingReview` | `target` (kind `COMMENT`) | Luôn | — |
| SCR-M08-03, cột phải | `CaseActionPanel`: Ẩn bình luận, Xét bình luận, Cảnh cáo, Ban, Kết luận | `allowedActions` | Ẩn khi `modState = NORMAL`. Xét khi `pendingReview`. Các nút khác khi actor đang giữ. | Mở `CaseDecisionDialog` |
| SCR-M08-04 | Radio Không vi phạm hoặc Vi phạm, TextArea | `draft` | `mode = REVIEW_FLAG` | `onConfirm` |

### 2.2 Lớp client và thuộc tính

Lớp chung ở [client dùng chung](../M08_common/detail.md#lớp-client-dùng-chung).

| Lớp biên và trang | Thành phần tường minh, kiểu | Gắn dữ liệu và điều kiện | Sự kiện và đích |
|---|---|---|---|
| `CaseView` → `CaseTargetPreview` | `outComment: Comment`, `StatusLabel` | `target.kind === 'COMMENT'`; nhãn chờ xét khi `target.pendingReview` | — |
| `CaseView` → `CaseActionPanel` | `subHideContent` “Ẩn bình luận”, `subReviewFlag` “Xét bình luận” | `allowed.canHideContent`, `allowed.canReviewFlag` | `onOpen('HIDE_CONTENT')`, `onOpen('REVIEW_FLAG')` |
| `DecisionDialog` → `CaseDecisionDialog` | `inChoice: Radio<'NOT_VIOLATING' \| 'VIOLATING'>` | `mode === 'REVIEW_FLAG'` | `violating = choice === 'VIOLATING'` |

| Owner | Thuộc tính ẩn | Khởi tạo | Cập nhật | Request |
|---|---|---|---|---|
| `CaseDecisionDialog` | `draft.choice` | `NOT_VIOLATING` | Radio | `ReviewFlagRequest.violating` |
| `ModReportCasePage` | `currentCase.target.pendingReview` | Từ A02 | Tải lại sau lệnh | Quyết định hiện nút Xét |

### 2.3 Lớp server, hàm và truy cập dữ liệu

| Thao tác | Lớp khai báo và hàm | Input có kiểu và nguồn | Return có kiểu | Mục đích, lỗi hoặc ghi |
|---|---|---|---|---|
| A02 | `ReportTargetResolver.resolve` (nhánh COMMENT) → `CommentService.findComment(long commentId)` | `k.commentId` | `Optional<CommentRef>` (`id, postId, authorId, modState`) | Tác giả là người bị báo cáo |
| A02 | `PostQueryService.getForModeration(ContentKind.COMMENT, commentId)` | `k.commentId` | `ReviewView` (`content, postId, postTitle, modState, deleted`) | Nội dung hoặc bản lưu |
| A02, A05 | `CaseResolutionServiceImpl.isPendingReview(ReportCase k, CommentRef c)` *(private)* | `reportRepository.findAiItems(caseId)`, `auditService.findByCase(caseId)` | `boolean` | Giả định A1 |
| A04 | `CaseResolutionService.hideContentInCase` → `PostModerationService.hideCommentByModeration(long commentId, long actorId, String reason)` | `k.commentId`, `actor.id`, lý do | `ContentMeasureOutcome(COMMENT, commentId, authorId, …)` | `CONFLICT` khi `modState = HIDDEN`, kể cả bình luận AI đang chờ xét (phải dùng A05) |
| A05 | `CaseResolutionService.reviewFlagInCase` | `CurrentUser actor, long caseId, boolean violating, String reason` | `ReviewOutcome(COMMENT, commentId, violating, deductPoints, banRequestMarked, expiresAt)` | `CONFLICT` khi không chờ xét |
| A05 | `PostModerationService.restoreAiHiddenComment(long commentId, long actorId)` | — | `void`, HIDDEN → NORMAL | FR-07.03 |
| A04, A05 | `AuditService.moderation(ModerationEntry.of(actor.id, HIDE_CONTENT, reason).comment(commentId).targetUser(authorId).reportCase(caseId))` | — | `void` | Với A05 vi phạm, dòng này là dấu đã xét (A1) |
| A04, A05 | `PointsService.deductForContent(ContentKind.COMMENT, long commentId)` *(đề xuất)* | — | `void` | Trừ điểm upvote đang hiệu lực (E7.6, E14.6). Không trừ khi Không vi phạm (SC-006 E2.4). |
| A06 | `SanctionService.warn(actor, userId, reason, k, ContentKind.COMMENT, commentId)` | — | `WarnOutcome` | `warnings.comment_id` |

### 2.4 Entity và sơ đồ kết quả

| Entity hoặc trường | Mô hình | Dùng |
|---|---|---|
| `ReportCase.commentId` | R-M08-05, `report_cases.comment_id` | Đích |
| `Report.isAiCreated`, `scanScore` | CD-M08 §2.1, DB `reports` | Xác định bình luận chờ xét (0,5 ≤ điểm < 0,9) |
| `Comment.modState`, `isPointsDeducted` | CD-M04 (NORMAL, HIDDEN) | M04 và M12 đổi |
| `ModerationLog(HIDE_CONTENT, comment_id, report_case_id)` | R-M08-22, R-M08-25 | Dấu đã xét (A1) và nhật ký ẩn |
| `Warning.commentId` | R-M08-15 | Cảnh cáo tác giả |

Sơ đồ lớp server hợp nhất nằm trong [detail](detail.md#yêu-cầu-và-hợp-đồng-thiết-kế). Giả định áp dụng: A1, A5, GAP-SC-M08-001, GAP-SC-M08-005.
