# M04 · Bình luận và trả lời bình luận

[Vietnamese Doc] Thiết kế để review · FR-M04 1.4, UC-M04-001/002/003/007, SC-M04-001/002/003. Người xem mở luồng trong bài. Người có quyền chọn viết gốc hoặc trả lời, gửi và thấy nội dung ngay trong luồng hai cấp. Hai thao tác dùng chung trình soạn và cùng giao dịch. Trả lời có thêm một đích và một gốc do server xác định. Sửa/xóa, xem lại bình luận bị ẩn, upvote và điều hành nhóm là các mục tiêu riêng.

## 1. Từ bước kịch bản tới màn hình và thao tác

| Bước và lớp biên | Điều khiển | Vai trò | Dữ liệu → thao tác → kết quả |
|---|---|---|---|
| SC001 M1–M2 · ThreadBoundary | Phần Bình luận và số đếm | out | Số bình luận bình thường, gồm trả lời. Dấu thay thế không tính. |
| SC001 E2–E4 | Top / Mới nhất / Cũ nhất | in/sub | Đổi `sort`, bỏ cursor cũ → `list` → chỉ đổi thứ tự gốc. |
| SC001 M2, E5–E12 | Dòng bình luận | out | Avatar/tên theo trạng thái tài khoản, thân, giờ, upvote, nhãn đã chỉnh sửa, dấu thay thế nếu gốc còn con hiện được. |
| SC001 M2, E6/E8 | Dòng trích dẫn | out | Đọc tên và phần đầu thân hiện tại của đích, tối đa một dòng. Đích đã xóa/ẩn hiện “trả lời [bình luận đã bị xóa]”. |
| SC002 M1–M2 · ComposerBoundary | Viết bình luận | in | Chọn chế độ gốc khi `commentPermission` cho phép; hai liên kết bình luận đều rỗng. |
| SC003 M1–M2, E1/E2 | Trả lời trên dòng đang hiện | sub | Chụp ID đích, tên và trích dẫn để mở composer. Trả lời con còn hiện hợp lệ kể cả khi gốc đang là dấu. |
| SC003 M2 | Tiêu đề Trả lời và Hủy | out/sub | Hiện tên đích; hủy đóng trình soạn trả lời tại chỗ, không gửi POST. |
| SC002/003 M3 | Ô nội dung và thanh định dạng | in | Tiptap giới hạn đậm, nghiêng, code trong dòng, LaTeX, liên kết, nhắc tên, trích dẫn. Không có tệp. Chọn mention giữ ID trong node. |
| SC002/003 M3–M4 | Bộ đếm từ và lỗi | out | Đếm phần chữ hiển thị trong body; trích dẫn người viết tự gõ có tính, trích dẫn đích tự sinh nằm ngoài body. |
| SC002/003 M3–M4 | Gửi | sub | content + replyToCommentId? → kiểm lại quyền/dữ liệu → bình luận mới hoặc lỗi tại chỗ. |
| SC001 E13–E17, SC002 E12, SC003 E18 | Đăng nhập | sub | Guest đọc bài công khai. Yêu cầu ghi cần phiên; khi mất phiên đang soạn giữ bản nhập. |

`ThreadReader.list(viewer,post,sort,cursor)` phối hợp quyền bài, danh tính và hai cấp bình luận. `WriteComment.submit(actor,post,target?,body)` điều phối tạo, mention và thông báo. `Comment` sở hữu quan hệ gốc, đích và trạng thái. Một bài có nhiều bình luận; một người viết có nhiều bình luận. Mỗi trả lời có đúng một gốc và một đích, cùng bài; hai ID có thể trùng nhau.

```mermaid
classDiagram
class ThreadBoundary {
 out_count
 in_sub_sort
 out_rootsAndReplies
 out_quote
 sub_openReply
}
class ComposerBoundary {
 in_content
 out_wordCount
 out_error
 sub_cancel
 sub_send
}
class ThreadReader {
 list(viewer, post, sort, cursor)
}
class WriteComment {
 submit(actor, post, target, body)
}
class Comment {
 content
 createRoot()
 createReply()
}
ThreadBoundary ..> ThreadReader
ThreadBoundary --> ComposerBoundary
ComposerBoundary ..> WriteComment
ThreadReader ..> Comment
WriteComment ..> Comment
Post "1" -- "0..*" Comment
User "1" -- "0..*" Comment
Comment "0..1" <-- "0..*" Comment : root
Comment "0..1" <-- "0..*" Comment : repliedTo
```

![Quan hệ gốc và đích của một trả lời](diagrams/m04-analysis.svg)

## 2. Ánh xạ sang thiết kế

| Boundary / lớp | Thuộc tính đã gán kiểu và vòng đời | Nguồn dữ liệu, sự kiện và kết quả |
|---|---|---|
| CommentSection ở PostDetailPage | `postId: number` từ route; `sort: Sort=top`; `cursor: string|null=null`; `target: CommentRow|null=null` | `PostDetail.commentPermission` điều khiển composer. Khi đổi sort bỏ cursor; danh sách theo khóa postId/sort. Load thêm nối theo ID. |
| CommentRow (UI Kit Comment) | `item: CommentView`, `placeholder: boolean`, `repliedTo: Quote|null` | Item có thân, thời điểm và publicAuthor, mỗi hành động Trả lời phát đúng ID của dòng. Dòng giữ chỗ chỉ để đọc. |
| CommentComposer | `content: EditorDoc` ban đầu trống, `target` từ page, `wordCount: number` dẫn xuất, `pending: boolean=false`, `error: ApiError|null` | Thay body cập nhật đếm; gửi serialize → PostApi. Chỉ xóa draft sau 201; lỗi xác thực/lưu giữ draft để người gửi xử lý. |
| CommentController / ContentWorkflow | GET gọi CommentService.list, POST lấy actor từ principal và gọi điều phối của workflow | DTO transport chứa id/name/body/count; HTTP dừng ở controller. Module post sở hữu Comment; workflow gọi post, notification và các service cần thiết. |
| CommentRepository / CommentServiceImpl | Query gốc, trả lời, đích, số bình thường. Repository lấy Post và target theo ID để kiểm lại trước tạo. | Factory Comment đặt parent và repliedTo độc lập; người dùng không truyền root hay createdAt. Lấy projection cho người xem để tránh lộ dữ liệu đã ẩn. |

[Sơ đồ lớp và hợp đồng chi tiết](detail.md) · [Báo cáo](report.md). Trạng thái của SCR-M04-01 gồm default, empty, loading, long và replying; guest, warned, locked, locked-full liên quan quyền; validation quá 1.000 từ. Hidden/deleted biểu diễn kết quả đọc có dấu; editing và các menu là điểm giao với UC khác. [Artboard trả lời](../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--replying--desktop.dc.html) xác nhận “Trả lời …”, “Hủy”, “Viết trả lời”, “Gửi”. [Artboard validation](../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--validation--desktop.dc.html) ghi “Bình luận dài hơn 1.000 từ”. UI nằm trong `/p/{id}` và nhận deep link `#c-{id}`. DD-UI-12 quy định avatar cạnh tên.

**Trạng thái nguồn.** CD/DB-M04 v1.0 đã chốt. NOTE-M04-02/03 giữ hai chuỗi thay thế riêng, không ấn định độ dài trích dẫn theo ký tự hoặc tự gửi lại sau lỗi. TBD-M04-01 đã đóng. M04 áp dụng cổng bài của M03 và quyền nhóm M11. Quét riêng theo FR-M08-08 và ARCH §5.11/§5.19.

**Nguồn** — [FR-M04](../../../../../../docs/specs/fr/FR-M04.md) đã chốt, [US-M04](../../../../../../docs/specs/us/US-M04.md) theo skill 2.3, [SC-M04](../../../../../../docs/specs/scenarios/M04/SC-M04.md) bản review theo skill 1.5. [ARCH-001 v0.5](../../architecture/ARCH-001-kien-truc-va-skeleton.md) chờ duyệt triển khai, [CD-M04](../../data-model/cd/CD-M04.md), [DB-M04](../../data-model/db/DB-M04.md) và [delta DB/CD](../../architecture/review-v0.5/downstream-changes.md). UI bàn giao theo [inventory 1.1](../../../../../../docs/specs/design/screen-inventory.md), [route 1.1](../../../../../../docs/specs/design/handoff/routes.md), [UI Kit 1.2](../../../../../../docs/specs/design/handoff/UI-KIT.md) và [DESIGN 1.3](../../../../../../docs/specs/design/DESIGN.md).
