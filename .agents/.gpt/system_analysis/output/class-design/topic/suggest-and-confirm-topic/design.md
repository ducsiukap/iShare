# Lấy gợi ý và hoàn tất lựa chọn Topic — thiết kế phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Module `topic`, Thành viên2. Một `design.md` cuối cùng kèm SVG, không chương báo cáo, chưa gen code/runtime; user review pending.

## 1. Hành trình, phạm vi và nguồn

SC-M13-005 primary; toàn bộ SC-M05-001/E10–E29 vàE35–E39 được trace ởassign-topic-to-own-post, ở đây mô tả provider/preflight/persistCandidate và localchoice→feedbackhandoff. M05/Topicowner, AiServiceinternalownerTV2, không publicAIgenericroute.

- [FR-M05.md](../../../../../../../docs/specs/fr/FR-M05.md)
- [US-M05.md](../../../../../../../docs/specs/us/US-M05.md)
- [SC-M05.md](../../../../../../../docs/specs/scenarios/M05/SC-M05.md)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [routes.tsx](../../../../../../../source/frontend/src/features/topic/routes.tsx)
- [TopicsPage.tsx](../../../../../../../source/frontend/src/features/topic/pages/TopicsPage.tsx)
- [AdminTopicsPage.tsx](../../../../../../../source/frontend/src/features/topic/pages/AdminTopicsPage.tsx)
- [ModTagsPage.tsx](../../../../../../../source/frontend/src/features/topic/pages/ModTagsPage.tsx)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [AuditCommandService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java)
- [RateLimiter.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/RateLimiter.java)
- [ChosenTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java)
- [PostTag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java)
- [PostTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java)
- [SuggestedTopic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java)
- [Tag.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Tag.java)
- [Topic.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/Topic.java)
- [TopicSuggestion.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java)
- [TopicSuggestionFeedback.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java)
- [FR-M13.md](../../../../../../../docs/specs/fr/FR-M13.md)
- [US-M13.md](../../../../../../../docs/specs/us/US-M13.md)
- [SC-M13.md](../../../../../../../docs/specs/scenarios/M13/SC-M13.md)
- [RateLimitRule.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/ratelimit/RateLimitRule.java)
- [AiDecisionLog.java](../../../../../../../source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java)
- [TopicSuggestionStatus.java](../../../../../../../source/backend/src/main/java/vn/ishare/topic/enums/TopicSuggestionStatus.java)
- [design.md](../../post/summarize-post/design.md)

## 2. Phân tích boundary, controls và operation

| Control/trigger | in/out/sub | Operation, owner và kết quả |
|---|---|---|
| Gợi ý topic/Gợi ý lại | sub/out | PosttopicSuggestionsrequest→readpreflight→Aioutsidewrite→candidate |
| Title/body/plaintext/dirty | in/out | Sharedwordcount/fingerprint/currentgeneration, không attachments |
| Suggested chips/currentselection | in/out/sub | ≤3candidatepreselected, NOTE01 reconciliationproposed |
| Postsubmit/saveedit | sub/out | CoreassignTopic→feedbackonlyvalidcurrentwrite, no immediaterecord |

### SC-M13-005 — main nguồn

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | An bấm Gợi ý Topic cho P-TOPIC. | P-TOPIC, tiêu đề/nội dung D-POST, lượt 1/60 giây. | M2 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| M2 | SYSTEM | Hệ thống kiểm quyền tác giả, ngưỡng 20 từ và hạn mức M05. UC005 mở UC008, kiểm tổng/Topic Bật, chỉ gửi tiêu đề và nội dung chữ tới AI thật, chờ tối đa 10 giây. | Payload chữ của P-TOPIC, files/images/poll nằm ngoài payload gợi ý. | M3 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-01.01, FR-M13-01.04, FR-M13-01.05, FR-M13-01.06, FR-M13-01.07, FR-M13-01.08, FR-M13-01.09, BR-M13-03, BR-M13-05, BR-M13-06, BR-M13-07, BR-M13-08, BR-M13-09, BR-M13-10, BR-M13-19 |
| M3 | ACT-006 | Dịch vụ AI trả danh sách Topic gợi ý trong thời gian chờ. | {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Kết quả ở giây 3. | M4 | FR-M13-05.01, FR-M13-05.02 |
| M4 | SYSTEM | Hệ thống ghi một log gợi ý Topic thành công gắn P-TOPIC, raw chứa toàn bộ danh sách AI đã trả, trước khi M05 lọc danh mục. M05 đối chiếu danh mục, bỏ Sinh vật lạ, hiển thị và chọn sẵn Toán học/Tin học. Tác giả được giữ, bỏ hoặc chọn lại Topic từ danh mục. | P-TOPIC, logTopic=1. {Toán học, Tin học, Sinh vật lạ}. Danh mục hiện tại gồm Toán học, Vật lý, Hóa học, Ngữ văn, Tin học, Lịch sử. “Sinh vật lạ” nằm ngoài danh mục. Gợi ý hợp lệ={Toán học, Tin học}, selected={Toán học, Tin học}. | M5 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, FR-M13-08.01, FR-M13-08.02, FR-M13-08.03, FR-M13-08.06, FR-M13-08.07, BR-M13-21, BR-M13-22 |
| M5 | ACT-002 | An chọn Toán học và Lịch sử cho bản soạn P-TOPIC. | Chọn từ danh mục, hai Topic phân biệt. Bỏ Tin học, giữ Toán học, thêm Lịch sử. | M6 | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22 |
| M6 | SYSTEM | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. | selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. | END:SUCCESS | FR-M13-05.01, FR-M13-05.02, FR-M13-05.03, FR-M13-05.04, FR-M13-05.05, FR-M05-01.01, FR-M05-01.04, FR-M05-01.05, FR-M05-01.10, FR-M05-02.01, FR-M05-02.02, FR-M05-02.03, FR-M05-02.04, FR-M05-02.05, FR-M05-02.06, FR-M05-02.07, FR-M05-02.08, FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.15, FR-M05-02.16, FR-M05-02.17, FR-M05-02.18, FR-M05-02.19, FR-M05-02.20, FR-M05-02.21, FR-M05-02.22, BR-M13-23 |

## 3. Client: composition, typed state và lớp

Panel bên trong SCR-M03-01, thuộc PostWrite/EditPage, không AIpage/chatbot riêng. Cần PostID từ savedDraft trước khi gợi ý (M13fixture đã có ID); tạo nháp riêng quaPost route nếu chưa có, không send Post mới chỉđểclickAI. Payloadtitle/contentText là bản đang soạn có thể chưa lưu, không thay bằng body DB cũ. 19words hiển thị too short, manual Topic vẫn được chọn. Không auto AI on input/mount/debounce. Thaytitle/chữsettextDirty và cảnh báo nhẹ+gợi ý lại, không block submit; thay tệp/style-onlykhôngdirty theochungextractor.

Response chỉ apply khi postId/viewerEpoch/requestGeneration/titletextsnapshot còn khớp; selectionGeneration thay trong lúc chờ thì không ghi đè lựa chọn actor. **NOTE-M05-01** chưa chốt oldmanualselectionhòa giải với suggestedselected: đề xuất panel candidate chọn sẵn tối đa3 và actor “Dùng gợi ý” để thay tập đang chọn sau xác nhận, hoặc chọn manual giữ tập cũ; controlnày **proposed**, khôngcoilàartboardđãduyệt. Nếusourcechốtreplace-on-response thìđổiprotocol này, không tự merge thành4–6Topic. FailurekhôngautoselectTopicmới/Khác, giữ nguyên manualdraftchứkhôngclearuserinput.

Clienttimeout phải cho phép2attempts10s +wait2s +overhead (đề xuất≥25s cấu hình), không auto send retry ở FE. 429 hiện retry After cho actor hoặc chọn manual;503disabled/failure hiện nonblockingcopy “Không thể gợi ý chủ đề lúc này, vui lòng chọn thủ công”. Guest401, Mod/AdminownPostcóquyềnnhưUser; othersPostAI403nooutbound. Chọn Topic xong chỉ local state, **chưa feedback/submit** như SC-M13-005/M6.

```mermaid
classDiagram
    direction TB
    namespace View {
      class TopicSuggestionPanel {
        +suggestButton Button
        +topicSelect TopicMultiSelect
        +suggestedChips TopicChipList
        +staleWarning InlineAlert
        +regenerateButton Button
        +applySuggestionButton Button proposed
        +manualSelect TopicMultiSelect
        +postId number
        +title string
        +contentText string
        -suggestionId number nullable
        -suggestedIds IdSet
        -selectedIds IdSet
        -requestStartedText string
        -textDirty boolean
        -selectionGeneration number
        -pendingSuggestedIds IdSet
        -model TopicSuggestionView nullable
        -pending boolean
        -generation number
        -viewerEpoch number
        -error ApiError nullable
        +suggestTopics(input) Promise~void~
      }
    }
    namespace API {
      class TopicApi {
        +suggestTopics(input) Promise~TopicSuggestionView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class TopicSuggestionView {
        +suggestionId number
        +topicIds IdSet
        +contentHash string
        +hashVersion string
        +requestStartedAt string
      }
    }
    TopicSuggestionPanel --> TopicApi
    TopicApi --> SharedApi
    TopicSuggestionPanel --> TopicSuggestionView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc

- [SCR-M03-01--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--anonymous--desktop.dc.html): 38controls; labels: “Chọn tệp”, “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “Đăng ẩn danh Người xem thấy “Ẩn danh” thay cho tên bạn. Owner, Group Mod của nhóm và Mod, Admin của iShare vẫn thấy danh tính thật.”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--default--desktop--dark.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--default--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--error--desktop.dc.html): 42controls; labels: “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”, “Thử lại”, “”.
- [SCR-M03-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--long--desktop.dc.html): 60controls; labels: “”, “”, “”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--pending--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Đang gửi…”, “Lưu nháp”.
- [SCR-M03-01--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--rejected--desktop.dc.html): 40controls; labels: “”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi lại”, “Lưu thay đổi”.
- [SCR-M03-01--rejected-ai--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--rejected-ai--desktop.dc.html): 41controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi lại”, “Lưu thay đổi”.
- [SCR-M03-01--tag-disabled--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--tag-disabled--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--topic-rate-limited--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-rate-limited--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--topic-stale--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-stale--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “Gợi ý lại”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--topic-suggested--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-suggested--desktop.dc.html): 40controls; labels: “Thêm bình chọn”, “”, “”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--topic-too-short--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-too-short--desktop.dc.html): 39controls; labels: “”, “Thêm bình chọn”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation--desktop.dc.html): 39controls; labels: “”, “Thêm bình chọn”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--validation-attach-tag--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation-attach-tag--desktop.dc.html): 43controls; labels: “”, “”, “”, “”, “”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--validation-draft--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation-draft--desktop.dc.html): 36controls; labels: “”, “”, “Chọn tệp”, “Thêm bình chọn”, “Gợi ý chủ đề”, “Gửi bài”, “Lưu nháp”.
- [SCR-M03-01--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--warned--desktop.dc.html): 41controls; labels: “Thêm bình chọn”, “”, “Gợi ý chủ đề”, “”, “”, “Gửi bài”, “Lưu nháp”.

## 4. Server: lớp, entity và owner tham gia

Các chữ ký là đích triển khai, không khẳng định skeleton đã có; entities chỉ có constructor/getter/relationship helpers hiện tại. ORM hydration implicit khi query, không new entity cho mỗi read.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class PostController {
        +suggestTopics(actor,id,input) ApiResponse~TopicSuggestionView~
      }
    }
    namespace Service {
      class TopicSuggestionService {
        <<interface>>
        +generateCandidate(context,input) SuggestionCandidate
        +persistCandidate(context,candidate) TopicSuggestionView
        +recordFeedback(context,ids,fingerprint,suggestionId) FeedbackReceipt
        +markOutdated(postId,currentFingerprint) void
      }
      class TopicSuggestionServiceImpl {
        +generateCandidate(context,input) SuggestionCandidate
        +persistCandidate(context,candidate) TopicSuggestionView
        +recordFeedback(context,ids,fingerprint,suggestionId) FeedbackReceipt
        +markOutdated(postId,currentFingerprint) void
      }
    }
    namespace Repository {
      class TopicRepository {
        +findCurrentCatalog() TopicRows
        +findLiveByCanonicalNames(names) TopicList
      }
      class TopicSuggestionRepository {
        +save(entity) TopicSuggestion
        +latestForPostForUpdate(id) Optional~TopicSuggestion~
        +markOlderContentMismatchesOutdated(postId,currentOrder,fingerprint) long
      }
      class SuggestedTopicRepository {
        +save(entity) SuggestedTopic
      }
    }
    namespace Entities {
      class TopicSuggestion {
        +id Long
        +status TopicSuggestionStatus
        +createdAt Instant
        +post Post required
        +author User nullable
        +TopicSuggestion(status,createdAt,post,author)
        +contentHash String proposed
        +hashVersion String proposed
        +requestStartedAt Instant proposed
        +markOutdated() void
      }
      class SuggestedTopic {
        +id Long
        +topicSuggestion TopicSuggestion required
        +topic Topic required
        +SuggestedTopic(topicSuggestion,topic)
      }
      class Topic {
        +id Long
        +name String
        +deletedAt Instant nullable
        +Topic(name,deletedAt)
      }
      class Post {
        +id Long
      }
      class User {
        +id Long
      }
    }
    namespace OwnerContracts {
      class TopicSuggestionWorkflow {
        +suggest(actor,postId,input) TopicSuggestionView
      }
      class UserAccessService {
        +requireSuggestionAuthor(proof) ActorContext
      }
      class PostSuggestionContextService {
        +readOwnDraftOrEditable(actor,id) SuggestionContext
        +lockAndRecheckOwnEditable(actor,id) SuggestionWriteContext
      }
      class RateLimiter {
        +check(key,rule) void
      }
      class PostContentTextExtractor {
        +wordCount(title,text) long
        +fingerprint(title,bodyOrText) TextFingerprint
      }
      class AiService {
        +suggestTopics(call) AiTopicResult
      }
      class AiGateway {
        +suggestTopics(payload,timeout) RawAiResult
      }
      class AiDecisionLogService {
        +appendSuggestionResult(call,result) void
      }
      class SuggestionMapper {
        +view(suggestion,topicRefs) TopicSuggestionView
      }
      class ClassificationMutationGuard {
        +tryShared() void
      }
    }
    PostController --> TopicSuggestionService
    TopicSuggestionServiceImpl ..|> TopicSuggestionService
    TopicSuggestionServiceImpl --> TopicRepository
    TopicSuggestionServiceImpl --> TopicSuggestionRepository
    TopicSuggestionServiceImpl --> SuggestedTopicRepository
    PostController --> TopicSuggestionWorkflow
    TopicSuggestionWorkflow --> UserAccessService
    TopicSuggestionWorkflow --> PostSuggestionContextService
    TopicSuggestionWorkflow --> ClassificationMutationGuard
    TopicSuggestionWorkflow --> TopicSuggestionService
    TopicSuggestionServiceImpl --> RateLimiter
    TopicSuggestionServiceImpl --> PostContentTextExtractor
    TopicSuggestionServiceImpl --> AiService
    TopicSuggestionServiceImpl --> SuggestionMapper
    AiService --> AiGateway
    AiService --> AiDecisionLogService
    TopicSuggestion "0..*" --> "1" Post
    TopicSuggestion "0..*" --> "0..1" User
    SuggestedTopic "0..*" --> "1" TopicSuggestion
    SuggestedTopic "0..*" --> "1" Topic
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. API, typed DTO, query và reverse mapping

POST `/api/v1/posts/{id}/topic-suggestions` `{title:string,contentText:string}` →200 TopicSuggestionView. SuggestionID/hash/order fields là proposed schema/DTO delta; actorUser chỉ principal.400short/invalidpayload,401Guest,403notown/currentaccount,404missingPost,409busy/stalecontext,429rate,503AiOff/provider/catalog/logfailure. `data.reason` typedtechnicaldetail nếu implement, không businessCodestringthaycode số; sourcehandbookmessagekeys cũ không wire envelope mới.

```typescript
type SuggestTopicsRequest={title:string;contentText:string}
type TopicSuggestionView={suggestionId:number;topicIds:number[];
 contentHash:string;hashVersion:string;requestStartedAt:string}
type SuggestionCandidate={postId:number;authorId:number;topicIds:number[];
 contentHash:string;hashVersion:string;requestStartedAt:string}
```

PostController là HTTP owner duy nhất (ARCH /posts/**); Workflow call TopicService2phase để re check Post mà không Topic import Post tầng cao. ARCHsuggestForPost façade cóthểdelegateworkflow nhưng không được giữ DBwritetx/Postlockquaprovider. AiService chỉproposedinterface trongsource hiệnchủyeuskeleton, gatewaymethod và Log service phảiimplement từ module AI; không khẳngđịnhOpenAISDKđãcógateway này.

RateLimiter thực `check(String key,RateLimitRule rule)` dùng rule(10,Duration60s), sliding singlebackendinstanceADR. Key authenticated uid+operation, không IP/post để nhân budget. Admission sauauth/20words trướcAiServiceflags; technicalchoice slotconsumed cả accepted request AI off/failure, sourcekhôngchốtrefund vìthếkhôngrefundđểtạounlimitedretry. Short/auth rejected không consume; providerattemptretrykhôngconsume2slots. Không thêm riêng limits AI khác.

AI timeout10s/attempt, retry đúng1lần saunggu2s, **tổng provider budget tối đa22s**, SDKautoRetrydisabledđểkhôngchồng. Dynamicflagchecktrướcoutbound, failurekhôngtựtắtflags. AiDecisionLog1/logicalcall (raw trước filter, immutable); khôngmỗiattempt1log, không Topic ghiAIlogrepo hoặc fake log nếu off/deniedtrướcoutbound. Logrecordtransaction độc lập sauprovider vìngoàitxwrite, không REQUIRES_NEW trongactivePosttx.

Currentcatalogfiltersecondread/finalguard; canonical names mapping giữ dấu, distinctmax3 và no Topic auto create. SC13fixture current catalog khác seed11M05: xem như snapshot minh họa đãcóAdminextensions; không thayseed chuẩn bằng Vật lý/Lịch sử tự động, production luôn currentCatalogowner. Numericerror503không chặn manual choice/submit nhưsourceE1/E2/E4–E9.

### Feedback, snapshot và freshness

TopicSuggestion source chỉ id,statusVALID/OUTDATED,createdAt,requiredPost,nullableAuthor; **không contentHash hoặc endedAt** dù ARCH dự kiến hash. Proposed delta `contentHash:string`, `hashVersion:string`, `requestStartedAt:Instant` để thứtựlogicalrequests không completiontime, và optional `consumedAt:Instant` hoặc dùng feedbackOneToOne làm consumedmarker. Không invent enumSUCCESS/PENDING/FAILED trongentity. FailedAI không tạo VALID suggestion giả; lograw/failure thuộc AI.

`recordFeedback(context,finalTopicIds,currentTextFingerprint,suggestionId?)` chỉ SUBMIT hoặc EDIT_SUBMITTED thành công, không DRAFTsave/failedcommand/Modedit. CallerPost tínhfingerprint từ **title+phần chữ của actual submitted body JSON** qua chung PostContentTextExtractor, không tin bodycurrentHash do FE gửi. Proposal SHA256 trên UTF8 với prefixversion và length-prefix từng title/text, không nối mơ hồ `ab+c`=`a+bc`, không attachments/poll/style-only. Dùng đúng `DR-POST-TEXT-NORMALIZATION` của bộ Post, không extractor thứ2 khác schema editor.

Nếu suggestionId absent/null thì skip feedback: actor chưa dùng lượt gợi ý ở lần chốt này; không tự lấy một lượt cũ còn VALID chỉ vì có row trong DB. Nếu có ID, chọn row mới nhất của post/author bằng requestStartedAt+id **không lọc VALID trước**, rồi kiểm ID khớp, statusVALID, hashmatch và chưa consumed. Lượt mới nhất stale/consumed thì skip, không fallback lượt VALID cũ hơn. ID là opt-in/hint từ FE, không cấp quyền; Post/author/row/hash đều kiểm lại ở BE. FE stickytextDirty sau thay tiêu đề/chữ (đính kèm đổi khôngdirty), gửi veto `suggestionInvalidated=true` được phép suppressfeedback, falsekhôngbypassBEhash/status. Draft chỉ save không consume; sau successfulsubmit/edit tạo **TopicSuggestionFeedback(recordedAt,suggestion)**2args, save trước child FK; mỗi finalTopic tạo **ChosenTopic(feedback,topic)**2args. SuggestedTopic rows giữ nguyên kể cả final không giữ suggested nào; historicalTopic tombstone không cascade. Khi AI thất bại, clear suggestionId/candidate cho lần đó nhưng giữ lựa chọn manual của actor; khi actor đổi toàn bộ selected topics sau một gợi ý thành công còn fresh thì vẫn giữ suggestionId để record suggested và final khác nhau theo E12.

OneToOne source feedback(suggestion) chặn duplicate, proposed unique(feedback,topic)/unique(suggestion,topic). Retry samecommand không record thêm; subsequentindependent edit không tự reuse đã consumed. Không mark OUTDATED chỉ vì feedbackrecorded vì enum chỉ freshness, consumed dùng feedback/field. Topicdelete/merge không re write Suggested/Chosen lịch sử; canonicalcurrentclassification mới sẽ khác historicalsuggestion có thể dùng để đánh giá.

Khi Account lifecycle xác nhận DELETED, workflow phải gọi proposed `TopicSuggestionService.detachAuthor(uid):long` trong cùng cleanup transaction; implementation dùng own `TopicSuggestionRepository.detachAuthor(uid)` với `UPDATE topic_suggestions SET author_id=NULL WHERE author_id=:uid`. Giữ Suggestion/Post FK, SuggestedTopic/Feedback/ChosenTopic và recordedAt; không xóa dữ liệu chất lượng, không lưu username/name snapshot vào feedback thay FK vừa bỏ. Query thống kê không expose/traverse Post→User để phục hồi danh tính; đây là unlink trực tiếp và quyền trình bày, không hứa ẩn danh không thể đảo khi các hồ sơ Post/AI log có chính sách lưu giữ khác. AI log giữ identity theo M13 do AI owner xử lý, không Topic xóa log để né khác biệt nguồn. Caller Account/owner port này chưa implement, cần nối cùng TV1; FR-M05-02.22 là căn cứ, không cron mới.

**DR-TOPIC-SUGGESTION-SCHEMA** bao hash/order/consumed/failurelatest semantics và unsavededit→revert. Hashsame không chứng minh chưa từng thay đổi; stickyFE chỉ UX, thiếu event log server không chứng minh lịch sử unsavededit mọi tab. Không tự thêm perkeystrokeAPI/enum/snapshotlog để né; review mức semantics này cùng NOTE01 trước tuyên bố feedback đủ mọi concurrency.


### Baseline, owner và phương án kỹ thuật dùng chung

FR-M05 v1.7 Đã chốt; US-M05 Chờ duyệt; SC-M05 v1.5 Đang soạn. FR-M13/US/SC được dẫn theo phần AI; không đổi approval status. ARCH v0.11 và ADR003 ưu tiên hơn detail/report cũ về kỹ thuật. `topic` sở hữu8bảng: topics,tags,post_topics,post_tags,topic_suggestions,suggested_topics,topic_suggestion_feedbacks,chosen_topics. Trending thuộc Discovery, Follow thuộc Interaction, Post text/state/revisions thuộc Post; common sở hữu audit. Topic tầng3 không import PostQueryService/InteractionRepository tầng cao để chạy workflow. Entity FK cross-module không cho phép đọc/SQL xuyên owner.

HTTP JSON `ApiResponse<T>={code:number,message:string,data:T}`, code khớp HTTP, validation `data.errors:[{field,message}]`. Không ProblemDetail/businessCode chuỗi trên wire. DTO/property/endpoint mới được ghi là đề xuất nếu chưa có source; Spring package hiện chủ yếu package-info, entity/helpers và FE PlaceholderPage không là use-case code hoàn chỉnh. JSONack200 cho delete/idempotent commands, không tạo response204rồi parse JSON.

Mutation principal/session/current role/account/consent qua User owner, không bodyactorId. Guest401 với writes, role không đủ403; public catalog cho Guest độc lập quyền đọc một Post. Normal Post grant và điều kiện sửa/nháp/submit thuộc Post/Group. Không bypass bài PENDING/DELETED/MOD_HIDDEN bằng API Topic. Owner caller cung cấp `ClassificationWriteContext` trusted (postRef,authorId,mode,guardedVersion,current relationships/permission) sau lock/check. Mode DRAFT cho0–3Topic; SUBMIT và EDIT_SUBMITTED cho1–3; không lấy boolean submitting=false để cho bài đã gửi0Topic. Grant không phải DTO public hoặc permission token tái dùng giữa request.

Required classification/Post/feedback/audit và merge/delete/Follow cleanup chung workflow transaction trực tiếp; audit common không tự REQUIRES_NEW/both/afterCommit. AI ngoài write transaction/locks, SSE nếu có saucommit. Không eventbus/broker/outbox/@Async, không Flyway. Các delta schema/JPA/unique phải được duyệt/triển khai theo Hibernate update, không tự SQL migration vào code trong lượt thiết kế.

**Protocol catalog lifecycle đề xuất:** `ClassificationMutationGuard.tryShared()` cho assign/save/state-transition/Follow Topic, `tryExclusive()` cho merge/delete, implementation dùng PostgreSQL transaction-scoped advisory key cố định riêng Topic (bindparam, không hashcode JVM). Sau User locks đã preplan và target Post lock nếu có, chỉ **try**, không chờ guard đang bị giữ; thất bại abort toàn transaction trước write, trả409 kèm data.reason=CLASSIFICATION_BUSY và refetch, không retry mutation mù. Merge/delete exclusive rồi Post owner khóa affected post IDs tăng dần; preflight snapshot→recheck set dưới guard, guard mọi writer thay relationship và mọi transition draft→nonDraft. Post đang bị mutation khác giữ lock sẽ hoàn tất hoặc tryShared fail/rollback, không chờ guard vòng ngược. Nếu caller không tham gia protocol thì chưa được bật merge/delete: `existsNonDraft` ngoài transaction không chống race. Transaction scoped guard tự release khi commit/rollback; timeout/deadlock PostgreSQL rollback whole request, không giả partial success.

Merge Follow qua Interaction **UPDATE topic FK +delete duplicates trên own follows**, không insert lại User relations/lateUserwrite locks; Topic không query Follow. Post classification joins do Topic cập nhật own rows; Post owner chỉ cung cấp states/refs/lock/counters context. Preplan mọi User locks tăng dần trước Post; không late User lock sau Post/Topic. Cần acceptance thật với Usercleanup/Follow/Postsubmit/Topicmerge; protocol là technicalproposal, không proof mọi deadlock đã loại.

`Topic.deletedAt` hiện có cho phép tombstone để bỏ khỏi catalog mà giữ SuggestedTopic/ChosenTopic lịch sử; mọi live query/selection dùng deletedAtNULL. Không cascade delete lịch sử gợi ý/feedback. Source `Topic.name unique=true` hiện chưa bảo đảm canonical equivalence hoặc re-add tombstoned name: cần quyết định index/schema ở mục11, không gọi existsByName là đủ chống concurrent create.


### Vị trí lớp và cách bắt đầu gen code

| Nhóm | Package/file đích và trách nhiệm |
|---|---|
| HTTP catalog/admin/tag | `vn.ishare.topic.controller.TopicController`, `AdminTopicController`, `ModTagController`; chỉ parse HTTP, lấy principal và gọi use case |
| HTTP bài viết | `vn.ishare.post.controller.PostController`, `ModPostController`; các route `/posts/**`/`/mod/posts/**` giữ một handler duy nhất |
| Topic nghiệp vụ | Interfaces trong `vn.ishare.topic.service.interfaces`; implementation trong `service.impl`. Classification, catalog, Tag, suggestion là các service riêng như UML |
| Persistence Topic | Repository trong `vn.ishare.topic.repository`; DTO request/response trong `topic.dto.request/response`; mapper trong `topic.mapper`; entity và enum giữ đúng source |
| Điều phối | `vn.ishare.workflow` theo ARCH §5.5: bổ sung service interface/impl của TopicWorkflow, Content integration hoặc Suggestion workflow theo luồng. Package này chưa có trong source hiện tại; không giả đã có các class đó |
| Hợp đồng owner | Post/User/Interaction/AI cung cấp interface thuộc module sở hữu. Các kiểu Context/Receipt ở đây là proposed contracts cần chốt cùng caller, không tạo lớp tổng bao mọi service |
| Frontend | `features/topic/api.ts`, `queries.ts`, `components/*`, thay PlaceholderPage cho Topics/AdminTopics/ModTags. Post editor/detail tiếp nhận Topic components theo props/events và API của đúng owner; không tạo Post page thứ hai |

Trước khi gen phần bị ảnh hưởng: triển khai delta schema/validation được chốt ở mục11, rồi owner ports và queries, service transaction, mapper/DTO, HTTP adapter, FE state/event. Chạy ca IMP tương ứng sau khi có code. Các đoạn SQL mô tả query shape, không phải migration đã được áp dụng hay query đã đo hiệu năng.


## 6. Thực thi, transaction, concurrency và trade-off

1. Actor bấm→credential/currentownPostpreflight→sharedwordcount/ratebudget→title+currentplaintexthash. Không auto run AI, không require Post already PUBLISHED, existing draft ID đủ.
2. Noouterwritetransaction, gọi AiService provider+retry/logownedAI, Topic không gọi SDK cộng thêm retry. Preserveonce-logicalcall; rawunknownnames vẫn log success trước lọc, gợi ý failure khi0valid.
3. Shorttxrechecksession/Post/currentcatalog sauprovider rồi persistSuggestionparent/Suggestedchildren. NoPostclassification/feedback từ request này, localchoice chưa business submit. Mất quyền trong22s ngăn record/candidateleak, AIlogcallalreadyperformed vẫn đúng lịch sử.
4. generation/epoch/selection/textguards trước apply; stickytitle/textdirty có cảnh báo, notattachments; no failedautoselect. NOTE01 panelapplycontrol là proposal. User chọn0Topic để tiếp tục draft vẫn hợp lệ, submitlater400nếu chưa chọn1–3.
5. Recordfeedbacksauvalidsubmit/edit quaAssignmentFEEDBACKcontract, failed/stale/draftskip. Hash/schemaorder/consumption chưa nguồn entities nênDRkhôngđóng.
6. Hai-phaseproviderngoàitx giảmDBlocklatency nhưng context có thể đổi, vì thế must re check và có thể tiêu budget/log mà không trả candidate. GiữPostlocksuốt22sdễserializeđơn giản nhưng phá ADR/gâycontention. Explicitcandidateapplygiảmoverwriteuserinput nhưngthêmcontrolUXkhôngartboard, chờ review NOTE01; auto-replaceítclickhơnnhưngcóthểmấtmanualselection.

## 7. Sequence client và diễn giải

```mermaid
sequenceDiagram
    autonumber
    actor U as Người dùng
    participant P as TopicSuggestionPanel
    participant A as TopicApi
    participant H as SharedApi
    participant S as Server
    U->>P: open feature boundary
    P->>P: initialize state and epoch
    alt Chủ động bấm Gợi ý topic
    U->>P: suggestTopics(input)
    P->>A: suggestTopics(input)
    A->>H: apiFetch(path,options)
    H->>S: POST /api/v1/posts/id/topic-suggestions
    S-->>H: TopicSuggestionView or numeric HTTP rejection
    break HTTP rejected
    H-->>A: ApiError
    A-->>P: command rejected
    end
    H-->>A: envelope data
    A-->>P: TopicSuggestionView
    end
    P->>P: render committed or selected state
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Actor mở boundary đúng luồng; query chỉ chạy theo route/trigger, không tự submit mutation.

2. Model null tới khi query thành công, state hiện tại/nháp tách riêng; abort hoặc bỏ response sai route/viewer/generation.

3. Control Chủ động bấm Gợi ý topic truyền SuggestTopicsRequest theo mục2/5; actor không gửi role/userId tùy ý để cấp quyền.

4. Single-flight target khi mutation, giữ input; read stale không được ghi đè dữ liệu committed mới.

5. Dùng đúng HTTP/body/auth ở mục5. BaseURL backend và numeric envelope theo ADR, không tự retry write nếu kết quả network unknown.

6. Một Server ở HTTP boundary, không vẽ FE gọi repository hoặc service nội bộ.

7. Write ack chỉ sau required transaction commit.400/401/403/404/409/429/503 theo endpoint, không tất cả endpoint đều có mọi code.

8. Status số/data.errors/retryAfterSeconds khi có; không phân nhánh bằng message tiếng Việt.

9. Giữ draft/current state đúng target, báo lỗi tại control;401/403 clear dữ liệu mất quyền, không success/navigate giả.

10. Map/validate typed DTO, không serialize JPA entity hoặc parse SSE như ApiResponse.

11. Apply đúng generation/epoch, refresh/invalidate keys liên quan; chi tiết từng field và continuation ở mục5/6.

12. Escape text, focus về control mở dialog sau success/cancel, pending/error aria-live; local selection không đồng nghĩa BE đã lưu.

<!-- sequence-steps:authored:end -->

## 8. Sequence server và diễn giải

```mermaid
sequenceDiagram
    autonumber
    participant C as PostController
    participant W as TopicSuggestionWorkflow
    participant U as UserAccessService
    participant P as PostSuggestionContextService
    participant S as TopicSuggestionServiceImpl
    participant X as PostContentTextExtractor
    participant L as RateLimiter
    participant A as AiService
    participant G as AiGateway
    participant LOG as AiDecisionLogService
    participant T as TopicRepository
    C->>W: suggest(actor,postId,input)
    W->>U: requireSuggestionAuthor(proof)
    W->>P: readOwnDraftOrEditable(actor,id)
    W->>S: generateCandidate(context,input)
    S->>X: wordCount(title,text)
    S->>X: fingerprint(title,bodyOrText)
    S->>L: check(key,rule)
    break Short content invalid auth or rate denied
    S-->>W:400401403429 without outbound
    end
    S->>T: findCurrentCatalog()
    S->>A: suggestTopics(call)
    A->>G: suggestTopics(payload,timeout)
    alt First attempt failed timeout or provider error
    A->>A: wait exactly two seconds
    A->>G: suggestTopics(payload,timeout)
    else First attempt succeeded
    A->>A: use first raw result
    end
    A->>LOG: appendSuggestionResult(call,result)
    LOG-->>A: recorded result
    A-->>S: AiTopicResult or disabled failure
    S->>T: findLiveByCanonicalNames(names)
    break No eligible topic or AI disabled failed
    S-->>W:503 nonblocking suggestion unavailable
    end
    S-->>W: SuggestionCandidate
```

[![Sequence — server-ai-request-sequence](diagrams/server-ai-request-sequence.svg)](diagrams/server-ai-request-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Fullworkflowmethod **không outerwritetx**. PathpostId+bodytitle/textstrings, không gửi attachments/poll/token raw content để log HTTP.

2. Currentaccount/session/consent, noGuestoutbound; roleADMIN/MODonlyownPost vẫn được.

3. Readpreflight currentauthor +Poststate/groupgate, PostID phải tồn tại; context bài người khác403trước AI. Readtxkếtthúc trước call provider.

4. Caller cungcấptrusteduid/PostID và unsavedtitle/plaintext, immutablefingerprint/requestStartedAtcaptured lúc admission.

5. Splitwhitespace theoFR, syllablesVNcountwords;19deny400AIonly, khôngcấmmanualsubmitcontentotherwisevalid.

6. LengthframedUTF8version theoFEEDBACKcontract, không use hash FE làauthority.

7. ActualRateLimiter contract key uid+TOPIC_SUGGESTION, RateLimitRule(10,Duration.ofSeconds(60)). Mộtlogicalrequest tiêu1slot, provider retry không check lần2.

8. No provider/logfake/suggestionrow. 429 commonretryAfterSeconds; khônglocalcounterthaybackend.

9. Snapshot currentlive IDs/names cho prompt/mapping, không hardcoded11only. New Admin Topic gợi ý được mà không deploy.

10. Aiowner checkeffectivetotalANDsuggestion flags lúcoutbound, no write locks tồn tại. Off→disabled/nooutbound. Topic không SDK retry vòng ngoài.

11. Attempt1max10s, title+plaintext+catalogwhitelist, no attachments/providerdefaultautomaticretry.

12. Retrybudget thuộc Aiservice, release/allwriteDBtx none, cancellation bounded.

13. Attempt2duy nhất max10s, khôngchồngparallel, khôngthirdattempt ở SDK/HTTP/Topicjob.

14. No retry dù mọi Topic names invalid sauTopicfilter; providerparseinvalidclassificationpolicy xemtypedfailure.

15. Một AiDecisionLog tổnglogicalcall(success/raw hoặc failure), trước Topic filter; không2logmỗiattempt. Logshorttx sauprovider, outsideouterwritetx.

16. OwnAIlogimmutable, fail append không báo valid suggestion nếu required log chưa lưu; là contract AI phảiimplement.

17. Rawresultsafeinternal, validproviderresponseallunknown vẫn Ai Call success log nhưng Topic gợi ý failure.

18. Re-readcurrentcatalog sauprovider, bỏ deleted/unknown, dedup/máxtốiđa3preserveproviderorder, không auto addTopic mới từ AI.

19. CopyNonblockingmanual, noVALIDsuggestionfake, noautoselect/failedfeedback. AIflags không tự tắt vì call failed.

20. UnpersistedtypedvalidIDs/fingerprint/requeststart/rawlogID, latest/currentcontext sẽ re check trongshortwritephase.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as TopicSuggestionWorkflow
    participant U as UserAccessService
    participant P as PostSuggestionContextService
    participant G as ClassificationMutationGuard
    participant S as TopicSuggestionServiceImpl
    participant T as TopicRepository
    participant E as TopicSuggestion
    participant R as TopicSuggestionRepository
    participant ST as SuggestedTopic
    participant SR as SuggestedTopicRepository
    participant M as SuggestionMapper
    W->>U: requireSuggestionAuthor(proof)
    W->>P: lockAndRecheckOwnEditable(actor,id)
    W->>G: tryShared()
    W->>S: persistCandidate(context,candidate)
    S->>T: findLiveByCanonicalNames(names)
    S->>E: new TopicSuggestion(VALID,now,postRef,authorRef)
    S->>R: save(entity)
    loop Up to three distinct valid topic refs
    S->>ST: new SuggestedTopic(suggestion,topic)
    S->>SR: save(entity)
    end
    S->>R: markOlderContentMismatchesOutdated(postId,currentOrder,fingerprint)
    S->>M: view(suggestion,topicRefs)
    M-->>S: TopicSuggestionView
    S-->>W: TopicSuggestionView
    W-->>W: return committed response
```

[![Sequence — server-suggestion-persist-sequence](diagrams/server-suggestion-persist-sequence.svg)](diagrams/server-suggestion-persist-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Bắt đầu short write phase newtransaction, recheckcurrentactor vì provider đã chờ tối đa22s; Userrefs/lockprotocolbeforePost.

2. Recheckauthor/currentPosteditable/Groupgate, lostpermissiondenybeforepersistSuggestion. Providerlog vẫn ghi nhận call đã xảy ra, không xóa để giả chưa gọi.

3. Currentcataloglifecyclegate, noblockingproviderlock, fail409noSuggestionrow/keepalreadyAIlog.

4. TrustedfreshPostref/Userref, client body không sở hữu context. Requestorder/hashschema cònDR.

5. Finalrecheckeligible dưới guard, retiredonesremoved. Zero→503nosuggestion, raw AI log success không đổi.

6. Sourceconstructor4args, chỉ sinh khi≥1livevalidtopic. Proposedhash/version/requestStartedAt phảisetsauconstruct/factoryonce schema được chốt.

7. SaveparenttrướcchildFK, latestlogicalorderchốngoldercallcompletionđènewer. Chưa có request Started At trongsource, không claim đã có.

8. Source2args, requiredrefs, không lưu names ngoài catalog thành new Topic.

9. Unique(suggestion,topic)proposed, nofeedbackyet.

10. Chỉ older rows khác fingerprint mới OUTDATED; cùng hash vẫn VALID nhưng không phải latest. Không mark OUTDATED chỉ vì có lượt mới và không đụng future/newer request khi response cũ hoàn tất trễ. Requestorder/hash còn DR cần schema.

11. Safe DTOid/ids/hash/version/start; không raw private AI response ở FE hoặcAiDecisionLogIDpublicreadgrant.

12. Selectedsuggestioncandidate, frontendcurrentgeneration phảiapplyguards theoNOTE01.

13. Commitactualsuggestion, noClassificationwrite/Feedbacktillactorvalidsubmit/edit.

14. HTTP200 saucommit, actor chọn manual/chipnext, SC13M6 chưa gửi Post. Mất connection không tự retry Ai Call.

<!-- sequence-steps:authored:end -->

## 9. Truy vết mọi E và hậu điều kiện

Không đồng nhất HTTP tại điểm rẽ với END sau actor sửa/chọn lại. Mọi lần gửi/lưu mới đều kiểm lại quyền/state/current catalog, không coi lần request lỗi trước đã lưu thành công.

### SC-M13-005 — branches

| E | Điều kiện từ nguồn | HTTP/result tại điểm rẽ | Writes/UI/continuation |
|---|---|---|---|
| E1 | AI tổng Tắt | 503 disabled →localmanualsuccess | Nooutbound/logfake; selectedfinalmanualsource nhưSCM13fixture, không feedbackngay. |
| E2 | Topic suggestion Tắt | 503 disabled →localmanualsuccess | Nooutbound/logfake; selectedfinalmanualsource nhưSCM13fixture, không feedbackngay. |
| E3 | Lần đầu lỗi, retry trả gợi ý hợp lệ | 200 after one retry | 1stfail→wait2s→2ndsuccess, oneAiDecisionLog/logicalcall, oneRateLimiteradmission. |
| E4 | Hai lần thử đều báo lỗi | 503 unavailable →localmanualsuccess | Provider2maxattempts10s/2sbudget, allunknownfilternoVALIDrow; rawsuccesslogvớiE9, failure log với provider errors. |
| E5 | Hai lần thử đều hết 10 giây | 503 unavailable →localmanualsuccess | Provider2maxattempts10s/2sbudget, allunknownfilternoVALIDrow; rawsuccesslogvớiE9, failure log với provider errors. |
| E6 | Lần đầu lỗi, lần hai hết 10 giây | 503 unavailable →localmanualsuccess | Provider2maxattempts10s/2sbudget, allunknownfilternoVALIDrow; rawsuccesslogvớiE9, failure log với provider errors. |
| E7 | Lần đầu hết 10 giây, retry báo lỗi | 503 unavailable →localmanualsuccess | Provider2maxattempts10s/2sbudget, allunknownfilternoVALIDrow; rawsuccesslogvớiE9, failure log với provider errors. |
| E8 | Lần đầu hết 10 giây, retry thành công | 200 after one retry | 1stfail→wait2s→2ndsuccess, oneAiDecisionLog/logicalcall, oneRateLimiteradmission. |
| E9 | Danh sách AI đúng kiểu nhưng mọi Topic đều ngoài danh mục | 503 unavailable →localmanualsuccess | Provider2maxattempts10s/2sbudget, allunknownfilternoVALIDrow; rawsuccesslogvớiE9, failure log với provider errors. |
| E10 | An giữ nguyên hai Topic được chọn sẵn | 200 suggestion/currentlocalchoice | Validcandidate≤3, userfinalselectionmanual; no feedback untilvalidsubmit/edit, noAIautopost. |
| E11 | An sửa nội dung sau khi nhận gợi ý rồi chọn thủ công | 200 selection with stale or regenerated | Oldtextchangewarningnotblockingmanual; regenerationnewidentity/fingerprint, feedbackonlylatestfreshafteractualwrite. |
| E12 | An chọn Topic thứ tư rồi hoàn tất tập hai Topic hợp lệ | Local fourthTopicreject →localvalidsuccess | Fourthnotselected, userfinal2valid, BEfeedbacknoyet. |
| E13 | Bản soạn có tiêu đề cộng nội dung chữ chỉ 19 từ | 400 | 19wordsnooutbound, editor/manualstillavailable; source END REJECTED gợi ý không Post submit. |
| E14 | Đã có 10 yêu cầu gợi ý trong 60 giây gần nhất | 429 | 11thwithin60snooutbound, commonretryAfter, noautomaticmutationretry. |
| E15 | An sửa chữ, yêu cầu gợi ý lại rồi chọn tập cuối mới | 200 selection with stale or regenerated | Oldtextchangewarningnotblockingmanual; regenerationnewidentity/fingerprint, feedbackonlylatestfreshafteractualwrite. |
| E16 | ACT-001 — Guest yêu cầu gợi ý Topic. Actor khởi tạo ACT-001, kết thúc END:REJECTED. | 401 | GuestnoAI/TopicSuggestion/feedback. |
| E17 | ACT-007 — Hòa ADMIN gợi ý Topic trên bài của chính mình. Actor khởi tạo ACT-007, kết thúc END:SUCCESS. | 200 suggestion/currentlocalchoice | Validcandidate≤3, userfinalselectionmanual; no feedback untilvalidsubmit/edit, noAIautopost. |
| E18 | ACT-008 — Minh MODERATOR gợi ý Topic trên bài của chính mình. Actor khởi tạo ACT-008, kết thúc END:SUCCESS. | 200 suggestion/currentlocalchoice | Validcandidate≤3, userfinalselectionmanual; no feedback untilvalidsubmit/edit, noAIautopost. |
| E19 | ACT-007 — Hòa ADMIN đang đổi Topic bài của tác giả khác. Actor khởi tạo ACT-007, kết thúc END:REJECTED. | 403 | Mod/AdminothersPostcannotAI, currentmanualclassificationownercontinues ifallowed. |
| E20 | ACT-008 — Minh MODERATOR đang đổi Topic bài của tác giả khác. Actor khởi tạo ACT-008, kết thúc END:REJECTED. | 403 | Mod/AdminothersPostcannotAI, currentmanualclassificationownercontinues ifallowed. |

### SC-M13-005 — terminal nguồn

| step | result | condition |
| --- | --- | --- |
| M6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E1.3 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E2.3 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E3.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E4.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E5.4 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E6.4 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E7.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E8.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E9.4 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E10.2 | SUCCESS | Hệ thống hiển thị tập hai Topic hợp lệ đã được An giữ lại trên bản soạn. Dữ liệu kết quả theo bước: selected={Toán học, Tin học}, phản hồi chờ sự kiện gửi/lưu sửa hợp lệ. |
| E11.2 | SUCCESS | Hệ thống đánh dấu gợi ý cũ hết hiệu lực, hiển thị cảnh báo nhẹ và khả năng gợi ý lại, áp dụng tập Topic An chọn. Nếu An gửi bài mà chưa gợi ý lại, M05 bỏ ghi phản hồi từ lượt cũ. Dữ liệu kết quả theo bước: P-TOPIC, stale=true, selected={Toán học, Lịch sử}. |
| E12.6 | SUCCESS | Hệ thống áp dụng và hiển thị hai Topic hợp lệ trên bản soạn. Dữ liệu kết quả theo bước: selected={Toán học, Vật lý}. |
| E13.1 | REJECTED | Hệ thống từ chối gợi ý vì chưa đủ 20 từ và cho tác giả tiếp tục soạn. Dữ liệu kết quả theo bước: wordCount=19, outbound=0 lời gọi. |
| E14.1 | REJECTED | Hệ thống từ chối yêu cầu thứ 11 theo M05, tác giả còn lựa chọn thủ công. Dữ liệu kết quả theo bước: 11/60 giây, outbound=0 lời gọi. |
| E15.6 | SUCCESS | Hệ thống áp dụng lựa chọn cuối hiện tại. Khi An gửi/lưu bản sửa mà gợi ý này vẫn còn hiệu lực, M05 ghi phản hồi cho lượt mới nhất với tập gợi ý/chọn cuối tương ứng. Dữ liệu kết quả theo bước: selected={Toán học,Vật lý}, feedback của sự kiện gửi/lưu sau đó dùng lượt gợi ý thứ hai. |
| E16.2 | REJECTED | Hệ thống từ chối quyền gợi ý của Guest. Dữ liệu kết quả theo bước: outbound=0 lời gọi. |
| E17.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E18.6 | SUCCESS | Hệ thống áp dụng tập hai Topic hợp lệ cho bản soạn và hiển thị lựa chọn cuối để tác giả tiếp tục soạn bài. Phản hồi M05 chỉ được ghi khi tác giả gửi bài hoặc lưu bản sửa và lượt gợi ý mới nhất còn hiệu lực. Dữ liệu kết quả theo bước: selected={Toán học, Lịch sử}, bản soạn có 2 Topic, chưa có sự kiện gửi/lưu sửa của lượt này. |
| E19.2 | REJECTED | Hệ thống kiểm ngữ cảnh phân loại bài của người khác và từ chối gợi ý AI. Chức năng đổi Topic thủ công theo quyền M05 tiếp tục được cung cấp trong ngữ cảnh đó. Dữ liệu kết quả theo bước: outbound gợi ý=0 lời gọi, yêu cầu gợi ý bị từ chối. |
| E20.2 | REJECTED | Hệ thống kiểm ngữ cảnh phân loại bài của người khác và từ chối gợi ý AI. Chức năng đổi Topic thủ công theo quyền M05 tiếp tục được cung cấp trong ngữ cảnh đó. Dữ liệu kết quả theo bước: outbound gợi ý=0 lời gọi, yêu cầu gợi ý bị từ chối. |

### AUT/RULE và NOTE liên quan

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M05-002 | Gửi bài/lưu sửa có gợi ý gần nhất chưa cũ; hoặc tài khoản tác giả chuyển DELETED | Ghi suggested/final kể cả tập giữ lại bằng0 nếu tác giả chọn Topic khác hợp lệ; không ghi khi không dùng gợi ý, gợi ý gần nhất cũ hoặc chỉ lưu nháp. Khi DELETED, giữ phản hồi không danh tính; phân biệt với log lời gọi AI vẫn liên kết username theo M13. Không tự đặt thời hạn lưu lượt gợi ý, không gửi phản hồi để train lại mô hình. | FR-M05-02.12, FR-M05-02.13, FR-M05-02.14, FR-M05-02.22, BR-M05-16, FR-M01-12.11, FR-M13-08.08, FR-M13-10.07 |
| AUT-M05-004 | Tiêu đề hoặc nội dung chữ thay đổi sau gợi ý | Đánh dấu gợi ý lỗi thời, cảnh báo nhẹ kèm nút gợi ý lại; không tự gọi lại, không bắt gợi ý lại, không ngăn gửi tập cuối hợp lệ. Gợi ý lại chỉ sau tác giả bấm và vẫn kiểm hai cờ/độ dài/hạn mức. Thay tệp không được đồng nhất với đổi chữ/tiêu đề. Phản hồi xét lượt gần nhất ở thời điểm gửi/lưu sửa. | FR-M05-02.09, FR-M05-02.10, FR-M05-02.11, FR-M05-02.13, BR-M05-15, BR-M05-16 |

RULE áp dụng theo US-M05 và nếu có US-M13, không biến RULE thành job.

| NOTE | Phần chưa chốt/ranh giới | Hướng xử lý nguồn |
|---|---|---|
| TBD-M05-01 | SSR/SEO/preview link công khai hoãn OPEN-006 | Ngoài phạm vi scenario MS1, không tự thêm luồng |
| TBD-M05-02 | View không là tương tác Trending ở MS1 | Không tính view, không tạo bộ đếm mới |
| NOTE-M05-01 | UI hòa giải Topic đã chọn trước khi có gợi ý mới chưa quy định | Không khẳng định tự hợp nhất/thay toàn bộ tập cũ. SC001 ghi tập gợi ý hợp lệ chọn sẵn theo nguồn rồi actor chủ động chốt tập cuối rõ ràng; chi tiết UI vẫn cần thiết kế/chốt nếu ảnh hưởng lựa chọn |
| NOTE-M05-02 | Tag kích hoạt lại và Trending | Vẫn điểm>0/kỳ gần nhất; không tính realtime hoặc tạo hạng điểm0 |
| NOTE-M05-03 | Gộp khác xóa độc lập | Gộp chuyển mọi bài trước bỏ nguồn; xóa độc lập chặn mọi bài ngoài nháp kể cả còn liên kết theo M03 |
| NOTE-M05-04 | Mô tả cũ nói thông báo Topic có bài mới | Áp FR-M07-02.24 hiện hành: không tạo thông báo; vẫn chuyển/bỏ follow đúng nguồn |
| NOTE-M05-05 | Chưa chốt log của yêu cầu lặp không đổi trạng thái và lỗi lưu trữ/transaction | Chỉ ghi giữ trạng thái; không tự cam kết thêm log, retry hoặc rollback. Không dùng khoảng trống này làm cớ cắt ngắn đường có thay đổi thành công |

## 10. Nghiệm thu dự kiến khi implement

Chưa chạy runtime. Các IMP dưới đây cần PostgreSQL thật cho locks/FK/unique/transaction, browser cho controls/stale response và fake AI cho timeout/retry/log; không gọi provider thật trong lượt tài liệu.

| IMP | Setup/trigger | Expected |
|---|---|---|
| IMP-01 | 19/20words | 19→400nooutbound;20eligible |
| IMP-02 | 10/11logicalrequests60s | 10allowed,11→429, uidbudgetnotpost/IP |
| IMP-03 | Aioffone/bothflags | Nooutbound, manualallowed |
| IMP-04 | Firstsuccess/failretry/2fail | 1or2attemptsmax, wait2s, timeout10each |
| IMP-05 | SDK/FE/jobretrylayers | No2×2 budget, FEtimeoutpermits22s+overhead |
| IMP-06 | AIpartialunknown/allunknown/duplicates | Filtercurrentcatalogmax3distinct, 0→unavailable |
| IMP-07 | Rawlogonebeforefilter | Rawallnamespreservedinternal, failureonecalllognotperattempt |
| IMP-08 | Post/userrolechangesduringprovider | RecheckdenybeforeSuggestionpersist; logalreadycallkept |
| IMP-09 | Overlappingtabs/reorderedresponses | No overwritecurrentselection/textgeneration |
| IMP-10 | Attachments-only vs title/textedit | Staleonlyrelevanttext; submitnotblocked |
| IMP-11 | Freshsubmit/edit vs draft/invalid | FeedbackonceonlyafterapprovedPostwrite |
| IMP-12 | Allmanualselectiondiscardssuggested | Recordbothsets iffstillfresh, notautomaticallystale |
| IMP-13 | Mod/Adminownvsothers | Ownallowed, othersAI403nooutbound |
| IMP-14 | RequiredAIlog/DBfailure | No fakecandidate/current committed state, errornonblockingmanual |
| IMP-15 | NOTE01existingmanualtopicset | UIreconciliationexplicitproposed, no silent4–6Topicmerge |

## 11. Quyết định và phụ thuộc cần review

**DR-TOPIC-SUGGESTION-SCHEMA** hash/order/consumed vàunsavedrevertsemantics; **DR-POST-TEXT-NORMALIZATION** chungPostextractor; **NOTE-M05-01** reconciliationUI chưa chốt. Không source GAP-SC-M05 mới. ModuleAI interfaces/once-log/raw-before-filter/retrybudget phải được bàn giao, sourceAiServicechưaimplement. SC13fixture catalog chỉ snapshot, productionseedgiữnguyênM05. Rateoff/failbudget là technical choice nêu rõ, không source đã duyệt.

Danh sách còn mở: `DR-TOPIC-SUGGESTION-SCHEMA`, `DR-POST-TEXT-NORMALIZATION`, `NOTE-M05-01`.

Không sửa/duyệt FR/US/SC/ARCH hoặc tự đóng NOTE; user được review một lượt sau khi đủ module.

## 12. QA và snapshot nguồn

Đã render/check 5 Mermaid/SVG và kiểm 3 sequence authored1..N ngày07/12/2026; đã xem preview nền tối. Audit 64 liên kết, SHA256 nguồn và method declarations/calls không phát hiện lỗi. Đây là kiểm định tài liệu, chưa compiler/PostgreSQL/browser runtime; user review pending. Các điểm mục11 còn mở, giữ chưa tích hoàn tất.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M05.md` | eb85b5dcb56995d791ed28a8d72a2f91c95588d8cd8d4fb1e74a8aabc2d701aa |
| `docs/specs/us/US-M05.md` | 1068c2ef4dc86d394fdbdc217b04153cfa69ea12ae996ac95a758aba92eac55b |
| `docs/specs/scenarios/M05/SC-M05.md` | 260936173d3b420a620c2e389c476ff9d0e22872ff03a5cfe1c28e97b0603764 |
| `.agent-instructions/skills/designing-class-diagrams/SKILL.md` | 7789300ecd3efc3adaf862ca2468271594b49c226346b80da9aeb3fcbf1dc18e |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | fa7909e25bbbca77926292179878818b75124a50d424ac171135b313d43332fa |
| `.agents/.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md` | 663eee8b586f7fc4d48dbc0a9df8b033687419206f288f91fbd0e237dfaeb14c |
| `.agents/.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md` | b5c627e68484ed2526bea790d3abea2973f29d47015fe6f5d1529b5b2472751f |
| `.agents/.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md` | 5288e0912f110156e4402a37cc685d61649e338cec506ccdb0adb227ac2959b8 |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md` | c80d437d522b69d9e2b055ae84a36fd6727f4181cc40079804b654d23fddcdc1 |
| `.agents/.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md` | 56c2e8d05c3a2f0258d8b293a38e40c23378e96908b1df4ba504bfcf2aadbae6 |
| `docs/specs/design/DESIGN.md` | 44bc11f82ed5863e11d38d1a4e0bf0b58234d3c2a3522f0f60b6bc8790b644a2 |
| `docs/specs/design/screen-inventory.md` | 61df176642691daf19930b08907ddfe740bd99937cf92d9b5e47a3b98210e539 |
| `docs/specs/design/handoff/routes.md` | aac0d0989fdd272f7bda081703089765059882cc096a054c7d55d429389a66a5 |
| `docs/specs/design/handoff/UI-KIT.md` | 3d200aa2840383c8af39ba446a26aa619cb395eee5dd4368d7d16a834ced4071 |
| `source/frontend/src/features/topic/routes.tsx` | 284f3f03d98dc62f737e223da707fc8fc47b0171f176487a266d84defa8ba864 |
| `source/frontend/src/features/topic/pages/TopicsPage.tsx` | 99f7971ee166051c68a63c6f4c98bedd7519aa8fee330ce84e8a4705fa02520b |
| `source/frontend/src/features/topic/pages/AdminTopicsPage.tsx` | f689c165f5373b9026c28fec339928359fc66f5d2ae72118c8d72c02659737b6 |
| `source/frontend/src/features/topic/pages/ModTagsPage.tsx` | 8b59f21dbce5300ea75ea3d352ab262fff785b05bc2ce1566ea01dd17fc7d14b |
| `source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java` | a0f6f7f69fb37f233bb24d53c76d65cef274bef72e51b91aa28de84ecfb1eb28 |
| `source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java` | f5827358b0c48848a2c165ac2b53f6d3beced010299f2ccd7148c493dce357c5 |
| `source/backend/src/main/java/vn/ishare/common/service/interfaces/AuditCommandService.java` | 3f2551f9d950898b9d34e532c2d264720931d4fc70983eed99f0b7c199ecbc15 |
| `source/backend/src/main/java/vn/ishare/common/service/interfaces/RateLimiter.java` | 036c6f6c3158ba6078e3c8cbb4628b7eed03be89cfc269ec38230d97a255e4cd |
| `source/backend/src/main/java/vn/ishare/topic/entity/ChosenTopic.java` | 79c3338a8fe89e59ec3f250be04301496729375a33f83ad0a026de90ece9edbe |
| `source/backend/src/main/java/vn/ishare/topic/entity/PostTag.java` | cf1a99f903da9e0ed00026821c3ae4bfb61ccaac4abfaf3a2cec096061721a9c |
| `source/backend/src/main/java/vn/ishare/topic/entity/PostTopic.java` | 2429cf4c3552f536a027abec28107255ecee6fca04c825d6c376b7bce29f7f36 |
| `source/backend/src/main/java/vn/ishare/topic/entity/SuggestedTopic.java` | 72a0823d41aeee2eab761e69eb2d7f952b08b7ead1937289da805aba7b7e780c |
| `source/backend/src/main/java/vn/ishare/topic/entity/Tag.java` | 81a5c1f20ea706b5a440d2ad4856d65e55c0eba4a317e1bea9922059698072f6 |
| `source/backend/src/main/java/vn/ishare/topic/entity/Topic.java` | 9bcce1cae00ddfb493fa00220e146815c7ab7932b3ceeb020f5d497e84e46f9a |
| `source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestion.java` | 90072b10f1dec94f41aa1b1f531d747963694684fdf64450ef49f045b3ec8b58 |
| `source/backend/src/main/java/vn/ishare/topic/entity/TopicSuggestionFeedback.java` | b56398edd4f5d40d07842b71ac74b472adcbc4be231ef15f09a4312ebfd2aa4c |
| `docs/specs/fr/FR-M13.md` | 54630715cc1e391b9ea361247784af26200fc2f01c1b1da96ea56ed1f75f9982 |
| `docs/specs/us/US-M13.md` | bda7188d565779d21d89941789c95ab05043620b4d0aba02b37456211445149a |
| `docs/specs/scenarios/M13/SC-M13.md` | aa20a15d08c060e9199142102564a1b4c769c1e15ea04564b2e5af61a9af2009 |
| `source/backend/src/main/java/vn/ishare/common/ratelimit/RateLimitRule.java` | c66db0076517cba485f13335012b1ab4b02cf0c8ccf9ca87b2f1bfce94d050ff |
| `source/backend/src/main/java/vn/ishare/ai/entity/AiDecisionLog.java` | 48850cbed125b6c03d151ea311c45cd3d5a5377d42839ebef910ede621e5b7ca |
| `source/backend/src/main/java/vn/ishare/topic/enums/TopicSuggestionStatus.java` | c7c05b47828adceb64fc658ead03fbe57dfe1fe77f6e4ff0446a1b71fbd4bc29 |
| `.agents/.gpt/system_analysis/output/class-design/post/summarize-post/design.md` | 5b853433ce936b80f965c68d549c829643480c153c63e423c9101cd2d7d92a0e |
