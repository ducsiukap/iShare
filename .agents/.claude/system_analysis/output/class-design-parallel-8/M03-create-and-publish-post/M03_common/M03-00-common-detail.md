<!-- [Vietnamese Doc] Chi tiết dùng chung của tính năng "Tạo và đăng bài viết" (M03). Bản nháp thiết kế, chưa phê duyệt. -->

# M03-00 — Tạo và đăng bài viết: phần dùng chung

Tác giả mở trình soạn, soạn bài với tệp đính kèm và bình chọn tùy chọn, lưu nháp rồi gửi. Hệ thống kiểm điều kiện, áp chính sách kiểm duyệt, quét qua M13 khi cần và trả trạng thái cuối cho tác giả. Tài liệu này giữ danh sách luồng đã xác nhận, các nguồn, các quyết định chung, phân tích và thiết kế dùng chung cho giai đoạn **soạn – lưu nháp – gửi – quét sau commit**, cùng các biểu đồ dùng lại ở hai biến thể.

Trạng thái: **bản nháp thiết kế**. FR đã chốt, US Chờ duyệt, SC Đang soạn, ARCH-001 v0.4 chờ duyệt triển khai. Tên lớp, chữ ký hàm, mã lỗi và payload đánh dấu *(đề xuất)* cần duyệt trước khi code.

## 1. Danh sách luồng đã xác nhận

| Flow | Actor, điểm vào và kết quả | Điểm khác về thiết kế | Bao phủ SC/US | Detail và report |
|---|---|---|---|---|
| A — Bài ngoài nhóm (`M03_standalone-post`) | ACT-002 (ACT-003 là nhánh: chỉ ADMIN thật được miễn quét). Vào `/write` hoặc mở lại nháp hay bài Bị từ chối của mình. Kết thúc ở Đã đăng, Chờ duyệt trong hàng chờ Mod hệ thống, Bị từ chối kèm nhóm vi phạm, hoặc chuyển ngữ cảnh sang M09. | Ma trận chính sách ngoài nhóm, chỉ ghi `is_in_review_queue`. Sau commit gọi M07, M08 (tự cảnh cáo khi điểm ≥ 0.9) và M13 (embedding). | SC-M03-001 toàn bộ; SC-M03-004 M1–M4, E1–E17, E26, E27, E30, E31. UC-M03-001/002/003/004/005, AUT-M03-001. | [Phân tích–thiết kế](../M03_standalone-post/M03-01-standalone-post-analysis-design.md) · [Detail](../M03_standalone-post/M03-01-standalone-post-detail.md) · [Report](../M03_standalone-post/M03-01-standalone-post.md) |
| B — Bài trong nhóm (`M03_group-post`) | ACT-002/ACT-009 là Member hoặc Group Mod, ACT-011 Owner, ACT-007 Admin. Vào `/write?group={id}`. Kết thúc ở Đã đăng, Chờ duyệt trong hàng chờ nhóm, Chờ duyệt trong hàng chờ Mod hệ thống (Owner), Bị từ chối, hoặc bị từ chối gửi vào nhóm. | Thêm cổng M11 (`GroupPostPolicy`), cờ GROUP_ENABLED, lựa chọn ẩn danh. Định tuyến theo Owner và công tắc duyệt trước, ghi `is_awaiting_group_review`. Lỗi nhóm riêng. Người nhận thông báo bị lọc theo ẩn danh và quyền xem nhóm Private. | SC-M03-001 (dùng chung); SC-M03-004 E18–E25, E28, E29, E32, E33 cùng kiểm tra chung E1–E7, E13/E26, E30; SC-M11-018 M1–M4, E1–E38. UC-M03-004/005, UC-M11-033, FR-M11-12. | [Phân tích–thiết kế](../M03_group-post/M03-02-group-post-analysis-design.md) · [Detail](../M03_group-post/M03-02-group-post-detail.md) · [Report](../M03_group-post/M03-02-group-post.md) |

**Ngoài phạm vi.**
- SC-M03-006, Mod/Admin duyệt hàng chờ hệ thống: là tính năng riêng.
- Sửa bài Bị từ chối (SC-M03-011 E7, có ghi phiên bản): luồng này chỉ dẫn tới bước lưu đó rồi gửi lại.
- Xử lý khiếu nại (M09), duyệt hàng chờ nhóm (M11), gợi ý Topic bằng AI (M05).
- Nội bộ cảnh cáo AI (M08), lựa chọn người nhận thông báo (M07), tạo embedding (M13): chỉ thiết kế tới lời gọi ranh giới.

## 2. Nguồn, phiên bản và trạng thái

| Nguồn | Phiên bản / ngày | Trạng thái |
|---|---|---|
| [FR-M03](../../../../../../../docs/specs/fr/FR-M03.md) | 1.10 / 2026-10-24, SHA `fc996ec5…` | Đã chốt |
| [US-M03](../../../../../../../docs/specs/us/US-M03.md) | skill 2.3 / 2026-11-24, SHA `f31b2940…` | Chờ duyệt |
| [SC-M03](../../../../../../../docs/specs/scenarios/M03/SC-M03.md) và [QA-M03](../../../../../../../docs/specs/scenarios/M03/QA-M03.md) | scenarios v1.5 / 2026-11-29 | Đang soạn. Bảng GAP rỗng. NOTE-M03-01..05 |
| [SC-M11](../../../../../../../docs/specs/scenarios/M11/SC-M11.md) (SC-M11-018) | v1.5 | Đang soạn. GAP-SC-M11-006 đang mở |
| FR-M11 1.3, FR-M13 1.3, FR-M08 1.7, FR-M05 1.7, FR-M07 1.5 | 2026-10-24 | Đã chốt |
| [ARCH-001](../../../architecture/ARCH-001-kien-truc-va-skeleton.md) | v0.4 / 2026-12-01 | Chờ duyệt triển khai |
| [ADR-002](../../../adr/ADR-002-four-layer-backend-modules.md) | 2026-12-02 | Bố cục 4 layer theo chỉ đạo của stakeholder |
| [CD-M03](../../../data-model/cd/CD-M03.md) 1.0, [DB-M03](../../../data-model/db/DB-M03.md) 1.0, DB-SYS 1.0 | 11/2026 | Đã chốt |
| [routes.md](../../../../../../../docs/specs/design/handoff/routes.md) 1.0, UI-KIT 1.1, screen-inventory 1.0, flows 1.0 | 2026-11-28 | Đã chốt |
| Mã nguồn `source/frontend` (`shared/api.ts`, `shared/ui/PollEditor.tsx`, `FileDrop.tsx`, `Attachment.tsx`, `shared/editor/content.ts`), `source/backend` (gốc `vn.ishare`) | checkout hiện tại | Trang `PostEditorPage` là placeholder |

## 3. Quyết định chung và đề xuất sửa nguồn

| Mã | Quyết định đã xác nhận | Đề xuất sửa nguồn |
|---|---|---|
| D-PKG | Gốc package Java là `vn.ishare`, theo checkout (`source/backend/src/main/java/vn/ishare`). Giữ tên lớp và layer của ARCH. | ARCH-001 §5 đang ghi `com.ishare`, cần đổi thành `vn.ishare`. |
| C1 | Tải tệp tạm: `POST /api/v1/attachments` trả `uploadId`. `POST/PUT /posts` mang `attachments { keep[], add[uploadId] }`, áp trong giao dịch lưu. | **ARCH §6.8, §5.11, §7.5.3:** thay `POST /posts/{id}/attachments` và `DELETE …/{attId}` bằng tải tạm cộng `attachments` trong lệnh lưu. Thêm tiền tố `/attachments` cho `post` ở §6.1. **DB-M03:** thêm bảng `post_attachment_uploads` (mục 6.1 của tài liệu này). Căn cứ: SC-M03-001 E4.1 (nháp chỉ có PDF) và E7.1–E7.4 (thêm/bỏ tệp áp khi Lưu nháp), trong khi `post_attachments.post_id` NOT NULL. |
| C2 | Có lời gọi ranh giới `AiFindingsService.applyPostScan` khi điểm ≥ 0.9 (FR-M08-09.01, ARCH §8.2 bước 5, DEC-198). | Không cần sửa ARCH. Đề xuất SC-M03-004 E12/E17/E23 ghi chú hiệu ứng M08 này. |
| C3 | Giữ quét đồng bộ trong request sau commit (ARCH §5.5, §9 mục 9). `PendingScanJob` làm lưới an toàn. | Không cần sửa. SC/US không cam kết HTTP đồng bộ, hai bên tương thích. |
| C4 | `AiService.scan` cần nhận cả ảnh và lựa chọn poll (FR-M13-02.01). | ARCH §5.9 ghi `scan(String text, AiSubject)`. Đề xuất `scan(ModerationInput input, AiSubject subject)`, với `ModerationInput(String text, List<String> imageUrls)`. |
| C5 | Biến thể nhóm cần biết Owner, công tắc duyệt trước, ẩn danh và trạng thái nhóm trong một lần đọc. | ARCH §5.11 SPI `GroupPostPolicy` chỉ có `canPost`, `isAnonymousAllowed`, `requiresPreApproval`. Đề xuất thêm `GroupPostingContext evaluate(long userId, long groupId)`. |
| C6 | Lệnh gửi kiểm 1–3 Topic bằng hàm sẵn có: đọc `getClassification` rồi gọi `assignToPost(…, submitting = true)`. | Không cần hàm mới ở M05. |
| U1 | `screen-inventory` SCR-M03-01 ghi «warned: … không lưu, gửi được» là mơ hồ. Thiết kế theo FR-M03-04.10/BR-M03-38: MEDIUM/HEAVY bị chặn cả tạo nháp mới lẫn gửi. | Sửa câu chữ handoff thành «không lưu nháp mới, không gửi». |
| E1 | Mã lỗi tệp theo code frontend hiện có: `FILE_TYPE_NOT_ALLOWED` (400) và `FILE_TOO_LARGE` (413). | ARCH §5.7.5 ghi `PAYLOAD_TOO_LARGE`, nên thống nhất một tên. |

### 3.1 Giả định triển khai đã chấp nhận

SC-M03 không có GAP ID nên dùng mã giả định riêng `GA-xx`. Mã NOTE/GAP có sẵn được dẫn khi liên quan.

| Mã | Giả định | Bằng chứng | Hành vi bị ảnh hưởng |
|---|---|---|---|
| GA-01 | Chặn kết quả quét cũ: khóa dòng `posts` và chỉ áp kết quả khi bài còn `PENDING`, chưa vào hàng chờ nào, và `updated_at` bằng mốc ghi lúc gửi (mã lần gửi). | DB-M03 không có cột phiên bản lần gửi. Bài Chờ duyệt có thể bị xóa, khôi phục về Nháp rồi gửi lại (BR-M03-35). | SC-M03-004 M4, E11–E17, E28/E29. Job khôi phục. |
| GA-02 | `AiService` trả `AI_OFF` (công tắc vừa tắt sau khi commit) được xử lý như quét thất bại: vào hàng chờ, không tự đăng. | FR-M13-01.02, tinh thần BR-M03-21. | Nhánh lỗi quét của hai biến thể. |
| GA-03 (NOTE-M03-05) | Không thiết kế rollback hay retry kho tệp ngoài M13. Tệp tạm mồ côi được job dọn theo kiểu cố gắng tối đa. | NOTE-M03-05. | Tải tạm, lưu nháp. |
| GA-04 (GAP-SC-M11-006) | Biến thể nhóm đánh giá **Owner** tại thời điểm áp kết quả quét. Không kiểm lại tư cách thành viên ở bước áp. **Tinh chỉnh khi thiết kế:** công tắc **duyệt trước** lấy theo lúc gửi, vì DB-M11 ghi `is_pre_approval_on` «dùng cho bài gửi sau thời điểm đổi» (BR-M11-18) và SC-M03-004 E32 dùng «snapshot duyệt trước». Giá trị được truyền qua `ScanTicket.preApprovalAtSubmit`. Ở đường job khôi phục không còn snapshot nên đọc giá trị hiện tại (rủi ro còn lại, xem [detail nhóm](../M03_group-post/M03-02-group-post-detail.md#5-kiểm-tra-và-quyết-định-còn-mở)). | GAP-SC-M11-006 «kiểm quyền hiện tại». DB-M11 `groups.is_pre_approval_on`. | SC-M03-004 E18–E23, E28/E29. SC-M11-018. |
| GA-05 | Kiểm `canPost` khi tạo nháp trong nhóm, kiểm lại lúc gửi. | ARCH `createDraft` (quyền nhóm qua SPI), SC-M03-004 E25. | Biến thể nhóm. |
| GA-06 | Đếm từ trên chữ thuần tách từ JSON Tiptap, tách theo khoảng trắng. Client và server dùng cùng quy tắc. | BR-M03-42, `shared/editor/content.ts::plainText`, ARCH `ContentDocument.plainText`. | SC-M03-001 E6, SC-M03-004 E7. |

Ngưỡng 0.5/0.9 là giá trị tạm (NOTE-M03-01). Thiết kế dùng băng điểm `ScoreBand` do M13 trả (`CLEAN`, `SUSPICIOUS`, `HIGH`), không viết lại ngưỡng ở `post`.

## 4. Phân tích dùng chung

### 4.1 Thứ tự màn hình và lớp biên logic

1. **SC-M03-001 M1–M2** (hoặc E5.1–E5.2 khi mở lại nháp): tác giả mở SCR-M03-01. Lớp biên `EditorBoundary` là trình soạn. Guest bị chặn trước khi vào (E23).
2. **M3–M4, E6**: nhập tiêu đề, nội dung, Lớp/Khối, Topic/Tag. Bộ đếm và cảnh báo nằm trên `EditorBoundary`.
3. **EP-DRAFT-ATTACH, E7–E13**: vùng tệp là `AttachmentBoundary`. Đây là lớp biên riêng vì có vòng đời tải lên và lỗi theo từng tệp, nhưng nằm trong cùng trang.
4. **EP-DRAFT-POLL, E15–E22**: khối bình chọn là `PollBoundary`. Chỉ hiện khi tác giả thêm poll.
5. **Biến thể nhóm, SC-M11-018 E15**: `GroupOptionBoundary` hiện tên nhóm và lựa chọn ẩn danh.
6. **M5–M6**: nút Lưu nháp trên `EditorBoundary`.
7. **SC-M03-004 M1, M4 và các nhánh kết quả**: nút Gửi trên `EditorBoundary`.
   - Đã đăng / Chờ duyệt: chuyển sang SCR-M03-02 (`/p/{id}`, trạng thái pending).
   - Bị từ chối do AI: ở lại SCR-M03-01, trạng thái `rejected`. `ModerationResultBoundary` hiện nhóm vi phạm, lối sửa rồi gửi lại (E13/E26) và lối khiếu nại (E27).

### 4.2 Thành phần nhập, xuất và gửi

| SC và bước, nguồn US/FR | Lớp biên | Thành phần | Vai trò | Dữ liệu hoặc thao tác |
|---|---|---|---|---|
| SC-001 M3, FR-M03-01.14/.16 | EditorBoundary | Tiêu đề, bộ đếm `n/150` | `in`, `out` | Nhập tiêu đề. A02 tính số ký tự và cảnh báo ngay (E6.2). |
| SC-001 M3–M4, FR-M03-01.02/.03/.15 | EditorBoundary | Nội dung giàu định dạng có LaTeX, bộ đếm từ `n/6000` | `in`, `out` | Nhập JSON Tiptap. A02 đếm từ (GA-06), hiển thị công thức. |
| SC-001 M3, FR-M03-01.05 | EditorBoundary | Lớp/Khối 10/11/12 hoặc trống | `in` | Giá trị gửi tới A05. |
| SC-001 M3, FR-M05-01.01/.10 | EditorBoundary | Topic 0–3, Tag 0–5 | `in` | Giá trị gửi tới A05. Lúc gửi M05 kiểm 1–3 Topic (SC-004 E6). |
| SC-001 E7–E13, FR-M03-02 | AttachmentBoundary | Vùng chọn/kéo-thả tệp | `in`, `sub` | Mỗi tệp: kiểm trước (loại, dung lượng, số lượng), rồi gọi A03. |
| SC-001 E7.3, E8–E13 | AttachmentBoundary | Danh sách tệp kèm nút Bỏ, lỗi từng tệp | `out`, `sub` | Hiện tệp đã có hoặc đã tải tạm. Bỏ thì loại tệp khỏi bản soạn (chưa ghi). |
| SC-001 E15–E22, FR-M03-03 | PollBoundary | 2–10 lựa chọn, chọn một/nhiều, hiện kết quả trước khi bình chọn, hạn kết thúc, nút Bỏ | `in`, `sub` | Mặc định A04 (chọn nhiều, ẩn kết quả). Giá trị gửi tới A05. Bỏ thì xóa poll khỏi bản soạn. |
| SC-M11-018 E15, FR-M11-12.07–.09 | GroupOptionBoundary | Tên nhóm, công tắc ẩn danh | `out`, `in` | A01 cung cấp ngữ cảnh nhóm. Công tắc chỉ hiện khi nhóm bật ẩn danh. |
| SC-001 M5–M6, E2–E4, E14 | EditorBoundary | Nút Lưu nháp, lỗi theo ô và lỗi chung | `sub`, `out` | Gọi A05, hiện lỗi `errors[].field` hoặc mã lỗi. |
| SC-004 M1–M4, E1–E7 | EditorBoundary | Nút Gửi, trạng thái «Đang kiểm duyệt» | `sub`, `out` | Lưu nếu còn thay đổi, rồi gọi A06–A09. Khóa khi đang gửi. |
| SC-004 E12, E17, E26, E27, FR-M03-05.12 | ModerationResultBoundary | Trạng thái, nhóm vi phạm, Sửa và gửi lại, Khiếu nại | `out`, `sub` | Kết quả A06/A08. Sửa: giữ trình soạn. Khiếu nại: điều hướng sang M09 (A11). |

### 4.3 Thao tác và owner

| Mã và tên logic | Kích hoạt | Input và nguồn | Output hoặc đổi trạng thái | Owner logic và lý do |
|---|---|---|---|---|
| A01 `loadEditorContext` | Mở `/write`, `/write?group={id}`, `/p/{id}/edit` | ID bài từ route (khi sửa), ID nhóm từ query | Bản soạn hiện có của tác giả và ngữ cảnh nhóm, nếu có | Trả `Post` (đọc qua hợp đồng đọc bài của SC-M03-007) và `Group` (M11). Trình soạn chỉ tiêu thụ. |
| A02 `checkDraftLimits` | Mỗi thay đổi tiêu đề/nội dung | Tiêu đề, nội dung | Số hiện tại / giới hạn, cờ vượt | Quy tắc nằm ở `Post` (BR-M03-42), client chạy bản sao để cảnh báo ngay. Server kiểm lại ở A05/A06. |
| A03 `stageAttachment` | Chọn tệp | Người tải (phiên), tệp | `StagedUpload` (uploadId, loại, định dạng, dung lượng, URL) | `StagedUpload`: tệp chưa thuộc bài nào nên không thể là `PostAttachment` (C1). |
| A04 `initPollDraft` | Thêm poll | — | Poll mặc định: chọn nhiều, ẩn kết quả, 2 ô trống, chưa có hạn | `Poll` sở hữu mặc định (FR-M03-03.06). Client dựng sẵn. |
| A05 `saveDraft` | Lưu nháp, hoặc trước khi gửi khi còn thay đổi | Tác giả; tiêu đề, nội dung, Lớp/Khối, Topic/Tag, poll, `keep[]`/`add[]`; nhóm và ẩn danh khi tạo trong nhóm | `Post` DRAFT mới hoặc đã cập nhật, kèm `Poll`, `PostAttachment`, phân loại M05 và mention | Use case điều phối nhiều entity và M05/M01. `Post` sở hữu bất biến nháp không trống và giới hạn. `Poll` sở hữu 2–10 lựa chọn và hạn. |
| A06 `submitPost` | Gửi | Người gửi, ID bài | Bài sang PUBLISHED, sang PENDING chờ quét, hoặc sang PENDING ở hàng chờ nhóm (biến thể B). Mọi lỗi kiểm tra đều không ghi gì. | Use case phối hợp quyền, M05, M10, M11. `Post` sở hữu chuyển trạng thái. |
| A07 `scanSubmission` | Sau commit A06 khi tuyến là SCAN | Tiêu đề, chữ thuần, lựa chọn poll, URL ảnh (không gửi tài liệu) | `ModerationResult`: điểm, nhóm vi phạm, băng điểm, hoặc FAILED / AI_OFF | M13 (`AiService`) sở hữu timeout 5 giây, chờ 2 giây và thử lại một lần, cách chọn điểm cao nhất và nhóm khi bằng điểm. |
| A08 `applyScanResult` | Có kết quả A07 | Vé quét (mã lần gửi), kết quả | Đã đăng, hàng chờ hệ thống, hàng chờ nhóm, tự từ chối, hoặc bỏ qua vì kết quả đã cũ | `Post` sở hữu trạng thái. Use case quét chọn tuyến theo biến thể. |
| A09 `recordPublicationEffects` | Cùng giao dịch với A06 (tuyến đăng ngay) hoặc A08 | Dữ kiện xuất bản hoặc từ chối | Thông báo M07, cảnh cáo AI M08 (điểm ≥ 0.9), cờ `needs_embedding`. Sau commit: embedding M13 và SSE. | Workflow điều phối. Mỗi module ghi bản ghi của mình. |
| A10 `resumePendingScan` | Job mỗi phút | Bài PENDING chưa vào hàng chờ, `updated_at` cũ hơn 2 phút | Như A07–A09 | Job workflow gọi lại cùng đường quét, chặn trùng bằng GA-01. |
| A11 `openAppeal` | Khiếu nại (SC-004 E27) | ID bài | Điều hướng sang SCR-M09-01 `/appeals/new?ref=…` | M09 sở hữu. M03 chỉ chuyển ngữ cảnh. |

### 4.4 Biểu đồ lớp phân tích (chuẩn cho hai biến thể)

Hai biến thể dùng chung lớp biên và cấu trúc thao tác. Biến thể nhóm thêm `GroupOptionBoundary` và tuyến hàng chờ nhóm trên cùng `Post`. Khác biệt về thao tác được ghi ở bản phân tích của từng biến thể.

```mermaid
classDiagram
    direction LR
    class EditorBoundary {
        <<boundary>>
        inTitle
        inContent
        inGradeLevel
        inTopics
        inTags
        outCounters
        outLimitWarning
        subSaveDraft
        subSubmit
        outFieldErrors
    }
    class AttachmentBoundary {
        <<boundary>>
        inSubFiles
        outSubItems
        outFileError
    }
    class PollBoundary {
        <<boundary>>
        inOptions
        inAllowMultiple
        inShowResultBeforeVote
        inExpiresAt
        subRemovePoll
        outPollErrors
    }
    class GroupOptionBoundary {
        <<boundary>>
        outGroupName
        inAnonymous
    }
    class ModerationResultBoundary {
        <<boundary>>
        outPublishState
        outViolationCategory
        subEditResubmit
        subAppeal
    }
    class PublishPostControl {
        <<control>>
        loadEditorContext()
        checkDraftLimits()
        stageAttachment()
        saveDraft()
        submitPost()
        applyScanResult()
        recordPublicationEffects()
        resumePendingScan()
    }
    class AiModeration {
        <<external M13>>
        scanSubmission()
    }
    class Post {
        title
        content
        gradeLevel
        publishState
        modState
        lockLevel
        isAnonymous
        scanScore
        violationCategory
        isInReviewQueue
        isAwaitingGroupReview
        publishedAt
    }
    class Poll {
        allowMultiple
        showResultBeforeVote
        expiresAt
        isClosed
    }
    class PollOption {
        label
    }
    class PostAttachment {
        kind
        fileFormat
        fileSize
        fileName
    }
    class StagedUpload {
        kind
        fileFormat
        fileSize
        fileName
    }
    class User {
        <<M01>>
        role
        warningLevel
    }
    class Group {
        <<M11>>
        anonymousAllowed
        preApproval
    }
    EditorBoundary *-- AttachmentBoundary
    EditorBoundary *-- PollBoundary
    EditorBoundary *-- GroupOptionBoundary : chỉ biến thể nhóm
    EditorBoundary ..> ModerationResultBoundary : kết quả gửi
    EditorBoundary ..> PublishPostControl
    AttachmentBoundary ..> PublishPostControl
    PublishPostControl ..> AiModeration
    PublishPostControl ..> Post
    PublishPostControl ..> StagedUpload
    Post "1" o-- "0..1" Poll
    Poll "1" *-- "2..10" PollOption
    Post "1" o-- "0..13" PostAttachment
    StagedUpload ..> PostAttachment : trở thành khi lưu
    User "1" -- "0..*" Post : tác giả
    Group "0..1" -- "0..*" Post : nhóm đích
```

[![Biểu đồ lớp phân tích dùng chung M03](diagrams/M03-00-analysis-classes.svg)](diagrams/M03-00-analysis-classes.svg)

## 5. Thiết kế tĩnh dùng chung

### 5.1 Bố cục màn hình SCR-M03-01

Bố cục `PageLayout` ba cột (routes.md):

- **Giữa:** `TextField` tiêu đề kèm `Counter`; `EditorToolbar` cùng vùng soạn `useRichEditor({ kind: 'post' })` kèm bộ đếm từ; `InlineAlert` cảnh báo vượt giới hạn; `AttachmentUploader` (FileDrop + danh sách `Attachment`); `PollEditor` khi có poll.
- **Cột phải:** `Select` Lớp/Khối, `TopicPicker`, `TagField`, và `GroupPostOptions` khi có nhóm.
- **Thanh hành động:** Lưu nháp, Gửi.
- **Trạng thái handoff:** `default`, `validation`, `error`, `pending` (đang gửi/kiểm duyệt), `rejected` (`ModerationOutcomeAlert`), `warned` (MEDIUM/HEAVY, khóa Lưu nháp mới và Gửi), `anonymous`, `long`.

Không vẽ mockup trong tài liệu này.

### 5.2 Lớp client và thuộc tính tường minh

| Lớp biên và trang/cha | Thành phần tường minh, kiểu | Bind dữ liệu, điều kiện hiển thị | Sự kiện, callback và đích |
|---|---|---|---|
| EditorBoundary → `PostEditorPage` (`features/post/pages/PostEditorPage.tsx`) | `ActionBar` với `Button subSaveDraft`, `Button subSubmit`; `InlineAlert outPageError`; `StatusLabel outPending` | Nút khóa khi `pending != null` hoặc `restricted`. «Đang kiểm duyệt» khi `pending = 'submit'`. | `saveDraft()` → A05. `submit()` → A05 (nếu `dirty`) rồi A06. |
| EditorBoundary → `PostEditor` (`features/post/components/PostEditor.tsx`) | `TextField inTitle`, `Counter outTitleCount`; `EditorToolbar` + `RichText inContent`, `Counter outWordCount`; `InlineAlert outLimitWarning`; `Select<GradeLevel> inGradeLevel`; `TopicPicker inTopics`, `TagField inTags` (feature `topic`) | Bind `value: EditorDraft`. Cảnh báo khi `titleLength > 150` hoặc `wordCount > 6000` (A02). Nút poll trên toolbar khóa khi đã có poll (E17). | `onChange(draft)` → `PostEditorPage.setDraft`. `onPoll` → `addDefaultPoll()` (A04). |
| AttachmentBoundary → `AttachmentUploader` (`features/post/components`) | `FileDrop inSubFiles` (accept ảnh + tài liệu), `Attachment[] outSubItems` (editable) | Bind `items: AttachmentItem[]`. Hiện tiến độ và lỗi từng tệp. | `addFiles(files)` → `checkUpload` → kiểm số lượng → `stageAttachment(file)` (A03). `remove(key)` → `onChange`. |
| PollBoundary → `PollEditor` (`shared/ui/PollEditor.tsx`) | Ô lựa chọn, `RadioGroup` chọn một/nhiều, `Checkbox` hiện kết quả, `DateTimeField` hạn, nút Bỏ | Bind `value: PollDraft`, `errors` từ `poll.options` / `poll.expiresAt`. | `onChange(poll)`, `onRemove()` → `PostEditor` đặt `poll = null`. |
| GroupOptionBoundary → `GroupPostOptions` (`features/post/components`, chỉ biến thể B) | `outGroupName`, `Switch inAnonymous` | Hiện khi có `groupId`. Công tắc chỉ hiện khi `group.anonymousAllowed`. | `onAnonymousChange(value)` → `draft.anonymous`. |
| ModerationResultBoundary → `ModerationOutcomeAlert` (`features/post/components`) | `InlineAlert outResult`, `StatusLabel outPublishState`, `outViolationCategory`, `Link subAppeal`, `Button subEditResubmit` | Hiện khi `outcome.publishState = 'REJECTED'`. Nhãn nhóm vi phạm lấy theo `tEnum('ViolationCategory', …)`. | Sửa và gửi lại: đóng cảnh báo, giữ trình soạn. Khiếu nại: điều hướng `/appeals/new?ref=…` (A11). |

| Lớp sở hữu | Thuộc tính ẩn, kiểu | Khởi tạo và nguồn | Cập nhật / reset | Nơi dùng, ánh xạ request |
|---|---|---|---|---|
| `PostEditorPage` | `postId: number \| null` | Route `:id` khi sửa, `null` khi viết mới | Gán sau `createDraft` thành công, đồng thời `navigate('/p/{id}/edit', { replace: true })` | Đường dẫn của `updatePost`, `submitPost` |
| `PostEditorPage` | `groupId: number \| null` | Query `?group=` khi viết mới, `post.groupId` khi mở lại | Không đổi sau khi tạo (nhóm cố định) | `PostDraftInput.groupId` chỉ ở `createDraft` |
| `PostEditorPage` | `draft: EditorDraft`, `baseline: EditorDraft \| null` | Rỗng, hoặc từ `getPost(id)` | `draft` đổi theo `onChange`. `baseline = draft` sau mỗi lần lưu thành công. | `dirty = !equal(draft, baseline)`. `toDraftInput(draft)` |
| `PostEditorPage` | `pending: 'save' \| 'submit' \| null`, `submitLock: useRef<boolean>` | `null`, `false` | Đặt trước request, gỡ trong `finally`. Khóa ref chặn bấm lặp trước khi render lại. | Khóa nút, hiện «Đang kiểm duyệt» |
| `PostEditorPage` | `fieldErrors: Record<string,string>`, `pageError: ApiError \| null`, `outcome: SubmitPostResponse \| null` | Rỗng / `null` | Đặt từ `ApiError.errors` hoặc kết quả gửi. Xóa khi người dùng sửa ô tương ứng. | `PostEditor.errors`, `ModerationOutcomeAlert` |
| `PostEditorPage` | `restricted: boolean` | `false` | `true` khi nhận `POSTING_RESTRICTED` | Trạng thái `warned`, khóa Lưu nháp mới và Gửi |
| `PostEditorPage` (B) | `group: GroupContextView \| null` | `getGroup(groupId)` | Tải lại khi nhận lỗi nhóm | `GroupPostOptions` |
| `AttachmentUploader` | `items: AttachmentItem[]` (prop có kiểm soát) | Từ `draft.attachments` | Thêm mục tạm có `progress`. Gán `uploadId` hoặc `error` khi xong. | `keep = items.attachmentId`, `add = items.uploadId` (bỏ mục lỗi) |
| `PostEditor` | `titleLength: number`, `wordCount: number` (giá trị dẫn xuất) | Tính từ `draft` | Mỗi lần render | Bộ đếm và cảnh báo (A02) |

`EditorDraft = { title: string; content: string; gradeLevel: GradeLevel | null; topicIds: number[]; tags: string[]; poll: PollDraft | null; attachments: AttachmentItem[]; anonymous: boolean }`. `PollDraft` dùng kiểu sẵn có ở `shared/ui/PollEditor.tsx` (`options`, `multiple`, `showResultsBeforeVote`, `endsAt`). `AttachmentItem = AttachmentFile & { attachmentId?: number; uploadId?: number }`, trong đó `AttachmentFile` có sẵn ở `shared/ui/Attachment.tsx`.

### 5.3 Biểu đồ lớp client (chuẩn, dùng cho hai biến thể)

Trong ô lớp, `in` là phần nhập/chọn, `out` là phần hiển thị, `sub` là thao tác gửi. Các thuộc tính còn lại là prop, state hoặc cache. Dấu `?` là giá trị có thể vắng.

```mermaid
classDiagram
    direction LR
    class PostEditorPage {
        <<boundary>>
        -ActionBar subActionBar
        -Button subSaveDraft
        -Button subSubmit
        -StatusLabel outPending
        -InlineAlert outPageError
        -number? postId
        -number? groupId
        -EditorDraft draft
        -EditorDraft? baseline
        -PendingAction? pending
        -boolean submitLock
        -Record fieldErrors
        -SubmitPostResponse? outcome
        -boolean restricted
        -GroupContextView? group
        +loadPost(id)
        +saveDraft() DraftResponse
        +submit()
        +handleSubmitResult(result)
        +handleError(error)
    }
    class PostEditor {
        <<boundary>>
        -TextField inTitle
        -Counter outTitleCount
        -EditorToolbar inToolbar
        -RichText inContent
        -Counter outWordCount
        -InlineAlert outLimitWarning
        -Select~GradeLevel~ inGradeLevel
        -TopicPicker inTopics
        -TagField inTags
        +EditorDraft value
        +Record errors
        +onChange(draft)
        +addDefaultPoll()
        +countWords(content) number
    }
    class AttachmentUploader {
        <<boundary>>
        -FileDrop inSubFiles
        -Attachment[] outSubItems
        +AttachmentItem[] items
        +addFiles(files)
        +remove(key)
        +onChange(items)
    }
    class PollEditor {
        <<boundary>>
        -TextField[] inOptions
        -RadioGroup inMultiple
        -Checkbox inShowResultsBeforeVote
        -DateTimeField inEndsAt
        -Button subRemove
        +PollDraft value
        +onChange(value)
        +onRemove()
    }
    class GroupPostOptions {
        <<boundary>>
        -string outGroupName
        -Switch inAnonymous
        +GroupContextView group
        +boolean anonymous
        +onAnonymousChange(value)
    }
    class ModerationOutcomeAlert {
        <<boundary>>
        -InlineAlert outResult
        -StatusLabel outPublishState
        -string outViolationCategory
        -Link subAppeal
        -Button subEditResubmit
        +SubmitPostResponse outcome
        +onEdit()
    }
    class EditorDraft {
        +string title
        +string content
        +GradeLevel? gradeLevel
        +number[] topicIds
        +string[] tags
        +PollDraft? poll
        +AttachmentItem[] attachments
        +boolean anonymous
    }
    class AttachmentItem {
        +string id
        +string name
        +AttachmentKindUi kind
        +number? size
        +number? attachmentId
        +number? uploadId
        +number? progress
        +string? error
    }
    class PostApi {
        <<module features/post/api.ts>>
        +getPost(id) PostDetail
        +createDraft(input) DraftResponse
        +updatePost(id, input) DraftResponse
        +submitPost(id) SubmitPostResponse
        +stageAttachment(file) StagedUploadResponse
    }
    class GroupApi {
        <<module features/group/api.ts>>
        +getGroup(id) GroupContextView
    }
    class SharedApi {
        <<module shared/api.ts>>
        +apiFetch(path, options)
        +apiUpload(path, file, kinds)
        +checkUpload(file, kinds)
    }
    PostEditorPage *-- PostEditor
    PostEditorPage *-- ModerationOutcomeAlert
    PostEditor *-- AttachmentUploader
    PostEditor *-- PollEditor
    PostEditor *-- GroupPostOptions : chỉ khi có nhóm
    PostEditorPage *-- EditorDraft
    EditorDraft *-- AttachmentItem
    PostEditorPage ..> PostApi
    PostEditorPage ..> GroupApi
    AttachmentUploader ..> PostApi
    PostApi ..> SharedApi
    GroupApi ..> SharedApi
```

[![Biểu đồ lớp client dùng chung M03](diagrams/M03-00-client-classes.svg)](diagrams/M03-00-client-classes.svg)

### 5.4 Lớp server dùng chung theo tầng

| Module, package, tầng | Lớp hoặc hợp đồng → triển khai | Trách nhiệm |
|---|---|---|
| post · `vn.ishare.post.controller` | `PostController`, `AttachmentUploadController` *(đề xuất)*, DTO `PostDraftRequest`, `DraftResponse`, `StagedUploadResponse` | `POST /posts`, `PUT /posts/{id}`, `POST /attachments`. Lấy actor từ JWT, ánh xạ DTO sang lệnh. |
| workflow · `vn.ishare.workflow.controller` | `ContentWorkflowController`, DTO `SubmitPostResponse` | `POST /posts/{id}/submit` |
| workflow · `vn.ishare.workflow.service.interfaces` / `impl` | `ContentWorkflowService` → `ContentWorkflowServiceImpl` | Không đặt `@Transactional` ở điểm vào. Giao dịch 1 = gửi (+ hiệu ứng nếu đăng ngay). Sau commit quét, giao dịch 2 = áp kết quả + hiệu ứng. Sau commit gọi embedding. |
| workflow · `vn.ishare.workflow.service` | `PendingScanJob` | Mỗi phút gọi `resumePendingScan` cho bài quét dở. |
| post · `vn.ishare.post.service.interfaces` / `impl` | `PostService` → `PostServiceImpl` | Tạo/cập nhật nháp, gửi và chọn tuyến (`@Transactional` REQUIRED). |
| post | `AttachmentService` → `AttachmentServiceImpl` | Tải tạm, áp `keep`/`add` khi lưu. |
| post | `PollService` → `PollServiceImpl` | Tạo, thay hoặc bỏ poll khi bài còn nháp. |
| post | `PostScanService` → `PostScanServiceImpl` | Chuẩn bị vé quét, gọi M13, áp kết quả có chặn kết quả cũ, liệt kê bài quét dở. |
| post | `GroupPostPolicy` (SPI) → `NoGroupPostPolicy` (post) / `GroupPostPolicyImpl` (group) | Cổng nhóm, chỉ dùng ở biến thể B. |
| post · `vn.ishare.post.service` | `ContentDocument` | `plainText(contentJson)`, `wordCount(contentJson)` (GA-06) |
| post · `vn.ishare.post.repository` | `PostRepository`, `StagedUploadRepository` *(đề xuất)* | Spring Data JPA. `Poll`, `PollOption`, `PostAttachment` được lưu theo cascade từ `Post`. |
| post · `vn.ishare.post.entity` | `Post`, `Poll`, `PollOption`, `PostAttachment`, `StagedUpload` *(đề xuất)* | Entity và bất biến trạng thái |
| Tích hợp | user `UserQueryService`; common `FeatureSwitchService`, `FileStorage`; topic `ClassificationService`; post `MentionService`, `PostEmbeddingService`; ai `AiService`; administration `AiFindingsService`; notification `NotificationService` | Gọi theo §5.19 ARCH |

### 5.5 Hợp đồng hàm dùng chung

`actorId`/`authorId: long` lấy từ principal. `postId` lấy từ path. Record trao đổi nằm ở package gốc của module định nghĩa (ARCH §5.3).

| Mã | Lớp khai báo và hàm | Input có kiểu và nguồn | Output có kiểu và ý nghĩa | Caller, trách nhiệm, lỗi và ghi |
|---|---|---|---|---|
| A03 | `AttachmentUploadController.stage(Jwt principal, MultipartFile file)` | Principal, part `file` | `ResponseEntity<StagedUploadResponse>` 201 | Gọi `AttachmentService.stage`. |
| A03 | `AttachmentService.stage(long uploaderId, MultipartFile file)` | Từ controller | `StagedUploadView(long uploadId, AttachmentKind kind, FileFormat format, String fileName, long fileSize, String url)` | Suy loại từ content type. Gọi `FileStorage.store(file, UploadPolicy, "staging")` (ảnh ≤ 5 MB, tài liệu ≤ 20 MB). Tạo `StagedUpload.of(…)` và `save`. Lỗi `FILE_TYPE_NOT_ALLOWED` 400, `FILE_TOO_LARGE` 413. |
| A03 | `FileStorage.store(MultipartFile, UploadPolicy, String folder)` | Như trên | `StoredFile(url, publicId, bytes, contentType, originalName)` | common, ARCH §5.7.5. |
| A05 | `PostController.createDraft(Jwt, PostDraftRequest)` / `update(Jwt, long id, PostDraftRequest)` | Principal, body, path | 201 / 200 `DraftResponse` | Ánh xạ sang `PostDraftCommand`. |
| A05 | `PostService.createDraft(long authorId, PostDraftCommand cmd)` | Từ controller | `DraftView` | `@Transactional`. Xem §7.3. Lỗi `POSTING_RESTRICTED`, `DRAFT_EMPTY`, `VALIDATION_FAILED`, `ATTACHMENT_LIMIT_EXCEEDED`, `UPLOAD_NOT_FOUND`, và lỗi nhóm ở biến thể B. |
| A05 | `PostService.update(long authorId, long postId, PostDraftCommand cmd)` | Từ controller | `DraftView` | Nhánh DRAFT ở luồng này. Bài REJECTED chuyển cho logic sửa của SC-M03-011. Trạng thái khác → `POST_NOT_EDITABLE` 409. Không phải tác giả → `POST_NOT_FOUND` 404. |
| A05 | `PollService.applyDraftPoll(Post post, PollDraftCommand poll, Instant now)` | `poll` có thể `null` (bỏ hoặc không có) | `void`, đổi `post.poll` | Kiểm 2–10 lựa chọn, có hạn, hạn không trước `now`. Gọi `Poll.draft` hoặc `poll.redraft`, hoặc `post.removePoll()`. |
| A05 | `AttachmentService.applyChanges(Post post, long authorId, AttachmentChanges changes)` | `keep: Set<Long>`, `add: List<Long>` | `List<StagedUpload>` đã dùng, để xóa sau | Đọc `StagedUploadRepository.findByIdInAndUploaderId(add, authorId)`, thiếu thì `UPLOAD_NOT_FOUND`. Gọi `post.keepAttachments(keep)` và `post.addAttachment(PostAttachment.fromUpload(post, u))`. Kiểm ≤ 10 ảnh, ≤ 3 tài liệu. |
| A05 | `ClassificationService.assignToPost(long postId, Set<Long> topicIds, List<String> tagNames, boolean submitting)` | Từ `cmd`, `submitting = false` | `void`, ghi `post_topics`/`post_tags` | topic (M05), cùng giao dịch. |
| A05 | `MentionService.sync(ContentKind kind, long contentId, long actorId, String contentJson)` | `POST`, ID bài, tác giả, nội dung | `Set<Long>` người mới được nhắc | Lưu `mentions`. Thông báo nhắc chỉ gửi khi bài công khai (RULE-M03-005). |
| A06 | `ContentWorkflowController.submit(Jwt, long id)` | Principal, path | 200 `SubmitPostResponse` | Gọi `ContentWorkflowService.submitPost`. |
| A06–A09 | `ContentWorkflowService.submitPost(long actorId, long postId)` | Từ controller | `SubmitOutcome` | Điều phối hai giao dịch và các bước sau commit. Xem detail của từng biến thể. |
| A06 | `PostService.submit(long actorId, long postId)` | Từ workflow, trong giao dịch 1 | `SubmitDecision(postId, authorId, groupId, anonymous, route, submittedAt, firstPublication)` | Khóa bài, kiểm, chọn tuyến `PUBLISH_NOW` / `SCAN` / `GROUP_QUEUE`, đổi trạng thái. |
| A07 | `PostScanService.prepare(long postId)` | ID bài | `Optional<ScanTicket>`, rỗng nếu bài không còn chờ quét | `@Transactional(readOnly)`. Dựng `ModerationInput` từ tiêu đề, chữ thuần, lựa chọn poll, URL ảnh. |
| A07 | `PostScanService.scan(ScanTicket ticket)` → `AiService.scan(ModerationInput, AiSubject)` | Vé quét | `ModerationResult(outcome, maxScore, category, band)` | Ngoài giao dịch. Timeout 5 giây, thử lại một lần sau 2 giây, nằm trong `AiService` (FR-M13-01.04–.06). |
| A08 | `PostScanService.applyNewSubmissionResult(ScanTicket ticket, ModerationResult result)` | Vé quét và kết quả | `ScanApplication(postId, effect, publishState, score, category, firstPublication, authorId, groupId, anonymous)` | Chạy trong giao dịch 2. Khóa bài, áp GA-01, chọn tuyến theo biến thể. |
| A10 | `PostScanService.findStalledScans(Instant cutoff, int limit)` | Mốc `now − 2 phút`, 50 | `List<Long>` ID bài | Đọc qua `PostRepository.findIdsAwaitingScan`. |
| A10 | `PendingScanJob.run()` → `ContentWorkflowService.resumePendingScan(long postId)` | Không tham số; ID từng bài | `void` | Bỏ qua bài đã được áp (GA-01). |
| A09 | `NotificationService.notify(long recipientId, NotificationEventType type, NotificationRefs refs)` | Từ workflow | `void`, lưu thông báo và đẩy SSE sau commit | `POST_PUBLISHED`, `POST_REJECTED`, `MENTION`. |
| A09 | `NotificationService.notifyFollowersOfNewPost(NewPostFacts facts)` *(đề xuất)* | `postId, authorId, groupId, anonymous` | `void` | M07 chọn follower (DEC-215), bỏ bài ẩn danh (FR-M07-02.22), lọc quyền xem nhóm Private (FR-M07-02.11). |
| A09 | `AiFindingsService.applyPostScan(PostScanFinding finding)` | `postId, authorId, score, category` | `AiFindingResult(Long warningId, boolean caseItemCreated)` | M08: tự cảnh cáo (FR-M08-09.01). Mod được thêm mục vào vụ thay vì cảnh cáo (09.08). HEAVY tạo yêu cầu ban (09.11). |
| A09 | `PostEmbeddingService.generateFor(long postId)` | Sau commit | `void` | Lỗi thì giữ `needs_embedding = true` cho `EmbeddingRetryJob`. |

| Entity / repository | Thành viên tham gia | Ghi chú |
|---|---|---|
| `Post` | `newDraft(authorId, groupId, anonymous, now)` (static factory): DRAFT / NORMAL / NONE, các cờ `false`, `createdAt = updatedAt = now`. `writeDraft(title, content, gradeLevel, now)`. `isAuthoredBy(userId)`. `isDraft()`. `isSubmittable()` (DRAFT hoặc REJECTED). `hasAnyDraftPart()`. `keepAttachments(ids)`, `addAttachment(a)`, `countAttachments(kind)`, `removePoll()`. `startScan(now)`: PENDING, cờ hàng chờ `false`, `scanScore = null`, `updatedAt = now`. `publish(score, now)` trả `boolean` lần đầu. `queueForSystemReview(score)`, `queueForGroupReview(score, now)`, `rejectByAi(score, category, now)`. `isAwaitingScan()`. | CD-M03 §2.1, DB-M03 `posts` |
| `Poll`, `PollOption` | `Poll.draft(post, labels, allowMultiple, showResultBeforeVote, expiresAt)`, `redraft(…)`. `PollOption(poll, label)` | `polls.post_id` UNIQUE. Hợp thành 2..10. |
| `PostAttachment` | `fromUpload(post, upload)` sao `kind`, `fileFormat`, `fileSize`, `fileUrl`, `fileName` | `post_attachments` |
| `StagedUpload` *(đề xuất)* | `of(uploaderId, StoredFile file, kind, format, now)` | Bảng mới `post_attachment_uploads` (§6.1) |
| `PostRepository` | `findByIdForUpdate(long id)`: `@Lock(PESSIMISTIC_WRITE)` `@Query("select p from Post p where p.id = :id")`. `findIdsAwaitingScan(Instant cutoff, Pageable page)`: `publishState = PENDING and isInReviewQueue = false and isAwaitingGroupReview = false and updatedAt <= :cutoff order by updatedAt`. `save(Post)`. | Cascade ALL + `orphanRemoval` cho `attachments` và `poll` |
| `StagedUploadRepository` *(đề xuất)* | `findByIdInAndUploaderId(Collection<Long> ids, long uploaderId)`, `findByCreatedAtBefore(Instant cutoff)`, `save`, `deleteAll` | — |

## 6. Hợp đồng HTTP và DTO dùng chung

Mọi endpoint nằm dưới `/api/v1`, header `Authorization: Bearer …`, lỗi theo RFC 9457 (ARCH §6.5). Guest gọi bất kỳ lệnh nào đều nhận `401 UNAUTHENTICATED` (SC-001 E23, SC-004 E30). Client chặn từ trước bằng `RequireAuth` của route `/write`.

### 6.1 Tải tệp tạm — `POST /attachments` *(đề xuất, C1)*

`multipart/form-data`, một tệp mỗi request, part `file`. Hàm client: `stageAttachment(file)` = `apiUpload('/attachments', file, ['image','document'])`.

```json
{ "uploadId": 9001, "kind": "IMAGE", "fileFormat": "PNG", "fileName": "hinh.png", "fileSize": 5242880, "url": "https://res.cloudinary.com/…/staging/hinh.png" }
```

| HTTP | Mã | Khi nào | Ghi |
|---|---|---|---|
| 201 | — | Tệp hợp lệ | 1 hàng `post_attachment_uploads` + tệp ở `staging/` |
| 400 | `FILE_TYPE_NOT_ALLOWED` (+ `allowedTypes`) | GIF, ZIP (SC-001 E8, E11) | Không ghi gì |
| 413 | `FILE_TOO_LARGE` (+ `maxBytes`) | Ảnh 6 MB, PDF 21 MB (E9, E12) | Không ghi gì |

Bảng đề xuất `post_attachment_uploads` (sửa DB-M03): `id bigint PK`, `uploader_id bigint FK users NOT NULL`, `kind varchar(30) NOT NULL`, `file_format varchar(30) NOT NULL`, `file_size integer NOT NULL`, `file_url text NOT NULL`, `file_name text NOT NULL`, `storage_public_id text NOT NULL`, `created_at timestamptz NOT NULL`. Hàng bị xóa khi được dùng trong lệnh lưu. Job `StagedUploadCleanupJob` *(đề xuất)* xóa hàng và tệp chưa dùng sau 24 giờ, theo kiểu cố gắng tối đa (GA-03).

### 6.2 Tạo và cập nhật nháp — `POST /posts`, `PUT /posts/{id}`

Ví dụ P301 với Q301 (SC-001 E15.3) và một ảnh đã tải tạm. `content` là chuỗi JSON Tiptap do `serializeContent` tạo. `expiresAt` là UTC (09/11/2026 10:00 +07).

```json
{
  "groupId": null,
  "anonymous": false,
  "title": "Giải phương trình bậc hai",
  "content": "{\"type\":\"doc\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"x^2 + 2x + 1 = 0\"}]}]}",
  "gradeLevel": "GRADE_10",
  "topicIds": [3],
  "tags": ["daiso"],
  "poll": {
    "options": ["Phương pháp thế", "Phân tích nhân tử", "Dùng công thức"],
    "allowMultiple": true,
    "showResultBeforeVote": false,
    "expiresAt": "2026-11-09T03:00:00Z"
  },
  "attachments": { "keep": [], "add": [9001] }
}
```

`PUT` dùng cùng body, bỏ `groupId` (nhóm cố định từ lúc tạo). `poll: null` nghĩa là không có poll hoặc bỏ poll (E22). `attachments.keep` là ID `PostAttachment` muốn giữ. Tệp không có trong `keep` bị bỏ khi lưu (E7.3).

```json
{
  "id": 301, "publishState": "DRAFT", "groupId": null, "anonymous": false,
  "createdAt": "2026-11-08T03:00:00Z", "updatedAt": "2026-11-08T03:00:00Z",
  "attachments": [ { "id": 7001, "kind": "IMAGE", "fileName": "hinh.png", "fileSize": 5242880, "url": "https://…" } ],
  "poll": { "id": 501, "options": [ { "id": 1, "label": "Phương pháp thế" } ], "allowMultiple": true, "showResultBeforeVote": false, "expiresAt": "2026-11-09T03:00:00Z" }
}
```

| HTTP | Mã | SC | Ghi |
|---|---|---|---|
| 201 / 200 | — | SC-001 M6, E4.1, E5.4, E7.4, E15.4, E21, E22 | Đã commit |
| 403 | `POSTING_RESTRICTED` | E1 (chỉ `POST`, tạo nháp mới) | Không ghi |
| 400 | `DRAFT_EMPTY` | E2 (chỉ có Lớp/Khối) | Không ghi |
| 400 | `VALIDATION_FAILED`, `errors[].field`: `gradeLevel` (E3), `title` (E6, > 150), `content` (E6, > 6.000 từ), `poll.options` (E16), `poll.expiresAt` (E18 thiếu, E19 trong quá khứ), `topicIds`/`tags` (M05) | — | Không ghi. Client giữ nguyên bản soạn (FR-M03-01.17). |
| 400 | `ATTACHMENT_LIMIT_EXCEEDED` | E10, E13 khi client bị vượt qua | Không ghi |
| 400 | `UPLOAD_NOT_FOUND` | `uploadId` không thuộc tác giả hoặc đã hết hạn | Không ghi |
| 404 | `POST_NOT_FOUND` | E14, E20 (người khác tác giả), bài không tồn tại | Không ghi, không lộ sự tồn tại |
| 409 | `POST_NOT_EDITABLE` | `PUT` vào bài PENDING/PUBLISHED/HIDDEN/DELETED khi đang ở luồng nháp | Không ghi |

Thêm poll thứ hai (E17) không biểu diễn được: `poll` là một đối tượng, nút poll trên toolbar bị khóa khi đã có poll. Body có `poll` là mảng bị từ chối `400 VALIDATION_FAILED`.

### 6.3 Gửi — `POST /posts/{id}/submit`

Không có body. Thành công trả 200, kể cả khi AI tự từ chối: đây là chuyển trạng thái đã commit, không phải lỗi request.

```json
{ "postId": 301, "publishState": "PUBLISHED", "reviewQueue": "NONE", "scan": "CLEAN", "scanScore": 0.2, "violationCategory": null, "publishedAt": "2026-11-08T03:01:00Z" }
```

`reviewQueue = NONE | SYSTEM | GROUP`. `scan = NOT_REQUIRED | CLEAN | SUSPICIOUS | HIGH | FAILED | SUPERSEDED`. Lỗi chung trước khi ghi:

| HTTP | Mã | SC-M03-004 |
|---|---|---|
| 404 | `POST_NOT_FOUND` | E1 |
| 409 | `POST_NOT_SUBMITTABLE` | E2 |
| 403 | `POSTING_RESTRICTED` | E3 |
| 400 | `VALIDATION_FAILED`: `title` (E4 thiếu, E7 > 150), `content` (E5 không nội dung và không poll, E7 > 6.000 từ), `topicIds` (E6) | E4–E7 |

Mã nhóm (biến thể B) nằm trong [detail nhóm](../M03_group-post/M03-02-group-post-detail.md#hợp-đồng-http-riêng).

## 7. Thực thi theo thứ tự gọi (giai đoạn dùng chung)

### 7.1 Client: soạn, tải tệp, lưu nháp

| Bước và owner | Lời gọi, đối số, dữ liệu đọc | Điều kiện và gán state | Kết quả / lỗi |
|---|---|---|---|
| 1 `PostEditorPage` | Route `/write` hoặc `/p/:id/edit`. Sửa thì `getPost(id)` → `GET /posts/{id}`. | Đặt `postId`, `groupId`. `draft = baseline = fromPost(post)`, hoặc nháp rỗng. | 404 → `ErrorPage`. Bài không phải DRAFT/REJECTED → chuyển `/p/{id}`. |
| 2 `PostEditor` | `onChange(draft)` | `titleLength = draft.title.length`. `wordCount = plainText(parseContent(content)).split(/\s+/).filter(Boolean).length`. | Vượt giới hạn: `outLimitWarning` hiện «151/150» hoặc «6001/6000», không xóa nội dung (E6.2). |
| 3 `AttachmentUploader` | `addFiles(files)` → mỗi tệp `checkUpload(file, ['image','document'])` | Đếm `items` theo loại. Ảnh thứ 11 hoặc tài liệu thứ 4 → lỗi ngay (E10.2/E13.2). | Lỗi → mục có `error`, không gọi server. |
| 4 `AttachmentUploader` | `stageAttachment(file)` → `apiUpload` → `POST /attachments` | Mục tạm có `progress`. 201 → gán `uploadId`, `url`. | 400/413 → `error` theo `code`, tệp không được coi là đã đính kèm (E8.2–E12.2). |
| 5 `PostEditor` | `addDefaultPoll()` | `poll = { options: ['', ''], multiple: true, showResultsBeforeVote: false, endsAt: null }` (FR-M03-03.06) | Khóa nút poll trên toolbar. |
| 6 `PostEditorPage.saveDraft()` | `toDraftInput(draft, groupId)` → `postId == null ? createDraft(input) : updatePost(postId, input)` → `apiFetch(POST/PUT)` | `pending = 'save'` | 201/200 → `postId = res.id`, `baseline = draft` (mục tạm thành `attachmentId`), `navigate('/p/{id}/edit', replace)`. Lỗi → `handleError`. |
| 7 `handleError(err)` | Theo `err.status`/`err.code` | `VALIDATION_FAILED` → `fieldErrors`. `DRAFT_EMPTY` → `pageError`. `POSTING_RESTRICTED` → `restricted = true`. `POST_NOT_FOUND` → `ErrorPage`. `POST_NOT_EDITABLE`/`POST_NOT_SUBMITTABLE` → tải lại bài. | Không bao giờ reset `draft` (FR-M03-01.17). |

### 7.2 Server: tải tệp tạm

1. `AttachmentUploadController.stage(principal, file)` → `attachmentService.stage(principal.userId, file)`.
2. `AttachmentServiceImpl.stage`: suy `kind` và `format` từ `file.getContentType()`; sai loại → `FILE_TYPE_NOT_ALLOWED`. `policy = kind == IMAGE ? 5 MB : 20 MB`. `stored = fileStorage.store(file, policy, "staging")` (quá dung lượng → `FILE_TOO_LARGE`).
3. `@Transactional`: `upload = StagedUpload.of(uploaderId, stored, kind, format, clock.instant())` → `setUploaderId`, `setKind`, `setFileFormat`, `setFileSize(stored.bytes)`, `setFileUrl(stored.url)`, `setFileName(stored.originalName)`, `setStoragePublicId(stored.publicId)`, `setCreatedAt(now)`. `stagedUploadRepository.save(upload)`, commit.
4. Trả `201 StagedUploadResponse`. Nếu bước ghi DB lỗi sau khi đã lưu tệp: gọi `fileStorage.delete(publicId)` theo kiểu cố gắng tối đa (GA-03).

### 7.3 Server: tạo và cập nhật nháp

`PostServiceImpl.createDraft(authorId, cmd)`, `@Transactional`:

| Bước | Lời gọi / đọc | Điều kiện và gán | Lỗi |
|---|---|---|---|
| D1 | `userQueryService.getRestriction(authorId)` | `canCreatePost()` | `false` → `POSTING_RESTRICTED` (E1) |
| D2 | (B) Cổng nhóm khi `cmd.groupId != null`: xem [detail nhóm](../M03_group-post/M03-02-group-post-detail.md#2-thứ-tự-thực-thi) | Kiểm cờ, nhóm, thành viên, ẩn danh (GA-05) | Lỗi nhóm |
| D3 | `validateDraft(cmd, existingAttachments = ∅)` | `gradeLevel ∈ {GRADE_10, GRADE_11, GRADE_12, null}`. `title.length ≤ 150`. `ContentDocument.wordCount(content) ≤ 6000`. Poll: 2–10 nhãn không rỗng, `expiresAt != null`, `!expiresAt.isBefore(now)`. Có ít nhất một trong tiêu đề, nội dung chữ, poll, `add[]`. Đếm `add[]` theo loại không vượt 10/3. | `VALIDATION_FAILED` (E3, E6, E16, E18, E19), `DRAFT_EMPTY` (E2), `ATTACHMENT_LIMIT_EXCEEDED` |
| D4 | `Post.newDraft(authorId, cmd.groupId, cmd.anonymous, now)` → `post.writeDraft(cmd.title, cmd.content, cmd.gradeLevel, now)` | `publishState = DRAFT`, `modState = NORMAL`, `lockLevel = NONE`, `isInReviewQueue = isAwaitingGroupReview = isEditedWhileHidden = isPermanentlyDeleted = isPointsDeducted = needsEmbedding = false`, `createdAt = updatedAt = now` (FR-M03-01.08/.09/.12) | — |
| D5 | `pollService.applyDraftPoll(post, cmd.poll, now)` | `Poll.draft(post, labels, allowMultiple, showResultBeforeVote, expiresAt)` → `setPost(post)`, `setAllowMultiple`, `setShowResultBeforeVote`, `setExpiresAt`, `setIsClosed(false)`, `options = labels.map(PollOption::new)`. `post.setPoll(poll)`. | — |
| D6 | `attachmentService.applyChanges(post, authorId, cmd.attachments)` → `stagedUploadRepository.findByIdInAndUploaderId(add, authorId)` | Thiếu ID → lỗi. Mỗi upload: `post.addAttachment(PostAttachment.fromUpload(post, u))`. | `UPLOAD_NOT_FOUND` |
| D7 | `postRepository.save(post)` | Cascade ghi `polls`, `poll_options`, `post_attachments`. Sinh `post.id`. | — |
| D8 | `classificationService.assignToPost(post.id, cmd.topicIds, cmd.tags, false)` | 0–3 Topic, ≤ 5 Tag (M05) | Lỗi M05 → `VALIDATION_FAILED` `topicIds`/`tags`, rollback |
| D9 | `mentionService.sync(POST, post.id, authorId, cmd.content)` | Lưu `mentions`. Không thông báo lúc này. | — |
| D10 | `stagedUploadRepository.deleteAll(usedUploads)` | Xóa hàng tạm đã dùng, giữ tệp (URL đã chép sang `post_attachments`) | — |
| D11 | Commit → `DraftView` | — | Mọi lỗi D1–D10 rollback toàn bộ |

`PostServiceImpl.update(authorId, postId, cmd)` khác ở chỗ:
- Mở đầu `postRepository.findByIdForUpdate(postId)`. Không có hoặc `!post.isAuthoredBy(authorId)` → `POST_NOT_FOUND` (E14, E20).
- `REJECTED` → chuyển sang logic sửa của SC-M03-011 E7. `!post.isDraft()` → `POST_NOT_EDITABLE`.
- Không kiểm `canCreatePost` (BR-M03-38 chỉ chặn nháp *mới*).
- `validateDraft` tính tệp còn lại = `post.attachments ∩ keep` cộng `add`.
- `post.writeDraft(…, now)` chỉ đổi `updatedAt`, giữ `createdAt` (E5.4).
- `applyDraftPoll` gọi `poll.redraft(…)` (E21) hoặc `post.removePoll()` (E22).
- `applyChanges` gọi `post.keepAttachments(keep)` trước, `orphanRemoval` xóa tệp bị bỏ.
- Không đổi `groupId`.

### 7.4 Server: phần chung của lệnh gửi và quét

- **Kiểm chung trong `PostServiceImpl.submit` (giao dịch 1), theo thứ tự:**
  1. `postRepository.findByIdForUpdate(postId)`. Không có hoặc không phải tác giả → `POST_NOT_FOUND` (E1).
  2. `!post.isSubmittable()` → `POST_NOT_SUBMITTABLE` (E2).
  3. `!userQueryService.getRestriction(actorId).canCreatePost()` → `POSTING_RESTRICTED` (E3).
  4. `validateSubmittable(post)`: tiêu đề không rỗng (E4); `content` có chữ hoặc có poll (E5, tệp không thay được); `title ≤ 150` và `wordCount ≤ 6000` (E7).
  5. Phân loại: `c = classificationService.getClassification(postId)` rồi `classificationService.assignToPost(postId, c.topicIds(), c.tagNames(), true)`. Thiếu Topic hoặc Topic đã bị xóa khỏi danh mục → lỗi M05 (E6).
  6. `role = userQueryService.findSummary(actorId).role()`, `aiOn = featureSwitchService.isAiOn(AI_MODERATION)` (công tắc tổng AND Moderation). Tuyến chọn theo biến thể.
  7. Mọi lỗi ở 1–5 ném trước khi đổi entity nên không ghi gì.
- **Quét sau commit (`ContentWorkflowServiceImpl.scanAndApply(postId, preApprovalAtSubmit)`, `preApprovalAtSubmit` rỗng ở bài ngoài nhóm và ở đường job):**
  - `ticket = postScanService.prepare(postId)`. Rỗng nghĩa là đã được áp → đọc trạng thái hiện tại, trả `SUPERSEDED`.
  - `result = postScanService.scan(ticket)` ngoài giao dịch.
  - `transactionTemplate.execute(…)`: `application = postScanService.applyNewSubmissionResult(ticket, result)`, rồi ghi hiệu ứng (A09) khi `application.effect != SUPERSEDED`.
  - Sau commit: `postEmbeddingService.generateFor(postId)` nếu đã đăng.
- **Chặn kết quả cũ (GA-01) trong `applyNewSubmissionResult`:** `post = postRepository.findByIdForUpdate(ticket.postId)`. Nếu `!post.isAwaitingScan() || !post.getUpdatedAt().equals(ticket.submittedAt())` → `ScanApplication.superseded(post)`, không ghi và không có hiệu ứng.
- **Hiệu ứng khi đăng (A09) trong cùng giao dịch:**
  - `notificationService.notify(authorId, POST_PUBLISHED, refs(postId))`.
  - Nếu `firstPublication`: `notificationService.notifyFollowersOfNewPost(new NewPostFacts(postId, authorId, groupId, anonymous))`.
  - Nếu `firstPublication`: với mỗi `uid` trong `mentionService.mentionedUserIds(POST, postId)` *(đề xuất)* mà `postQueryService.canView(postId, uid)`, gọi `notificationService.notify(uid, MENTION, refs(postId))`.
  - `publish(…)` đã đặt `needsEmbedding = true`.

### 7.5 Job khôi phục quét

`PendingScanJob.run()` (`@Scheduled(fixedDelay = 60 s)`, ARCH §5.20):
- `cutoff = clock.instant().minus(2 phút)` (lớn hơn thời gian quét tối đa khoảng 12 giây).
- `ids = postScanService.findStalledScans(cutoff, 50)`.
- Với mỗi ID: `contentWorkflowService.resumePendingScan(id)` = `scanAndApply(id, null)` cộng hiệu ứng sau commit. Lỗi một bài được ghi log và bỏ qua, không dừng vòng lặp.

Chạy lặp hoặc chạy đồng thời với request: lần ghi sau gặp GA-01 và trả `SUPERSEDED`, không áp hai lần, không thông báo hai lần. Có thể tốn thêm một lời gọi AI, chấp nhận được.

## 8. Biểu đồ tuần tự dùng chung

### 8.1 Client — soạn, tải tệp và lưu nháp

```mermaid
sequenceDiagram
    actor A as Tác giả
    participant P as PostEditorPage
    participant E as PostEditor
    participant U as AttachmentUploader
    participant F as PostApi
    participant H as SharedApi
    participant S as Server
    A->>P: Mở /write hoặc /p/{id}/edit
    opt Mở lại nháp
        P->>F: getPost(id)
        F->>H: apiFetch(GET /posts/{id})
        H->>S: GET /api/v1/posts/{id}
        S-->>H: 200 PostDetail
        H-->>P: draft = baseline = fromPost(post)
    end
    A->>E: Nhập tiêu đề, nội dung, Lớp, Topic, Tag
    E->>E: countWords(content), titleLength
    alt Vượt 150 ký tự hoặc 6000 từ
        E-->>A: Cảnh báo n/150 hoặc n/6000, giữ nội dung
    end
    A->>U: Chọn tệp
    U->>H: checkUpload(file, kinds)
    alt Sai loại, quá dung lượng hoặc vượt 10 ảnh / 3 tài liệu
        U-->>A: Lỗi trên mục, không gửi
    else Hợp lệ
        U->>F: stageAttachment(file)
        F->>H: apiUpload(/attachments, file, kinds)
        H->>S: POST /api/v1/attachments
        alt 201
            S-->>H: StagedUploadResponse
            H-->>U: Gán uploadId vào mục
        else 400 FILE_TYPE_NOT_ALLOWED hoặc 413 FILE_TOO_LARGE
            S-->>H: problem+json
            H-->>U: ApiError, đánh dấu mục lỗi
        end
    end
    opt Thêm poll
        A->>E: Bấm Bình chọn
        E->>E: addDefaultPoll(), chọn nhiều, ẩn kết quả
    end
    A->>P: Lưu nháp
    P->>P: pending = save
    P->>F: createDraft(input) hoặc updatePost(id, input)
    F->>H: apiFetch(POST /posts hoặc PUT /posts/{id})
    H->>S: POST /api/v1/posts hoặc PUT /api/v1/posts/{id}
    alt 201 hoặc 200
        S-->>H: DraftResponse
        H-->>P: postId, baseline = draft, navigate /p/{id}/edit
    else 400 VALIDATION_FAILED hoặc DRAFT_EMPTY
        S-->>H: problem+json
        H-->>P: fieldErrors hoặc pageError, giữ bản soạn
    else 403 POSTING_RESTRICTED
        S-->>H: problem+json
        H-->>P: restricted = true, trạng thái warned
    else 404 POST_NOT_FOUND hoặc 409 POST_NOT_EDITABLE
        S-->>H: problem+json
        H-->>P: Trang lỗi hoặc tải lại bài
    end
    P->>P: pending = null
```

[![Tuần tự client soạn và lưu nháp](diagrams/M03-00-client-save-sequence.svg)](diagrams/M03-00-client-save-sequence.svg)

### 8.2 Client — gửi bài và xử lý kết quả

Dùng chung cho hai biến thể. Mã lỗi nhóm chỉ xuất hiện ở biến thể B.

```mermaid
sequenceDiagram
    actor A as Tác giả
    participant P as PostEditorPage
    participant M as ModerationOutcomeAlert
    participant F as PostApi
    participant H as SharedApi
    participant S as Server
    A->>P: Gửi
    alt submitLock đang bật
        P-->>A: Bỏ qua lần bấm lặp
    end
    P->>P: submitLock = true, pending = submit, hiện Đang kiểm duyệt
    opt postId rỗng hoặc dirty
        P->>F: createDraft(input) hoặc updatePost(id, input)
        F->>H: apiFetch(POST hoặc PUT)
        H->>S: POST /api/v1/posts hoặc PUT /api/v1/posts/{id}
        S-->>H: 201 hoặc 200, hoặc lỗi lưu
        break Lưu lỗi
            H-->>P: ApiError, handleError, dừng gửi
        end
    end
    P->>F: submitPost(postId)
    F->>H: apiFetch(POST /posts/{id}/submit)
    H->>S: POST /api/v1/posts/{id}/submit
    Note over S: Kiểm, commit, quét tối đa khoảng 12 giây, áp kết quả
    alt 200 PUBLISHED
        S-->>H: SubmitPostResponse
        H-->>P: Toast Đã đăng, navigate /p/{id}
    else 200 PENDING, reviewQueue SYSTEM hoặc GROUP
        S-->>H: SubmitPostResponse
        H-->>P: navigate /p/{id} trạng thái pending
    else 200 REJECTED
        S-->>H: SubmitPostResponse với violationCategory
        H-->>P: outcome = response
        P->>M: Hiện nhóm vi phạm, Sửa và gửi lại, Khiếu nại
    else 400 VALIDATION_FAILED
        S-->>H: problem+json
        H-->>P: fieldErrors, giữ bản soạn
    else 403 POSTING_RESTRICTED
        S-->>H: problem+json
        H-->>P: restricted = true
    else 404 POST_NOT_FOUND hoặc 409 POST_NOT_SUBMITTABLE
        S-->>H: problem+json
        H-->>P: Tải lại bài và trạng thái
    else 403 GROUP_POST_FORBIDDEN, GROUP_LOCKED, FEATURE_DISABLED, 404 GROUP_NOT_FOUND, 400 ANONYMOUS_NOT_ALLOWED
        S-->>H: problem+json
        H-->>P: pageError, tải lại ngữ cảnh nhóm
    else Mất kết nối, NETWORK_ERROR
        H-->>P: ApiError status 0
        P->>F: getPost(postId) để biết trạng thái đã commit
    end
    P->>P: submitLock = false, pending = null
    opt Khiếu nại bài bị AI từ chối
        A->>M: Khiếu nại
        M-->>A: navigate /appeals/new?ref=… (M09)
    end
```

[![Tuần tự client gửi bài](diagrams/M03-00-client-submit-sequence.svg)](diagrams/M03-00-client-submit-sequence.svg)

### 8.3 Server — tải tệp tạm

```mermaid
sequenceDiagram
    participant C as AttachmentUploadController
    participant S as AttachmentService
    participant FS as FileStorage
    participant U as StagedUpload
    participant R as StagedUploadRepository
    C->>S: stage(uploaderId, file)
    S->>S: Suy kind và format từ contentType
    break Sai loại
        S-->>C: FILE_TYPE_NOT_ALLOWED
        Note over C: 400 problem+json, không ghi gì
    end
    S->>FS: store(file, policy, staging)
    break Quá dung lượng
        FS-->>S: FILE_TOO_LARGE
        S-->>C: 413 problem+json
    end
    FS-->>S: StoredFile url, publicId, bytes
    Note over S,R: Giao dịch ghi hàng tạm
    S->>U: of(uploaderId, stored, kind, format, now)
    S->>R: save(upload)
    R-->>S: upload.id
    S-->>C: StagedUploadView
    Note over C: 201 StagedUploadResponse
```

[![Tuần tự server tải tệp tạm](diagrams/M03-00-stage-upload-sequence.svg)](diagrams/M03-00-stage-upload-sequence.svg)

### 8.4 Server — tạo nháp mới

Nhánh cập nhật (`PUT`) khác ở các bước đã nêu tại §7.3: khóa bài, kiểm tác giả, kiểm DRAFT, không kiểm hạn chế cảnh cáo, `redraft` hoặc `removePoll`, `keepAttachments`.

```mermaid
sequenceDiagram
    participant C as PostController
    participant S as PostService
    participant Q as UserQueryService
    participant G as GroupPostPolicy
    participant E as Post
    participant PS as PollService
    participant AS as AttachmentService
    participant UR as StagedUploadRepository
    participant R as PostRepository
    participant T as ClassificationService
    participant M as MentionService
    C->>S: createDraft(authorId, cmd)
    Note over S,M: Một giao dịch @Transactional
    S->>Q: getRestriction(authorId)
    Q-->>S: UserRestriction
    break canCreatePost sai
        S-->>C: POSTING_RESTRICTED, 403
    end
    opt cmd.groupId khác rỗng, biến thể nhóm
        S->>G: evaluate(authorId, groupId)
        G-->>S: GroupPostingContext
    end
    S->>S: validateDraft(cmd)
    break Lớp sai, quá dài, poll sai, trống, vượt số tệp
        S-->>C: VALIDATION_FAILED, DRAFT_EMPTY hoặc ATTACHMENT_LIMIT_EXCEEDED, 400
    end
    S->>E: newDraft(authorId, groupId, anonymous, now)
    S->>E: writeDraft(title, content, gradeLevel, now)
    S->>PS: applyDraftPoll(post, cmd.poll, now)
    PS->>E: setPoll(Poll.draft(post, labels, allowMultiple, showResultBeforeVote, expiresAt))
    S->>AS: applyChanges(post, authorId, cmd.attachments)
    AS->>UR: findByIdInAndUploaderId(add, authorId)
    break Thiếu uploadId
        AS-->>C: UPLOAD_NOT_FOUND, 400, rollback
    end
    AS->>E: addAttachment(PostAttachment.fromUpload(post, upload))
    S->>R: save(post)
    R-->>S: post.id, cascade poll và tệp
    S->>T: assignToPost(postId, topicIds, tags, false)
    S->>M: sync(POST, postId, authorId, content)
    S->>UR: deleteAll(usedUploads)
    S-->>C: DraftView
    Note over C: Commit rồi trả 201 DraftResponse
```

[![Tuần tự server tạo nháp](diagrams/M03-00-save-draft-sequence.svg)](diagrams/M03-00-save-draft-sequence.svg)

### 8.5 Server — job khôi phục quét

Phần quét và áp kết quả được vẽ trong biểu đồ của từng biến thể: [ngoài nhóm](../M03_standalone-post/M03-01-standalone-post-detail.md#42-server--quét-và-áp-kết-quả) và [trong nhóm](../M03_group-post/M03-02-group-post-detail.md#43-server--quét-và-áp-kết-quả).

```mermaid
sequenceDiagram
    participant J as PendingScanJob
    participant PS as PostScanService
    participant R as PostRepository
    participant W as ContentWorkflowService
    J->>PS: findStalledScans(now trừ 2 phút, 50)
    PS->>R: findIdsAwaitingScan(cutoff, page)
    R-->>PS: Danh sách ID PENDING chưa vào hàng chờ
    PS-->>J: ids
    loop Mỗi postId
        J->>W: resumePendingScan(postId)
        Note over W: scanAndApply(postId, null) như luồng gửi, GA-01 chặn áp hai lần
        W-->>J: Xong hoặc lỗi được ghi log
    end
```

[![Tuần tự job khôi phục quét](diagrams/M03-00-pending-scan-job-sequence.svg)](diagrams/M03-00-pending-scan-job-sequence.svg)

## 9. Ca kiểm tra cho giai đoạn dùng chung

| SC và sự kiện | Input | HTTP và mã | Dữ liệu, hiệu ứng và trạng thái UI |
|---|---|---|---|
| SC-M03-001 M1–M6 | P301 đủ dữ liệu, Lan NONE | `POST /posts` 201 | `posts`: DRAFT/NORMAL/NONE, `created_at = updated_at = 08/11 10:00`, `grade_level = GRADE_10` (độc lập Lớp hồ sơ 12). `post_topics` có Toán, `post_tags` #daiso. Không quét. UI về `/p/301/edit`. |
| E1 | Lan MEDIUM, tạo nháp mới | 403 `POSTING_RESTRICTED` | Không có hàng mới. UI `warned`. |
| E2 | Chỉ chọn Lớp 10 | 400 `DRAFT_EMPTY` | Không ghi |
| E3 | `gradeLevel = "GRADE_9"` | 400 `VALIDATION_FAILED` `gradeLevel` | Không ghi |
| E4 | Chỉ tiêu đề, hoặc chỉ nội dung, hoặc chỉ poll hợp lệ, hoặc chỉ `add=[PDF]` | 201 | DRAFT, Topic có thể 0, Lớp có thể trống. Trường hợp chỉ PDF chứng minh C1. |
| E5 | Mở lại P301 (tạo 07/11 09:00), sửa chữ | `PUT` 200 | `created_at` giữ, `updated_at = 08/11 10:00`, không có `post_revisions`. |
| E6 | Tiêu đề A×151 hoặc 6001 từ | Client cảnh báo «151/150». Lưu → 400 `VALIDATION_FAILED`. | Bản soạn giữ nguyên. Sửa về A×150 / 6000 từ → 201. |
| E7 | Thêm `hinh.png` 5 MB và `de.pdf` 20 MB, bỏ PDF, lưu | 2× `POST /attachments` 201, rồi `POST /posts` với `add=[ảnh]` | `post_attachments` chỉ có `hinh.png`. Hàng tạm của PDF còn lại, job dọn sau 24 giờ. |
| E8 / E9 / E11 / E12 | GIF 1 MB / PNG 6 MB / ZIP / PDF 21 MB | Client chặn. Gửi thẳng: 400 `FILE_TYPE_NOT_ALLOWED` hoặc 413 `FILE_TOO_LARGE`. | Không ghi. Lưu phần chữ vẫn 201. |
| E10 / E13 | Ảnh thứ 11 / tài liệu thứ 4 | Client chặn. Gửi thẳng: 400 `ATTACHMENT_LIMIT_EXCEEDED`. | Không ghi |
| E14 / E20 | Minh `PUT /posts/301` (thêm tệp hoặc poll) | 404 `POST_NOT_FOUND` | Không ghi, không lộ bài nháp của Lan. |
| E15 | Q301 3 lựa chọn, hạn 09/11 10:00 | 201 | `polls` có `allow_multiple = true`, `show_result_before_vote = false`, `expires_at = 2026-11-09T03:00Z`, `is_closed = false`. 3 hàng `poll_options`. |
| E16 / E18 / E19 | 1 hoặc 11 lựa chọn / thiếu hạn / hạn 08/11 09:00 | 400 `VALIDATION_FAILED` `poll.options` / `poll.expiresAt` | Không ghi |
| E17 | Thêm poll thứ hai | UI khóa nút. Body có mảng → 400. | — |
| E21 / E22 | Đổi sang chọn một, thêm D, hạn 10/11 / bỏ Q301 | `PUT` 200 | `redraft`: 4 lựa chọn, `allow_multiple = false`, `show_result_before_vote = true`. `removePoll`: `orphanRemoval` xóa poll. |
| E23 | Guest mở `/write` | Client chuyển `/login?next=/write`. Gọi thẳng: 401. | Không ghi |
| Chỉ kiểm triển khai (GA-01, §7.5) | Job và request cùng áp một bài | Lần sau trả `SUPERSEDED` | Một lần chuyển trạng thái, một bộ thông báo |
| Chỉ kiểm triển khai (GA-03) | Lỗi DB sau khi đã lưu tệp tạm | 500 | `fileStorage.delete` được gọi, không còn hàng `post_attachment_uploads`. |

**Quyết định còn mở**
- Duyệt thay đổi ARCH/DB ở §3: C1, C4, C5, D-PKG, E1.
- Định dạng `ref` của M09 cho bài bị AI từ chối (`/appeals/new?ref=…`) do M09 chốt.
- Hàm `MentionService.mentionedUserIds` và `NotificationService.notifyFollowersOfNewPost` là đề xuất mới so với ARCH.
