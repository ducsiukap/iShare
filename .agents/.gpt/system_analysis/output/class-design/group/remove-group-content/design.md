# Gỡ bài hoặc bình luận theo quyền nhóm — phân tích và thiết kế chi tiết

[Vietnamese Doc] — 07/12/2026. Module code `group`, Thành viên1. Một tài liệu cuối cùng cho luồng, SVG kèm theo; chưa triển khai application code.

## 1. Phạm vi, nguồn và baseline

SC-M11-022: Owner/Group Mod gỡ bài hoặc bình luận theo thứ bậc, đặt dấu riêng, giữ dữ liệu và điểm; tích hợp visibility/notification và không cấp quyền khôi phục/khiếu nại cấp nhóm.

FR-M11 v1.3 **Đã chốt**; US-M11/SC-M11 **Chờ duyệt**, không tự coi được duyệt khi dùng làm đầu vào. ARCH v0.11 và ADR001/003 quyết định ownership/code hiện hành. Mẫu đại diện được dùng cho độ chi tiết, không copy các contract kỹ thuật cũ. Các endpoint/method/DTO và lựa chọn kỹ thuật dưới đây là đề xuất triển khai trừ phần có evidence source.

- [FR-M11.md](../../../../../../../docs/specs/fr/FR-M11.md)
- [SC-M11.md](../../../../../../../docs/specs/scenarios/M11/SC-M11.md)
- [US-M11.md](../../../../../../../docs/specs/us/US-M11.md)
- [FR-M03.md](../../../../../../../docs/specs/fr/FR-M03.md)
- [FR-M04.md](../../../../../../../docs/specs/fr/FR-M04.md)
- [FR-M07.md](../../../../../../../docs/specs/fr/FR-M07.md)
- [FR-M08.md](../../../../../../../docs/specs/fr/FR-M08.md)
- [FR-M12.md](../../../../../../../docs/specs/fr/FR-M12.md)
- [Post.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Post.java)
- [Comment.java](../../../../../../../source/backend/src/main/java/vn/ishare/post/entity/Comment.java)
- [SKILL.md](../../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [ARCH-001-kien-truc-va-skeleton.md](../../../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md](../../../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ADR-001-chia-module-he-thong.md](../../../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-003-backend-implementation-decisions.md](../../../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [CD-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB-CODE-MODULES.md](../../../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [screen-inventory.md](../../../../../../../docs/specs/design/screen-inventory.md)
- [routes.md](../../../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT.md](../../../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN.md](../../../../../../../docs/specs/design/DESIGN.md)
- [routes.tsx](../../../../../../../source/frontend/src/features/group/routes.tsx)
- [ApiResponse.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/dto/response/ApiResponse.java)
- [ApiExceptionHandler.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/exception/ApiExceptionHandler.java)
- [FeatureSwitchService.java](../../../../../../../source/backend/src/main/java/vn/ishare/common/service/interfaces/FeatureSwitchService.java)
- [Group.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/Group.java)
- [GroupJoinBlock.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java)
- [GroupJoinRequest.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java)
- [GroupMember.java](../../../../../../../source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_group-post/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_common/detail.md)
- [detail.md](../../../../../../.gemini/system_analysis/output/class-design/M04-comment-and-reply/detail.md)

## 2. Suy dẫn từ kịch bản đến control và operation

| SC / boundary / control | in / out / sub | Operation, typed input/result và owner |
|---|---|---|
| Row target | in/out | targetType/id từ đúng PostCard hoặc CommentRow; allowedActions chỉ UX |
| Confirm removal | sub | POST content-removals qua workflow; hủy không request |
| Removal ack | out | GroupContentRemovalView; giữ publishState/points |
| Restricted rendering | out | Read policy của Post/Comment owner áp lớp Group và removed flag |

### SC-M11-022 — các sự kiện chính

| step | subject | action | data | next | sources |
|---|---|---|---|---|---|
| M1 | ACT-010 | Bình chọn gỡ P11 của Chi khỏi N11. | P11 Đã đăng, chưa mang dấu gỡ; author=U-C Member; actor=U-B Group Mod; không nhập lý do bắt buộc do nguồn không đặt | M2 | FR-M11-14.01 |
| M2 | SYSTEM | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm/không Khóa và tác giả thấp hơn, đặt dấu Bị gỡ khỏi nhóm/xóa mềm; giữ dữ liệu và trạng thái đăng Đã đăng của P11. Tập xem bị giới hạn thêm: tác giả, Owner/Group Mod của nhóm, Mod/Admin theo quyền ngữ cảnh; dấu gỡ không cấp quyền mở Private hoặc nhóm Ẩn/Xóa. Thông báo ứng dụng cho Chi, không trừ20 điểm. Trả đã gỡ, tác giả không tự hiện lại/khiếu nại cấp nhóm; báo cáo/can thiệp M08 vẫn áp dụng. | P11 state Đã đăng→Đã đăng; removedFromGroup=false→true; author Chi; 20→20; recipient U-C; dữ liệu giữ | END:SUCCESS | FR-M11-14.01, FR-M11-14.02, FR-M11-14.03, FR-M11-14.04, FR-M11-14.05, FR-M11-14.06, FR-M11-14.07, FR-M11-14.08, BR-M11-05, BR-M11-06, BR-M11-21, BR-M11-22, BR-M11-30, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M12-02.16, FR-M15-02.27, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

## 3. Thiết kế client: composition, visible/hidden state

Route **`/g/{id}/posts/{postId}`**. Row menu của bài hoặc bình luận, không menu xóa của tác giả. Owner/Group Mod thấy action theo allowedActions từ server; server vẫn kiểm lại quyền. Không bắt nhập lý do vì FR/SC không yêu cầu. Hủy dialog không gửi request. Success loại nội dung khỏi danh sách thường của viewer không đủ quyền; viewer vẫn thuộc tập được xem có thể thấy dấu đã gỡ. Không giảm điểm trên UI, không xóa bài cha khi target là bình luận. Không hiện nút tự khôi phục hoặc khiếu nại quyết định cấp nhóm. Trường hợp tự gỡ nội dung của Owner/Group Mod giữ GAP003 để review, không tự quyết bằng UI.

Typed controls/props và state nằm trong lớp View bên dưới. `groupId` lấy từ route khi có, `view` ban đầu null, `pending=false`; generation tăng khi đổi route/query, epoch đổi theo phiên. Cursor/form/draft chỉ cập nhật bởi event tương ứng, reset khi đổi target/account; không gán quyền từ system role hoặc cached UI. SharedApi thực hiện auth/envelope, không store JPA entity ở client. Dialog theo UI Kit quản lý keyboard/focus và restore focus về trigger.

```mermaid
classDiagram
    direction TB
    namespace View {
      class GroupContentRemovalAction {
        +contentMenu Menu
        +removeAction Button
        +confirmDialog Dialog
        +confirmButton Button
        -targetType ContentType
        -targetId number
        -parentPostId number
        -groupId number nullable
        -requestGeneration number
        -viewerEpoch number
        -pending boolean
        -error ApiError nullable
        -view GroupContentRemovalView nullable
        +load() Promise~void~
        +removeContent(input) Promise~void~
      }
    }
    namespace API {
      class GroupApi {
        +removeContent(input) Promise~GroupContentRemovalView~
      }
      class SharedApi {
        +apiFetch(path,options) Promise~ApiResponse~
      }
    }
    namespace Models {
      class GroupContentRemovalView {
        +groupId number
        +targetType ContentType
        +targetId number
        +isRemovedFromGroup boolean
        +changed boolean
      }
    }
    GroupContentRemovalAction --> GroupApi
    GroupApi --> SharedApi
    GroupContentRemovalAction --> GroupContentRemovalView
```

[![Class client](diagrams/client-classes.svg)](diagrams/client-classes.svg)

### Artboard đã đọc và control thực tế

- [SCR-M11-03--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--anonymous--desktop.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M11-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--default--desktop--dark.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M11-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--default--desktop.dc.html): 9 button, 1 input/select/textarea.
- [SCR-M11-03--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--empty--desktop.dc.html): 10 button, 1 input/select/textarea.
- [SCR-M11-03--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--error--desktop.dc.html): 6 button, 1 input/select/textarea.
- [SCR-M11-03--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--guest--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-03--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--hidden--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-03--invite-link--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--invite-link--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-03--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--locked--desktop.dc.html): 7 button, 1 input/select/textarea.
- [SCR-M11-03--locked-owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--locked-owner--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-03--menu--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--menu--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M11-03--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--mod--desktop.dc.html): 8 button, 1 input/select/textarea.
- [SCR-M11-03--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--owner--desktop.dc.html): 12 button, 1 input/select/textarea.
- [SCR-M11-03--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--pending--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M11-03--visitor--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M11-03--visitor--desktop.dc.html): 8 button, 1 input/select/textarea.
- [SCR-M03-01--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--anonymous--desktop.dc.html): 33 button, 5 input/select/textarea.
- [SCR-M03-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--default--desktop--dark.dc.html): 35 button, 5 input/select/textarea.
- [SCR-M03-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--default--desktop.dc.html): 35 button, 5 input/select/textarea.
- [SCR-M03-01--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--error--desktop.dc.html): 37 button, 5 input/select/textarea.
- [SCR-M03-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--long--desktop.dc.html): 47 button, 13 input/select/textarea.
- [SCR-M03-01--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--pending--desktop.dc.html): 35 button, 5 input/select/textarea.
- [SCR-M03-01--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--rejected--desktop.dc.html): 35 button, 5 input/select/textarea.
- [SCR-M03-01--rejected-ai--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--rejected-ai--desktop.dc.html): 36 button, 5 input/select/textarea.
- [SCR-M03-01--tag-disabled--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--tag-disabled--desktop.dc.html): 35 button, 5 input/select/textarea.
- [SCR-M03-01--topic-rate-limited--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-rate-limited--desktop.dc.html): 35 button, 5 input/select/textarea.
- [SCR-M03-01--topic-stale--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-stale--desktop.dc.html): 35 button, 5 input/select/textarea.
- [SCR-M03-01--topic-suggested--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-suggested--desktop.dc.html): 35 button, 5 input/select/textarea.
- [SCR-M03-01--topic-too-short--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--topic-too-short--desktop.dc.html): 34 button, 5 input/select/textarea.
- [SCR-M03-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation--desktop.dc.html): 34 button, 5 input/select/textarea.
- [SCR-M03-01--validation-attach-tag--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation-attach-tag--desktop.dc.html): 38 button, 5 input/select/textarea.
- [SCR-M03-01--validation-draft--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--validation-draft--desktop.dc.html): 31 button, 5 input/select/textarea.
- [SCR-M03-01--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-01--warned--desktop.dc.html): 36 button, 5 input/select/textarea.
- [SCR-M03-02--anonymous--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--anonymous--desktop.dc.html): 8 button, 1 input/select/textarea.
- [SCR-M03-02--banned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--banned--desktop.dc.html): 37 button, 5 input/select/textarea.
- [SCR-M03-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop--dark.dc.html): 37 button, 5 input/select/textarea.
- [SCR-M03-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--default--desktop.dc.html): 37 button, 5 input/select/textarea.
- [SCR-M03-02--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--deleted--desktop.dc.html): 9 button, 4 input/select/textarea.
- [SCR-M03-02--flagged--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--flagged--desktop.dc.html): 8 button, 4 input/select/textarea.
- [SCR-M03-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--forbidden--desktop.dc.html): 6 button, 1 input/select/textarea.
- [SCR-M03-02--group-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--group-mod--desktop.dc.html): 40 button, 5 input/select/textarea.
- [SCR-M03-02--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--guest--desktop.dc.html): 29 button, 4 input/select/textarea.
- [SCR-M03-02--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--hidden--desktop.dc.html): 9 button, 4 input/select/textarea.
- [SCR-M03-02--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--loading--desktop.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M03-02--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked--desktop.dc.html): 24 button, 4 input/select/textarea.
- [SCR-M03-02--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--locked-full--desktop.dc.html): 24 button, 4 input/select/textarea.
- [SCR-M03-02--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--long--desktop.dc.html): 37 button, 5 input/select/textarea.
- [SCR-M03-02--menu--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu--desktop.dc.html): 39 button, 5 input/select/textarea.
- [SCR-M03-02--menu-muted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--menu-muted--desktop.dc.html): 39 button, 5 input/select/textarea.
- [SCR-M03-02--mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod--desktop.dc.html): 43 button, 5 input/select/textarea.
- [SCR-M03-02--mod-hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--mod-hidden--desktop.dc.html): 10 button, 4 input/select/textarea.
- [SCR-M03-02--not-found--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--not-found--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M03-02--owner--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner--desktop.dc.html): 44 button, 5 input/select/textarea.
- [SCR-M03-02--owner-mod-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-mod-locked--desktop.dc.html): 31 button, 4 input/select/textarea.
- [SCR-M03-02--owner-self-locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--owner-self-locked--desktop.dc.html): 31 button, 4 input/select/textarea.
- [SCR-M03-02--pending--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--pending--desktop.dc.html): 8 button, 4 input/select/textarea.
- [SCR-M03-02--poll-closed--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--poll-closed--desktop.dc.html): 36 button, 2 input/select/textarea.
- [SCR-M03-02--rejected--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected--desktop.dc.html): 9 button, 4 input/select/textarea.
- [SCR-M03-02--rejected-ai--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--rejected-ai--desktop.dc.html): 10 button, 4 input/select/textarea.
- [SCR-M03-02--results-visible--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--results-visible--desktop.dc.html): 37 button, 5 input/select/textarea.
- [SCR-M03-02--review--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M03-02--review-deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--review-deleted--desktop.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M03-02--scanning--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--scanning--desktop.dc.html): 8 button, 4 input/select/textarea.
- [SCR-M03-02--tag-disabled--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--tag-disabled--desktop.dc.html): 37 button, 5 input/select/textarea.
- [SCR-M03-02--voted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-02--voted--desktop.dc.html): 38 button, 2 input/select/textarea.
- [SCR-M03-03--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--default--desktop--dark.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M03-03--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--default--desktop.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M03-03--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--forbidden--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M03-03--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-03--loading--desktop.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M03-04--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-04--default--desktop--dark.dc.html): 4 button, 2 input/select/textarea.
- [SCR-M03-04--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-04--default--desktop.dc.html): 4 button, 2 input/select/textarea.
- [SCR-M03-04--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-04--validation--desktop.dc.html): 4 button, 2 input/select/textarea.
- [SCR-M03-05--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--default--desktop--dark.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M03-05--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--default--desktop.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M03-05--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--empty--desktop.dc.html): 2 button, 0 input/select/textarea.
- [SCR-M03-05--error--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--error--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M03-05--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--loading--desktop.dc.html): 2 button, 0 input/select/textarea.
- [SCR-M03-05--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M03-05--validation--desktop.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M04-01--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--default--desktop--dark.dc.html): 26 button, 1 input/select/textarea.
- [SCR-M04-01--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--default--desktop.dc.html): 26 button, 1 input/select/textarea.
- [SCR-M04-01--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--deleted--desktop.dc.html): 24 button, 1 input/select/textarea.
- [SCR-M04-01--editing--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--editing--desktop.dc.html): 32 button, 2 input/select/textarea.
- [SCR-M04-01--empty--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--empty--desktop.dc.html): 8 button, 1 input/select/textarea.
- [SCR-M04-01--guest--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--guest--desktop.dc.html): 20 button, 0 input/select/textarea.
- [SCR-M04-01--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--hidden--desktop.dc.html): 23 button, 1 input/select/textarea.
- [SCR-M04-01--loading--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--loading--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M04-01--locked--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--locked--desktop.dc.html): 13 button, 0 input/select/textarea.
- [SCR-M04-01--locked-full--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--locked-full--desktop.dc.html): 15 button, 0 input/select/textarea.
- [SCR-M04-01--long--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--long--desktop.dc.html): 38 button, 1 input/select/textarea.
- [SCR-M04-01--menu-group-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-group-mod--desktop.dc.html): 28 button, 1 input/select/textarea.
- [SCR-M04-01--menu-mod--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-mod--desktop.dc.html): 28 button, 1 input/select/textarea.
- [SCR-M04-01--menu-other--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-other--desktop.dc.html): 27 button, 1 input/select/textarea.
- [SCR-M04-01--menu-own--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--menu-own--desktop.dc.html): 28 button, 1 input/select/textarea.
- [SCR-M04-01--replying--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--replying--desktop.dc.html): 32 button, 2 input/select/textarea.
- [SCR-M04-01--validation--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--validation--desktop.dc.html): 11 button, 1 input/select/textarea.
- [SCR-M04-01--warned--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-01--warned--desktop.dc.html): 14 button, 0 input/select/textarea.
- [SCR-M04-02--default--desktop--dark.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--default--desktop--dark.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M04-02--default--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--default--desktop.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M04-02--deleted--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--deleted--desktop.dc.html): 4 button, 1 input/select/textarea.
- [SCR-M04-02--forbidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--forbidden--desktop.dc.html): 5 button, 1 input/select/textarea.
- [SCR-M04-02--hidden--desktop.dc.html](../../../../../../../docs/resources/design/canvas/giao-dien/project/SCR-M04-02--hidden--desktop.dc.html): 4 button, 1 input/select/textarea.

Các state hiện hữu là baseline giao diện; state suy ra thêm trong hợp đồng phải có nguồn SC hoặc ghi proposed, không tự thêm confirm/reason/password. Error field gắn input, lỗi quyền/không tồn tại xóa dữ liệu nhạy cảm, busy503 giữ lối vào theo FR.

## 4. Thiết kế server, declaring/implementing owner và entity

Group chỉ cấp grant kiểm quyền và scope. Post owner khóa/chuyển dấu trên Post hoặc Comment; Group không có foreign repository. Notification owner lưu GROUP_CONTENT_REMOVED cho tác giả. isRemovedFromGroup đã có trên cả hai entity; removeFromGroup và các service là method đề xuất, không phải implementation đã có. Trường hợp tác giả không còn membership vẫn có author User: không suy role từ historical GroupMember. Không thay publishState của bài, không gọi điểm/ban/xóa file/AI.

```mermaid
classDiagram
    direction TB
    namespace Controller {
      class GroupContentController {
        +remove(actor,gid,input) ApiResponse~GroupContentRemovalView~
      }
    }
    namespace Service {
      class GroupContentService {
        <<interface>>
        +authorizeRemoval(actor,gid,header) GroupRemovalGrant
      }
      class GroupContentServiceImpl {
        +authorizeRemoval(actor,gid,header) GroupRemovalGrant
      }
    }
    namespace Workflow {
      class GroupContentRemovalWorkflow {
        +remove(actor,gid,input) GroupContentRemovalView
      }
    }
    namespace Policy {
      class UserActionService {
        +lockActorAndAuthor(actor,header) UserReferenceMap
      }
      class GroupPermissions {
        +requireRemoval(actor,group,actorMember,authorMember) GroupRemovalGrant
      }
    }
    namespace PostOwner {
      class PostQueryService {
        +contentRemovalHeader(gid,type,id) ContentRemovalHeader
      }
      class PostModerationService {
        +removeFromGroup(grant,header) GroupRemovalOutcome
      }
      class PostRepository {
        +findByIdForUpdate(id) Optional~Post~
        +flush() void
      }
      class CommentRepository {
        +findByIdForUpdate(id) Optional~Comment~
        +flush() void
      }
      class Post {
        +id Long
        +publishState PublishState
        +isRemovedFromGroup boolean
        +group Group nullable
        +removeFromGroup() boolean
      }
      class Comment {
        +id Long
        +post Post
        +isRemovedFromGroup boolean
        +removeFromGroup() boolean
      }
    }
    namespace NotificationOwner {
      class NotificationService {
        +recordGroupContentRemoved(outcome) NoticeReceipt
        +pushAfterCommit(receipt) void
      }
    }
    namespace Mapping {
      class GroupContentMapper {
        +removed(outcome) GroupContentRemovalView
      }
    }
    namespace Repository {
      class GroupRepository {
        +findByIdForUpdate(gid) Optional~Group~
      }
      class GroupMemberRepository {
        +findCurrentForUpdate(gid,uid) Optional~GroupMember~
      }
    }
    namespace Entities {
      class Group {
        +id Long
        +name String
        +description String nullable
        +privacy GroupPrivacy
        +joinQuestion String nullable
        +isPreApprovalOn boolean
        +isAnonymousOn boolean
        +createdAt Instant
        +isDeleted boolean
        +modState GroupModState
        +inviteLink String
        +creator User
        +Group(name,description,privacy,question,pre,anonymous,createdAt,deleted,modState,inviteLink,creator)
      }
      class GroupMember {
      +leftAt Instant nullable proposed
        +id Long
        +role GroupRole
        +joinedAt Instant
        +modAppointedAt Instant nullable
        +user User
        +group Group
        +GroupMember(role,joinedAt,modAppointedAt,user,group)
      }
    }
    GroupContentServiceImpl ..|> GroupContentService
    GroupContentServiceImpl --> GroupRepository
    GroupContentServiceImpl --> GroupMemberRepository
    GroupContentController --> GroupContentRemovalWorkflow
    GroupContentRemovalWorkflow --> UserActionService
    GroupContentRemovalWorkflow --> GroupContentService
    GroupContentRemovalWorkflow --> PostQueryService
    GroupContentRemovalWorkflow --> PostModerationService
    GroupContentServiceImpl --> GroupPermissions
    PostModerationService --> PostRepository
    PostModerationService --> CommentRepository
    PostRepository --> Post
    CommentRepository --> Comment
    Comment --> Post
    GroupContentRemovalWorkflow --> NotificationService
    GroupContentRemovalWorkflow --> GroupContentMapper
```

[![Class server](diagrams/server-classes.svg)](diagrams/server-classes.svg)

## 5. HTTP, DTO, query và reverse field mapping

```typescript
type GroupContentRemovalRequest={targetType:'POST'|'COMMENT';targetId:number}
type GroupContentRemovalView={groupId:number;targetType:'POST'|'COMMENT';targetId:number;isRemovedFromGroup:true;changed:boolean}
type ContentRemovalHeader={groupId:number;authorUserId:number;parentPostId:number;targetType:'POST'|'COMMENT';targetId:number}
```

POST `/api/v1/groups/{gid}/content-removals` →200 GroupContentRemovalView. 400 malformed type/id;401 absent/invalid auth;403 current role/hierarchy denied;404 missing/cross-group/deleted/HIDDEN or Private inaccessible;409 LOCKED or target lifecycle changed;503 user-entry GroupOFF nonADMIN. Self-removal branch remains unresolved GAP003, do not invent runtime HTTP/behavior. No mandatory reason, no DELETE content route, no restore/appeal route created here. Retry after unknown outcome rereads current state; repeated authorized removal returns changed=false and does not duplicate notification. Recheck authorization even when already removed.

**Read predicates:** apply existing post/comment visibility first (Group lifecycle, current Private membership or narrowly bound M08 case, post/comment state). Then if target removed, intersect viewer with author/current Owner/current GroupMod/system reviewer authorized for this context. Never let the removed flag alone open Private/HIDDEN/deleted Group, or let system ADMIN ordinary navigation bypass Private. A removed parent cannot be bypassed by direct comment permalink. Normal feed/search/new detail/bookmark/notification loads apply current predicate; prior downloaded public content cannot be retracted from a browser. Do not rewrite every saved notification payload with content bodies. Anonymous identity presentation stays governed by original anonymity/context policy.

**Persistence:** Post.isRemovedFromGroup and Comment.isRemovedFromGroup map existing is_removed_from_group booleans. Post publishState stays PUBLISHED; Comment has no new PublishState. No isDeleted substitute that would conflate author deletion/system removal/group removal. Required flag+GROUP_CONTENT_REMOVED insert one transaction; conditional false→true and lock serialize duplicate commands. No point ledger reversal, author/content/attachment deletion, parent mutation or GroupJoinBlock write. M08 intervention/report stays available under its case rules; Group decision itself does not create M09 appeal eligibility.

### Hợp đồng nền và ranh giới thực thi

`ApiResponse<T>={code:number,message:string,data:T}` theo source hiện tại; validation `data.errors:[{field,message}]`. Endpoint có JSON không dùng204. Không thêm businessCode chuỗi hoặc RFC9457 từ mẫu cũ. Actor/sid/role lấy từ principal và User owner kiểm current state; ADMIN chỉ qua cờ Group, không qua quyền nhóm, Private hoặc LOCKED. `FeatureSwitchService.isOn(GROUP_ENABLED)` là method thực; wrapper policy thực hiện exemption theo current role, không tự giả overload requireOn(name,actor) đã có.

Group sở hữu `groups/group_members/group_join_requests/group_join_blocks`. `posts/comments` thuộc post; notices thuộc notification; User thuộc user. Workflow gọi service owner, không đọc/ghi foreign repository hoặc đi xuyên JPA association để thay owner service. Post→Group không được tạo cycle service: Group gọi Post, Post khai báo SPI `GroupPostPolicy`, Group cài đặt SPI; các tên policy trong bộ Post cũ phải adapter về SPI này khi code.

Transaction ghi khóa User IDs tăng→Group IDs tăng→GroupMember/Request/Block→Post/Comment khi cần, nhất quán với workflow Account. Mọi caller dùng cùng protocol; tránh User lock được lấy sau Group/Post bằng cách đọc scalar IDs trước transaction và recheck tập dưới lock. Nếu tập đổi thì abort/reload ở một transaction mới; không retry vô hạn hoặc coi snapshot là authority. Điểm cần review về chọn ứng viên kế nhiệm không tự được giải bằng lock.

Required DB writes liên module chung một transaction qua bean proxy/TransactionTemplate; không REQUIRES_NEW nối tiếp, không @Async/broker/outbox cho ghi bắt buộc. Notification owner chọn recipient/payload theo quyền; SSE chỉ sau commit. SMTP/AI/storage ngoài write lock. Mỗi domain method/index/constraint ghi proposed cần triển khai, source hiện mới có entity/skeleton, không phải runtime đã chạy. ORM hydrate implicit, chỉ vẽ constructor khi tạo mới entity/DTO; helper association có thể initialize collection, phải đo SQL/N+1 thật.

Group.creator là người tạo bất biến để tính hạn5/24h, **không phải Owner hiện tại**. Owner lấy từ GroupMember(role=OWNER). `isInstantJoin` derive PUBLIC và joinQuestion trống, không thêm cột đã loại ở CODE/SYS. Không GroupChat/followGroup/Invitation entity/quota tổng số nhóm. Soft-delete/hidden giữ graph và điểm; không cascade/xóa file hoặc trừ points chỉ vì nhóm biến mất.

### Phụ thuộc schema và tích hợp chung cần review

`DR-GROUP-MEMBERSHIP-LIFECYCLE` đề xuất thêm `GroupMember.leftAt:Instant?`; **source chưa có trường này**. Đây là baseline thiết kế tích hợp của bộ Group, chưa phải migration đã được duyệt. Current membership luôn có `left_at IS NULL`: áp cho Owner/Group Mod/Member, count/list, quyền Private, join/auto-accept, notification recipients, hierarchy, GroupPostPolicy và kế nhiệm. Rời/kick chỉ đặt leftAt, giữ row lịch sử vì `Post.groupHolder` còn FK. Tham gia lại tạo row mới, joinedAt mới và không phục hồi thâm niên Mod cũ. Unique membership phải là partial unique `(group_id,user_id) WHERE left_at IS NULL`; partial unique Owner cũng chỉ áp row hiện hành. Không giữ unique vô điều kiện rồi đồng thời cho phép tạo row khi tham gia lại. Constructor source năm tham số của GroupMember vẫn được trích nguyên, domain factory mới khởi tạo leftAt=null. Nhãn query findByGroupAndUser/findRole trong sơ đồ là **query hiện hành** theo predicate trên, không đọc row lịch sử như membership đang hoạt động. Cần sửa đồng bộ tất cả consumer trước khi code; các flow chỉ đọc không tự thực hiện migration.

ARCH phân biệt gate tại user entry với SPI nội bộ: `GroupPostPolicyImpl`, `applyModeration`, `OwnerSuccessionService` **không kiểm feature Group**; system/M08 continuations vẫn chạy khi OFF. Controller/workflow user-entry mới áp exemption ADMIN và kiểm role nhóm/lifecycle. Không bỏ LOCKED/Private chỉ vì ADMIN hoặc vì đã có case. Không có broker/outbox chỉ để thay required transaction.

## 6. Thứ tự thực thi, invariant và transaction

1. UI lấy target từ menu nội dung, xác nhận và gửi đúng type/id. Không yêu cầu lý do vì nguồn không đặt yêu cầu đó. Hủy dialog không có side effect.
2. Workflow lấy scalar header qua PostQueryService, khóa User actor/tác giả theo thứ tự, rồi Group và membership hiện tại. Recheck group scope, quyền, hierarchy và trạng thái; không dùng historical role của người đã rời nhóm.
3. Group chỉ cấp grant. PostModerationService sở hữu cả hai repository, khóa Post trước Comment và kiểm lại target dưới lock. Post chỉ đổi dấu, Comment chỉ đổi dấu của chính comment; bài cha không đổi vì gỡ comment.
4. Compare false→true trả changed. Required notice cho tác giả cùng transaction với flag; lỗi lưu notice rollback flag. Duplicate request còn quyền trả changed=false, không ghi notification lần hai. SSE sau commit.
5. Các truy vấn đọc áp giao các lớp quyền, không dùng removed flag để vượt Private/hidden/deleted. Không trừ điểm, khôi phục bởi tác giả, khiếu nại cấp nhóm hoặc tự tác động các reply khác. Source chưa chốt self-removal của quản trị nhóm: giữ GAP003.
6. Một endpoint typed union giảm lặp logic quyền/transaction so với hai endpoint Post/Comment; đổi lại phải exhaustively validate type và test cả hai adapter. Hard delete đơn giản hơn nhưng sai yêu cầu giữ dữ liệu; dùng cờ riêng đúng source và cần cập nhật mọi read path. Shared transaction đảm bảo flag/notice atomic nhưng tăng phụ thuộc module; gọi foreign repository trực tiếp vi phạm ADR ownership.

## 7. Sequence client và giải thích từng message

```mermaid
sequenceDiagram
    autonumber
    actor U as Người thực hiện
    participant P as GroupContentRemovalAction
    participant A as GroupApi
    participant H as SharedApi
    participant S as Server
    U->>P: Open /g/{id}/posts/{postId}
    P->>P: capture route and auth epoch
    alt Xác nhận gỡ bài hoặc bình luận
    U->>P: Xác nhận gỡ bài hoặc bình luận
    P->>P: validate and capture GroupContentRemovalRequest
    P->>A: removeContent(input)
    A->>H: apiFetch removeContent
    H->>S: POST /api/v1/groups/id/content-removals
    S-->>H: GroupContentRemovalView or typed rejection
    H-->>A: numeric envelope data or error
    A-->>P: GroupContentRemovalView
    end
    P->>P: render current model and restore focus
```

[![Sequence — client-sequence](diagrams/client-sequence.svg)](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Route/component thuộc bàn giao UI; khởi tạo state theo mục3, không lấy role nhóm từ role hệ thống trên client.

2. Xóa dữ liệu quyền cao của viewer/target trước; abort request cũ và chỉ apply response đúng generation/epoch.

3. Actor chọn đúng command này; các nhánh không tự chạy nối tiếp vì vừa mở trang.

4. Validation từ controls, giữ input khi lỗi; pending một command, không optimistic quyền/thành viên hoặc tự submit sau login.

5. Typed input ở mục5; actor/role và các field trạng thái server quản lý không nhận từ client.

6. Chọn HTTP/body theo contract; mutation unknown không tự retry mù hoặc đảo trạng thái để hoàn tác.

7. Server kiểm lại quyền/state trong transaction, không tin allowedActions từ lần đọc trước.

8. HTTP cụ thể trong bảng nhánh; success chỉ sau required writes commit, validation/no-write được phân biệt với continuation.

9. Không ép lỗi thành success/empty collection, không thay business state bằng toast giả.

10. Apply cùng target/generation/epoch, refresh list/count/quyền liên quan; giữ input và focus cho lỗi có thể sửa.

11. Nội dung/tên/câu hỏi render như text an toàn; lỗi403/404 xóa model bị cấm, cleanup pending không ghi đè request mới.

<!-- sequence-steps:authored:end -->

## 8. Sequence server: read, constructor, mutation và commit

```mermaid
sequenceDiagram
    autonumber
    participant C as GroupContentController
    participant W as GroupContentRemovalWorkflow
    participant Q as PostQueryService
    participant U as UserActionService
    participant S as GroupContentServiceImpl
    participant G as GroupRepository
    participant M as GroupMemberRepository
    participant P as GroupPermissions
    participant A as PostModerationService
    participant R as PostRepository
    participant CR as CommentRepository
    participant E as Post
    participant CE as Comment
    participant N as NotificationService
    participant MAP as GroupContentMapper
    C->>W: remove(actor,gid,input)
    W->>Q: contentRemovalHeader(gid,type,id)
    Q-->>W: ContentRemovalHeader
    W->>U: lockActorAndAuthor(actor,header)
    W->>S: authorizeRemoval(actor,gid,header)
    S->>G: findByIdForUpdate(gid)
    S->>M: findCurrentForUpdate(gid,actorId)
    S->>M: findCurrentForUpdate(gid,authorId)
    S->>P: requireRemoval(actor,group,actorMember,authorMember)
    P-->>S: GroupRemovalGrant
    S-->>W: GroupRemovalGrant
    W->>A: removeFromGroup(grant,header)
    A->>R: findByIdForUpdate(parentPostId)
    alt Target POST
    A->>E: removeFromGroup()
    A->>R: flush()
    else Target COMMENT
    A->>CR: findByIdForUpdate(targetId)
    A->>CE: removeFromGroup()
    A->>CR: flush()
    end
    A-->>W: GroupRemovalOutcome
    opt Actual false-to-true transition
    W->>N: recordGroupContentRemoved(outcome)
    N-->>W: NoticeReceipt
    end
    W->>MAP: removed(outcome)
    MAP-->>W: GroupContentRemovalView
    W->>N: pushAfterCommit(receipt)
    W-->>C:200 after commit
```

[![Sequence — server-sequence](diagrams/server-sequence.svg)](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

1. Typed targetType POST/COMMENT và targetId; không nhận author/role/publishState/removed flag từ client.

2. Scalar group/author/parent IDs để chuẩn bị lock; không trả body hoặc tác giả ẩn danh cho client trước authorization.

3. Comment lấy gid từ parent Post; không tin gid do client gán, không suy mọi comment đều thuộc Group.

4. User IDs tăng dần trước Group. Kiểm actor hiện tại qua owner; giữ user references cho notice. Header đổi phải abort/replan.

5. Cùng transaction với Post flag và required notice.

6. Recheck tồn tại, deleted/HIDDEN, LOCKED và feature user-entry. ADMIN chỉ miễn GroupOFF.

7. Current OWNER/GROUP_MOD; leftAt=NULL theo migration đề xuất, role hệ thống không cấp role nhóm.

8. Current hierarchy của tác giả. Nếu đã rời thì không dùng role lưu ở historical row; không tiết lộ danh tính tác giả ẩn danh ra UI.

9. Group Mod chỉ tác động thấp hơn; Owner được gỡ của Group Mod/Member. Self-target giữ GAP003 chưa tự chọn allow/deny.

10. Bound actor/gid/target type/id/author; valid trong transaction, không serialize thành token quyền cho client.

11. Gặp quyền/state không hợp lệ trả403/404/409/503, không gọi mutation hoặc notice.

12. Post owner recheck same group/author/parent dưới khóa; không dùng snapshot làm authority.

13. Khóa Post trước Comment nhất quán mọi writer; Post target phải Đã đăng theo SC. Không biến queue decision thành removal.

14. Compare false→true, giữ publishState PUBLISHED, author/group/body/modState và điểm. Đã true trả changed=false.

15. Không hard-delete/cascade, không gọi statistics debit hoặc AI.

16. Recheck comment.post.id đúng parent đã khóa, thuộc nhóm này và còn tồn tại; không dùng postId làm commentId.

17. Chỉ comment.isRemovedFromGroup=true; giữ body/author/parent và Post nguyên trạng. Không gán PublishState cho Comment.

18. Không gỡ bài cha hoặc tự gỡ tất cả reply; truy vấn visibility phải áp cả parent và target.

19. Có changed/targetType/targetId/author/group/parent và current publishState khi POST. Không trả JPA entity.

20. GROUP_CONTENT_REMOVED in-app cho đúng tác giả, FK post hoặc comment đúng loại; failure rollback flag. Retry changed=false không ghi notice thứ hai.

21. Không thêm email/lý do bắt buộc/appealLink hoặc trừ điểm.

22. DTO ack flag true/changed và identity, không expose danh tính tác giả ẩn danh ngoài quyền.

23. Không tuyên bố bài DELETED hoặc Comment PUBLISHED.

24. Chỉ khi có receipt, sau commit; disconnect không rollback flag hoặc gửi lại mutation.

25. Frontend cập nhật đúng target và reload các view bị ảnh hưởng; không tự phục hồi khi request sau lỗi quyền.

<!-- sequence-steps:authored:end -->

## 9. Kiểm chứng mọi nhánh nguồn và hậu điều kiện

HTTP ở điểm rẽ khác terminal cuối sau khi actor sửa/gửi lại; không chạy tất cả E nối tiếp. Nhánh no-write không được ghi required effects của success. Các bảng hậu điều kiện giữ nguyên từ source để review từng đường.

### SC-M11-022 — exception nguồn

| id | kind | at | condition | entry | sources |
|---|---|---|---|---|---|
| E1 | user-choice | M1 | Bình chọn gỡ bình luận C11 của Chi thay vì bài P11 | E1.1 | FR-M11-14.01, FR-M11-14.03, FR-M11-14.04, FR-M11-14.05, FR-M11-14.06, FR-M11-14.07, FR-M11-14.08, BR-M11-05, BR-M11-21, BR-M11-22, BR-M11-30, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M12-02.16, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E2 | system | M1 | Bình Group Mod gỡ nội dung của An Owner | E2.1 | FR-M11-14.08, BR-M11-05 |
| E3 | system | M1 | Bình Group Mod gỡ nội dung của Dũng Group Mod | E3.1 | FR-M11-14.08, BR-M11-05 |
| E4 | system | M2 | Cờ Group Tắt và người yêu cầu không có vai trò hệ thống ADMIN | E4.1 | FR-M11-17.01, FR-M11-17.02, FR-M11-17.04, FR-M11-17.05, FR-M11-17.06, FR-M11-17.07, FR-M11-17.08, BR-M11-29, FR-M10-12.04, FR-M10-12.05, FR-M10-12.06, FR-M10-12.07 |
| E5 | system | M2 | Nhóm đích Đã xóa hoặc Bị ẩn tại lúc mở/thực hiện | E5.1 | FR-M11-15.01, FR-M11-15.02, FR-M11-15.05, FR-M11-16.01, FR-M11-16.02, BR-M11-23, BR-M11-27 |
| E6 | system | M2 | Nhóm đích Bị khóa, hành vi này thuộc tập bị chặn | E6.1 | FR-M11-16.04, FR-M11-16.07, BR-M11-28 |
| E7 | system | M1 | ACT-011 — An Owner gỡ bài của Bình Group Mod thấp hơn. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E7.1 | FR-M11-14.01, FR-M11-14.03, FR-M11-14.04, FR-M11-14.05, FR-M11-14.06, FR-M11-14.07, BR-M11-05, BR-M11-30, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-06, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E8 | system | M1 | ACT-007 — Hòa ADMIN qua cờ Group Tắt, có đúng Group Mod; vẫn chịu Khóa/Private/hạn/quyền đích. Actor khởi tạo ACT-007; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E8.1 | FR-M11-14.01, FR-M11-17.03, FR-M10-12.08, FR-M11-14.02, FR-M11-14.03, FR-M11-14.04, FR-M11-14.05, FR-M11-14.06, FR-M11-14.07, FR-M11-14.08, BR-M11-05, BR-M11-06, BR-M11-21, BR-M11-22, BR-M11-30, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M12-02.16, FR-M15-02.27, FR-M11-17.01, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E9 | system | M1 | ACT-009 — Lan Member yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-009; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E9.1 | FR-M11-14.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E10 | system | M1 | ACT-002 — Phúc người ngoài yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-002; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E10.1 | FR-M11-14.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E11 | system | M1 | ACT-008 — Minh MODERATOR không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-008; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E11.1 | FR-M11-14.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E12 | system | M1 | ACT-007 — Hòa ADMIN không Group Mod yêu cầu chức năng bằng quyền nhóm không có. Actor khởi tạo ACT-007; END:REJECTED; dùng hậu điều kiện tương ứng mục 4. | E12.1 | FR-M11-14.02, BR-M11-06, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |
| E13 | system | M1 | ACT-011 — An Owner thực hiện chức năng kiểm duyệt/quản lý nhóm, vẫn đúng đích và holder khi cần. Actor khởi tạo ACT-011; END:SUCCESS; dùng hậu điều kiện tương ứng mục 4. | E13.1 | FR-M11-14.01, FR-M11-14.02, FR-M11-14.03, FR-M11-14.04, FR-M11-14.05, FR-M11-14.06, FR-M11-14.07, FR-M11-14.08, BR-M11-05, BR-M11-06, BR-M11-21, BR-M11-22, BR-M11-30, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, FR-M12-02.16, FR-M15-02.27, FR-M11-17.01, FR-M11-17.03, FR-M11-17.08, BR-M11-23, BR-M11-27, BR-M11-28, BR-M11-29 |

| Nhánh | HTTP/result tại điểm rẽ | Writes, continuation và kết quả UI |
|---|---|---|
| E1 | 200 | Gỡ đúng target thấp hơn, giữ state/điểm/dữ liệu, thông báo tác giả; ADMIN chỉ qua cờ. |
| E2 | 403 | Sai hierarchy hoặc không có GroupRole cần thiết; không mutation/notice. |
| E3 | 403 | Sai hierarchy hoặc không có GroupRole cần thiết; không mutation/notice. |
| E4 | 503 | Feature OFF và không ADMIN: không thay đổi, không replay khi bật lại. |
| E5 | 404 | Nhóm xóa/ẩn không mở, không thực hiện removal. |
| E6 | 409 | LOCKED cấm removal kể cả Owner/ADMIN. |
| E7 | 200 | Gỡ đúng target thấp hơn, giữ state/điểm/dữ liệu, thông báo tác giả; ADMIN chỉ qua cờ. |
| E8 | 200 | Gỡ đúng target thấp hơn, giữ state/điểm/dữ liệu, thông báo tác giả; ADMIN chỉ qua cờ. |
| E9 | 403 | Sai hierarchy hoặc không có GroupRole cần thiết; không mutation/notice. |
| E10 | 403 | Sai hierarchy hoặc không có GroupRole cần thiết; không mutation/notice. |
| E11 | 403 | Sai hierarchy hoặc không có GroupRole cần thiết; không mutation/notice. |
| E12 | 403 | Sai hierarchy hoặc không có GroupRole cần thiết; không mutation/notice. |
| E13 | 200 | Gỡ đúng target thấp hơn, giữ state/điểm/dữ liệu, thông báo tác giả; ADMIN chỉ qua cờ. |

### SC-M11-022 — terminal postconditions

| step | result | condition |
| --- | --- | --- |
| M2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm/không Khóa và tác giả thấp hơn, đặt dấu Bị gỡ khỏi nhóm/xóa mềm; giữ dữ liệu và trạng thái đăng Đã đăng của P11. Tập xem bị giới hạn thêm: tác giả, Owner/Group Mod của nhóm, Mod/Admin theo quyền ngữ cảnh; dấu gỡ không cấp quyền mở Private hoặc nhóm Ẩn/Xóa. Thông báo ứng dụng cho Chi, không trừ20 điểm. Trả đã gỡ, tác giả không tự hiện lại/khiếu nại cấp nhóm; báo cáo/can thiệp M08 vẫn áp dụng. Dữ liệu kết quả theo bước: P11 state Đã đăng→Đã đăng; removedFromGroup=false→true; author Chi; 20→20; recipient U-C; dữ liệu giữ |
| E1.2 | SUCCESS | Hệ thống kiểm cờ/trạng thái, Group Mod Bình và tác giả Chi Member thấp hơn; đặt dấu Bị gỡ khỏi nhóm trên C11/xóa mềm, giữ dữ liệu. Chỉ tập tác giả/Owner/Group Mod/Mod/Admin theo các lớp quyền còn xem, báo ứng dụng cho Chi, không trừ điểm 20; không cho tự hiện lại/khiếu nại cấp nhóm. Trả đã gỡ bình luận, không gán trạng thái đăng của bài lên bình luận hoặc gỡ bài cha P11. Dữ liệu kết quả theo bước: C11.removedFromGroup=true; P11 giữ nguyên; dữ liệu/điểm 20 giữ; recipient Chi |
| E2.2 | REJECTED | Hệ thống từ chối gỡ nội dung Owner hoặc Group Mod khác bằng vai trò Group Mod; không đặt dấu gỡ mới. Dữ liệu kết quả theo bước: P-other trạng thái/dấu/điểm giữ |
| E3.2 | REJECTED | Hệ thống từ chối gỡ nội dung Owner hoặc Group Mod khác bằng vai trò Group Mod; không đặt dấu gỡ mới. Dữ liệu kết quả theo bước: P-other trạng thái/dấu/điểm giữ |
| E4.1 | REJECTED | Hệ thống từ chối với “Hệ thống đang bận, vui lòng thử lại sau”; giữ lối vào/dữ liệu và các việc tự làm/kiểm duyệt M08. Bật lại không làm bù lệnh này; muốn làm cần yêu cầu mới hợp lệ. Dữ liệu kết quả theo bước: Group=false; người yêu cầu không ADMIN; không thực hiện chức năng của lần bị chặn |
| E5.1 | REJECTED | Hệ thống không hiển thị nhóm/nội dung và không thực hiện hành vi trên nhóm không còn được mở; giữ dữ liệu theo xóa mềm/ẩn, không tự khôi phục. Dữ liệu kết quả theo bước: Nhóm Đã xóa hoặc Bị ẩn; không nội dung được trả, dữ liệu giữ |
| E6.1 | REJECTED | Hệ thống từ chối hành vi trong nhóm Bị khóa kể cả Owner/Group Mod hoặc ADMIN; quyền đọc/lưu/báo cáo/Member-Group Mod tự rời và tự kế nhiệm theo hợp đồng riêng vẫn giữ. Dữ liệu kết quả theo bước: Nhóm Bị khóa; không thực hiện thay đổi/duyệt/nhận mở queue bị chặn |
| E7.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner/không Khóa/thứ bậc, đặt dấu gỡ xóa mềm P-B, giữ trạng thái Đã đăng/dữ liệu/điểm. Thu hẹp tập xem theo lớp quyền, báo ứng dụng cho Bình. Không khiếu nại/hiện lại cấp nhóm; trả đã gỡ. Dữ liệu kết quả theo bước: P-B.removed=true; stateĐã đăng; recipient Bình; dữ liệu/điểm giữ |
| E8.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Group Mod đúng nhóm/không Khóa và tác giả thấp hơn, đặt dấu Bị gỡ khỏi nhóm/xóa mềm; giữ dữ liệu và trạng thái đăng Đã đăng của P11. Tập xem bị giới hạn thêm: tác giả, Owner/Group Mod của nhóm, Mod/Admin theo quyền ngữ cảnh; dấu gỡ không cấp quyền mở Private hoặc nhóm Ẩn/Xóa. Thông báo ứng dụng cho Chi, không trừ20 điểm. Trả đã gỡ, tác giả không tự hiện lại/khiếu nại cấp nhóm; báo cáo/can thiệp M08 vẫn áp dụng. Dữ liệu kết quả theo bước: P11 state Đã đăng→Đã đăng; removedFromGroup=false→true; author Chi; 20→20; recipient U-C; dữ liệu giữ |
| E9.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E10.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E11.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E12.2 | REJECTED | Hệ thống kiểm quyền nhóm đúng hành vi và từ chối; quyền hệ thống không cấp membership/Owner/Group Mod. Không thực hiện thay đổi hoặc tiết lộ dữ liệu quản trị theo yêu cầu này. Dữ liệu kết quả theo bước: Không có kết quả chức năng hợp lệ mới; dữ liệu trước giữ |
| E13.2 | SUCCESS | Hệ thống kiểm cờ Group cho phép (nếu Tắt chỉ ADMIN qua rào cờ), nhóm Hoạt động/không Bị ẩn, điều kiện Khóa và quyền hiện tại đúng hành vi. Kiểm Owner đúng nhóm/không Khóa và tác giả thấp hơn, đặt dấu Bị gỡ khỏi nhóm/xóa mềm; giữ dữ liệu và trạng thái đăng Đã đăng của P11. Tập xem bị giới hạn thêm: tác giả, Owner/Group Mod của nhóm, Mod/Admin theo quyền ngữ cảnh; dấu gỡ không cấp quyền mở Private hoặc nhóm Ẩn/Xóa. Thông báo ứng dụng cho Chi, không trừ20 điểm. Trả đã gỡ, tác giả không tự hiện lại/khiếu nại cấp nhóm; báo cáo/can thiệp M08 vẫn áp dụng. Dữ liệu kết quả theo bước: P11 state Đã đăng→Đã đăng; removedFromGroup=false→true; author Chi; 20→20; recipient U-C; dữ liệu giữ |

### AUT/RULE gắn cùng hành trình

| ID | Trigger/phạm vi | Kết quả | Nguồn |
|---|---|---|---|
| AUT-M11-005 | Sự kiện nhóm hoặc bài vừa hoàn tất đúng nguồn | Mời→người được mời +link; yêu cầu mới→Owner/các Group Mod; chấp nhận yêu cầu→người gửi; bổ nhiệm→người được bổ nhiệm; kick→người bị kick; kế nhiệm chỉ định/tự động→Owner mới; gỡ→tác giả. Bài đăng/từ chối dùng sự kiện M03/M07, Đã đăng giao mốc embedding M13; không hứa tạo embedding xong khi cờ/lỗi của M13. Không báo khi vào ngay Public, từ chối yêu cầu, giáng. Không email hoặc lời mời chấp nhận riêng; thông báo Private vẫn lọc quyền, preview mời chỉ tên/mô tả/link. Thứ tự/lỗi phát GAP007. Thông báo bài mới cho người theo dõi tác giả theo M07 chỉ ở lần công khai đầu đủ điều kiện, không gửi cho bài ẩn danh hoặc người không có quyền xem. | FR-M11-05.02, FR-M11-06.04, FR-M11-06.07, FR-M11-06.08, FR-M11-06.09, FR-M11-08.03, FR-M11-08.06, FR-M11-09.06, FR-M11-10.07, FR-M11-11.07, FR-M11-14.06, BR-M11-37, FR-M07-02.01, FR-M07-02.02, FR-M07-02.11, BR-M07-01, FR-M13-03.01, FR-M07-02.22, BR-M07-23 |

## 10. Ca nghiệm thu dự kiến khi gen code

Chưa chạy runtime. Mỗi ca phải kiểm state DB/transaction/notification và UI, dùng PostgreSQL thật cho unique/locks/concurrency; không chỉ mock lại implementation.

| ID | Setup / trigger | Expected |
|---|---|---|
| IMP-01 | Post lower-rank removal | Only flag changes, state PUBLISHED and points remain; author notice once |
| IMP-02 | Comment lower-rank removal | Only target comment changes, parent/replies untouched |
| IMP-03 | Hierarchy/current role race | GroupMod cannot remove Owner/peer; promotion before write is rechecked |
| IMP-04 | System role vs GroupRole | ADMIN flag exemption only, MODERATOR nonmember denied |
| IMP-05 | Group lifecycle | OFF/LOCKED/deleted/HIDDEN and Private all checked |
| IMP-06 | Duplicate concurrent commands | One flag transition and one notice, authorized repeat changed=false |
| IMP-07 | Notice persistence failure | Flag rollback, no SSE before commit |
| IMP-08 | Restricted reads/permalinks | Parent + target + Private/lifecycle intersection, no anonymous identity leak |
| IMP-09 | No restore/appeal/points | Group decision cannot be author restored or appealed; M08 scope remains |
| IMP-10 | Self-removal unresolved | GAP003 remains visible; no guessed policy encoded |

## 11. Quyết định, trade-off, dependency và source GAP

GAP-SC-M11-003 chặn việc tự suy quyền quản trị nhóm gỡ nội dung của chính mình. DR-GROUP-MEMBERSHIP-LIFECYCLE là phụ thuộc chung để query current role nhất quán khi kick/rời. Transaction atomic flag/notice và duplicate behavior là đề xuất kỹ thuật theo ADR003, không sửa nguồn nghiệp vụ. Không đánh dấu flow đủ điều kiện triển khai tuyệt đối khi GAP003 chưa chốt. Phụ thuộc chung DR-GROUP-MEMBERSHIP-LIFECYCLE ở mục5 chưa được duyệt; mọi consumer current-membership phải triển khai cùng baseline, không tích hoàn tất chỉ vì không có GAP riêng của luồng.

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-003 | NOTE-M11-03; BR-M11-05, FR-M11-14.08, FR-M11-14.01 | SC022: dùng quyền nhóm gỡ chính nội dung mình chưa rõ. Không tạo nhánh cho/chặn giả; quyền sửa/xóa của tác giả vẫn theo M03/M04, không đồng nghĩa gỡ nhóm. | SC-M11-022 | yes | open | - |

Không tự sửa FR/US/SC/ARCH hoặc đóng GAP vì đã đề xuất kỹ thuật. Mọi dependency owner TV2 chỉ là contract caller cần, chưa khẳng định owner đã triển khai.

## 12. QA tài liệu và source snapshot

Trạng thái: đã render và tự review kỹ thuật; user review pending. Chưa gen code, chưa có runtime pass.

| Source | SHA-256 |
|---|---|
| `docs/specs/fr/FR-M11.md` | 1908d300f75d5f7fa0fd5b31b1d375bc6a63ccd42da254de6e9d0d7d9ef16307 |
| `docs/specs/scenarios/M11/SC-M11.md` | 9ac50513afa091c8ce9707a6c6f1276b5e1c6283c250a503379f7f9855c19e3b |
| `docs/specs/us/US-M11.md` | 3ff57cc704284e8271117002ed86e6bddab5d6add2f8387b54c06bcb74fa4a76 |
| `docs/specs/fr/FR-M03.md` | fc996ec5520b6485277fca6a3dbae018bfce02263aba8e15ea87871f35865980 |
| `docs/specs/fr/FR-M04.md` | c2fe0e4f6c4bc6835af27585cb711ac03f9fed516d435e759d20ddd58bfd1039 |
| `docs/specs/fr/FR-M07.md` | 05fb18237e049e3742d06c49b824e76e238c7587e7099b8dc4a84a2e1daf4f5b |
| `docs/specs/fr/FR-M08.md` | a92e6e370038af300a9ddd735414dcb2c4fbffe07c81abaaa3c92dff447c25f0 |
| `docs/specs/fr/FR-M12.md` | 7aa660866cf625220db602509c93775b713fb26e568cc1d9df2d9aaa399f2430 |
| `source/backend/src/main/java/vn/ishare/post/entity/Post.java` | 7d7a478d11262714ec18fd936d4a295063cfc8317a8a6b2bcab971e0ba07f3e4 |
| `source/backend/src/main/java/vn/ishare/post/entity/Comment.java` | 0ad9c5cd96a9ab8d02d3bf62b9f902d1c98484cb11805af2630e4d0984767704 |
| `source/backend/src/main/java/vn/ishare/group/entity/Group.java` | 8c61519c3850f320ce76c44ce20d504bdadbd6548a8788f2a8d36c84b7a1ba31 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinBlock.java` | 7139fd89d843fdaa1f5c275a2e0be8706e751e3329522d1dbe8359aa9a690c77 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupJoinRequest.java` | 19c79b0074258d524957a906a1982571d29e635ccfba5291f1d66f7478a28bb2 |
| `source/backend/src/main/java/vn/ishare/group/entity/GroupMember.java` | f5245004d92cd9cc1a92753541f7e2e2ba61d8e9b9cff54a9e79a2b5c612f341 |

<!-- group-qa:completed -->

### Tự review kỹ thuật07/12/2026

- 4 Mermaid/4 SVG render/check đạt; nền trắng, đã preview trên nền tối.
- 2 sequence authored check đạt, diễn giải1..N theo đúng message; operation/owner/constructor/transaction đã đối chiếu.
- 140 link local hợp lệ, không source hash drift.
- 13 E / 14 terminal / 1 AUT; 10 ca IMP dự kiến. Chưa chạy runtime.
