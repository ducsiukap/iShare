# Review thiết kế module Interaction — phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Thành viên 2 theo PLAN002/ARCH v0.11. Đã soạn và tự review **5/5 luồng trong checklist**; mỗi luồng có một design.md cuối cùng và SVG đi kèm. Chưa gen application code, chưa chạy runtime; tất cả đang chờ user review.

## 1. Tài liệu đầu ra

| Luồng | Class / sequence / SVG | E / terminal nguồn | IMP dự kiến | Trạng thái / điểm mở |
|---|---|---|---|---|
| [Lưu và bỏ lưu bài viết](bookmark-unbookmark-post/design.md) | 2 / 3 / 5 | 6 / 8 | 10 | NOTE-M02-04 |
| [Dọn Bookmark và chuyển/dọn quan hệ theo lifecycle](cleanup-and-transfer-relations/design.md) | 1 / 3 / 4 | 0 / 0 | 12 | DR-TOPIC-CATALOG-GUARD |
| [Theo dõi và bỏ theo dõi User hoặc Topic](follow-unfollow-user-topic/design.md) | 2 / 3 / 5 | 14 / 16 | 10 | GAP-SC-M07-002, DR-TOPIC-CATALOG-GUARD |
| [Xem danh sách Bookmark cá nhân](view-bookmarks/design.md) | 2 / 2 / 4 | 6 / 7 | 11 | Đạt tự review tài liệu |
| [Xem danh sách follower và following](view-follow-lists/design.md) | 2 / 2 / 4 | 5 / 6 | 9 | Đạt tự review tài liệu |

Tổng **5 tài liệu thiết kế, 9 class diagram + 13 sequence = 22 SVG**. Bốn luồng UI có lớp/sequence client và server; luồng lifecycle nội bộ có lớp server cùng ba sequence Post/User/Topic, client ghi N/A vì không có màn hình. Không tạo analysis/detail/report cho mỗi luồng.

Đã đối chiếu **6 SC primary, toàn bộ 31 nhánh E và 37 dòng hậu điều kiện terminal**. AUT-M02-003 primary được nối lifecycle; SC-M05-005/006, SC-M01-022 và AUT-M01-002 chỉ supplementary/handoff, không đếm lại ownership của Topic/User. Có **52 ca IMP** dự kiến cần chạy khi implement; không phải 52 runtime tests đã pass.

## 2. Các quyết định cần giữ khi gen code

- Follow chỉ User/Topic, không self-follow; không bắt đầu follow BANNED. Quan hệ cũ với BANNED/DEACTIVATED giữ lại và vẫn được unfollow. Following feed/Notification không dùng nhầm bộ lọc ACTIVE của danh sách công khai.
- User follow mới gọi Notification owner qua workflow. Notification dedup actor→recipient trong toàn lịch sử; bỏ rồi follow lại tạo timestamp quan hệ mới nhưng không tạo NEW_FOLLOWER lần hai. Topic follow và Bookmark không tạo Notice/email.
- Public follower/following counts chỉ tính User peer ACTIVE, không Topic. Guest xem count trên profile hợp lệ nhưng không mở danh sách. Query own follows rồi batch User owner; scan tới đủ eligible/EOF và count toàn bộ population, không cap tổng quan hệ hoặc N+1.
- Follow XOR target, self-check và unique pair; Bookmark unique user-post. Source hiện chưa đủ constraints; phải triển khai schema/constructor validation đúng phạm vi. New constructors dùng 4 args Follow, 3 args Bookmark; merge Follow dùng UPDATE giữ timestamp, không constructor/reinsert.
- Bookmark save cần current Post viewability; FULLY_LOCKED vẫn cho lưu/bỏ lưu. **DELETE own Bookmark không yêu cầu quyền mở Post**, kể cả placeholder. Không áp global PostDetail read gate lên route un-save này.
- Danh sách riêng owner giữ mọi retained Bookmark slot đúng savedAt order. Bài tạm không xem được → “Nội dung không tồn tại”, không title/author/reason bí mật; vẫn có Bỏ lưu. Xem được lại thì hiện ở vị trí/timestamp cũ. Empty khác danh sách toàn placeholder.
- Post permanent hoặc author DELETED → dọn Bookmark thật; User owner DELETED → dọn own Bookmark và outgoing/incoming Follow. **SC-M01-022 là vô hiệu hóa tạm, không purge**. Không xóa upvote/điểm/Notification/history của module khác bằng Interaction.
- Required cleanup commit cùng lifecycle transition. GET Bookmark read-only; trường hợp dữ liệu cũ trái invariant permanent-orphan trả lỗi kỹ thuật và cần repair có kiểm soát, không giả placeholder tạm hoặc tự xóa âm thầm trong GET. Không thêm Interaction Scheduler vì thấy AUT.
- Topic merge dedup source nếu đã có target, giữ target timestamp; phần còn lại đổi FK và giữ source timestamp/id. Standalone Topic delete chỉ xóa Topic follows sau Topic owner chấp nhận điều kiện mọi nonDraft. Catalog guard kế thừa Topic, không khóa JVM hoặc chờ guard theo vòng ngược.
- Giữ các port caller đã công bố: Post `BookmarkCleanupService.removeForPermanentPost`, Account `InteractionErasureService.eraseFollowsAndBookmarks`, Topic `InteractionTopicService.transferFollows/removeTopicFollows/followCount`. Bridge delegate logic own module, không thay caller bằng tên mới hoặc SQL xuyên owner.

## 3. Điểm còn mở

| ID | Phạm vi | Đề xuất / giới hạn |
|---|---|---|
| GAP-SC-M07-002 | Bắt đầu follow User DEACTIVATED | Nguồn chưa chốt. Không tự đặt luật chỉ ACTIVE hoặc tự cấm mọi trạng thái khác. Các nhánh ACTIVE/BANNED/self/Guest và unfollow quan hệ cũ đã thiết kế đầy đủ. |
| NOTE-M02-04 | Un-save khi own Bookmark không tồn tại; UX lỗi mạng/lưu trữ | Đề xuất technical DELETE idempotent200 savedfalse; network unknown refetch trước thao tác tiếp. Đây chưa là yêu cầu/SC được duyệt, giữ điểm mở để review. |
| DR-TOPIC-CATALOG-GUARD | Follow Topic cạnh tranh merge/delete và lifecycle | Tái dùng tryShared/tryExclusive transaction-scoped advisory guard đã đề xuất ở Topic. Cần triển khai mọi writer và nghiệm thu cạnh tranh trước bật chức năng lifecycle; không tự coi DR cũ đã được user duyệt. |

Checklist tích **hai luồng truy vấn** sau tự review tài liệu. Ba luồng còn điểm mở giữ chưa tích, nhưng đã có đầy đủ đầu ra để review. User approval, technical documentation status và runtime là ba trạng thái riêng.

## 4. Trade-off đã đối chiếu

1. **Batch owner ports + full count scan** giữ ADR003 và exact active counts, nhưng O(n) theo số quan hệ. Foreign SQL JOIN nhanh hơn nhưng vi phạm boundary; read model cần thiết kế đồng bộ trạng thái. Chọn batch trước, đo thật rồi quyết định tối ưu, không cắt count để che chi phí.
2. **Cleanup đồng bộ cùng transaction** giữ consistency sau commit, đổi lại transaction có thể dài. Async purge/outbox cần cửa sổ orphan, read policy, retry và ADR mới. Baseline hiện chọn direct required workflow, không tự tạo cơ chế nền mới.
3. **Desired-state POST/DELETE + unique và khóa owner theo thứ tự** làm thao tác của một actor serialize nhưng xử lý duplicate/race dễ kiểm chứng. Toggle hoặc check-exists ngoài transaction có thể đảo trạng thái/lưu trùng; unique-only retry cần retry toàn transaction, không bắt lỗi rồi chạy tiếp rollback-only.

## 5. Bằng chứng kiểm định tài liệu

- Render/check **22 Mermaid/SVG**: đạt; nền trắng opaque phù hợp khi xem trên nền tối.
- Check **13 sequence authored 1..N**: đạt, không sinh diễn giải tự động thay nội dung nghiệp vụ.
- Audit **274 liên kết** của năm design.md: không hỏng; SHA-256 nguồn không drift; method calls trong sequence có declaration tương ứng.
- Đã xem contact sheet của cả năm luồng và hình class server lifecycle. Đã chỉnh return path qua bridge để receipt nội bộ map sang đúng kiểu caller nhận.
- Chưa chạy application compile, PostgreSQL concurrency hoặc browser nghiệp vụ; nguồn frontend vẫn có PlaceholderPage và chưa có feature Interaction hoàn chỉnh. IMP là tiêu chí triển khai, không bằng chứng runtime.

## 6. Đường đọc và tiến độ

[Checklist chung](../CHECKLIST.md#tv2--interaction) · [Manifest TV2](../flow-manifest-tv2.json) · [Coverage TV2](../coverage-register-tv2.md) · [Review Topic](../topic/REVIEW.md).

Nên đọc Follow/Bookmark mutation trước, rồi hai query, cuối cùng lifecycle và caller contracts. Trước khi gen phần phụ thuộc điểm mở, chốt đúng mục3; các phần đã rõ vẫn có interface/DTO/query/transaction/control/sequence/IMP chi tiết để triển khai.

TV2 hiện **13/72 luồng mới có tài liệu** (Topic8 + Interaction5), **59 chưa soạn**; 3 luồng đạt tự review tài liệu và 10 luồng còn điểm mở. Một tài liệu bổ sung Tag không tăng số72. Manifest/49 luồng TV1 giữ nguyên.
