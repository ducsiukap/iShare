# M04 · Bình luận và trả lời bình luận — phân tích và thiết kế

[Chi tiết triển khai](detail.md) · [Báo cáo](report.md)

## 1. Kịch bản và kết quả từng bước

[FR-M04 v1.4](../../../../../../docs/specs/fr/FR-M04.md) quyết định luật, [SC-M04 v1.5](../../../../../../docs/specs/scenarios/M04/SC-M04.md) mô tả hành vi. [ARCH v0.5](../../architecture/ARCH-001-kien-truc-va-skeleton.md) §5.11/5.19–20, §6, [kế hoạch H35](../../architecture/ARCH-001-v0.5-revision-plan.md) và [downstream §1–2](../../architecture/review-v0.5/downstream-changes.md) quyết định triển khai. [CD-M04](../../data-model/cd/CD-M04.md) và [DB-M04](../../data-model/db/DB-M04.md) mô tả Comment và hai FK tự tham chiếu. [Routes](../../../../../../docs/specs/design/handoff/routes.md), [UI-KIT](../../../../../../docs/specs/design/handoff/UI-KIT.md) và [brief sửa UI nhóm G2](../../../../design/output/design-audit/UI-FIX-BRIEF-for-Claude-Desktop.md) xác định thành phần màn hình. Các helper, factory, DTO bên dưới là thiết kế đề xuất. SCR-M04-01 nằm trong chi tiết bài. Route và UI handoff là nguồn cho thao tác mở trang; SC-002 và SC-003 bắt đầu tại lựa chọn viết hoặc trả lời.

| Bước | Actor / trigger | Thay đổi FE | BE và kết quả quan sát được |
|---|---|---|---|
| SC-M04-001 M1–M2 | Mở bình luận P401 | Mở ThreadBoundary ở PostDetailPage | Kiểm quyền xem, lấy trang gốc Top kèm replies, trích dẫn, tổng hiển thị. Đổi sort chỉ tác động thứ tự gốc. |
| SC-M04-002 M1–M2 | Lan chọn viết gốc | ComposeBoundary mở dưới bài, không có quote | Dùng quyền hiện hành từ dữ liệu trang. Chưa tạo bình luận. |
| SC-M04-003 M1–M2, E1–E3 | Hà bấm Trả lời trên C401 hoặc R411 | Cùng ComposeBoundary mở dưới đích, hiện quote và Hủy | Đích phải nhìn thấy. Chọn R411 gắn parent=C401 và repliedTo=R411. R411 còn được trả lời kể cả C401 chỉ còn dấu thay thế. |
| SC-M04-002/003 M3 | Gõ và gửi | Đếm từ trên chữ người dùng nhập, khóa nút khi gửi | Chỉ chuyển document và ID đích tùy chọn. Quote hệ thống và root không phải dữ liệu tin cậy từ client. |
| SC-M04-002/003 M4 | Server nhận lệnh | Khi thành công hiện bình luận mới và tổng mới | Kiểm lại quyền, khóa, trạng thái đích; lưu NORMAL và lập thông báo theo người nhận. Kết thúc request trước lần quét nền. |
| SC-M04-003 E4/E9–E14 | Đích mất/khóa/quyền đổi hoặc nội dung sai giữa lúc soạn và gửi | Giữ draft, báo lỗi đúng màn, làm mới đích/quyền nếu cần | Từ chối trước khi lưu. AI không tham gia quyết định nhận lệnh. |

## 2. Từ giao diện tới từng thành phần

| Boundary | Control | Vai trò | Dữ liệu và sự kiện |
|---|---|---|---|
| ThreadBoundary | outRootRows | out | Trang gốc và reply, quote đích, thời điểm, tên, dấu chỉnh sửa. |
| ThreadBoundary | inOutSort | in/out/sub | Hiện Top mặc định; đổi sang newest/oldest gọi reload. |
| ThreadBoundary | subLoadMore | sub | Cuộn hết lô, dùng cursor trả về. |
| ThreadBoundary | outVisibleCount | out | Tổng gốc và reply hiển thị bình thường, bỏ các placeholder. |
| ThreadBoundary | subWrite | sub | Chọn viết ở cấp bài nếu được phép. |
| ThreadBoundary | subReply | sub | Mở composer theo ID dòng được bấm; dấu xóa không có nút. |
| ComposerBoundary | inContent | in | Document tối giản; format cho phép theo BR-M04-01. |
| ComposerBoundary | outWordCount | out | Cảnh báo khi vượt 1.000 từ, giữ nguyên nội dung. |
| ComposerBoundary | outReplyContext | out | Tên và phần đầu nội dung đích hiện tại, một dòng. |
| ComposerBoundary | outBlockedReason | out | Cho biết tác giả hay Mod khóa, hạn chế tài khoản hoặc quyền nhóm. |
| ComposerBoundary | subSend | sub | Gọi lệnh tạo theo root/reply và phản hồi lỗi tại chỗ. |
| ComposerBoundary | subCancel | sub | Hủy reply, bỏ đích và đóng composer tại dòng. |

## 3. Từ control tới thao tác logic

| Bước và control | Operation(input) → output | Owner và lý do |
|---|---|---|
| 001 M2, outRootRows/inOutSort | listVisibleComments(post,viewer,sort,cursor) → threadPage | CommentThread phối hợp đọc các Comment của đúng Post, kiểm quyền xem từ Post. |
| 003 M1, subReply | selectReplyTarget(comment) → replyContext | ComposerBoundary cần đích vừa chọn và quote, hoàn toàn ở client. |
| 002/003 M3, subSend | validateContent(document) → validContent/fieldError | CommentContent sở hữu kiểu định dạng và giới hạn từ. |
| 002 M4, subSend | createRoot(post,author,body,now) → Comment | Kết quả là Comment. Comment sở hữu hai FK trống và trạng thái khởi tạo. |
| 003 M4, subSend | createReply(post,author,visibleTarget,body,now) → Comment | Comment lấy gốc của target, giữ cả target thực sự. Một reply thuộc đúng một gốc. |
| 002/003 M4 | publishComment(command) → createdComment | Use case điều phối kiểm quyền, persistence, mention và thông báo nhiều owner. |

```mermaid
classDiagram
class ThreadBoundary {
  outRootRows
  inOutSort
  outVisibleCount
  subReply
  subWrite
  subLoadMore
}
class ComposerBoundary {
  inContent
  outReplyContext
  outWordCount
  outBlockedReason
  subCancel
  subSend
  selectReplyTarget(comment)
}
class CommentThread {
  listVisibleComments(post,viewer,sort,cursor)
}
class CommentContent {
  validateContent(document)
}
class Comment {
  content
  publishedAt
  modState
  createRoot(post,author,body,now)
  createReply(post,author,target,body,now)
}
ThreadBoundary --> ComposerBoundary
ThreadBoundary --> CommentThread
ComposerBoundary ..> Comment
Comment *-- CommentContent
Post "1" -- "0..*" Comment
Comment "0..1" <-- "0..*" Comment : parent
Comment "0..1" <-- "0..*" Comment : repliedTo
```

![Mô hình phân tích](diagrams/analysis-classes.svg)

## 4. Thiết kế tĩnh và luồng FE

ThreadBoundary tách thành CommentSection điều phối query, Comment hiển thị một dòng. ComposerBoundary ánh xạ vào CommentComposer dùng lại ở cấp bài và cấp dòng. PostDetailPage cung cấp quyền hiển thị và postId. Khác biệt root/reply nằm ở target và vị trí composer; cả hai nhánh dùng một mutation.

| Control → owner | Prop/state có kiểu, nguồn và vòng đời | Hành vi |
|---|---|---|
| outRootRows, outVisibleCount, subLoadMore → CommentSection | pages:CommentPage[] từ GET, nextCursor:string? từ trang cuối, queryKey=(postId,sort); reset khi đổi trang/bộ xếp | load thêm theo cursor, lấy tổng từ server. |
| inOutSort → CommentSection | sort:Sort=TOP do người xem đổi | Thay key, bỏ response của key cũ, tải trang đầu mới. |
| subReply, outReplyContext → Comment / CommentSection | item:CommentView, target:CommentView? ban đầu null; bấm Reply gán target, đổi bài/Hủy xóa target | Target là reply vẫn mở ở cấp hai. Với placeholder chỉ xuất nhãn. |
| subWrite, outBlockedReason → CommentComposer | blockedReason:string? từ quyền/khóa của bài; page truyền onSubmit; target null khi viết gốc | Guest nhắc đăng nhập. LOCKED/FULL_LOCK hiển thị lý do đúng người khóa. |
| inContent, outWordCount → CommentComposer | draft:EditorDoc rỗng, count:int tính lại mỗi thay đổi, fieldError:string? | Chấp nhận bold/italic/inline code/LaTeX/link/mention/blockquote; bỏ file và node ngoài tập. |
| subSend, subCancel → CommentComposer | pending:boolean=false; onSubmit(draft,targetId?) do page/section truyền | Chặn gửi trùng; 201 xóa draft, hủy reply và làm mới query; lỗi giữ nội dung. |

Luồng FE: PostDetailPage → CommentSection.load → PostApi.getComments → apiFetch → Server → CommentSection/Comment. Sau khi đọc, Comment chọn target, CommentComposer gọi onSubmit, CommentSection chuyển request tới PostApi, nhận response và làm mới đúng cây. Theo brief UI G2 mục 5/17, kiểu replying có Hủy, quote và trạng thái locked-full. Gốc xóa có replies hiện “[Bình luận đã bị xóa]”, quote trỏ vào đích đã mất hiện “trả lời [bình luận đã bị xóa]”. Các trạng thái này thuộc thiết kế UI đang cập nhật.

## 5. Thiết kế tĩnh và luồng BE

| Package / lớp nhận trách nhiệm | Hàm, input → output | Caller, dữ liệu, lỗi và mục đích |
|---|---|---|
| vn.ishare.post.controller.CommentController | list(postId:long,sort:Sort,cursor:String?,principal?) → CommentPage | GET từ FE, map sort/quyền, trả 200 hoặc 404 khi bài ngoài phạm vi xem. |
| vn.ishare.workflow.controller.ContentWorkflowController | create(postId:long,input:CreateCommentRequest,principal) → CommentResponse | POST từ FE, lấy actor từ phiên, bind content và replyToCommentId. |
| vn.ishare.workflow.service.impl.ContentWorkflowServiceImpl | createComment(actorId:long,postId:long,targetId:Long?,content:String) → CommentCreated | Mở một giao dịch CommentService → MentionService → NotificationService. Chỉ trả thành công sau commit. |
| vn.ishare.post.service.impl.CommentServiceImpl, triển khai CommentService | list(postId,sort,viewerId,cursor) → CursorPage<CommentView>; create(authorId,postId,replyToCommentId,content) → CommentCreated | Đọc quyền Post/Group, kiểm canComment, gọi repository, validate và factory; map entity đã có ID. |
| post.repository.CommentRepository | pageRoots(postId,sort,cursor) → RootRow[]; replies(rootIds) → ReplyRow[]; findTargetForUpdate(postId,targetId) → Optional<Comment>; save(Comment) → Comment | Projection lấy quote hiện hành, đích hoặc khóa ghi tương ứng. DB khóa cùng bài/trạng thái trong đường đổi quyền nội dung để ngăn tính hợp lệ thay đổi giữa check và insert. |
| post.entity.Comment | createRoot(post,author,content,now) → Comment; createReply(post,author,target,content,now) → Comment | Tạo entity dưới invariant cùng bài, đúng hai cấp. Reply tới reply lấy target.parent làm parent. |
| workflow.CommentScanJob, post.service.CommentScanServiceImpl | run(); pickThreads(batchSize) → ThreadScanTask[]; apply(task,result) → CommentScanApplied | Job quét theo tốc độ sau khi ghi, không dựa bộ nhớ. Đọc ngoài giao dịch AI, về giao dịch kiểm phiên bản/trạng thái trước khi cập nhật và phối hợp các module M08/M12/M07. |

Luồng BE bắt đầu ở controller của request đọc hoặc ghi. Việc tạo comment chỉ ghi qua module post, mention/thông báo qua service sở hữu. Đọc projection không làm phát sinh lệnh cập nhật. Hai khóa parent_comment_id, replied_to_id là FK nullable riêng. scanned_at đã có trong DB-M04; §1–2 của downstream không bổ sung cột comment cho luồng này. Phần BE chính và các mối quan hệ được vẽ trong [detail](detail.md).