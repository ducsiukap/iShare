# Chuẩn bị thiết kế lớp các chức năng còn lại của Thành viên 1

[Checklist triển khai và review](CHECKLIST.md) là sổ tiến độ cần cập nhật sau mỗi luồng. Khi viết xong và review đạt, đổi mục tương ứng thành `[x]`, gắn link trực tiếp tới `design.md` thực tế, ghi ngày review/bằng chứng và cập nhật trạng thái trong `flow-manifest.json`. Chưa review hoặc chưa render/kiểm chứng đủ thì vẫn để `[ ]`. Các bộ cũ được tích theo baseline cũ; mục rà ADR riêng chỉ tích sau khi đối chiếu và xử lý xong khác biệt. Không chạy lại script tạo checklist để ghi đè tiến độ thủ công.

[Vietnamese Doc] — 06/12/2026. **Module user đã có đủ 12/12 thiết kế**; đã render/check 54 SVG và kiểm 31 sequence. [Trang review cả module](user/REVIEW.md) dẫn tới từng tài liệu và các quyết định còn mở. **Module post cũng đã có12/12 thiết kế,53 SVG/30 sequence được kiểm tra**; [review module Post](post/REVIEW.md).**Group đã có15/15 thiết kế, 66 SVG/36 sequence đã kiểm tra**; [review module Group](group/REVIEW.md).**Discovery đã có3/3 feed mới (15 SVG/9 sequence) và1 bản bổ sung rà ADR tìm kiếm (5 SVG/3 sequence)**; [review Discovery](discovery/REVIEW.md).**Notification đã có7/7thiết kế,32SVG/19sequence đã kiểm**; [review Notification](notification/REVIEW.md).Toàn bộ49candidates đã có tài liệu,12mục tích kỹ thuật/37mục còn quyết định mở; userreview/runtime tách riêng. Group còn quyết định nguồn/schema, xem trang review trước gen code. Tiến độ này là tài liệu, chưa code/runtime.

## 1. Yêu cầu áp dụng cho lần triển khai này

Áp dụng designing-class-diagrams theo yêu cầu riêng của người dùng: chỉ một tài liệu cuối `design.md` cho mỗi hành trình, tích hợp phân tích, thiết kế tĩnh và chi tiết thực thi; không tạo analysis-design.md/detail.md/report.md riêng, không thêm chương báo cáo. Lưu trong workspace GPT theo module code mới. Đây là ngoại lệ được người dùng yêu cầu đối với output location và bộ ba tài liệu của skill; không sửa SKILL.md gốc.

Luồng có giao diện cần ít nhất hai class diagram (client, server) và hai sequence tương ứng (client, server). “Một output” nghĩa là một tài liệu đọc chính; SVG là tài sản kèm theo. Không bỏ kiểm quyền, lỗi, transaction hoặc hậu điều kiện chỉ vì không viết báo cáo. Giữ suy dẫn SC → boundary/control → operation/owner → lớp typed → execution, nhưng gộp vào cùng design.md.

Job/luồng nền không có client: không tạo trang hay HTTP actor giả. Bốn luồng nền có server class và server sequence, ghi client nghiệp vụ N/A với trigger và lý do. Riêng Notification delivery có shared SSE consumer thực nên bổ sung client class/sequence, không đổi số system journeys. Đây là cách áp dụng theo bản chất luồng của skill; cần giữ rõ ngoại lệ này khi review yêu cầu “hai class diagram”. Nếu muốn bốn hình cho mọi folder thì cần đổi cách nhóm job vào một hành trình có client thực, không bịa client.

## 2. Phạm vi Thành viên 1

Theo PLAN-002: user, post, group, discovery, notification. Gồm phần common security/SSE/shared app và workflow Account/Content/Group đã giao; các phần chung được ghi như hợp đồng tích hợp trong luồng, chưa tạo module nghiệp vụ common/workflow mới. Không viết thay topic/interaction/chat/administration/ai/statistics của TV2; mô tả service interface cần dùng, owner và dependency chưa bàn giao.

| Module | Luồng dự kiến | Có client | Nền |
|---|---:|---:|---:|
| `user` | 12 | 11 | 1 |
| `post` | 12 | 11 | 1 |
| `group` | 15 | 15 | 0 |
| `discovery` | 3 | 3 | 0 |
| `notification` | 7 | 5 | 2 |


Tổng 49 hành trình ứng viên: 45 có client và 4 nền. Đây là cách nhóm thiết kế đề xuất, không phải nguồn quy định đúng 49 use case. Chỉ chốt sau walkthrough nguồn/đường vào–kết quả; tách/gộp khi có khác biệt cấu trúc thực sự và cập nhật manifest. Không dùng số SC làm số tài liệu.

## 3. Phần đã có và phần cần làm

83 SC có chủ trì TV1 trong PLAN-002: 22 SC đã thuộc phạm vi tài liệu báo cáo nên giữ tham chiếu, không sinh lại; 61 SC còn lại được nối tới các folder dự kiến. Một SC có thể dùng nhiều góc nhìn/module; SC-M14-006 dùng trong ba feed nhưng không có ba implementation banner khác nhau.

“Đã có” chỉ là scope của bộ thiết kế Gemini, không xác nhận đúng ADR v0.11, đủ mọi E hoặc code chạy. Đặc biệt Google, envelope lỗi, SQL xuyên owner, audit service, retry và entity Trending phải rà lại. Không sửa bộ Gemini hoặc nguồn FR/US/SC trong lượt chuẩn bị.

Các mục completion tái sử dụng phần đã mô tả: login Google, edit profile, đọc policy, đọc bài, review content, mention, feed common, popup Chat, embedding và delivery. Chỉ viết phần thiếu và đường vào/kết quả cần cho code; dẫn đúng source cũ. Nếu source cũ đã đủ toàn bộ, chuyển mục đó sang reuse thay vì tạo design.md trùng.

## 4. Cấu trúc đầu ra

```text
class-design/
  README.md                 phạm vi, quy trình, thứ tự
  flow-manifest.json        inventory, trạng thái, dependency, đường output
  coverage-register.md      83 SC: reuse hoặc tài liệu dự kiến
  design-template.md        template một tài liệu, chưa có Mermaid giả
  user/<flow>/design.md
  post/<flow>/design.md
  group/<flow>/design.md
  discovery/<flow>/design.md
  notification/<flow>/design.md
  <module>/<flow>/diagrams/
    client-classes.svg      chỉ với client thật
    server-classes.svg
    client-sequence.svg     chỉ với client thật
    server-sequence.svg
```

Đã tạo folder luồng/diagrams; design.md và SVG chỉ xuất hiện khi thiết kế thật. Git không giữ folder rỗng; manifest là inventory bền để tái tạo. Không tạo file placeholder làm người đọc tưởng output đã hoàn tất. Có thể thêm sequence server cho job hoặc nhánh khác cấu trúc; bốn hình là mức tối thiểu cho luồng UI, không phải trần.

## 5. Baseline và quy tắc thiết kế

- FR cung cấp luật, SC/US cung cấp hành vi/trạng thái/ngoại lệ; đọc cả E, GAP, AUT, RULE liên quan. Source status/version phải ghi, không coi quyền làm liên tục là phê duyệt nguồn.
- ARCH v0.11 và ADR-003 hiện hành thay brief v0.5 ở điểm kỹ thuật đã chốt. Nếu khác hành vi FR/SC, ghi mâu thuẫn và đề xuất xử lý; không âm thầm sửa nghiệp vụ.
- Module chỉ truy cập dữ liệu module khác qua service owner; DTO batch có quyền/cursor; không SQL/repository xuyên owner. Entity association không cấp quyền bỏ qua service.
- Gọi trực tiếp/workflow, không event/broker/outbox/@Async. AI ngoài tx ghi; ghi bắt buộc chung transaction; SSE sau commit. Caller quyết định audit policy từ yêu cầu.
- Google OAuth popup qua backend, token và envelope theo ADR-003; không copy idToken/ProblemDetail/businessCode cũ hoặc so message. Contract thiếu được đánh dấu đề xuất, không tự tuyên bố đã chốt.
- Đọc screen-inventory, routes, UI-KIT, DESIGN và artboard đúng screen. Phân biệt state bàn giao với state suy ra. Các path/code hiện có chỉ là evidence của implementation, không tự thay luật FR.
- Client class có visible controls/props và hidden state typed; server class có controller/service interface/impl, repository owner, entity và quan hệ thực sự tham gia. Model FE dạng type có thể biểu diễn UML class như skill, không mặc định React có class runtime.
- Sequence detail có cả nhánh thành công và lỗi đáng kể; bảng trace phủ mọi nhánh SC. UI đến một Server ở HTTP boundary; BE từ controller/job tới domain operation/persistence/return. ORM hydration ghi implicit.
- Mỗi sequence có autonumber và walkthrough authored đúng 1..N ngay dưới SVG. Mermaid editable và SVG sát fence, đường tương đối, nền trắng, preview trên nền tối.

## 6. Thứ tự thực hiện dự kiến

1. Kiểm tra lại 22 SC reuse với ADR, đánh dấu dependency/migration cần thiết; không sinh lại bộ báo cáo.
2. User: login/access → logout → policy → password → profile/avatar → deactivate/reactivate → lifecycle. Không phụ thuộc toàn bộ TV2 mới viết được owner contract, nhưng phải đánh dấu integration chưa có.
3. Post: đọc/review → revisions → poll → lock/hide/delete/restore → upvote/mention/summary → embedding; dùng lại đăng bài và bình luận đã có.
4. Group: tạo/xem/cài đặt → membership/join/blocks/roles → rời/kế nhiệm → queue/gỡ nội dung. Post policy được đọc từ bước 3 và common report source.
5. Notification: read/mute/popup → production/delivery/email queue. Chốt payload sớm để Content/Group/TV2 không tự tạo Notification trực tiếp.
6. Discovery: ba feed thời gian với banner/pagination, dùng owner batch; không làm lại search/Trending.

Hai lát cắt đầu đề xuất: user/login-and-access và user/logout. Mỗi lượt hoàn thiện một design.md cùng hình, kiểm trace rồi mới đánh trạng thái. Người dùng đã cho phép chạy liên tục toàn bộ user và đã có đủ12 tài liệu để review một lượt; chưa yêu cầu chạy toàn bộ các module khác.

## 7. Kiểm tra và trạng thái công cụ

Khi có tài liệu thật, chạy tool trên riêng folder luồng hoặc module có source; không quét template trống hoặc scope chỉ có kế hoạch:

```text
python .agent-instructions/skills/designing-class-diagrams/tools/sync_sequence_steps.py <flow-dir> --check --require-authored
python .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <flow-dir> --mmdc <local-cli>
python .agent-instructions/skills/designing-class-diagrams/tools/render_mermaid.py <flow-dir> --check
```

Luồng này đặt source SVG trong chính folder flow, không nhúng ảnh Gemini ngoài root để tránh vi phạm giới hạn render tool. Nguồn cũ liên kết bằng Markdown thông thường; khi thực sự tái dùng hình cần chọn phạm vi source/render hợp lệ, không copy ảnh mà quên Mermaid source.

Khi triển khai login/access đã xác minh Mermaid CLI 12.2.0 trong npm cache, render lại đủ 9 SVG rồi chạy check và preview nền tối. PATH toàn máy không phải điều kiện để CLI hoạt động. Các luồng tiếp theo dùng CLI khả dụng hoặc ghi rõ render blocked; không đánh Done chỉ nhờ --check. --check chỉ kiểm cấu trúc/path/nền, không chứng minh SVG khớp source; render mới và review trực quan vẫn cần. Kiểm authored kiểm số bước, không chứng minh diễn giải đúng nghiệp vụ.

Trạng thái: planned → source-reviewed → drafting → rendered → verified; blocker theo từng dependency/nhánh, không dùng toàn module blocked khi còn việc độc lập. verified chỉ khi đủ nguồn, class/sequence khớp typed contracts, E/postcondition, đường link, SVG mới và walkthrough/preview. Không chạy code/backend/DB/test do việc này chỉ tạo tài liệu.

## 8. Nguồn và danh sách ứng viên

- [Skill gốc](../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md)
- [PLAN-002 phân công TV1](../../../../.claude/system_analysis/output/architecture/PLAN-002-phan-cong-trien-khai-hai-thanh-vien.md)
- [ARCH-001 v0.11](../../../../.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md)
- [ADR-001-chia-module-he-thong.md](../../../../.claude/system_analysis/output/adr/ADR-001-chia-module-he-thong.md)
- [ADR-002-four-layer-backend-modules.md](../../../../.claude/system_analysis/output/adr/ADR-002-four-layer-backend-modules.md)
- [ADR-003-backend-implementation-decisions.md](../../../../.claude/system_analysis/output/adr/ADR-003-backend-implementation-decisions.md)
- [EC ownership](../../../../.claude/system_analysis/output/data-model/ec/EC-CODE-MODULES.md)
- [CD ownership](../../../../.claude/system_analysis/output/data-model/cd/CD-CODE-MODULES.md)
- [DB ownership](../../../../.claude/system_analysis/output/data-model/db/DB-CODE-MODULES.md)
- [Screen inventory](../../../../../docs/specs/design/screen-inventory.md)
- [Routes](../../../../../docs/specs/design/handoff/routes.md)
- [UI-KIT](../../../../../docs/specs/design/handoff/UI-KIT.md)
- [DESIGN](../../../../../docs/specs/design/DESIGN.md)
- [Bộ thiết kế báo cáo đã có](../../../../.gemini/system_analysis/output/class-design/PROGRESS.md)

Mỗi dòng là hành trình ứng viên; “completion” cần audit để biết phần còn thiếu. Đọc flow-manifest.json để lấy source paths và dependency đầy đủ trước khi triển khai.

| Module/luồng | Kết quả cần mô tả | SC | Loại | Ghi chú |
|---|---|---|---|---|
| `user/login-and-access` | Đăng nhập và hoàn tất điều kiện truy cập | SC-M01-007 | UI | Completion/tái sử dụng có audit |
| `user/logout` | Đăng xuất thiết bị hiện tại | SC-M01-014 | UI | Thiết kế mới trong phạm vi này |
| `user/change-password` | Đổi mật khẩu khi đã đăng nhập | SC-M01-017 | UI | Thiết kế mới trong phạm vi này |
| `user/reset-password` | Quên và đặt lại mật khẩu | SC-M01-018 | UI | Thiết kế mới trong phạm vi này |
| `user/deactivate-account` | Vô hiệu hóa tài khoản | SC-M01-022 | UI | Thiết kế mới trong phạm vi này |
| `user/reactivate-account` | Kích hoạt lại tài khoản bằng mã email | SC-M01-023 | UI | Thiết kế mới trong phạm vi này |
| `user/view-profile` | Xem hồ sơ theo quyền người xem | SC-M02-001 | UI | Thiết kế mới trong phạm vi này |
| `user/edit-profile` | Sửa thông tin hồ sơ | SC-M02-003 | UI | Completion/tái sử dụng có audit |
| `user/change-avatar` | Đổi avatar | SC-M02-004 | UI | Thiết kế mới trong phạm vi này |
| `user/read-public-policy` | Đọc chính sách công khai | SC-M01-037 | UI | Completion/tái sử dụng có audit |
| `user/accept-policy-update` | Đồng ý lại phiên bản chính sách mới | SC-M01-039 | UI | Thiết kế mới trong phạm vi này |
| `user/account-lifecycle-job` | Cảnh báo và xử lý tài khoản hết hạn vô hiệu hóa | AUT: AUT-M01-002, AUT-M01-003 | Nền | Thiết kế mới trong phạm vi này |
| `post/read-post` | Đọc bài viết và kết quả poll theo quyền | SC-M03-007 | UI | Completion/tái sử dụng có audit |
| `post/vote-poll` | Bỏ phiếu, đổi và rút phiếu poll | SC-M03-008 | UI | Thiết kế mới trong phạm vi này |
| `post/manage-poll` | Đổi hạn, kết thúc và thêm lựa chọn poll | SC-M03-009, SC-M03-019, SC-M03-020 | UI | Thiết kế mới trong phạm vi này |
| `post/view-revisions` | Xem lịch sử sửa bài | SC-M03-012 | UI | Thiết kế mới trong phạm vi này |
| `post/hide-unhide-post` | Tự ẩn và hiện lại bài | SC-M03-013, SC-M03-017, SC-M13-003 | UI | Thiết kế mới trong phạm vi này |
| `post/lock-unlock-post` | Khóa, hạ mức khóa và mở khóa bài | SC-M03-014, SC-M03-021 | UI | Thiết kế mới trong phạm vi này |
| `post/delete-restore-post` | Xóa mềm và khôi phục bài | SC-M03-015, SC-M03-016 | UI | Thiết kế mới trong phạm vi này |
| `post/review-own-content` | Xem lại bài trong ngữ cảnh xử lý hoặc khiếu nại | SC-M03-018, SC-M01-025 | UI | Completion/tái sử dụng có audit |
| `post/mention-in-content` | Nhắc tên trong nội dung từ gợi ý tới thông báo | SC-M01-034 | UI | Completion/tái sử dụng có audit |
| `post/summarize-post` | Yêu cầu và xem tóm tắt bài viết | SC-M13-006 | UI | Thiết kế mới trong phạm vi này |
| `post/upvote-content` | Đặt trạng thái upvote bài và bình luận | SC-M12-001 | UI | Thiết kế mới trong phạm vi này |
| `post/embedding-job` | Tạo và tạo bù embedding bài | AUT: AUT-M13-001, AUT-M13-002 | Nền | Completion/tái sử dụng có audit |
| `group/create-group` | Tạo nhóm và trở thành Owner | SC-M11-001 | UI | Thiết kế mới trong phạm vi này |
| `group/edit-group` | Sửa thông tin và cài đặt nhóm | SC-M11-002 | UI | Thiết kế mới trong phạm vi này |
| `group/delete-group` | Xóa mềm nhóm | SC-M11-003 | UI | Thiết kế mới trong phạm vi này |
| `group/browse-groups` | Xem danh sách nhóm | SC-M11-004 | UI | Thiết kế mới trong phạm vi này |
| `group/view-group` | Xem trang và nội dung nhóm theo quyền | SC-M11-005 | UI | Thiết kế mới trong phạm vi này |
| `group/view-members` | Xem danh sách thành viên và vai trò | SC-M11-006 | UI | Thiết kế mới trong phạm vi này |
| `group/join-withdraw-group` | Gia nhập hoặc rút yêu cầu đang chờ | SC-M11-007, SC-M11-008 | UI | Thiết kế mới trong phạm vi này |
| `group/invite-to-group` | Mời và vào nhóm qua link | SC-M11-009 | UI | Thiết kế mới trong phạm vi này |
| `group/review-join-requests` | Duyệt hoặc từ chối yêu cầu gia nhập | SC-M11-010 | UI | Thiết kế mới trong phạm vi này |
| `group/manage-join-blocks` | Chặn, xem và bỏ chặn yêu cầu gia nhập | SC-M11-011, SC-M11-012, SC-M11-013 | UI | Thiết kế mới trong phạm vi này |
| `group/manage-group-moderators` | Bổ nhiệm và giáng Group Mod | SC-M11-014, SC-M11-015 | UI | Thiết kế mới trong phạm vi này |
| `group/kick-member` | Kick thành viên | SC-M11-016 | UI | Thiết kế mới trong phạm vi này |
| `group/leave-and-succeed-owner` | Rời nhóm và kế nhiệm Owner | SC-M11-017 | UI | Thiết kế mới trong phạm vi này |
| `group/review-group-posts` | Hàng chờ, nhận và duyệt bài nhóm | SC-M11-019, SC-M11-020, SC-M11-021 | UI | Thiết kế mới trong phạm vi này |
| `group/remove-group-content` | Gỡ bài hoặc bình luận theo quyền nhóm | SC-M11-022 | UI | Thiết kế mới trong phạm vi này |
| `discovery/following-feed` | Feed người dùng và Topic đang theo dõi | SC-M14-003, SC-M14-006 | UI | Completion/tái sử dụng có audit |
| `discovery/group-feed` | Feed nhóm đang tham gia | SC-M14-004, SC-M14-006 | UI | Completion/tái sử dụng có audit |
| `discovery/newest-feed` | Feed bài mới ngoài nhóm | SC-M14-005, SC-M14-006 | UI | Completion/tái sử dụng có audit |
| `notification/read-notifications` | Xem, đọc, mở đích và đánh dấu thông báo | SC-M07-003, SC-M07-004, SC-M07-005 | UI | Thiết kế mới trong phạm vi này |
| `notification/chat-popup-and-badge` | Popup và số cuộc trò chuyện chưa đọc | SC-M07-007 | UI | Completion/tái sử dụng có audit |
| `notification/mute-post` | Bật và tắt thông báo của bài | SC-M07-008 | UI | Thiết kế mới trong phạm vi này |
| `notification/mute-conversation` | Bật và tắt popup từng cuộc trò chuyện | SC-M07-009 | UI | Thiết kế mới trong phạm vi này |
| `notification/mute-all-chat` | Bật và tắt popup toàn bộ Chat | SC-M07-010 | UI | Thiết kế mới trong phạm vi này |
| `notification/produce-dispatch-notifications` | Tạo, gộp và đẩy thông báo theo kết quả nghiệp vụ | AUT: AUT-M07-001, AUT-M07-002, AUT-M07-003, AUT-M07-006 | Nền | Completion/tái sử dụng có audit |
| `notification/email-queue-job` | Xếp hàng, gửi và retry email | AUT: AUT-M07-004, AUT-M07-005 | Nền | Thiết kế mới trong phạm vi này |

## Bổ sung checklist Thành viên 2 — 07/12/2026

[Hướng dẫn chạy TV2](TV2-README.md) · [Checklist chung TV1/TV2](CHECKLIST.md) · [Manifest TV2](flow-manifest-tv2.json) · [Coverage TV2](coverage-register-tv2.md). 72luồng mới/completion trong6module,7biến thể cũ tái sử dụng,77SC/32AUTprimary đã có mapping. Các số49luồng/tiến độ phía trên và flow-manifest.json vẫn chỉTV1; không tuyên bố toàn bộTV2đãsoạn.

## Topic — Thành viên2,07/12/2026

[Review Topic](topic/REVIEW.md):8/8luồng mới đã có tài liệu và1bản bổ sung Tag, tổng42SVG/24sequence/135E. Catalog mới tích kỹ thuật;7luồng còn DR/NOTE giữ chưa tích. Chưa gen code/runtime; các số49luồng ở phầnTV1 không đổi. Tại cuối lượt Topic còn64/72luồng chưa soạn; tiến độ hiện tại xem Interaction bên dưới.

## Interaction — Thành viên 2, 07/12/2026

[Review Interaction](interaction/REVIEW.md) · [Index năm luồng](interaction/README.md):5/5luồng đã có design.md cuối cùng,9class+13sequence=22SVG;31E/37terminal,52ca IMP dự kiến. Hai query đạt tự review tài liệu, ba luồng còn GAP/NOTE/DR; chưa gen code/runtime. Tại cuối lượt Interaction:13/72luồng đãsoạn,59chưa; tiến độ mới xem Chat bên dưới,49TV1 không đổi.

## Chat — Thành viên 2, 07/12/2026

[Review Chat](chat/REVIEW.md) · [Index14luồng](chat/README.md) · [Contracts dùng chung](chat/CONTRACTS.md):14/14luồng mới/completion códesign.md; thêm1bản rà gửi/thu hồi cũ. Tổng29class+36sequence=65SVG,147E/162terminal,143IMP dự kiến. Hai luồng đạt tài liệu,12còn điểm mở, userreview/runtime riêng. TV2 hiện27/72luồng mới đãsoạn,45chưa;49TV1 và report cũ giữ nguyên.


## Cập nhật Administration — 07/12/2026

Đã viết29 luồng mới/hoàn thiện và4 alignment cho report baseline: [index Administration](administration/README.md), [review](administration/REVIEW.md), [hợp đồng gen code](administration/CONTRACTS.md). Tổng123 SVG (61 class,62 sequence);8 luồng được tick sau tự kiểm tài liệu,21 luồng giữ quyết định nguồn mở. Chưa triển khai runtime, mọi tài liệu chờ người dùng review.

Tiến độ TV2 hiện tại56/72 luồng mới đã có tài liệu,16 luồng chưa viết (AI6,Statistics10);13 đủ điều kiện hoàn tất tài liệu kỹ thuật,43 có quyết định mở. Inventory79 journey/7 legacy không đổi;6 tài liệu alignment bổ sung không tăng số journey. TV1 manifest49 luồng giữ nguyên. Các con số trong phần cập nhật Topic/Interaction/Chat trước đó là snapshot tại thời điểm chạy.


## Cập nhật AI — 07/12/2026

Đã soạn6/6 luồng AI: [index](ai/README.md), [hợp đồng gen code](ai/CONTRACTS.md), [review/GAP](ai/REVIEW.md). Tổng17 SVG gồm7 class diagrams và10 sequence diagrams. Đã kiểm render, authored walkthrough, method/số tham số, link và hash nguồn. Cả6 flow còn quyết định nguồn mở nên giữ [ ] trong checklist; user review pending, runtime false.

Tiến độ TV2 hiện tại62/72 luồng mới đã có tài liệu; còn10 luồng Statistics chưa viết. Có13 luồng đủ điều kiện hoàn tất tài liệu kỹ thuật và49 luồng có quyết định mở. Inventory79 journey/7 legacy và6 tài liệu alignment bổ sung giữ nguyên. Sáu SC-M13-001..006 là supplementary trace, không đổi primary ownership; AUT log003/cache004 thuộc AI, embedding001/002 vẫn Post. Những cập nhật module trước là snapshot lịch sử, không phải tiến độ hiện tại.

## Cập nhật Statistics — 07/12/2026

Đã viết và tự review 10/10 luồng Statistics: 16 class diagrams, 21 sequences, 37 SVG. Xem [index Statistics](statistics/README.md) và [các quyết định còn mở](statistics/REVIEW.md). Mốc hiện tại TV2: 72/72 luồng new/completion đã có tài liệu, 0 luồng chưa viết; 13 luồng có trạng thái verified_documentation và 59 luồng reviewed_with_open_decisions. Inventory vẫn 79 journeys gồm 7 legacy variants; 6 tài liệu alignment không cộng thêm primary journey. Các số đếm ở mục cập nhật trước là lịch sử. Checkbox Statistics giữ mở do GAP/decision chưa chốt; tất cả chờ người dùng review, runtime false.

## Workflow TV1 và TV2 — 07/12/2026

Đã soạn và tự kiểm tĩnh 8/8 nhóm: Account/Content/Group TV1, Topic/Interaction/Chat/Moderation/Reward TV2. Xem [index](workflow/README.md), [CONTRACTS](workflow/CONTRACTS.md), [HANDOFF](workflow/HANDOFF.md), [REVIEW](workflow/REVIEW.md) và [checklist](workflow/CHECKLIST.md). Có42 SVG (15class/27sequence); source GAP và WF-01..07 còn mở, user review pending, runtime false. Đây là lớp tích hợp, không đổi số primary journeys/SC/AUT hoặc đánh hoàn tất Common C1–C6.
