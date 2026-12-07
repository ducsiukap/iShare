# Review thiết kế module Topic — phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Thành viên2, module `topic` theo PLAN002/ARCH v0.11. **Đã soạn và tự review 8/8 luồng mới trong checklist**. Mỗi luồng có một design.md, client/server class diagram, client/server sequence và các sequence bổ sung khi cần. Chưa gen code, chưa chạy runtime; tất cả chờ user review.

## 1. Đầu ra và cách đếm

Tám luồng mới có **16 class +22 sequence =38 SVG**, trace **122 nhánh E/121 terminal rows**,101 ca nghiệm thu IMP dự kiến. Có thêm **1 tài liệu rà ADR/bổ sung contract Tag** cho bộ báo cáo đã tồn tại:2 class+2 sequence/4 SVG,13E/15terminal/8IMP. Tổng lượt này **9 tài liệu chính,18 class+24 sequence=42 SVG,135 E/136 terminal và109 IMP dự kiến**. Các IMP là đặc tả kiểm thử cần chạy khi có code, không phải109 test runtime đã pass.

| Tài liệu mới/completion | Class / sequence / SVG | E / terminal | IMP | Điểm cần chốt |
|---|---|---|---|---|
| [Gắn và chốt Tag tự do cho bài](assign-freeform-tags/design.md) | 2 / 2 / 4 | 17 / 18 | 14 | DR-TOPIC-INACTIVE-TEXT, DR-TOPIC-TAG-EDIT-PATCH |
| [Gán và chốt Topic cho bài của mình](assign-topic-to-own-post/design.md) | 2 / 3 / 5 | 39 / 32 | 14 | DR-TOPIC-INACTIVE-TEXT, DR-TOPIC-TAG-EDIT-PATCH, DR-TOPIC-SUGGESTION-SCHEMA, DR-POST-TEXT-NORMALIZATION |
| [Xem danh mục Topic và Tag](browse-topic-tag-catalog/design.md) | 2 / 3 / 5 | 5 / 6 | 8 | Không điểm mở riêng |
| [Thêm Topic vào danh mục](create-topic/design.md) | 2 / 3 / 5 | 6 / 7 | 13 | DR-TOPIC-CANONICAL-SCHEMA |
| [Xóa Topic không có bài ngoài nháp](delete-unused-topic/design.md) | 2 / 3 / 5 | 10 / 11 | 13 | DR-TOPIC-CATALOG-GUARD |
| [Gộp Topic nguồn vào Topic đích](merge-topics/design.md) | 2 / 3 / 5 | 5 / 6 | 13 | DR-TOPIC-CATALOG-GUARD, DR-TOPIC-MERGE-AUDIT-CONTEXT |
| [Đổi Topic và Tag trên bài người khác](moderate-post-classification/design.md) | 2 / 2 / 4 | 20 / 20 | 11 | DR-TOPIC-OPTIONAL-AUDIT-REASON, DR-TOPIC-TAG-EDIT-PATCH, DR-TOPIC-INACTIVE-TEXT, NOTE-M05-05 |
| [Lấy gợi ý và hoàn tất lựa chọn Topic](suggest-and-confirm-topic/design.md) | 2 / 3 / 5 | 20 / 21 | 15 | DR-TOPIC-SUGGESTION-SCHEMA, DR-POST-TEXT-NORMALIZATION, NOTE-M05-01 |

[Bổ sung contract Tag theo ADR](tag-contract-alignment/design.md) giữ nguyên bộ Gemini analysis/detail/report, chỉ sửa cách dùng khi gen code. Tài liệu bổ sung không tạo journey thứ73 của TV2 hoặc báo cáo mới.

Nguồn M05 có9SC với115E; cộng SC-M13-005 có20E thành10SC/135E được trace trong lượt này. Hai SC Tag007/008 đã thuộc bộ đại diện, được rà qua bản bổ sung. SC-M05-001 bao cả manual/AI/edit/draft variants nên một số handoff được dẫn sang luồng gợi ý; không đếm mỗi E thành một chức năng mới. Primary AUT002/003/004 của Topic đã nối đủ; AUT-M05-001 Trending thuộc Discovery TV1, tiếp tục reuse thiết kế Trending, không viết job thứ hai.

## 2. Những invariant cần giữ khi implement

- Danh mục Topic phẳng, seed11 và mọi Topic Admin thêm; không hardcode11 hoặc cap100. Public Tag chỉACTIVE. Nhãn của Post phải qua Post read grant trước khi ClassificationService trả projection, không API nhãn riêng vượt quyền.
- Nháp0–3Topic; gửi và sửa bài đã gửi1–3, distinct/current catalog. Tag0–5, lowercase giữ dấu,≤30ký tự, chỉ chữ/số/_ và có chữ. Không tự gán Khác, sửa punctuation thành Tag hợp lệ hoặc dùng AI cho Tag.
- Disabled Tag cũ giữ PostTag và bị ẩn; nhập tên disabled mới thành plain text, không new link. Enable hiện lại liên kết cũ, không biến plain text đã nhập thành Tag. Patch phải giữ hidden existing IDs, không replace bằng tập active đang thấy.
- Merge chuyển **mọi Post còn liên kết**, gồm pending/hidden/deleted, dedup target và union Follow qua Interaction. Delete độc lập chặn **mọi linked nonDraft**, kể cả hard-deleted nhưng link còn; chỉ draft-only mới bỏ links và Follow. Không dùng publicfeedcount làm delete guard.
- Topic retirement dùng deletedAt để bỏ khỏi live catalog và giữ FK lịch sử Suggested/Chosen. Không cascade feedback/history hoặc alias/redirect source→target ngoài yêu cầu. Canonical-name constraint cần đồng bộ với tombstone.
- Mod/Admin chỉnh phân loại dùng narrow workflow: kiểm quyền/state hiện tại, chỉ classification/plain text; **không author notification, PostRevision, scan hay embedding** chỉ vì lệnh này. Không AI cho bài người khác. Lý do audit tùy chọn là yêu cầu nguồn, current Common cần sửa validation đúng phạm vi.
- Gợi ý chỉ khi actor bấm, cần20từ và rate10logicalrequests/60s/người. Provider10s/lần, đợi2s rồi retry một lần, không SDK/FE/job retry chồng; AI log1logicalcall trước Topic filter, kể cả failure. Call ngoài write transaction, sau trả về phải recheck current author/Post/catalog trước persist.
- Gợi ý được chọn trên UI chưa là gửi bài/feedback. Feedback chỉ sau valid submit/edit của fresh/latest eligible suggestion; draft/stale/invalid/modeMod không record. Fingerprint dùng title+plain text thực gửi qua Post extractor, không tin hash FE. Xóa account phải unlink author trực tiếp và không expose identity trong quality queries, vẫn giữ feedback theo source.

## 3. Những điểm còn mở trước gen phần bị ảnh hưởng

| ID | Phát hiện đã xác minh / đề xuất cụ thể |
|---|---|
| DR-TOPIC-INACTIVE-TEXT | ARCH yêu cầu Post.inactive_tag_text nhưng Postentity chưa có. Post owner bổ sung field/transport/render plain text; Topic trả outcome, không SQL posts hoặc chèn body tùy ý. |
| DR-TOPIC-TAG-EDIT-PATCH | Full tags:string[] từ UI chỉ thấy active sẽ làm mất hidden PostTag. Đề xuất keep/remove IDs và addNames; thống nhất với mọi Post caller/FE và validate IDs thuộc đúng bài. |
| DR-TOPIC-SUGGESTION-SCHEMA | TopicSuggestion chưa có contentHash/hashVersion/request order/consumed metadata. Chốt latest request, retry/failure, fresh/consumed và unsaved-edit→revert semantics trước implement feedback đầy đủ. Hash equality không tự chứng minh chưa từng sửa nội dung. |
| DR-POST-TEXT-NORMALIZATION | Dùng cùng PostContentTextExtractor/schema editor của bộ Post, không extractor thứ hai. Title+text framing/word count, loại tệp/poll/style phải thống nhất FE/BE. |
| DR-TOPIC-CANONICAL-SCHEMA | Source unique raw name chưa chặn case/space equivalence. Đề xuất canonicalName active unique key, giữ displayname/dấu, xử lý tombstone và drop/backfill oldunique có kiểm soát; Hibernate update không tự bảo đảm drop constraint cũ. |
| DR-TOPIC-CATALOG-GUARD | Cần đồng bộ tryShared/tryExclusive transaction-scoped guard với Post save/submit/state transition, TopicFollow/cleanup và merge/delete. Nếu một writer bỏ protocol thì check existsNonDraft không đủ chống race. Có trade-off409 và lock fanout, cần PostgreSQL acceptance. |
| DR-TOPIC-MERGE-AUDIT-CONTEXT | AdminEntry/AdminLog chỉ có một Topic FK, chưa có destination để lưu source→target của SC005. Đề xuất targetTopicId nullable/action-validated hoặc structured context được chốt cùng Common; không nhét metadata vào lý do actor giả. |
| DR-TOPIC-OPTIONAL-AUDIT-REASON | ModerationEntry và ModerationLog đều reject blank, trái FR/SC optional reason. Đề xuất cho phép empty reason riêng DISABLE_TAG/ENABLE_TAG/CHANGE_POST_TOPIC_TAG ở cả DTO và entity, giữ nonblank với chế tài khác; DB NOTNULL vẫn dùng empty string. Không dùng placeholder giả. |
| NOTE-M05-01 | UI hòa giải manual selection với gợi ý mới chưa chốt. Đề xuất candidate panel selected trước, actor áp dụng rõ ràng; control mới được ghi proposed, không coi đã có artboard. |
| NOTE-M05-05 | Log khi command không đổi trạng thái, storage failure policy còn mở. Đề xuất no extra log cho no-op, required audit cùng caller transaction cho actual change; đây là technical policy, không tự duyệt nguồn. |

Không có GAP-SC-M05 structured source; các DR trên là phát hiện/đề xuất thiết kế, không tự tạo GAP nguồn hoặc sửa FR. Review điểm nào thì chỉ mở gen phần đã đủ căn cứ; các điểm không ảnh hưởng catalogread không chặn catalog.

## 4. Ownership, package và phần tái sử dụng

Topic sở hữu8bảng và các Classification/Catalog/Tag/Suggestion interfaces/impl/repositories; User quản principal/lifecycle, Post quản text/state/revision và managed references, Interaction quản Follow, AI quản provider/retry/rawlog, Common quản audit/config. `workflow` điều phối cross-owner, chưa có package implementation trong source hiện tại. Không Topic import PostQueryService/InteractionRepository tầngcao để tự điều phối; JPA FK cross-module không cấp quyền query bảng foreign.

Post save/submit/edit tiếp tục PostApi/Content workflow đã thiết kế, Topic editor components dùng props/events. Các route admin/catalog/tag thuộc Topic; /posts/** và /mod/posts/** có một handler theo Post/workflow owner. Bảng Admin Số bài dùng protected owner aggregates, không SQL join posts từ Topic repository. Gọi trực tiếp, ghi bắt buộc cùng transaction; AI ngoài write lock, SSE nếu có sau commit; không eventbus/outbox/@Async/Flyway.

Source frontend Topic hiện vẫn PlaceholderPage/routes; backend phần nghiệp vụ là skeleton/package-info và entity/helpers. Các interface/method/DTO/index/domain mutations trong thiết kế là đích cần viết, không code đã chạy. Constructors hiện có đã đối chiếu: Topic(name,deletedAt),Tag(name,status,createdAt),PostTopic(topic,post),PostTag(tag,post),TopicSuggestion(status,createdAt,post,author),SuggestedTopic(suggestion,topic),TopicSuggestionFeedback(recordedAt,suggestion),ChosenTopic(feedback,topic).

## 5. QA, trạng thái checklist và thứ tự thực hiện

Đã render/check42 Mermaid/SVG opaque-white, kiểm24 sequence authored1..N, xem9 contact sheets trên nền tối; audit link/hash/method không phát hiện lỗi. Khi rà đã đồng bộ DTO create/merge/delete trong UML với HTTP, chuyển Post write calls về PostApi và để classification read ở ClassificationService theo ARCH. Các source statuses giữ nguyên: FR-M05 v1.7 và FR-M13 v1.3 Đã chốt, US Chờ duyệt, SC v1.5 Đang soạn. Không chạy application code/PostgreSQL/browser/AI provider.

Checklist tích duy nhất luồng catalog mới đã không có điểm mở riêng;7luồng mới còn DR/NOTE giữ chưa tích dù đã soạn/render/tự review. Tag bộ báo cáo vẫn tích theo baseline cũ; mục audit Tag có bản bổ sung nhưng giữ chưa tích vì audit contract/NOTE05 còn mở. Tất cả bản mới đang chờ user review.

Thứ tự gen code đề xuất: review schema/contract trên→Catalog read và mapper→Common audit optional reason/canonical constraints→Post editor Tagpatch/plaintext/extractor và lifecycle guard→Classification writes→Admin merge/delete với Interaction→Suggestion AI boundary/persistence/freshness→feedback/anonymous cleanup→109IMP trên PostgreSQL/browser/fakeAI. Không dùng kết quả kiểm tài liệu thay runtime pass.
