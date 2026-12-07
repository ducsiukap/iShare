# Nhắc tên trong nội dung từ gợi ý tới thông báo — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:mention-in-content revision:1 -->

## 1. Hành trình, phạm vi và nguồn

SC-M01-034 kết thúc tại chèn/xóa atom trong bản soạn; AUT-M01-005 tiếp tục lúc nội dung công khai hoặc sửa thêm target. Không thay thế chức năng đại diện publish/comment; đây là contract chung gắn vào các đường đó.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [US-M01.md](../../../../../../../docs/specs/us/US-M01.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [Mention.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Mention.java)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md)

## 2. Phân tích theo SC: boundary, từng control và owner

| Control / SC trigger | in/out/sub | Operation / logical owner / kết quả |
|---|---|---|
| Chuỗi sau@ vàcontext | in | Discovery.suggestMentions |
| Gợi ý<=5 | out | avatar/displayName/username |
| Chọn/xóa atom | sub | MentionComposer.choose/removeAtom |
| Public transition | system | MentionService.sync/notifyNewPublic cùng contentTx |

### SC-M01-034 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Người soạn gõ @Lan trong bài viết trong Group G12 và ngừng gõ 300 mili giây. | Chuỗi tìm Lan; bản soạn DRAFT-101; @ một mình chưa đủ điều kiện | M2 | FR-M01-14.01 |
| M2 | SYSTEM | Hệ thống tìm theo display_name và username, khớp mọi vị trí, bỏ phân biệt hoa/thường và dấu, hỗ trợ sai nhẹ/khoảng trắng; lọc tài khoản không hợp lệ, xếp người đang theo dõi → thành viên chính G12 → người còn lại rồi theo độ khớp trong mỗi tầng, trả tối đa 5 người. | D-MENTION-G: truy vấn "Lan"; G12 là Group bài. U201=Lan (đang theo dõi), U202=Lan Anh (đang theo dõi), U203=Lan Chi (cùng G12), U204=Lan Hương (chỉ chung G99, không G12), U205=Lan Mai (khác), U206=Hoàng Lan (khác). Thứ tự minh họa: U201,U202,U203,U204,U205; U206 ngoài top 5. U204/U205 được giả lập có độ khớp khác nhau để không tự đặt quy tắc phá hòa. U207=Lan cũ DEACTIVATED; U208=Lan xóa DELETED; U209=Lan khóa BANNED; U210=Lan mới EMAIL_VERIFIED đều bị loại.; mỗi dòng có avatar, display_name và username mờ | M3 | FR-M01-14.01, FR-M01-14.02, FR-M01-14.03, FR-M01-14.04, FR-M01-14.05, FR-M01-14.06, FR-M01-14.07, FR-M01-14.08, FR-M01-14.12, FR-M01-14.13, FR-M01-14.14, BR-M01-26, BR-M01-27, BR-M01-28, BR-M01-29, BR-M01-40 |
| M3 | ACT-002 | Người soạn chọn U203 Lan Chi từ danh sách gợi ý. | U203 ACTIVE/SETUP_COMPLETED; username=lan_chi; danh sách hiện có U203 | M4 | FR-M01-14.06 |
| M4 | SYSTEM | Hệ thống chèn khối nhắc tên gắn U203; nhãn là display_name hiện tại Lan Chi, làm nổi bật, không có @ và không sửa từng ký tự; chưa gửi thông báo vì nội dung chỉ là bản soạn. | Khối tài khoản U203, nhãn Lan Chi; không phải chuỗi tên tự do; DRAFT-101 vẫn chưa công khai | END:SUCCESS | FR-M01-14.06, FR-M01-14.07, FR-M01-14.08, FR-M01-14.10, BR-M01-28, BR-M01-29, BR-M01-30 |

## 3. Thiết kế client: composition, state, API và UML

MentionComposer tích hợp PostEditorPage và CommentComposer hiện có trong chức năng đại diện. MentionNode là inline atom: userId bất biến, label không sửa, không có @ khi render; Backspace/Delete tại biên xóa cả node, paste/plain text không tự tạo mention. SuggestionPopover dùng keyboard Up/Down/Enter/Escape, aria-activedescendant, avatar/displayName/username. Trigger chỉ khi sau @ có >=1 ký tự và ngừng gõ300ms; IME composition chưa hoàn tất không gọi API. Abort request trước và so sánh query/context/auth epoch khi nhận kết quả. Empty list chỉ đóng/rỗng, không sáng tác thông báo. Khi tài khoản đổi trạng thái, render label từ UserPresentation hiện tại, không tin label lưu trong document.

```mermaid
classDiagram
    direction TB
    namespace View {
      class MentionComposer {
        -document RichTextDocument
        -query string
        -debounceTimer Timer nullable
        -generation number
        -context ComposeContext
        +onInput(text) void
        +onCompositionEnd() void
        +choose(user) void
        +removeAtom(position) void
        +submit() Promise~void~
      }
      class SuggestionPopover {
        +items MentionSuggestionList
        +activeIndex number
        +show(items) void
        +select(userId) void
      }
      class MentionNode {
        +type mention
        +userId number
        +label string
        +atom boolean
      }
    }
    namespace API {
      class DiscoveryApi {
        +suggestMentions(query,context) Promise~MentionSuggestionList~
      }
      class PostApi {
        +saveContent(command) Promise~ContentView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class MentionSuggestion {
        +userId number
        +displayName string
        +username string
        +avatarUrl string nullable
      }
      class RichTextDocument {
        +schemaVersion number
        +nodes RichTextNodeList
      }
    }
    MentionComposer *-- SuggestionPopover
    MentionComposer *-- MentionNode
    MentionComposer --> DiscoveryApi
    MentionComposer --> PostApi
    DiscoveryApi --> SharedApi
    PostApi --> SharedApi
    SuggestionPopover --> MentionSuggestion
    MentionComposer --> RichTextDocument
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-01--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--anonymous--desktop.dc.html): 38input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--default--desktop--dark.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--default--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--error--desktop.dc.html): 42input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--long--desktop.dc.html): 60input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--pending--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--rejected--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--rejected-ai--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--rejected-ai--desktop.dc.html): 41input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--tag-disabled--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--tag-disabled--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--topic-rate-limited--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-rate-limited--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--topic-stale--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-stale--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--topic-suggested--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-suggested--desktop.dc.html): 40input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--topic-too-short--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-too-short--desktop.dc.html): 39input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation--desktop.dc.html): 39input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--validation-attach-tag--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation-attach-tag--desktop.dc.html): 43input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--validation-draft--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation-draft--desktop.dc.html): 36input/button/select/textarea trong artboard nguồn.
- [SCR-M03-01--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--warned--desktop.dc.html): 41input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--default--desktop--dark.dc.html): 27input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--default--desktop.dc.html): 27input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--deleted--desktop.dc.html): 25input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--editing--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--editing--desktop.dc.html): 34input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--empty--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--guest--desktop.dc.html): 20input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--hidden--desktop.dc.html): 24input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--loading--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--locked--desktop.dc.html): 13input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--locked-full--desktop.dc.html): 15input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--long--desktop.dc.html): 39input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--menu-group-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-group-mod--desktop.dc.html): 29input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--menu-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-mod--desktop.dc.html): 29input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--menu-other--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-other--desktop.dc.html): 28input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--menu-own--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-own--desktop.dc.html): 29input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--replying--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--replying--desktop.dc.html): 34input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--validation--desktop.dc.html): 12input/button/select/textarea trong artboard nguồn.
- [SCR-M04-01--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--warned--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--default--desktop--dark.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--default--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--deleted--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--forbidden--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M04-02--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--hidden--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

Discovery sở hữu gợi ý, gọi UserMentionQuery, FollowQueryService (interaction), GroupMentionContext (group) qua service. Không repository/SQL join xuyên module. Post sở hữu Mention, parser và sync vào content transaction; NotificationService ghi MENTION same transaction lúc public, sau commit SSE. Workflow publish/edit hiện hữu gọi MentionService; không broker, không @Async bắt buộc-write, không endpoint cho client tự phát mention. AUT-M01-005 là continuation của publish, không cron quét mọi draft.

```mermaid
classDiagram
    direction TB
    namespace Workflow {
      class MentionSuggestionController {
        +suggest(actor,q,context) ApiResponse~MentionSuggestionList~
      }
      class ContentWriteWorkflow {
        +saveOrPublish(actor,command) ContentView
      }
    }
    namespace Service {
      class MentionSuggestionService {
        <<interface>>
        +suggest(actor,q,context) MentionSuggestionList
      }
      class MentionSuggestionServiceImpl {
        +suggest(actor,q,context) MentionSuggestionList
      }
      class UserMentionQuery {
        +requireEligibleActor(actor) ActorGrant
        +rankCandidates(query,tierIds,exclude,limit) MentionCandidateList
        +validateAndReference(ids) UserReferenceList
      }
      class FollowQueryService {
        +followedIds(actor) IdSet
      }
      class GroupMentionContext {
        +resolveComposeScope(actor,context) ComposeScope
        +memberIds(scope) IdSet
      }
      class MentionService {
        <<interface>>
        +sync(content,document,visibility) MentionDelta
        +notifyNewPublic(delta) NoticeReceiptList
      }
      class MentionServiceImpl {
        +sync(content,document,visibility) MentionDelta
        +notifyNewPublic(delta) NoticeReceiptList
      }
      class RichTextMentionParser {
        +extractValidated(document) IdSet
      }
      class NotificationService {
        +recordMention(actor,target,content) NoticeReceipt
        +publishAfterCommit(receipts) void
      }
    }
    namespace Repository {
      class MentionRepository {
        +findByContentForUpdate(key) MentionList
        +saveAll(rows) MentionList
        +deleteRemoved(key,ids) long
      }
    }
    namespace Entity {
      class Mention {
        +notifiedAt Instant nullable
        +mentionedUser User
        +post Post nullable
        +comment Comment nullable
        +Mention(notifiedAt,user,post,comment)
        +markNotified(now) void
      }
    }
    MentionSuggestionController --> MentionSuggestionService
    MentionSuggestionServiceImpl ..|> MentionSuggestionService
    MentionSuggestionServiceImpl --> UserMentionQuery
    MentionSuggestionServiceImpl --> FollowQueryService
    MentionSuggestionServiceImpl --> GroupMentionContext
    ContentWriteWorkflow --> MentionService
    MentionServiceImpl ..|> MentionService
    MentionServiceImpl --> UserMentionQuery
    MentionServiceImpl --> RichTextMentionParser
    MentionServiceImpl --> MentionRepository
    MentionServiceImpl --> NotificationService
    MentionRepository --> Mention
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type ComposeContext={kind:'POST_CREATE';groupId:number|null}|{kind:'POST_EDIT';postId:number}|{kind:'COMMENT_CREATE'|'COMMENT_EDIT';postId:number;commentId?:number}
type MentionNode={type:'mention';userId:number} // label do server presentation render, không tin từ input
type MentionSuggestion={userId:number;displayName:string;username:string;avatarUrl:string|null}
```
GET `/api/v1/discovery/mention-suggestions?q=Lan&contextKind=...&postId=...&groupId=...`:200 max5,400 invalidcontext/query,401 no session,403 cannotcompose,404 missingparent. Client debounce300ms, query>=1; đề xuất max100chars chống query vô hạn. Body saveContent giữ RichTextDocument version1 với allowlisted text/mention nodes, serialize an toàn vào contentString hiện có; **chưa có RichTextDocument DB entity**, cần tích hợp format của editor đại diện. Không tạo endpoint `/mentions/notify` cho FE.

Matching đề xuất dùng same normalizer như discovery tìm người: lower(unaccent) + collapse spaces, substring ở bất kỳ vị trí; fuzzy pg_trgm similarity>=0.3 cho q>=3, q<3 chỉsubstring. Score exact1, prefix0.9, substring0.8, còn lại similarity; tier1followed/tier2group/tier3other là sortkey trước score, idASC technical tie-breaker. Các threshold/score là lựa chọn kỹ thuật cần tune dữ liệu tiếng Việt, không khẳng định FR chốt. Userowner query status ACTIVE,verification SETUP_COMPLETED và ban gate. Chạy tier1 top5 rồi tier2 thiếu, tier3 thiếu (exclude IDs đã lấy), không lấy globaltop5 rồi mới xếp theofollow. Group ngoàiGroup dùng có chung ít nhất1group; comment derive từ actualpost.

Mention source(id,notifiedAt?,mentionedUser,post?,comment?) tạo `new Mention(null,userRef,post,null)` hoặc `(null,userRef,null,comment)`. Đề xuất unique partial(post_id,mentioned_user_id),unique partial(comment_id,mentioned_user_id),check đúng1containerFK, index content lookup. Existing source chưa cómarkNotified method/constraints. Nội dung→extract IDs→diff old/new; draft/pendingkhông notice. Firstpublic notify các row chưa notified; publicedit notify newSet-oldSet, giữmarkerexisting. Display label resolve Userowner hiện tại: DEACTIVATED=Tài khoản tạm thời vô hiệu hoá,DELETED=[Người dùng đã xóa], không profile link.

NotificationService tạo eventMENTION theo17args actual constructor và typedowner method, post/comment refs đúngcontainer, recipienttarget/actorverified; không email và bỏquamutePost **chỉ eventMENTION**, không vô hiệu mọipreference. Lỗi noticepersist rollbackcontent/Mention; SSE saucommit.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Editor phát request sau @+ít nhất1 ký tự và ngừng300ms; IME chưa kết thúc không tìm. Discovery kiểm phiên/context; comment lấy Group từ bài cha thực. Guest401, danh sách rỗng không tự tạo message/mention.
2. User owner so displayName/username không dấu, không phân biệt hoa/thường, substring/fuzzy/khoảng trắng. Follow/Group qua owner services để xếp tier: followed→cùng Group hiện tại→còn lại; ngoài Group dùng người chung ít nhất1Group. Trong mỗi tier sort độ khớp rồi technical tie-breaker, tối đa5 sau lọc ACTIVE/setup-completed/not-BANNED.
3. Chọn userId tạo atom immutable, nhãn displayName không@. Không sửa từng ký tự, Backspace xóa cả atom. Plain text @tên không tự là Mention. FE loại request stale và không gửi recipients/notifiedAt tự khai.
4. Save/publish transaction parse allowlisted structured document, extract distinct target IDs và kiểm target qua User owner. Lock content, đọc old Mention set, giữ notifiedAt của target còn nguyên, xóa row bị remove và chèn row mới đúng1FK post hoặc comment. Draft/PENDING không phát notice.
5. First public notify các target chưa notified; public edit chỉ newSet-oldSet. Notification owner ghi MENTION in-app cùng transaction, kể cả mute bài, không email. Chỉ markNotified sau DB notice thành công; any failure rollback content/Mention/notice. SSE sau commit.
6. Khi render, User owner thay nhãn DEACTIVATED/DELETED và bỏ profile link; không lấy nhãn cũ để lộ PII. Self-mention, target đổi trạng thái và re-notify qua hide/public còn DR policy; format rich text cần thống nhất editor nguồn.
7. Structured atom giữ account ID và chống giả tên tốt hơn regex, đổi lại phải version serialization/editor. Service-tier tránh SQL xuyên owner nhưng tập ID lớn cần bounded paging/merge đảm bảo không cắt mất top5 đúng.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người soạn
    participant E as MentionComposer
    participant P as SuggestionPopover
    participant D as DiscoveryApi
    participant A as PostApi
    participant H as SharedApi
    participant B as Server
    U->>E: type @Lan then wait300ms
    E->>D: suggestMentions(query,context)
    D->>H: apiFetch suggestions
    H->>B: GET /api/v1/discovery/mention-suggestions
    B-->>H:200 max5 suggestions or401
    H-->>D: numeric envelope data
    D-->>E: current suggestions
    E->>P: show(items)
    U->>P: choose userId
    P->>E: choose(userId)
    alt Delete or attempt label edit
    U->>E: backspace into atom
    else Save or publish content
    U->>E: submit current document
    E->>A: saveContent(command)
    A->>H: apiFetch content command
    H->>B: POST or PUT content
    B-->>H: committed ContentView
    H-->>A: numeric envelope
    A-->>E: ContentView
    end
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Bài/bình luận, context bài chứa bình luận quyết định tier Group; @ đơn lẻ/chưa300ms không gửi.

2. Capture generation/context/auth, abort cũ; không gọi normal GET PostDetail để tạo bản soạn.

3. Credential bắt buộc; query dùng URLSearchParams, không nối chuỗi SQL.

4. Server kiểm phiên và ngữ cảnh, không tin groupId của comment nếu không khớp parent.

5. ACTIVE,SETUP_COMPLETED, không BANNED; không extra PII.

6. Status/data.errors giữ nguyên, lỗi không auto-insert tên cũ.

7. Discard response stale, empty không tự tạo thông báo.

8. Avatar, displayName, username mờ, keyboard focus không mất selection editor.

9. Chọn trong list hiện hành; đổi lựa chọn E1 chèn đúng user mới, không free-text account.

10. Tạo MentionNode immutable atom, displayName không @, chưa thông báo.

11. Xóa trọn node; sửa ký tự bị chặn, không giữ nửa nhãn thành mention mới.

12. Save draft không notice; command publish theo chức năng đại diện và current guards.

13. Gửi structured document IDs, không tự gửi recipients hoặc notifiedAt.

14. Endpoint create/edit post/comment của owner, không mention-notify public endpoint.

15. BE extract/validate/diff mentions trong tx của content.

16. Không success nếu content hoặc required notice ghi thất bại.

17. Network unknown không tự submit lại nội dung không idempotency.

18. Áp current generation, label theo server presentation; notification SSE độc lập sau commit.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant C as MentionSuggestionController
    participant A as MentionSuggestionServiceImpl
    participant U as UserMentionQuery
    participant G as GroupMentionContext
    participant F as FollowQueryService
    C->>A: suggest(actor,q,context)
    A->>U: requireEligibleActor(actor)
    A->>G: resolveComposeScope(actor,context)
    G-->>A: ComposeScope
    A->>F: followedIds(actor)
    F-->>A: followedIds
    A->>G: memberIds(scope)
    G-->>A: tier2Ids
    A->>U: rankCandidates(q,tierIds,exclude,5)
    U-->>A: max5 MentionCandidate
    A-->>C:200 MentionSuggestionList
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. q trim>=1, bound100technical, 300ms debounce chỉFE; rate limiting theo sharedpolicy chưa tự đặt quota.

2. Guest401; current session/account gates, không cung cấp danh sách anonymous.

3. Group compose chứng minh quyền soạn, comment derive actual parentGroup; ngoàiGroup dùng sharedGroup với actor.

4. Không dùng groupId tùy ý để lộ private membership ranking.

5. Owner interaction chỉ trả scalar IDs hoặc bounded tier-query contract, không foreign SQL join.

6. Snapshot phục vụ xếp hạng, không cấp quyền tài khoản đã bị loại.

7. TrongGroup chỉ chínhGroup đó, ngoàiGroup là unionGroup chung, loại duplicate.

8. Nếu tập quá lớn cần bounded owner paging/merge, không unbounded IN production.

9. Userowner normalize/unaccent+trigram, status ACTIVE/setupcompleted/notBANNED, rank tier trước score rồi id stable.

10. Tier1followed → tier2group → còn lại; fullquery ranking trong mỗi tier, không cắt top5 global trước tier.

11. Projection avatar/displayName/username, empty[] hợp lệ, không notice hoặc Mention insert.

<!-- sequence-steps:authored:end -->

```mermaid
sequenceDiagram
    autonumber
    participant W as ContentWriteWorkflow
    participant M as MentionServiceImpl
    participant P as RichTextMentionParser
    participant U as UserMentionQuery
    participant R as MentionRepository
    participant E as Mention
    participant N as NotificationService
    W->>M: sync(content,document,visibility)
    M->>P: extractValidated(document)
    P-->>M: distinct targetIds
    M->>U: validateAndReference(ids)
    U-->>M: validated refs and presentation
    M->>R: findByContentForUpdate(key)
    R-->>M: existing Mention rows
    loop New distinct targets
    M->>E: new Mention(null,userRef,postOrNull,commentOrNull)
    M->>R: saveAll(newRows)
    end
    M->>R: deleteRemoved(key,removedIds)
    M-->>W: MentionDelta
    opt Content just public or public edit adds targets
    W->>M: notifyNewPublic(delta)
    M->>N: recordMention(actor,target,content)
    N-->>M: NoticeReceipt
    M->>E: markNotified(now)
    end
    W->>W: commit content and mentions and notices
    W->>N: publishAfterCommit(receipts)
    N-->>W: transport best effort
```

[![Sequence — publication-sequence](diagrams/publication-sequence.svg)](diagrams/publication-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Trong tx content sau author/lock/mod/group guards; Post→Comment lock, parent lock serialize cácedit.

2. Sanitize allowlisted node schema, mention userId positive, dedup theo tài khoản; không regex @name hoặc tin hidden recipients.

3. Không nhầm tự do text nhãn thành account; không xóa arbitraryHTML bằng regex.

4. Recheck target eligibility cho node mới và managed refs; target cũ deactivated/deleted giữ node với replacementlabel, không leakPII.

5. Canonical labels, no client-supplieddisplayname persistence authority.

6. Exactlyone post/comment FK, đọc oldset+notifiedAt trước diff trong cùngcontenttx.

7. Draft cũng lưu refs nhưng notifiedAt=null; giữ notifiedAt người vẫn còn.

8. Constructor source4args, đúng1containerFK; helperinverse có thể loadcollection phải đoSQL.

9. Unique content-target +checkXOR đề xuấtDB, txlock chốngconcurrentduplicates.

10. Chỉ remove currentmentions bịxóa khỏidocument, không xóa notificationlịch sử.

11. Publicnewtargets hoặc firstpublic unnotified; draftpending chỉpersist không phát.

12. AUT continuation sau public transition; không tự chạy khi save draft/hidden edit.

13. MENTION in-app kểcảmutePost; no email. Required DBwrite join sameTx với content vàMention.

14. Dedupe theo actual delta+transaction, không gửi lạitarget khôngđổi; self/recipient state policy chưachốt ghiđiểmmở.

15. Setter/domainmethod bổ sung vào source, không đánh dấu trước khi noticepersistthànhcông.

16. Anyfailure rollbackall, không publishedcontentmà missingrequirednotice.

17. SSE saucommit không giữlock/khôngrollback DB vì disconnected; reloadnotifications phục hồi.

18. Không SMTP/AIcall, không repeat DBnotice vì SSEfailed.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M01-034 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M3 | Người soạn muốn thay lựa chọn ban đầu bằng một người khác đang có trong gợi ý | E1.1 | FR-M01-14.06, FR-M01-14.07, FR-M01-14.10, BR-M01-28, BR-M01-30 |
| E2 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bài viết trong Group G12 | E2.1 | FR-M01-14.01, FR-M01-14.02, FR-M01-14.03, FR-M01-14.04, FR-M01-14.05, FR-M01-14.06, FR-M01-14.07, FR-M01-14.08, FR-M01-14.12, FR-M01-14.13, FR-M01-14.14, BR-M01-26, BR-M01-27, BR-M01-28, BR-M01-29, BR-M01-40, FR-M01-14.10, BR-M01-30 |
| E3 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bài viết trong Group G12; Chỉ gõ @, hoặc chưa đạt 300 ms kể từ lần gõ gần nhất | E3.1 | FR-M01-14.01, BR-M01-26 |
| E4 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bài viết trong Group G12; Không còn tài khoản phù hợp sau lọc | E4.1 | FR-M01-14.01, FR-M01-14.14, BR-M01-40 |
| E5 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bài viết ngoài Group | E5.1 | FR-M01-14.01, FR-M01-14.02, FR-M01-14.03, FR-M01-14.04, FR-M01-14.05, FR-M01-14.06, FR-M01-14.07, FR-M01-14.08, FR-M01-14.12, FR-M01-14.13, FR-M01-14.14, BR-M01-26, BR-M01-27, BR-M01-28, BR-M01-29, BR-M01-40, FR-M01-14.10, BR-M01-30 |
| E6 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bài viết ngoài Group; Chỉ gõ @, hoặc chưa đạt 300 ms kể từ lần gõ gần nhất | E6.1 | FR-M01-14.01, BR-M01-26 |
| E7 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bài viết ngoài Group; Không còn tài khoản phù hợp sau lọc | E7.1 | FR-M01-14.01, FR-M01-14.14, BR-M01-40 |
| E8 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bình luận trên bài trong Group G12 | E8.1 | FR-M01-14.01, FR-M01-14.02, FR-M01-14.03, FR-M01-14.04, FR-M01-14.05, FR-M01-14.06, FR-M01-14.07, FR-M01-14.08, FR-M01-14.12, FR-M01-14.13, FR-M01-14.14, BR-M01-26, BR-M01-27, BR-M01-28, BR-M01-29, BR-M01-40, FR-M01-14.10, BR-M01-30 |
| E9 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bình luận trên bài trong Group G12; Chỉ gõ @, hoặc chưa đạt 300 ms kể từ lần gõ gần nhất | E9.1 | FR-M01-14.01, BR-M01-26 |
| E10 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bình luận trên bài trong Group G12; Không còn tài khoản phù hợp sau lọc | E10.1 | FR-M01-14.01, FR-M01-14.14, BR-M01-40 |
| E11 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bình luận trên bài ngoài Group | E11.1 | FR-M01-14.01, FR-M01-14.02, FR-M01-14.03, FR-M01-14.04, FR-M01-14.05, FR-M01-14.06, FR-M01-14.07, FR-M01-14.08, FR-M01-14.12, FR-M01-14.13, FR-M01-14.14, BR-M01-26, BR-M01-27, BR-M01-28, BR-M01-29, BR-M01-40, FR-M01-14.10, BR-M01-30 |
| E12 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bình luận trên bài ngoài Group; Chỉ gõ @, hoặc chưa đạt 300 ms kể từ lần gõ gần nhất | E12.1 | FR-M01-14.01, BR-M01-26 |
| E13 | user-choice | M1 | Ngữ cảnh soạn thay thế: Chèn lượt nhắc tên khi soạn bình luận trên bài ngoài Group; Không còn tài khoản phù hợp sau lọc | E13.1 | FR-M01-14.01, FR-M01-14.14, BR-M01-40 |
| E14 | user-choice | M3 | Sau khi chọn người được nhắc, actor xóa lùi vào khối vừa chèn | E14.1 | FR-M01-14.06, FR-M01-14.07, FR-M01-14.08, FR-M01-14.10, BR-M01-28, BR-M01-29, BR-M01-30, FR-M01-14.09 |
| E15 | user-choice | M3 | Sau khi chọn người được nhắc, actor thử sửa nhãn khối rồi chọn xóa trọn khối | E15.1 | FR-M01-14.06, FR-M01-14.07, FR-M01-14.08, FR-M01-14.10, BR-M01-28, BR-M01-29, BR-M01-30, FR-M01-14.09 |
| E16 | system | M2 | Yêu cầu gợi ý không có phiên đăng nhập hợp lệ tại thời điểm kiểm tra | E16.1 | FR-M01-14.11 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 200 suggestions + local atom | Đúng ngữ cảnh/ranking, chọn accountID, label displayName không@; chưa public không notice. |
| E2 | 200 suggestions + local atom | Đúng ngữ cảnh/ranking, chọn accountID, label displayName không@; chưa public không notice. |
| E3 | N/A no HTTP | Chưa đủ trigger: không gọi API, không insert atom/notice; đủ điều kiện bắt đầu request mới. |
| E4 | 200 [] | Không ứng viên hợp lệ: không chèn atom hoặc sáng tác message/notice. |
| E5 | 200 suggestions + local atom | Đúng ngữ cảnh/ranking, chọn accountID, label displayName không@; chưa public không notice. |
| E6 | N/A no HTTP | Chưa đủ trigger: không gọi API, không insert atom/notice; đủ điều kiện bắt đầu request mới. |
| E7 | 200 [] | Không ứng viên hợp lệ: không chèn atom hoặc sáng tác message/notice. |
| E8 | 200 suggestions + local atom | Đúng ngữ cảnh/ranking, chọn accountID, label displayName không@; chưa public không notice. |
| E9 | N/A no HTTP | Chưa đủ trigger: không gọi API, không insert atom/notice; đủ điều kiện bắt đầu request mới. |
| E10 | 200 [] | Không ứng viên hợp lệ: không chèn atom hoặc sáng tác message/notice. |
| E11 | 200 suggestions + local atom | Đúng ngữ cảnh/ranking, chọn accountID, label displayName không@; chưa public không notice. |
| E12 | N/A no HTTP | Chưa đủ trigger: không gọi API, không insert atom/notice; đủ điều kiện bắt đầu request mới. |
| E13 | 200 [] | Không ứng viên hợp lệ: không chèn atom hoặc sáng tác message/notice. |
| E14 | N/A local CANCELLED | Xóa cả atom; label immutable, không phát notice vì xóa bản nháp. |
| E15 | N/A local CANCELLED | Xóa cả atom; label immutable, không phát notice vì xóa bản nháp. |
| E16 | 401 | Không phiên: không suggestions, không insert atom, clear list. |

### SC-M01-034 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M4 | SUCCESS | Hệ thống chèn khối nhắc tên gắn U203; nhãn là display_name hiện tại Lan Chi, làm nổi bật, không có @ và không sửa từng ký tự; chưa gửi thông báo vì nội dung chỉ là bản soạn. Dữ liệu kết quả theo bước: Khối tài khoản U203, nhãn Lan Chi; không phải chuỗi tên tự do; DRAFT-101 vẫn chưa công khai |
| E1.2 | SUCCESS | Hệ thống chèn khối gắn U202 với display_name Lan Anh, làm nổi bật và không có @; chưa gửi thông báo. Dữ liệu kết quả theo bước: Khối U202; bản soạn chưa công khai |
| E2.4 | SUCCESS | Hệ thống chèn khối nhắc tên gắn U203; nhãn là display_name hiện tại Lan Chi, làm nổi bật, không có @ và không sửa từng ký tự; chưa gửi thông báo vì nội dung chỉ là bản soạn. Dữ liệu kết quả theo bước: Khối tài khoản U203, nhãn Lan Chi; không phải chuỗi tên tự do; DRAFT-101 vẫn chưa công khai |
| E3.2 | REJECTED | Hệ thống chưa mở/tìm gợi ý theo trigger; không chèn lượt nhắc. Dữ liệu kết quả theo bước: Chưa đạt điều kiện ít nhất một ký tự và ngừng gõ 300 ms; khi người soạn tiếp tục đủ điều kiện thì khởi tạo luồng chính |
| E4.2 | REJECTED | Hệ thống không đưa tài khoản bị loại vào gợi ý; chưa có lựa chọn hợp lệ để chèn lượt nhắc. Không tự sáng tác thông báo cho danh sách rỗng. Dữ liệu kết quả theo bước: Mọi ứng viên đều DEACTIVATED/DELETED/BANNED/chưa SETUP_COMPLETED hoặc không khớp |
| E5.4 | SUCCESS | Hệ thống chèn khối nhắc tên gắn U203; nhãn là display_name hiện tại Lan Chi, làm nổi bật, không có @ và không sửa từng ký tự; chưa gửi thông báo vì nội dung chỉ là bản soạn. Dữ liệu kết quả theo bước: Khối tài khoản U203, nhãn Lan Chi; không phải chuỗi tên tự do; DRAFT-101 vẫn chưa công khai |
| E6.2 | REJECTED | Hệ thống chưa mở/tìm gợi ý theo trigger; không chèn lượt nhắc. Dữ liệu kết quả theo bước: Chưa đạt điều kiện ít nhất một ký tự và ngừng gõ 300 ms; khi người soạn tiếp tục đủ điều kiện thì khởi tạo luồng chính |
| E7.2 | REJECTED | Hệ thống không đưa tài khoản bị loại vào gợi ý; chưa có lựa chọn hợp lệ để chèn lượt nhắc. Không tự sáng tác thông báo cho danh sách rỗng. Dữ liệu kết quả theo bước: Mọi ứng viên đều DEACTIVATED/DELETED/BANNED/chưa SETUP_COMPLETED hoặc không khớp |
| E8.4 | SUCCESS | Hệ thống chèn khối nhắc tên gắn U203; nhãn là display_name hiện tại Lan Chi, làm nổi bật, không có @ và không sửa từng ký tự; chưa gửi thông báo vì nội dung chỉ là bản soạn. Dữ liệu kết quả theo bước: Khối tài khoản U203, nhãn Lan Chi; không phải chuỗi tên tự do; DRAFT-101 vẫn chưa công khai |
| E9.2 | REJECTED | Hệ thống chưa mở/tìm gợi ý theo trigger; không chèn lượt nhắc. Dữ liệu kết quả theo bước: Chưa đạt điều kiện ít nhất một ký tự và ngừng gõ 300 ms; khi người soạn tiếp tục đủ điều kiện thì khởi tạo luồng chính |
| E10.2 | REJECTED | Hệ thống không đưa tài khoản bị loại vào gợi ý; chưa có lựa chọn hợp lệ để chèn lượt nhắc. Không tự sáng tác thông báo cho danh sách rỗng. Dữ liệu kết quả theo bước: Mọi ứng viên đều DEACTIVATED/DELETED/BANNED/chưa SETUP_COMPLETED hoặc không khớp |
| E11.4 | SUCCESS | Hệ thống chèn khối nhắc tên gắn U203; nhãn là display_name hiện tại Lan Chi, làm nổi bật, không có @ và không sửa từng ký tự; chưa gửi thông báo vì nội dung chỉ là bản soạn. Dữ liệu kết quả theo bước: Khối tài khoản U203, nhãn Lan Chi; không phải chuỗi tên tự do; DRAFT-101 vẫn chưa công khai |
| E12.2 | REJECTED | Hệ thống chưa mở/tìm gợi ý theo trigger; không chèn lượt nhắc. Dữ liệu kết quả theo bước: Chưa đạt điều kiện ít nhất một ký tự và ngừng gõ 300 ms; khi người soạn tiếp tục đủ điều kiện thì khởi tạo luồng chính |
| E13.2 | REJECTED | Hệ thống không đưa tài khoản bị loại vào gợi ý; chưa có lựa chọn hợp lệ để chèn lượt nhắc. Không tự sáng tác thông báo cho danh sách rỗng. Dữ liệu kết quả theo bước: Mọi ứng viên đều DEACTIVATED/DELETED/BANNED/chưa SETUP_COMPLETED hoặc không khớp |
| E14.4 | CANCELLED | Hệ thống xóa toàn bộ lượt nhắc U203, không để lại một phần nhãn thành lượt nhắc khác. Dữ liệu kết quả theo bước: Khối U203 không còn trong DRAFT-101; không còn nhãn Lan Ch; không phát thông báo mới chỉ vì xóa ở bản soạn |
| E15.6 | CANCELLED | Hệ thống xóa toàn bộ lượt nhắc U203, không để lại một phần nhãn thành lượt nhắc khác. Dữ liệu kết quả theo bước: Khối U203 không còn trong DRAFT-101; không còn nhãn Lan Ch; không phát thông báo mới chỉ vì xóa ở bản soạn |
| E16.1 | REJECTED | Hệ thống không hiển thị gợi ý nhắc tên cho yêu cầu chưa đăng nhập và không chèn khối. Dữ liệu kết quả theo bước: Không có danh sách được cung cấp; không có lượt nhắc mới |

### AUT-M01-005

| AUT | Trigger | Outcome | Source |
|---|---|---|---|
| AUT-M01-005 | M03/M04 phát sự kiện nội dung chứa mention được công khai; Nội dung có tham chiếu tài khoản đã được chèn đúng. Đường chuẩn P201 vừa công khai với U201/U203; người U203 đã tắt thông báo của bài. Lần sửa minh họa giữ hai người cũ, thêm U204. | Hệ thống xác định những tài khoản được nhắc khi nội dung hiển thị công khai và ghi thông báo nhắc tên trong ứng dụng qua M07, kể cả người đã tắt thông báo bài; không gửi email nhắc tên. Dữ liệu: U201/U203 nhận thông báo ở lúc P201 công khai; bản soạn trước đó không phát thông báo; áp dụng cả bài viết và bình luận Trường hợp Nội dung đã công khai được sửa, giữ U201/U203 và thêm U204: Hệ thống chỉ ghi thông báo cho U204 mới được nhắc thêm; không gửi lại cho U201/U203 do họ vẫn còn trong nội dung. Dữ liệu: Tập cũ={U201,U203}; tập mới={U201,U203,U204}; người nhận mới={U204} | FR-M01-14.10, BR-M01-30, BR-M07-03, BR-M07-06, FR-M01-14.17 |

Kiểm kê luồng này: **16nhánh E, 17terminal rows**, 1AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Four compose contexts | Groupactualparent ranking vscommonGroupoutside |
| IMP-02 | Debounce IME and stale response | No request@alone/200ms, max5, responsecurrentonly |
| IMP-03 | Vietnamese fuzzy ranking | Lan/lan/unaccent/space andtypo; tierpriority beforematch |
| IMP-04 | Invalid target account | No DEACTIVATED/DELETED/BANNED/incompletecandidate |
| IMP-05 | Atom behavior and XSS | Immutable/no@, backspacedeletesall, noforgedfree-textIDs |
| IMP-06 | Draft andfirstpublic | No noticesindraft, allrequirednewtargets notifiedatomic |
| IMP-07 | Edit old A,B→A,B,C | OnlyC newnotice; A/B notifiedAtunchanged |
| IMP-08 | Mute/SMTP/rollback | MENTIONin-appdespitemute,noemail, noticefailure rollbackcontent |
| IMP-09 | Identity state display | Replacementlabels,noprofilelinkfordeactivated/deleted |

## 11. Quyết định, source gap, dependency và trade-off

DR-POST-MENTION-POLICY: cần review self-mention, target đổi trạng thái sau chọn và lifetime re-notify khi ẩn/công khai lại; không tự gán defaults trái FR. DR-POST-RICHTEXT-FORMAT: format structured mention node phải thống nhất editor đại diện và contentString schema trước gen code. Ngưỡng trigram/tie-breaker/querybounds là đề xuất kỹ thuật minh bạch; có thể tune không đổi5/tier/300ms. Không tạoBFe riêngchosuggestion hoặc cronmention.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/scenarios/M01/SC-M01.md` | 5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227 |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `source/backend/src/main/java/vn/ishare/post/entity/Mention.java` | 62c01414f2049ba95113f2df2a85525a23e323f2473d927fa9ffaba579afdf30 |

### Kết quả tự review07/12/2026

- Render/--check: 5Mermaid/5SVG khớp source.
- Authored walkthrough --check --require-authored: 3sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 68tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 16E/17terminal và1AUT; 9ca IMP dự kiến. Không có runtime pass được báo.
