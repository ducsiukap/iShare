# Review thiết kế Discovery — Tìm kiếm và Feed

[Vietnamese Doc] — 07/12/2026. Thành viên1, module code `discovery` theo PLAN002/ARCH v0.11. Chưa gen code/runtime; user review pending.

## 1. Đầu ra và cách đếm

Đã viết **3/3 luồng feed mới trong checklist**, mỗi luồng một design.md có client/server class, client sequence, server list và server banner sequence. Tổng **6 class +9 sequence =15 SVG**. Đã thêm **1 tài liệu hoàn thiện mục rà ADR tìm kiếm** cho4 biến thể cũ, thêm2 class+3 sequence=5 SVG; không tạo hành trình mới trong49 candidates. Tổng lượt này4 tài liệu chính/20 SVG/12 sequence.

| Tài liệu | Source SC | Class / sequence / SVG | E / terminal occurrences |
|---|---|---|---|
| [Feed người dùng và Topic đang theo dõi](following-feed/design.md) | SC-M14-003, SC-M14-006 | 2 / 3 / 5 | 29/31 |
| [Feed nhóm đang tham gia](group-feed/design.md) | SC-M14-004, SC-M14-006 | 2 / 3 / 5 | 29/31 |
| [Feed bài mới ngoài nhóm](newest-feed/design.md) | SC-M14-005, SC-M14-006 | 2 / 3 / 5 | 22/24 |

[Rà ADR tìm kiếm và contract bổ sung](search-contract-alignment/design.md) nối autocomplete, query-search, filter-browse và local history đã có. Đã kiểm kê6 SC/88 E của source M06, không chứng nhận code/thiết kế cũ hoàn tất khi NOTE chưa chốt. Bốn bộ báo cáo Gemini giữ nguyên.

Feed bao4 SC khác nhau (SC003/004/005/006) với48 E và52 terminal source rows. Ba tài liệu có80 E/86 terminal occurrences vì SC006 banner được dẫn trong cả3 flow; không đếm thành80 business flows. Có51 IMP cases dự kiến cho feed và17 ca bổ sung search. Không phải68 runtime tests đã pass.

## 2. Những khác biệt phải giữ khi code

| Phạm vi | Quy tắc |
|---|---|
| Following | Người hoặc Topic đang theo dõi, một Post một lần; anonymous chỉ qua Topic; loại mọi Private kể cả viewer là member. |
| Group | Chỉ nhóm đang là thành viên, Public/Private; không gồm nhóm Public đã rời hoặc nhóm chưa tham gia. |
| Newest | Ngoài mọi nhóm, Guest được xem; không cho ADMIN bypass để thêm bài nhóm. |
| Search | Private current member được tìm; HEAVY×.5 chỉ sort relevance, không feed/newest/top; anonymous following match qua Topic. |
| GroupOFF | Feed/search entries còn hiển thị theo scope, mở/tương tác request mới qua Group/Post gate; không gọi normal Post detail20lần để populate card. |
| Empty routes | Following→/search idle, chưa q/filter thì không tự search; Group→/groups directory với quyền hiện tại kể cả GroupOFF; Newest empty copy còn GAP001. |
| BANNED/HEAVY | Tác giả vẫn có bài, không lọc do ban/warning; nhãn ban chỉ cạnh danh tính được phép, không public warning. Viewer bị ban theo AccountGate riêng. |

Gọi trực tiếp owner batch services: Post tự query posts/upvotes/comments của mình; Group/User/Topic/Interaction tự query bảng sở hữu. Discovery chỉ repository ba bảng Trending. Follow thuộc interaction dù source BA M07. Entity association không cấp quyền query foreign tables. Không copy VisiblePostSql/FollowingScopeSql với JOIN xuyên module từ thiết kế cũ. DTO numeric ApiResponse theo ApiExceptionHandler source, không ProblemDetail/businessCode chuỗi.

## 3. Các quyết định cần review

**DR-DISCOVERY-BANNER-ALL:** ARCH §5.16 ghi trần200/gợi ý reload, trái FR-M14-08.07 và BR18/SC006 yêu cầu chèn tất cả. Thiết kế theo FR/SC, giữ API route và đề xuất base/upper/prependCursor, mỗi request20 rồi drain mọi page.30mới→20+10;205mới→11page, không cắt200/reloadtab. Giữ old-tail, prependBuffer chỉ merge khi complete và giữ anchor theo postId/viewport offset. Đây là đề xuất thay ARCH, chưa sửa source ARCH.

**GAP-SC-M14-001/002/003/004/005:** lỗi/cursor/empty, tie timestamp, mốc bài mới/restore/quan hệ đổi với bài cũ, giao nhau staff-anonymous-ban và consistency khi nhiều request vẫn chưa được nguồn chốt hết. Keyset ID tie-break,30s poll, per-request REPEATABLE_READ và scope fingerprint là technical proposals, không tự đóng GAP. Head/tail không freeze relation cũ: unfollow/rời trước read/click phải trả current scope; fingerprint chỉ chốt giữa các trang cùng một prepend.

**DR-GROUP-MEMBERSHIP-LIFECYCLE:** feed Group và Search/Following với Group context phụ thuộc baseline [Group REVIEW](../group/REVIEW.md). Source chưa có leftAt, proposed historical membership giữ Post holder FK; query current=leftAtNULL cần triển khai đồng bộ. Không giữ historical row rồi cấp quyền Private cho người đã rời.

**NOTE-M06-01/02/03:** vị trí business filters so với Top120, equality history theo case/space/dấu, tie/cursor/snapshot khi concurrent changes chưa chốt. Bản cũ đã chọn lọc trước và trim history nhưng đó không phải quyết định stakeholder đã duyệt. Bản bổ sung giữ lựa chọn và trade-off rõ, exact original-string examples, không bịa runtime HTTP cho nhánh chưa có nghiệp vụ. Structured GAP table M06 hiện trống, không tự gán GAP ID nguồn không tồn tại.

**Text/vector:** Post source chỉ content JSON và vector/needsEmbedding, không plainText/content_text/textVersion/embeddingTextVersion đã implement. PostContentTextExtractor là proposal, dùng cùng node schema editor. Full-text/150-character excerpt lấy phần chữ, không JSON markup hoặc poll/tệp; không query cột không tồn tại. Tối ưu materialized searchText/index hoặc current-vector version cần đồng bộ bộ Post, chưa có runtime proof. Không query embedding/ghi query log trong feed; search query embedding không có AiDecisionLog hoặc server history.

## 4. Source status, reuse và giới hạn

FR-M14 v1.1, FR-M06 v1.5 đã chốt; US hai module Chờ duyệt, SC hai module v1.5 Đang soạn. Handoff DESIGN v1.3 cập nhật05/12: banner không đếm số, error “Chưa tải được bảng tin”, idle/endcap/guestprompt có state. FE HomeFeedPage/SearchPage hiện chỉ PlaceholderPage, BE Discovery service/controller chỉ skeleton; UML/method/DTO mới là contract đề xuất.

Trending Post/Topic/Tag và jobs đã có bộ Gemini; SC-M14-001/002/AUT001 tiếp tục reuse, mục rà ADR Trending vẫn chưa hoàn tất. Lượt này không tạo lại báo cáo Trending hoặc sửa nguồn FR/US/SC/ARCH, không sửa source frontend/backend.

## 5. Bằng chứng và trình tự triển khai

Đã render/check20 Mermaid và20 SVG opaque-white, xem preview trên nền tối;12 sequence authored check1..N đạt. Local links/hash nguồn/method class-sequence đã audit, không phát hiện link hỏng/source drift/method thiếu trong lớp khai báo. Đây là kiểm tra tài liệu, không Java compiler/runtime hoặc chứng minh performance.

Trước code: review các quyết định trên→chốt owner ports/DTO/cursor→Post text projection/batch queries→FeedService/scanner→FE epoch/polling/anchor→search alignment→chạy IMP cases trên PostgreSQL/browser. Tập sparse feed scan nhiều raw rows có rủi ro performance, scanner phải lặp tới21eligible/EOF hoặc lỗi503, không giả EOF sau100 raw bị lọc. Polling healthy target≤60s, không hứa deadline tuyệt đối khi outage/browser throttling.

[Checklist](../CHECKLIST.md) · [Manifest](../flow-manifest.json) · [Coverage](../coverage-register.md)
