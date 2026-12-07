# Xem lại bài trong ngữ cảnh xử lý hoặc khiếu nại — thiết kế chi tiết phục vụ gen code

[Vietnamese Doc] — 07/12/2026. Owner `post` / Thành viên 1. Một `design.md` cuối cùng cùng SVG; không viết chương báo cáo và không triển khai application code trong lượt này.

<!-- post-flow:review-own-content revision:1 -->

## 1. Hành trình, phạm vi và nguồn

Xem retained post bằng context được server xác minh; SC-M03-018 và trường hợp danh tính DEACTIVATED/DELETED trong SC-M01-025. Chỉ read-only, không thay thế quyền xử lý case của M08/M09.

FR là nguồn nghiệp vụ đã chốt theo metadata từng file; US/SC giữ trạng thái chờ duyệt/đang soạn. ARCH v0.11 và ADR-001/002/003 quyết định module/code. Mẫu đại diện M03 ngoài nhóm, common và M04 được dùng để đối chiếu mức chi tiết: control→operation, lớp FE/BE, DTO, query, constructor/mutation, call order và failure. RFC9457/ProblemDetail, đường API hoặc metadata cũ trong mẫu không thay thế envelope numeric và source hiện tại. Tất cả method/DTO/index/schema bổ sung dưới đây là **đề xuất triển khai**, không khẳng định skeleton đã có nghiệp vụ.

- [FR-M01.md](../../../../../../../docs/specs/fr/FR-M01.md)
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [SC-M01.md](../../../../../../../docs/specs/scenarios/M01/SC-M01.md)
- [SC-M03.md](../../../../../../../docs/specs/scenarios/M03/SC-M03.md)
- [US-M01.md](../../../../../../../docs/specs/us/US-M01.md)
- [US-M03.md](../../../../../../../docs/specs/us/US-M03.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [PostRevision.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/PostRevision.java)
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
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_non-group-post/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

## 2. Phân tích theo SC: boundary, từng control và owner

| Control / SC trigger | in/out/sub | Operation / logical owner / kết quả |
|---|---|---|
| Link thông báo/khiếu nại | in | ReviewContextRef locator, không phải bearer grant |
| Nội dung/tệp/poll/lịch sử | out | PostReviewView đã lọc theo context |
| Mở ngữ cảnh | sub | getReview(actor,id,context) |
| Danh tính DEACTIVATED | out | UserPresentation owner, chỉ staff current grant |

### SC-M03-018 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-002 | Lan mở thông báo kết quả xử lý về P301 của mình. | P301 Đã xóa/permanent=true; notification N301 trỏ kết quả vụ việc của P301 | M2 | FR-M03-07.08 |
| M2 | SYSTEM | Hệ thống kiểm chính tác giả và liên kết vụ việc rồi trả bài chỉ đọc, kể cả xóa hẳn; không hiển thị danh tính, lý do đã chọn, mô tả hoặc bằng chứng người báo cáo. Không đưa bài trở lại tab/feed hoặc cho khôi phục. | P301 nội dung/tệp/poll/phiếu/lịch sử còn giữ; dữ liệu người báo cáo không được trả | END:SUCCESS | FR-M03-07.08, FR-M03-07.09, FR-M03-07.10, FR-M03-17.02, FR-M03-17.03, BR-M03-37 |

### SC-M01-025 — sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-003 | Mod/Admin yêu cầu xem bài bị ẩn và danh tính tác giả. | P101; A01 DEACTIVATED; tên thật còn lưu Minh An; username An_12A1 | M2 | FR-M01-13.05 |
| M2 | SYSTEM | Hệ thống kiểm vai trò và trạng thái, hiển thị bài bị ẩn cùng danh tính thật còn được lưu của tác giả. | P101 và nội dung gốc; Minh An/An_12A1; không đổi trạng thái A01 hoặc công khai lại bài cho người khác | END:SUCCESS | FR-M01-13.05, BR-M01-41 |

## 3. Thiết kế client: composition, state, API và UML

PostReviewPage dùng route /posts/:id/review?contextType=...&contextId=... từ notification/appeal/case; các ID chỉ là locator, không phải capability. Không mount PostDetailPage có controls tương tác rồi ẩn bằng CSS. Không nút vote/edit/restore; lịch sử và attachment cũng dùng context grant trên từng request. Staff mất quyền hoặc tác giả bị DELETED phải bỏ dữ liệu danh tính trong state/cache. Không persist context content vào localStorage; response Cache-Control:no-store. Chuyển account hủy request và xóa model.

```mermaid
classDiagram
    direction TB
    namespace View {
      class PostReviewPage {
        +content ReadOnlyContent
        +historyLink Link
        +contextHeader Text
        -postId number
        -viewerEpoch number
        -requestGeneration number
        -pending boolean
        -error ApiError
        -view PostReviewView
        -context ReviewContextRef
        +load() Promise~void~
      }
    }
    namespace API {
      class PostApi {
        +getReview(postId,context) Promise~PostReviewView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class PostReviewView {
        +postId number
        +readOnly boolean
        +context ReviewContextRef
        +author AuthorPresentation
        +content string
      }
    }
    PostReviewPage --> PostApi
    PostApi --> SharedApi
    PostReviewPage --> PostReviewView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### UI handoff đã đọc

Các trạng thái dưới đây thuộc màn hình hiện hành; control ngoài phạm vi luồng được giữ làm handoff tới owner, không tự tạo tính năng mới.

- [SCR-M03-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--default--desktop--dark.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--default--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M03-03--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--forbidden--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M03-03--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--loading--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M08-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--default--desktop--dark.dc.html): 55input/button/select/textarea trong artboard nguồn.
- [SCR-M08-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--default--desktop.dc.html): 55input/button/select/textarea trong artboard nguồn.
- [SCR-M08-01--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--forbidden--desktop.dc.html): 44input/button/select/textarea trong artboard nguồn.
- [SCR-M08-01--group--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--group--desktop.dc.html): 51input/button/select/textarea trong artboard nguồn.
- [SCR-M08-01--submitted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--submitted--desktop.dc.html): 44input/button/select/textarea trong artboard nguồn.
- [SCR-M08-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--validation--desktop.dc.html): 55input/button/select/textarea trong artboard nguồn.
- [SCR-M08-01--validation-image--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-01--validation-image--desktop.dc.html): 55input/button/select/textarea trong artboard nguồn.
- [SCR-M08-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--default--desktop--dark.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M08-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--default--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M08-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--empty--desktop.dc.html): 4input/button/select/textarea trong artboard nguồn.
- [SCR-M08-02--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--flagged--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M08-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-02--loading--desktop.dc.html): 4input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--ban-active--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--ban-active--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--ban-required--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--ban-required--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--concluded--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--concluded--desktop.dc.html): 4input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--default--desktop--dark.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--default--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--deleted--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--flagged--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--flagged-comment--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--flagged-comment--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--held-by-other--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--held-by-other--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--pending--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--released--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--released--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--target-admin--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-admin--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--target-anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-anonymous--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--target-comment--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-comment--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--target-group--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-group--desktop.dc.html): 11input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--target-group-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-group-locked--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--target-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-mod--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M08-03--target-user--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-03--target-user--desktop.dc.html): 8input/button/select/textarea trong artboard nguồn.
- [SCR-M08-04--conclude--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--conclude--desktop.dc.html): 16input/button/select/textarea trong artboard nguồn.
- [SCR-M08-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--default--desktop--dark.dc.html): 16input/button/select/textarea trong artboard nguồn.
- [SCR-M08-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--default--desktop.dc.html): 16input/button/select/textarea trong artboard nguồn.
- [SCR-M08-04--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--validation--desktop.dc.html): 16input/button/select/textarea trong artboard nguồn.
- [SCR-M08-04--warn--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-04--warn--desktop.dc.html): 14input/button/select/textarea trong artboard nguồn.
- [SCR-M08-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--default--desktop--dark.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M08-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--default--desktop.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M08-05--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--empty--desktop.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M08-05--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-05--warned--desktop.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M08-06--admin--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-06--admin--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M08-06--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-06--default--desktop--dark.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M08-06--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-06--default--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M08-06--detail--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-06--detail--desktop.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M08-06--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-06--empty--desktop.dc.html): 4input/button/select/textarea trong artboard nguồn.
- [SCR-M08-06--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-06--loading--desktop.dc.html): 4input/button/select/textarea trong artboard nguồn.
- [SCR-M08-06--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-06--mod--desktop.dc.html): 4input/button/select/textarea trong artboard nguồn.
- [SCR-M08-07--active--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--active--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M08-07--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--default--desktop--dark.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M08-07--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--default--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M08-07--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--not-found--desktop.dc.html): 4input/button/select/textarea trong artboard nguồn.
- [SCR-M08-07--remove-warning-confirm--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--remove-warning-confirm--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M08-07--unban-confirm--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M08-07--unban-confirm--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M09-01--ai-rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--ai-rejected--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M09-01--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--banned--desktop.dc.html): 4input/button/select/textarea trong artboard nguồn.
- [SCR-M09-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--default--desktop--dark.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M09-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--default--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M09-01--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--forbidden--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M09-01--post--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--post--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M09-01--submitted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--submitted--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M09-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-01--validation--desktop.dc.html): 9input/button/select/textarea trong artboard nguồn.
- [SCR-M09-02--accepted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--accepted--desktop.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M09-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--default--desktop--dark.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M09-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--default--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M09-02--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--empty--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M09-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--loading--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M09-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--pending--desktop.dc.html): 7input/button/select/textarea trong artboard nguồn.
- [SCR-M09-02--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-02--rejected--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M09-03--admin--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-03--admin--desktop.dc.html): 3input/button/select/textarea trong artboard nguồn.
- [SCR-M09-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-03--default--desktop--dark.dc.html): 3input/button/select/textarea trong artboard nguồn.
- [SCR-M09-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-03--default--desktop.dc.html): 3input/button/select/textarea trong artboard nguồn.
- [SCR-M09-03--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-03--empty--desktop.dc.html): 3input/button/select/textarea trong artboard nguồn.
- [SCR-M09-03--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-03--mod--desktop.dc.html): 3input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--by-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--by-mod--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--concluded--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--concluded--desktop.dc.html): 5input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--consequence-group--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--consequence-group--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--consequence-resubmitted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--consequence-resubmitted--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--content-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--content-deleted--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--default--desktop--dark.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--default--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--forbidden--desktop.dc.html): 3input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--held--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--held--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--pending--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--released--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--released--desktop.dc.html): 6input/button/select/textarea trong artboard nguồn.
- [SCR-M09-04--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M09-04--validation--desktop.dc.html): 10input/button/select/textarea trong artboard nguồn.

## 4. Thiết kế server hợp nhất, declaring/implementing owner

PostReviewService là owner của retained Post projection. Administration cung cấp ReviewContextService, Notification cung cấp ResultNotificationAccess: xác minh ownership, liên kết đúng postId, vụ xử lý/appeal còn có thể tra cứu và quyền staff hiện tại. UserPresentationService cấp danh tính đã lọc theo trạng thái và grant, tuyệt đối không lấy từ moderation log. Không đọc repository của các owner này trong Post. Read transaction dùng snapshot nhất quán và current authority recheck trước khi map response; nếu source yêu cầu thu hồi tức thời, dùng user lock/read barrier với luồng đổi role/deletion, không chỉ tin JWT.

```mermaid
classDiagram
    direction TB
    namespace Workflow {
      class PostReviewController {
        +getReview(actor,id,context) ApiResponse~PostReviewView~
      }
    }
    namespace Service {
      class PostReviewService {
        <<interface>>
        +getReview(actor,id,context) PostReviewView
      }
      class PostReviewServiceImpl {
        +getReview(actor,id,context) PostReviewView
        +loadAuthorizedHistory(actor,id,context,cursor) RevisionPage
      }
      class UserReviewAccess {
        +requireCurrentSession(actor) ActorGrant
        +recheckPresentation(grant,authorId) AuthorPresentation
      }
      class ReviewContextService {
        +authorizePostContext(actor,context,postId,authorId) ReviewGrant
      }
      class ResultNotificationAccess {
        +resolveOwnedResult(actor,notificationId,postId) CaseRef
      }
      class PostReviewMapper {
        +toView(post,grant,author,children) PostReviewView
      }
    }
    namespace Repository {
      class PostRepository {
        +findReviewHeader(id) Optional~ReviewHeader~
        +findRetainedProjection(id) RetainedPostProjection
      }
      class PostRevisionRepository {
        +findByPostIdKeyset(id,cursor,limit) RevisionPage
      }
      class PollRepository {
        +readAuthorizedReviewPoll(id,policy) PollView
      }
    }
    namespace Entity {
      class Post {
        +publishState PublishState
        +modState ModState
        +isPermanentlyDeleted boolean
        +author User
        +attachments List~PostAttachment~
      }
      class PostRevision {
        +title String
        +content String
        +editedAt Instant
      }
      class Poll {
        +expiresAt Instant
        +isClosed boolean
      }
    }
    namespace DTO {
      class PostReviewView {
        +postId long
        +context ReviewContextRef
        +readOnly boolean
        +author AuthorPresentation
        +content String
        +attachments AttachmentViewList
        +poll PollView nullable
        +historyAvailable boolean
      }
    }
    PostReviewController --> PostReviewService
    PostReviewServiceImpl ..|> PostReviewService
    PostReviewServiceImpl --> UserReviewAccess
    PostReviewServiceImpl --> ReviewContextService
    ReviewContextService --> ResultNotificationAccess
    PostReviewServiceImpl --> PostRepository
    PostReviewServiceImpl --> PostRevisionRepository
    PostReviewServiceImpl --> PollRepository
    PostReviewServiceImpl --> PostReviewMapper
    PostRepository --> Post
    PostRevisionRepository --> PostRevision
    PollRepository --> Poll
    PostReviewMapper --> PostReviewView
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, typed DTO, query và reverse field mapping

```typescript
type ReviewContextRef={type:'NOTIFICATION'|'APPEAL'|'REPORT_CASE'|'REPORT_HISTORY';id:number}
type PostReviewView={postId:number;context:ReviewContextRef;readOnly:true;author:AuthorPresentation;title:string|null;content:string;attachments:AttachmentView[];poll:PollView|null;historyAvailable:boolean;identityEligibility:'AVAILABLE'|'DELETED'|'MASKED'}
```
GET `/api/v1/posts/{id}/review?contextType=...&contextId=...`: 200 read-only view, 400 malformed locator, 401 guest, 403 denied context/owner/staff state, 404 missing hoặc authority-revoked masked theo SC-M01-025. Không PUT/POST phục hồi qua endpoint này. GET `/api/v1/posts/{id}/review/revisions` cùng context + cursor, limit20/max50 theo view-revisions; mỗi trang kiểm lại grant. Nếu UI yêu cầu riêng danh tính thật qua `/review/author-identity`, DELETED trả403 và data.reason=DELETED_IDENTITY, không real-name null giả thành SUCCESS của mục tiêu đó.

Projection content không chứa reporterId/username/reason/description/evidence của báo cáo. Context result/case có thể cung cấp kết luận cho actor theo owner, không lẫn payload báo cáo riêng tư. Attachment URL ký ngắn hạn/phục vụ qua authorized file endpoint, không giả public fileUrl là capability an toàn. Query header trước grant, children sau grant, batch scalar để tránh N+1. Không thêm endpoint browse permanent posts.

AuthorPresentation lấy từ user service và context: DEACTIVATED có PII còn lưu cho staff hợp lệ, DELETED tuyệt đối không PII. username giữ để audit không đồng nghĩa name/avatar/email phục hồi được. Anonymous mask policy của read-post vẫn áp dụng với actor không có quyền danh tính.

### Hợp đồng nền hiện hành

`ApiResponse<T>={code:number,message:string,data:T}` khớp HTTP status, có `data` kể cả null. Validation dùng `data.errors:[{field,message}]` theo source ApiExceptionHandler; không phân nhánh bằng message hoặc businessCode chuỗi. `data.reason` nếu có là field chi tiết đề xuất từng endpoint, không đổi code số. Không serialize JPA entity/lazy graph. FE dùng BE origin cấu hình, không mặc định Vite proxy; auth ADR Q14 lưu cặp token localStorage. Shared auth/api hiện có phần contract cũ phải được nối theo thiết kế login/logout trước khi dùng.

User authority/sid/status/role/warning/consent và Group access phải qua service owner, không đọc foreign repository/đi xuyên JPA association để thay service. Chỉ dùng managed reference xuyên module để attach FK trong transaction theo ADR Q07. Read projection sau authorization; field bị cấm không tải vào response rồi trông cậy FE ẩn. Các mutation kiểm lại authority dưới lock, Clock lấy sau chờ lock. Lock order dùng User actor → Post → child Poll/Comment/rows; nhiều User/target thì lock id tăng và thống nhất với workflow liên quan. Không khẳng định thứ tự cục bộ đã loại hết deadlock: kiểm PostgreSQL với FK/notification, rollback toàn tx khi lỗi.

## 6. Thực thi, entity transitions, transaction và failure

1. Mở route review từ notification/appeal/case/history có locator type/id. Locator không phải capability: require current session, đọc Post header tối thiểu rồi gọi owner xác minh context liên kết đúng postId và quyền actor.
2. Author path chỉ chính tác giả có kết quả xử lý/khiếu nại hợp lệ. Staff chỉ đúng case được xử lý/tra cứu theo M08/M09; không browse bài đã xóa, không đọc DRAFT/REJECTED người khác. Context thiếu/giả không fallback sang đặc quyền normal read.
3. Sau grant mới load retained content, tệp, poll và history. Response tác giả không có reporter identity, lý do chọn, mô tả hoặc bằng chứng báo cáo. Mỗi request history/file tiếp tục kiểm context, không dùng public file URL làm quyền.
4. Read-only không restore, không công khai lại, không đưa vào feed và không ngầm mark notification read. Poll áp result visibility hiện tại, không cấp quyền vote.
5. Trước map/return kiểm current authority và User presentation. DEACTIVATED có thể cho staff hợp lệ xem danh tính còn lưu. DELETED không phục dựng PII từ log/username; eligibility danh tính và content được tách như đề xuất DR-POST-REVIEW-IDENTITY, cần user review cách map terminal nguồn.
6. SC-M01-025 quyền staff/session hết hiệu lực dùng thông điệp Nội dung không tồn tại. Client clear model khi lỗi/đổi account/context, response no-store. Read barrier/lock User ngắn giúp đồng bộ deletion/role revoke, đổi lại thêm contention so với chỉ tin JWT.

ORM hydration là implicit khi SELECT; chỉ gọi constructor khi tạo DTO/entity mới. Method nghiệp vụ và metadata được ghi proposed phải được triển khai cùng invariant/migration, không giả source skeleton đã có. Required owner writes phải join cùng transaction qua proxy/TransactionTemplate; không REQUIRES_NEW hoặc self-invocation giả. Provider/SMTP/storage và SSE không nằm trong write lock; SSE chỉ sau commit. Kiểm SQL/N+1 và lock race trên PostgreSQL thật khi code, acceptance cases trong tài liệu chưa phải runtime pass.

## 7. Sequence client và diễn giải từng bước

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as PostReviewPage
    participant API as PostApi
    participant H as SharedApi
    participant BE as Server
    U->>P: open linked review context
    P->>API: getReview(postId,context)
    API->>H: apiFetch context endpoint
    H->>BE: GET /api/v1/posts/id/review?contextType=...&contextId=...
    BE-->>H:200 PostReviewView or 401/403/404
    H-->>API: numeric envelope
    API-->>P: authorized read-only view
    P->>P: render retained content
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Tác giả mở kết quả xử lý/khiếu nại của chính mình; staff mở case có quyền. Không browse bài đã xóa.

2. Validate locator, capture auth epoch/request generation, bắt đầu loading không giữ dữ liệu vụ trước.

3. Gửi credential và contextType/contextId; không gửi role hoặc isOwner tự khai.

4. Không gọi normal GET trước: bài permanent chỉ được đọc sau context authorization.

5. Mọi nội dung đã lọc ở server, source M01 quyền hết hạn trả thông điệp Nội dung không tồn tại.

6. Không khôi phục danh tính từ cache/log khi server trả tombstone hoặc lỗi.

7. Chỉ apply cùng post/context/auth epoch; lỗi xóa model và hiển thị empty state.

8. Không mutate bài hoặc đưa bài vào feed; history/file requests giữ context và được BE kiểm lại.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: query, construction, mutation, commit

```mermaid
sequenceDiagram
    autonumber
    participant C as PostReviewController
    participant A as PostReviewServiceImpl
    participant U as UserReviewAccess
    participant R as PostRepository
    participant X as ReviewContextService
    participant N as ResultNotificationAccess
    participant PR as PollRepository
    participant M as PostReviewMapper
    C->>A: getReview(actor,id,context)
    A->>U: requireCurrentSession(actor)
    A->>R: findReviewHeader(id)
    R-->>A: ReviewHeader
    A->>X: authorizePostContext(actor,context,id,authorId)
    opt Context is notification
    X->>N: resolveOwnedResult(actor,notificationId,id)
    N-->>X: verified CaseRef
    end
    X-->>A: ReviewGrant or deny
    A->>R: findRetainedProjection(id)
    R-->>A: retained post and attachments
    A->>PR: readAuthorizedReviewPoll(id,policy)
    PR-->>A: policy-filtered PollView
    A->>U: recheckPresentation(grant,authorId)
    U-->>A: AuthorPresentation or authority revoked
    A->>M: toView(post,grant,author,children)
    M-->>A: new PostReviewView
    A-->>C:200 read-only view or rejected response
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Context enum NOTIFICATION/APPEAL/REPORT_CASE/REPORT_HISTORY; missing/malformed400, actor identity from session.

2. Guest401, current sid/status/role; staff authority không suy từ group role.

3. Chỉ lấy id/author/status để xét policy, chưa fetch body/tệp/phiếu. Missing404 abort.

4. Không expose header riêng để dò existence.

5. Owner service xác minh ID liên kết đúng bài và chính tác giả hoặc staff có quyền case; biết link không đủ.

6. Notification phải thuộc actor, đúng kết quả vụ liên quan bài; notificationId không tự cấp quyền staff.

7. Liên kết case thực, không tin URL client hoặc dùng context của bài khác.

8. Author path non-owner403; staff DRAFT/REJECTED người khác deny; thiếu case hợp lệ deny, không fallback bypass normal read.

9. Chỉ sau grant; permanent content còn giữ, không thay publishState/modState hoặc copy ra public list.

10. Không query reporter identity/reason/description/evidence vào projection dành tác giả.

11. Áp chính sách quyền kết quả poll như read-post; không tạo quyền vote hay mặc định lộ người bỏ phiếu.

12. Nếu kết quả chưa được phép thì results=null, không counts nhạy cảm trong hidden DOM.

13. Kiểm current authority trước serialize; DEACTIVATED+staff valid có danh tính còn lưu; DELETED không phục dựng từ log.

14. DELETED trả tombstone username được giữ theo policy, không real name/email/avatar; endpoint yêu cầu danh tính thật phải từ chối phần yêu cầu đó. Revoked trả404 thông điệp nguồn.

15. readOnly=true; allowRestore/allowEdit/allowVote=false, không reporter fields, lịch sử là link context-scoped.

16. Constructor DTO tạo rõ, không constructor lại JPA entity, no-store response.

17. Read-only tx không ghi notification read-state như side effect; không khôi phục hoặc đưa vào feed.

<!-- sequence-steps:authored:end -->

## 9. Truy vết đầy đủ exceptions, terminal và automation

### SC-M03-018 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Người mở không phải tác giả trên đường xem lại dành cho tác giả | E1.1 | FR-M03-07.10 |
| E2 | system | M2 | Không có thông báo/khiếu nại hợp lệ liên quan bài | E2.1 | FR-M03-07.08, FR-M03-17.04, BR-M03-49 |
| E3 | system | M1 | ACT-001 — Guest yêu cầu chức năng này; thay toàn bộ đường chính. Actor khởi tạo ACT-001; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E3.1 | FR-M03-07.06 |
| E4 | system | M1 | ACT-003 — Mod/Admin mở đúng bài từ báo cáo/lịch sử báo cáo/khiếu nại liên quan. Actor khởi tạo ACT-003; kết quả END:SUCCESS, dùng hậu điều kiện tương ứng ở mục 4. | E4.1 | FR-M03-07.11, FR-M03-17.04, FR-M03-07.02, FR-M03-17.02, BR-M03-37, BR-M03-49 |
| E5 | system | M1 | ACT-003 — Mở Nháp/Bị từ chối người khác. Actor khởi tạo ACT-003; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E5.1 | FR-M03-07.07, FR-M03-07.11, FR-M03-17.04, BR-M03-49 |
| E6 | system | M1 | ACT-003 — Mở Tự ẩn/Đã xóa/xóa hẳn ngoài vụ liên quan. Actor khởi tạo ACT-003; kết quả END:REJECTED, dùng hậu điều kiện tương ứng ở mục 4. | E6.1 | FR-M03-07.07, FR-M03-07.11, FR-M03-17.04, BR-M03-49 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 403 | Không phải tác giả trên author path, không trả retained content. |
| E2 | 403 | Context giả/khác bài bị từ chối, không fallback đặc quyền. |
| E3 | 401 | Guest không tự login hoặc thực hiện action. |
| E4 | 200 | Staff có quyền và đúng case đọc retained content; không đổi state. |
| E5 | 403 | Staff không được đọc DRAFT/REJECTED người khác. |
| E6 | 403 | Staff không có case không browse self-hidden/deleted/permanent. |

### SC-M03-018 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm chính tác giả và liên kết vụ việc rồi trả bài chỉ đọc, kể cả xóa hẳn; không hiển thị danh tính, lý do đã chọn, mô tả hoặc bằng chứng người báo cáo. Không đưa bài trở lại tab/feed hoặc cho khôi phục. Dữ liệu kết quả theo bước: P301 nội dung/tệp/poll/phiếu/lịch sử còn giữ; dữ liệu người báo cáo không được trả |
| E1.1 | REJECTED | Hệ thống từ chối xem lại bài xóa hẳn của người khác, không dựa vào việc biết link. Dữ liệu kết quả theo bước: Minh mở N301/P301 của Lan |
| E2.1 | REJECTED | Hệ thống không mở đường xem lại đặc biệt; URL thông thường phải theo quyền đọc. Dữ liệu kết quả theo bước: Ngữ cảnh giả hoặc vụ việc liên quan P999 khác P301 |
| E3.2 | REJECTED | Hệ thống từ chối thao tác khi chưa đăng nhập; không tự chạy đăng nhập hoặc thay đổi bài/poll/phiếu. Dữ liệu kết quả theo bước: Giữ dữ liệu trước yêu cầu, chưa hoàn tất chức năng |
| E4.2 | SUCCESS | Hệ thống kiểm quyền và liên kết bài–vụ việc, trả nội dung được giữ của bài Tự ẩn/Đã xóa/Đã xóa hẳn trong ngữ cảnh vụ; Bị gắn cờ/Bị Mod ẩn theo đường M08/M09. Không biến hành vi đọc thành khôi phục hoặc công khai. Dữ liệu kết quả theo bước: Snapshot P301 permanent=true, dữ liệu còn; chỉ vụ C301 đang xem |
| E5.2 | REJECTED | Hệ thống từ chối đường truy cập không được phép; không có danh mục tìm/browse bài đã xóa. Dữ liệu kết quả theo bước: P301 Nháp hoặc Bị từ chối của Lan |
| E6.2 | REJECTED | Hệ thống từ chối đường truy cập không được phép; không có danh mục tìm/browse bài đã xóa. Dữ liệu kết quả theo bước: P301 Tự ẩn/Đã xóa/permanent, URL trực tiếp không vụ liên quan |

### SC-M01-025 — nhánh nguồn và hợp đồng kết quả

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | system | M2 | Tác giả đã DELETED ở snapshot trả dữ liệu | E1.1 | FR-M01-13.01, FR-M01-13.02, FR-M01-12.08, FR-M01-12.10, BR-M01-41, BR-M01-47 |
| E2 | system | M2 | Quyền Mod/Admin hoặc phiên của người kiểm duyệt không còn hợp lệ lúc hệ thống trả dữ liệu; không được dùng yêu cầu đã gửi để vượt kiểm quyền | E2.1 | FR-M01-13.01, FR-M01-13.02, BR-M01-23, BR-M01-24, BR-M01-41 |

| Nhánh | HTTP/result tại điểm rẽ | Writes / UI / continuation |
|---|---|---|
| E1 | 200 content tombstone /403 real identity request | Mục tiêu lấy danh tính thật REJECTED: không trả PII đã xóa; bài không công khai lại, username trong log không dùng phục dựng. Hợp đồng tách content và identity eligibility. |
| E2 | 404 | Thông điệp đúng Nội dung không tồn tại; không trả bài ẩn hoặc danh tính thật; FE clear model. |

### SC-M01-025 — hậu điều kiện cuối nguồn

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm vai trò và trạng thái, hiển thị bài bị ẩn cùng danh tính thật còn được lưu của tác giả. Dữ liệu kết quả theo bước: P101 và nội dung gốc; Minh An/An_12A1; không đổi trạng thái A01 hoặc công khai lại bài cho người khác |
| E1.1 | REJECTED | Hệ thống không cung cấp danh tính thật đã xóa; bài vẫn ẩn. Nhật ký kiểm duyệt/AI còn liên kết qua username, không dùng để tái tạo thông tin cá nhân. Dữ liệu kết quả theo bước: A01 DELETED; username An_12A1 giữ vĩnh viễn; display_name/email/avatar đã xóa |
| E2.1 | REJECTED | Hệ thống áp dụng hiển thị thay thế, không trả bài ẩn hoặc danh tính thật; hiển thị đúng thông điệp Nội dung không tồn tại. Dữ liệu kết quả theo bước: Thông điệp="Nội dung không tồn tại"; danh tính thật không cung cấp; bình luận/tin nhắn theo RULE-M01-001 ở phụ lục |

Kiểm kê luồng này: **8nhánh E, 10terminal rows**, 0AUT. Nhánh thay thế không chạy nối tiếp nhau; nhánh sửa/gửi lại phải về command guard hiện hành, không tạo effect hai lần. HTTP tại điểm rẽ có thể là từ chối rồi actor sửa, khác terminal sau continuation.

## 10. Acceptance tests dự kiến cho lần code

Chưa chạy runtime trong lượt tài liệu. Khi triển khai, test authority/transaction/query trên PostgreSQL thật và UI/theme/keyboard theo handoff, không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Owner with valid notification permanent post | 200 retained content, readOnly, no reporter data |
| IMP-02 | Other owner or context points another post | 403 before content query |
| IMP-03 | Staff DRAFT/REJECTED or no related case | 403; no browse API |
| IMP-04 | Valid staff DEACTIVATED author | PII still stored provided only via current grant |
| IMP-05 | Author DELETED during request | No deleted PII, identity request403, no reconstruction |
| IMP-06 | Role/session revoked before response | 404 Nội dung không tồn tại, clear FE model |
| IMP-07 | Poll result hidden / attachments | No unauthorized result/identity, file requests reauthorize |
| IMP-08 | Review does not mutate | No restore/feed/notification-state writes |

## 11. Quyết định, source gap, dependency và trade-off

Đề xuất DR-POST-REVIEW-IDENTITY: tách content read-only và eligibility danh tính để không trả PII đã xóa nhưng vẫn thực hiện quyền retained content. SC-M01-025/E1 gộp mục tiêu và END:REJECTED nên cần review cách map HTTP của subrequest; không đánh dấu toàn bộ hợp đồng đã chốt. Context services là dependency TV2; không tạo foreign repository shortcut. Read lock giúp current-authority policy chính xác hơn nhưng tăng contention so với snapshot/JWT-only, cần test cùng deletion flow.

## 12. QA, source snapshot và bàn giao

Trạng thái: đã render và tự review kỹ thuật; chờ user review; chưa gen code hoặc chạy runtime. Các lựa chọn kỹ thuật có thể triển khai được ghi rõ, không tự sửa FR/SC hoặc coi nguồn đã được phê duyệt.

| Nguồn trọng yếu | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M01.md` | d53a66dded755b787687ff8b96de3c0e7e89d7a9d671145e63d44f33cb29178a |
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/scenarios/M01/SC-M01.md` | 5c3364542c935cfe3ee1a71869a09b92c92aa037c877f539e5b4063da9102227 |
| `docs/specs/scenarios/M03/SC-M03.md` | cdbb3be0a67169070c7ec5864d6b1bcfde279f0d99e46376b74da9e4d985a687 |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
| `source/backend/src/main/java/vn/ishare/post/entity/PostRevision.java` | 1e5894d9a68fb75af9b27eccb4150187653db722839e7ad1876be79941fb71aa |

### Kết quả tự review07/12/2026

- Render/--check: 4Mermaid/4SVG khớp source.
- Authored walkthrough --check --require-authored: 2sequence pass; caller/owner/method/constructor/return đã rà cùng class design.
- 118tham chiếu local:0link hỏng. Preview toàn bộ SVG trên nền tối; nền trắng, mở SVG gốc để zoom sơ đồ rộng.
- Truy vết: 8E/10terminal và0AUT; 8ca IMP dự kiến. Không có runtime pass được báo.
