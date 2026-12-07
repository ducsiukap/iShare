# Review bộ thiết kế Group — Thành viên 1

[Vietnamese Doc] — 07/12/2026. Đã soạn và tự kiểm tra **15/15 hành trình** trong checklist; chờ người dùng review. Một `design.md` cho mỗi hành trình, không tạo bộ ba tài liệu báo cáo. Chưa triển khai application code hoặc chạy runtime.

## 1. Kết quả và phạm vi nguồn

Đọc FR-M11 v1.3 (Đã chốt), US-M11/SC-M11 (Chờ duyệt), ARCH v0.11, ADR001/003, PLAN002, CD/DB CODE, entity source, screen inventory/routes/UI Kit và artboard. Áp dụng [designing-class-diagrams](../../../../../../.agent-instructions/skills/designing-class-diagrams/SKILL.md), dùng mẫu đại diện để kiểm mức chi tiết. Source là bằng chứng nghiệp vụ, không phải lệnh yêu cầu phát sinh ngoài phạm vi.

15 tài liệu mới ánh xạ **21 SC**:001–017,019–022. Không bằng số nhánh: đã trace **222 E**, đối chiếu **236 terminal postcondition rows**, và thiết kế **126 ca nghiệm thu dự kiến**. **30 class diagram + 36 sequence = 66 SVG**. Tất cả flow có client/server class và client/server sequence; flow có tự động hóa thêm server sequence khi cần.

SC-M11-018 (đăng bài vào nhóm) đã thuộc tài liệu báo cáo, giữ [thiết kế đại diện](../../../../../.gemini/system_analysis/output/class-design/M03-create-and-publish-post/M03_group-post/detail.md), không sinh lại. Bộ đó vẫn cần rà tương thích ARCH/ADR/SPI/version; tái sử dụng không có nghĩa đã chứng nhận mọi nhánh hiện hành. Vì vậy tổng nguồn M11 có22 SC nhưng lần này chỉ thêm15 tài liệu cho21 SC còn lại. AUT không bị bỏ vì không có trang riêng.

| # | Tài liệu cuối | SC-M11 | AUT-M11 | Class / sequence | E / terminal | IMP |
|---|---|---|---|---|---|---|
| 1 | [Tạo nhóm và trở thành Owner](create-group/design.md) | 001 | — | 2 / 2 | 10 / 8 | 8 |
| 2 | [Sửa thông tin và cài đặt nhóm](edit-group/design.md) | 002 | 001 | 2 / 2 | 17 / 15 | 8 |
| 3 | [Xóa mềm nhóm](delete-group/design.md) | 003 | — | 2 / 2 | 8 / 9 | 7 |
| 4 | [Xem danh sách nhóm](browse-groups/design.md) | 004 | — | 2 / 2 | 3 / 4 | 7 |
| 5 | [Xem trang và nội dung nhóm theo quyền](view-group/design.md) | 005 | 006 | 2 / 4 | 17 / 18 | 8 |
| 6 | [Xem danh sách thành viên và vai trò](view-members/design.md) | 006 | — | 2 / 2 | 7 / 8 | 7 |
| 7 | [Gia nhập hoặc rút yêu cầu đang chờ](join-withdraw-group/design.md) | 007, 008 | 005 | 2 / 2 | 20 / 22 | 9 |
| 8 | [Mời và vào nhóm qua link](invite-to-group/design.md) | 009 | 005 | 2 / 3 | 10 / 11 | 8 |
| 9 | [Duyệt hoặc từ chối yêu cầu gia nhập](review-join-requests/design.md) | 010 | 005 | 2 / 2 | 12 / 13 | 8 |
| 10 | [Chặn, xem và bỏ chặn yêu cầu gia nhập](manage-join-blocks/design.md) | 011, 012, 013 | — | 2 / 2 | 25 / 27 | 9 |
| 11 | [Bổ nhiệm và giáng Group Mod](manage-group-moderators/design.md) | 014, 015 | 005 | 2 / 2 | 19 / 21 | 7 |
| 12 | [Kick thành viên](kick-member/design.md) | 016 | 005 | 2 / 2 | 14 / 15 | 8 |
| 13 | [Rời nhóm và kế nhiệm Owner](leave-and-succeed-owner/design.md) | 017 | 002, 005 | 2 / 3 | 10 / 11 | 10 |
| 14 | [Hàng chờ, nhận và duyệt bài nhóm](review-group-posts/design.md) | 019, 020, 021 | 003, 004, 005 | 2 / 4 | 37 / 40 | 12 |
| 15 | [Gỡ bài hoặc bình luận theo quyền nhóm](remove-group-content/design.md) | 022 | 005 | 2 / 2 | 13 / 14 | 10 |

## 2. Nội dung mỗi tài liệu

Mỗi tài liệu có nguồn và snapshot hash; main/exception/terminal trace; boundary/control→operation; FE visible/hidden state và typed model; BE controller, service interface/implementation, repository theo owner và entity; HTTP/input/output/error/query; transition/transaction/rollback/concurrency; Mermaid editable và SVG; diễn giải từng message authored; acceptance cases và quyết định còn mở. SVG là tài sản kèm theo, không tính thành tài liệu nghiệp vụ độc lập.

`group` sở hữu Group/Member/JoinRequest/JoinBlock. Bài/bình luận thuộc `post`, notification thuộc `notification`, phiên/User thuộc `user`. Group gọi PostQueryService/PostModerationService, Post khai báo SPI GroupPostPolicy để Group cài đặt; không tạo vòng service, không truy repository xuyên owner. ADMIN chỉ miễn feature GroupOFF ở user entry; không tự có GroupRole, vượt Private/LOCKED/quota. Internal GroupPostPolicyImpl/applyModeration/OwnerSuccessionService không gate feature Group.

## 3. Sáu tự động hóa có địa chỉ thiết kế

| AUT | Thiết kế và điểm thực hiện |
|---|---|
| AUT-M11-001 | [edit-group](edit-group/design.md): settings trở thành instant-join nhận **toàn bộ** PENDING, membership và notices cùng transaction; không xả Post queue. |
| AUT-M11-002 | [leave-and-succeed-owner](leave-and-succeed-owner/design.md): Owner unavailable qua Account/M08 workflow; ưu tiên Mod theo appointment hiện tại rồi Member theo joinedAt; old Owner ở lại Member; chỉ Owner thì soft-delete. Chạy khi OFF/LOCKED; tie/candidate state còn GAP001. |
| AUT-M11-003 | [review-group-posts](review-group-posts/design.md): Post owner job nhả lease sau30 phút; exact deadline đã hết quyền dù job trễ, không tự publish/reject. |
| AUT-M11-004 | [review-group-posts](review-group-posts/design.md): accepted AI-reject appeal đúng rejection cycle và chưa resubmit → clean Group gate, không AI quét lại hoặc ghi đè lần gửi mới. |
| AUT-M11-005 | Các workflow có notice: invite, new join request, approval, Mod appointment, kick, Owner transfer, content removal. Required DB notice cùng transaction; SSE sau commit. Không tự thêm notice reject/demote/instant-join hoặc email. |
| AUT-M11-006 | [view-group](view-group/design.md), sequence apply-moderation: M08 xác minh case/decision; Group owner chỉ áp NORMAL/LOCKED/HIDDEN, giữ privacy/graph/points, không unhide HIDDEN. |

## 4. Quyết định kỹ thuật phải review trước gen code hoàn chỉnh

### DR-GROUP-MEMBERSHIP-LIFECYCLE — phụ thuộc chung cả bộ

Đã xác minh `Post.groupHolder` là FK đến GroupMember, trong khi source GroupMember chưa có leftAt. Hard-delete row khi kick/rời có thể lỗi FK; tự xóa holder sớm lại chưa được GAP006 cho phép. Đề xuất thêm leftAt nullable để lưu membership lịch sử, current=leftAt NULL. Rejoin tạo row mới và joinedAt mới, không hồi thâm niên cũ.

Migration cần thay unique membership vô điều kiện (nếu đang có) bằng partial unique(current group,user); unique current Owner cũng chỉ current. Backfill membership hiện tại leftAt=NULL; không tạo lịch sử không có bằng chứng. Cập nhật đồng bộ role/count/list/Private/join/autoaccept/notification recipients/GroupPostPolicy/succession. Holder FK giữ historical row cho tới release hợp lệ; historical membership không cấp quyền hiện hành. Constructor source vẫn năm tham số; domain factory khởi tạo leftAt=null. Cần rà entity helper và query SQL thật khi code.

Hai hướng thay thế: hard-delete+clear holder giảm schema nhưng tự thêm hành vi nhả sớm chưa có nguồn; chuyển holder FK sang User hoặc snapshot tránh lịch sử membership nhưng đổi mô hình holder và cần xác định lại semantics. leftAt giữ FK và ranh giới quyền rõ hơn, đổi lại phải sửa toàn bộ consumer. **Chưa tự coi migration được duyệt**, nên15 mục Group vẫn chưa tích hoàn tất mặc dù đã có đủ tài liệu và self-review.

### DR-GROUP-QUEUE-VERSION — review/resubmit và lease

Source Post đã có groupHolder/lastHolderActionAt/isAwaitingGroupReview nhưng chưa có groupReviewVersion/groupHoldVersion. Đề xuất reviewVersion tăng khi enqueue/resubmit/payload review đổi, holdVersion tăng khi claim/release/terminal. Quyết định cần đúng cả hai, current holder/role và deadline. UI gửi explicit POST open để chỉ hành vi mở detail của holder mới renew; list/reader khác không renew. Mọi enqueue/edit/retry path của bộ Post phải tăng version cùng transaction.

Chỉ holderId+timestamp không phân biệt đầy đủ tab cũ của cùng actor sau reclaim/resubmit. Dùng updatedAt ít cột hơn nhưng metadata khác cũng đổi nó và không biểu đạt rõ hai cycle. Hai version tốn migration/consumer integration, đổi lại fencing rõ. Không thêm queue table/broker/Redis chỉ để thực hiện phần này.

### Chuyển Owner và atomicity

Với partial unique Owner, phải demote Owner cũ rồi flush, promote successor rồi flush, cuối cùng mới đánh dấu người cũ departed khi tự nguyện. Commit giữ đúng một Owner cho nhóm còn hoạt động; trạng thái trung gian không xuất ra bên ngoài. Tự kế nhiệm khác tự rời: Owner cũ còn current Member. Không dùng creator làm Owner hiện tại hoặc đổi creator khiến quota5/24h sai.

Required writes qua các owner service cùng một transaction proxy/TransactionTemplate; lỗi persist notice rollback transition, SSE sau commit. SQL lock User IDs tăng→Group→children→Post/Comment; preplan scalar IDs và recheck, không lấy User ID nhỏ hơn sau khi đã giữ User khác. Provider/AI/storage ngoài write lock. Đây là đề xuất theo ADR003, không tự đóng GAP007 của nguồn.

## 5. Source GAP giữ nguyên trạng thái

| GAP nguồn | Căn cứ | Nội dung | Phạm vi | blocking | status | resolution |
|---|---|---|---|---|---|---|
| GAP-SC-M11-001 | NOTE-M11-01; FR-M11-11.01, FR-M11-11.02, BR-M11-26 | AUT002: hòa thời điểm bổ nhiệm/tham gia hoặc trạng thái tài khoản ứng viên kế nhiệm chưa chốt. Chỉ minh họa ứng viên có mốc khác nhau; không tự tie-break/lọc ACTIVE. Chặn đúng trường hợp ứng viên chưa xác định. | AUT002 / kế nhiệm Owner | yes | open | - |
| GAP-SC-M11-002 | NOTE-M11-02; FR-M11-01.08, FR-M11-01.09, FR-M11-02.11, BR-M11-31, BR-M11-08 | SC001/002/007/010: đơn vị Unicode/trim, độ dài câu hỏi/câu trả lời và phiên bản câu hỏi sau sửa chưa chốt. Biên dùng ASCII100/101 và500/501, không tự trim/chặn dài câu hỏi/snapshot câu cũ. | SC-M11-001, SC-M11-002, SC-M11-007, SC-M11-010 | yes | open | - |
| GAP-SC-M11-003 | NOTE-M11-03; BR-M11-05, FR-M11-14.08, FR-M11-14.01 | SC022: dùng quyền nhóm gỡ chính nội dung mình chưa rõ. Không tạo nhánh cho/chặn giả; quyền sửa/xóa của tác giả vẫn theo M03/M04, không đồng nghĩa gỡ nhóm. | SC-M11-022 | yes | open | - |
| GAP-SC-M11-004 | NOTE-M11-04, UC-M11-008/A2, UC-M11-011/A1, FR-M11-04.10, FR-M11-07.04, FR-M11-16.07, BR-M11-28, BR-M11-36 | Phạm vi rút yêu cầu và đọc danh sách chặn khi nhóm Bị khóa. | SC-M11-008/E6, SC-M11-012/E8, SC-M11-013/E8 | no | resolved | US-M11 revision 2.3 làm rõ quyền rút yêu cầu đang chờ của chính người gửi và quyền đọc danh sách của người có thẩm quyền. Điều kiện cờ, quyền đọc và giới hạn bỏ chặn tiếp tục áp dụng. |
| GAP-SC-M11-005 | NOTE-M11-05; FR-M11-17.01, FR-M11-17.07, FR-M11-17.08, BR-M11-29 | SC004/UC024: câu chặn mọi thao tác so với vẫn hiện danh sách/lối vào. Áp dòng cụ thể17.07: liệt kê còn theo quyền, mở/tương tác bị chặn với người không ADMIN. Không chặn phần đã rõ; cần xác nhận cách diễn đạt nguồn, không coi list là mởPrivate. | SC-M11-004, UC-M11-024 | no | open | - |
| GAP-SC-M11-006 | NOTE-M11-06; FR-M11-02.05, FR-M11-02.15, FR-M11-13.14, BR-M11-20, BR-M11-39, BR-M11-40, BR-M03-46 | SC018/020/021, AUT003/004: nhóm/Owner/role thay đổi giữa lúc AI/duyệt/khiếu nại chờ, Group Mod có bài chờ rồi thànhOwner, mất role holder chưa đủ hợp đồng. Kiểm quyền hiện tại, không tự nhả sớm/chuyển queue/xả bài; giữ ngoại lệ đã gửi lại không ghi đè. | SC-M11-018, SC-M11-020, SC-M11-021, AUT003/004 | yes | open | - |
| GAP-SC-M11-007 | NOTE-M11-07; FR-M11-10.04, FR-M11-02.14, FR-M11-15.01, BR-M11-37 | SC002/003/017 và các nhánh phát sự kiện: giao dịch/thất bại/thứ tự phát, chấp nhận hàng loạt/đồng thời chưa chốt. Giữ thứ tự chuyển Owner trước khi đưa người cũ ra theo nguồn, không bịa atomicity/rollback/retry/outbox/thông báo lỗi. | SC-M11-002, SC-M11-003, SC-M11-017 | yes | open | - |
| GAP-SC-M11-008 | NOTE-M11-08; BR-M11-33, BR-M11-40, FR-M03-06.01, FR-M03-07.02, FR-M09-06.04, FR-M09-06.05 | SC005/AUT004: giao tiếp Private trong ngữ cảnh xét khiếu nại M09 chưa có mô tả tương ứng đủ rõ ở M11. Giữ quyền ngữ cảnh owner M09/M03/M08, không biến cấm mở trang thường thành cấm xét hợp lệ hoặc tự cho xem toàn Private. | SC-M11-005, AUT004 | yes | open | - |

GAP004 đã resolved bởi US revision2.3: own-withdraw và authorized block-list read được phép khi LOCKED, không suy thành unblock write được phép. GAP005 còn wording open nhưng nonblocking, directory áp dòng cụ thể17.07. GAP001/002/003/006/007/008 còn cần quyết định đúng phạm vi. Không trả HTTP đoán mò cho self-removal hoặc tie kế nhiệm rồi coi đó là nghiệp vụ đã chốt.

## 6. Thứ tự bàn giao để triển khai

1. Review baseline membership/queue schema và các GAP trên; chốt format/Unicode/question và case intersections trước khi triển khai nhánh chịu ảnh hưởng.
2. Viết migration cùng domain factories/current queries và service ports; Group create/read/settings/join/member/block/role/departure phải dùng cùng baseline. Không ghép hai bản schema khác nhau giữa các tài liệu.
3. Tích hợp User AccountStatusWorkflow với OwnerSuccessionService, cập nhật hợp đồng cũ tại User bằng một thay đổi có review; không tự chạy đồng thời hai thuật toán kế nhiệm.
4. Rà Post đại diện/consumer GroupPostPolicy, publication notices và marker embedding; ContentPublicationService là một owner ghi POST_PUBLISHED, Group queue không ghi lại lần hai. Bổ sung version vào tất cả enqueue/resubmit/payload-change paths.
5. Notification owner triển khai đúng enum và FK target, transaction receipt/after-commit SSE; không có generic event bus thay required writes. M08 owner cung cấp verified case/decision, không cho client tự khai grant.
6. Chạy các IMP cases của từng flow với PostgreSQL thật, gồm unique/locks/concurrency/rollback/Private/anonymous và stale-tab. Kiểm runtime theo yêu cầu code, không coi audit tài liệu là runtime pass.

## 7. Bằng chứng tự kiểm tra

- Dựng/check 66 Mermaid và SVG với tool skill; có nền trắng, ảnh preview trên nền tối. 36 sequence có diễn giải authored kiểm đúng message1..N.
- Local links, source SHA-256 và operation gọi trong sequence so với lớp đã audit; không có broken link/source drift/method thiếu trong các sơ đồ đã khai báo. Kiểm này không thay Java compiler/runtime hoặc chứng minh toàn bộ nghiệp vụ đã được người dùng duyệt.
- 222 E/236 terminal source rows; 126 ca IMP dự kiến, chưa chạy runtime. Tất cả15 luồng user review pending; schema/GAP được giữ riêng với technical self-review.
- [Checklist tổng](../CHECKLIST.md), [manifest](../flow-manifest.json), [coverage register](../coverage-register.md). Các bundle User/Post được giữ nguyên.
