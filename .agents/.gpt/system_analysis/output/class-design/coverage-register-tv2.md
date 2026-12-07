# Coverage thiết kế Thành viên 2

[Vietnamese Doc] — 07/12/2026. Inventory nối theo PLAN002 và source IDs hiện có; **chưa walkthrough đầy đủ E/terminal/GAP**. [Checklist](CHECKLIST.md) · [Hướng dẫn chạy](TV2-README.md) · [Manifest](flow-manifest-tv2.json).

## Scenario chủ trì TV2

| SC | Hành trình nguồn | Module code | Luồng thiết kế/tài liệu có sẵn |
|---|---|---|---|
| [SC-M02-002](../../../../../docs/specs/scenarios/M02/SC-M02.md) | Xem danh sách người theo dõi hoặc đang theo dõi | `interaction` | [interaction/view-follow-lists](interaction/view-follow-lists/design.md) |
| [SC-M02-005](../../../../../docs/specs/scenarios/M02/SC-M02.md) | Lưu bài viết để đọc lại | `interaction` | [interaction/bookmark-unbookmark-post](interaction/bookmark-unbookmark-post/design.md) |
| [SC-M02-006](../../../../../docs/specs/scenarios/M02/SC-M02.md) | Bỏ lưu bài khỏi danh sách cá nhân | `interaction` | [interaction/bookmark-unbookmark-post](interaction/bookmark-unbookmark-post/design.md) |
| [SC-M02-007](../../../../../docs/specs/scenarios/M02/SC-M02.md) | Xem danh sách Bookmark riêng tư của mình | `interaction` | [interaction/view-bookmarks](interaction/view-bookmarks/design.md) |
| [SC-M03-006](../../../../../docs/specs/scenarios/M03/SC-M03.md) | Duyệt bài đang nằm trong hàng chờ Mod hệ thống | `administration` | [administration/review-system-pending-content](administration/review-system-pending-content/) |
| [SC-M05-001](../../../../../docs/specs/scenarios/M05/SC-M05.md) | Gán và chốt Topic cho bài viết của mình | `topic` | [topic/assign-topic-to-own-post](topic/assign-topic-to-own-post/design.md) |
| [SC-M05-002](../../../../../docs/specs/scenarios/M05/SC-M05.md) | Gắn và chốt Tag tự do cho bài viết của mình | `topic` | [topic/assign-freeform-tags](topic/assign-freeform-tags/design.md) |
| [SC-M05-003](../../../../../docs/specs/scenarios/M05/SC-M05.md) | Xem danh mục và nhãn phân loại Topic, Tag | `topic` | [topic/browse-topic-tag-catalog](topic/browse-topic-tag-catalog/design.md) |
| [SC-M05-004](../../../../../docs/specs/scenarios/M05/SC-M05.md) | Thêm Topic mới vào danh mục hệ thống | `topic` | [topic/create-topic](topic/create-topic/design.md) |
| [SC-M05-005](../../../../../docs/specs/scenarios/M05/SC-M05.md) | Gộp Topic nguồn vào Topic đích | `topic` | [topic/merge-topics](topic/merge-topics/design.md) |
| [SC-M05-006](../../../../../docs/specs/scenarios/M05/SC-M05.md) | Xóa Topic không có bài viết ngoài nháp | `topic` | [topic/delete-unused-topic](topic/delete-unused-topic/design.md) |
| [SC-M05-007](../../../../../docs/specs/scenarios/M05/SC-M05.md) | Vô hiệu hóa Tag trong tình huống khủng hoảng | `topic` | [topic/tag-enable-disable](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-008](../../../../../docs/specs/scenarios/M05/SC-M05.md) | Kích hoạt lại Tag đã vô hiệu hóa | `topic` | [topic/tag-enable-disable](../../../../.gemini/system_analysis/output/class-design/M05-tag-enable-disable) |
| [SC-M05-009](../../../../../docs/specs/scenarios/M05/SC-M05.md) | Đổi Topic và Tag trên bài viết của người khác | `topic` | [topic/moderate-post-classification](topic/moderate-post-classification/design.md) |
| [SC-M07-001](../../../../../docs/specs/scenarios/M07/SC-M07.md) | Theo dõi người dùng hoặc Topic | `interaction` | [interaction/follow-unfollow-user-topic](interaction/follow-unfollow-user-topic/design.md) |
| [SC-M07-002](../../../../../docs/specs/scenarios/M07/SC-M07.md) | Bỏ theo dõi người dùng hoặc Topic | `interaction` | [interaction/follow-unfollow-user-topic](interaction/follow-unfollow-user-topic/design.md) |
| [SC-M07-006](../../../../../docs/specs/scenarios/M07/SC-M07.md) | Phản hồi đề xuất làm Mod hoặc Admin | `administration` | [administration/respond-role-proposal](administration/respond-role-proposal/) |
| [SC-M08-001](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Gửi báo cáo vi phạm một đối tượng | `administration` | [administration/submit-violation-report](administration/submit-violation-report/) |
| [SC-M08-002](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Tra cứu hàng chờ và điều tra chi tiết vụ | `administration` | [administration/handle-post-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report) · [administration/handle-comment-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report) · [administration/handle-user-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_user-report) · [administration/handle-group-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report) |
| [SC-M08-003](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Nhận quyền xử lý duy nhất của một vụ | `administration` | [administration/handle-post-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report) · [administration/handle-comment-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report) · [administration/handle-user-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_user-report) · [administration/handle-group-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report) |
| [SC-M08-004](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Giải quyết hoàn chỉnh một vụ báo cáo | `administration` | [administration/handle-post-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report) · [administration/handle-comment-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report) · [administration/handle-user-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_user-report) · [administration/handle-group-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report) |
| [SC-M08-005](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Kết luận một vụ đang giữ | `administration` | [administration/handle-post-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report) · [administration/handle-comment-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report) · [administration/handle-user-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_user-report) · [administration/handle-group-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report) |
| [SC-M08-006](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Xét và quyết định nội dung đang chờ sau AI | `administration` | [administration/review-system-pending-content](administration/review-system-pending-content/) |
| [SC-M08-007](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Ẩn một bài viết hoặc bình luận vi phạm trong vụ | `administration` | [administration/handle-post-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report) · [administration/handle-comment-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report) |
| [SC-M08-008](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Cảnh cáo người vi phạm được xác định trong vụ | `administration` | [administration/handle-post-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report) · [administration/handle-comment-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report) · [administration/handle-user-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_user-report) · [administration/handle-group-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report) |
| [SC-M08-009](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Bỏ một cảnh cáo do AI ra | `administration` | [administration/remove-ai-warning](administration/remove-ai-warning/) |
| [SC-M08-010](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Ban người vi phạm trong vụ theo quyết định con người | `administration` | [administration/handle-post-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_post-report) · [administration/handle-comment-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_comment-report) · [administration/handle-user-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_user-report) · [administration/handle-group-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report) |
| [SC-M08-011](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Gỡ sớm một ban đang hiệu lực | `administration` | [administration/lift-active-ban](administration/lift-active-ban/) |
| [SC-M08-012](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Xem mức cảnh cáo và hạn thử thách được phép | `administration` | [administration/view-warning-probation](administration/view-warning-probation/) |
| [SC-M08-013](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Ẩn nhóm vi phạm và toàn bộ nội dung của nhóm | `administration` | [administration/handle-group-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report) |
| [SC-M08-014](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Khóa hoạt động một nhóm vi phạm | `administration` | [administration/handle-group-report](../../../../.gemini/system_analysis/output/class-design/M08-report-handling/M08_group-report) |
| [SC-M08-015](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Mở khóa nhóm để hoạt động theo quyền thông thường | `administration` | [administration/unlock-moderated-group](administration/unlock-moderated-group/) |
| [SC-M08-016](../../../../../docs/specs/scenarios/M08/SC-M08.md) | Tra cứu nhật ký kiểm duyệt trong phạm vi được phép | `administration` | [administration/view-moderation-log](administration/view-moderation-log/) |
| [SC-M09-001](../../../../../docs/specs/scenarios/M09/SC-M09.md) | Gửi khiếu nại về một lần xử lý của mình | `administration` | [administration/submit-view-own-appeal](administration/submit-view-own-appeal/) |
| [SC-M09-002](../../../../../docs/specs/scenarios/M09/SC-M09.md) | Xem hồ sơ khiếu nại và nội dung liên quan của mình | `administration` | [administration/submit-view-own-appeal](administration/submit-view-own-appeal/) |
| [SC-M09-003](../../../../../docs/specs/scenarios/M09/SC-M09.md) | Tra cứu hàng chờ và căn cứ của một khiếu nại | `administration` | [administration/resolve-post-appeal](administration/resolve-post-appeal/) · [administration/resolve-ai-rejected-post-appeal](administration/resolve-ai-rejected-post-appeal/) · [administration/resolve-warning-appeal](administration/resolve-warning-appeal/) · [administration/resolve-ban-appeal](administration/resolve-ban-appeal/) |
| [SC-M09-004](../../../../../docs/specs/scenarios/M09/SC-M09.md) | Nhận quyền xử lý duy nhất một khiếu nại | `administration` | [administration/resolve-post-appeal](administration/resolve-post-appeal/) · [administration/resolve-ai-rejected-post-appeal](administration/resolve-ai-rejected-post-appeal/) · [administration/resolve-warning-appeal](administration/resolve-warning-appeal/) · [administration/resolve-ban-appeal](administration/resolve-ban-appeal/) |
| [SC-M09-005](../../../../../docs/specs/scenarios/M09/SC-M09.md) | Giải quyết hoàn chỉnh một khiếu nại | `administration` | [administration/resolve-post-appeal](administration/resolve-post-appeal/) · [administration/resolve-ai-rejected-post-appeal](administration/resolve-ai-rejected-post-appeal/) · [administration/resolve-warning-appeal](administration/resolve-warning-appeal/) · [administration/resolve-ban-appeal](administration/resolve-ban-appeal/) |
| [SC-M09-006](../../../../../docs/specs/scenarios/M09/SC-M09.md) | Kết luận một khiếu nại đang giữ và thi hành hệ quả | `administration` | [administration/resolve-post-appeal](administration/resolve-post-appeal/) · [administration/resolve-ai-rejected-post-appeal](administration/resolve-ai-rejected-post-appeal/) · [administration/resolve-warning-appeal](administration/resolve-warning-appeal/) · [administration/resolve-ban-appeal](administration/resolve-ban-appeal/) |
| [SC-M10-001](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Tra cứu người dùng và thao tác quản trị áp dụng | `administration` | [administration/browse-admin-users](administration/browse-admin-users/) |
| [SC-M10-002](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Gửi đề xuất nhận vai trò Mod | `administration` | [administration/propose-mod-admin](administration/propose-mod-admin/) |
| [SC-M10-003](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Gửi đề xuất nhận vai trò Admin | `administration` | [administration/propose-mod-admin](administration/propose-mod-admin/) |
| [SC-M10-004](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Trả lời một đề xuất nhận vai trò của mình | `administration` | [administration/respond-role-proposal](administration/respond-role-proposal/) |
| [SC-M10-005](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Giáng cấp một Mod về User | `administration` | [administration/demote-revoke-roles](administration/demote-revoke-roles/) |
| [SC-M10-006](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Thu hồi vai trò Admin của một Admin khác | `administration` | [administration/demote-revoke-roles](administration/demote-revoke-roles/) |
| [SC-M10-007](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Tự từ chức vai trò sau xác nhận | `administration` | [administration/resign-role](administration/resign-role/) |
| [SC-M10-008](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Điều chỉnh AI tổng hoặc một phạm vi AI riêng | `administration` | [administration/configure-ai-scopes](administration/configure-ai-scopes/) |
| [SC-M10-009](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Bật hoặc tắt chế độ bảo trì | `administration` | [administration/toggle-maintenance](administration/toggle-maintenance/) |
| [SC-M10-010](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Bật hoặc tắt tạm dừng đăng ký mới | `administration` | [administration/toggle-registration](administration/toggle-registration/) |
| [SC-M10-011](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Bật hoặc tắt cờ Group, Chat hoặc Gamification | `administration` | [administration/toggle-feature-flags](administration/toggle-feature-flags/) |
| [SC-M10-012](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Đặt mới hoặc sửa nội dung banner toàn trang | `administration` | [administration/manage-global-banner](administration/manage-global-banner/) |
| [SC-M10-013](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Gỡ banner cho toàn hệ thống | `administration` | [administration/manage-global-banner](administration/manage-global-banner/) |
| [SC-M10-014](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Xem và đóng riêng banner hiện tại | `administration` | [administration/view-dismiss-banner](administration/view-dismiss-banner/) |
| [SC-M10-015](../../../../../docs/specs/scenarios/M10/SC-M10.md) | Tra cứu nhật ký thao tác Admin theo tiêu chí | `administration` | [administration/view-admin-log](administration/view-admin-log/) |
| [SC-M12-002](../../../../../docs/specs/scenarios/M12/SC-M12.md) | Tra cứu bảng xếp hạng theo chu kỳ và Lớp/Khối | `statistics` | [statistics/view-leaderboards](statistics/view-leaderboards/) |
| [SC-M12-003](../../../../../docs/specs/scenarios/M12/SC-M12.md) | Xem điểm và thành tích được công bố qua hồ sơ | `statistics` | [statistics/view-profile-achievements](statistics/view-profile-achievements/) |
| [SC-M13-005](../../../../../docs/specs/scenarios/M13/SC-M13.md) | Lấy gợi ý và hoàn tất lựa chọn Topic cho bản soạn | `topic` | [topic/suggest-and-confirm-topic](topic/suggest-and-confirm-topic/design.md) |
| [SC-M13-007](../../../../../docs/specs/scenarios/M13/SC-M13.md) | Xem căn cứ nhật ký AI trong khiếu nại bài bị tự từ chối | `administration` | [administration/resolve-ai-rejected-post-appeal](administration/resolve-ai-rejected-post-appeal/) |
| [SC-M13-008](../../../../../docs/specs/scenarios/M13/SC-M13.md) | Xem tỷ lệ Topic gợi ý được giữ lại theo khoảng thời gian | `statistics` | [statistics/view-topic-suggestion-quality](statistics/view-topic-suggestion-quality/) |
| [SC-M15-001](../../../../../docs/specs/scenarios/M15/SC-M15.md) | Xem thống kê người dùng | `statistics` | [statistics/user-statistics](statistics/user-statistics/) |
| [SC-M15-002](../../../../../docs/specs/scenarios/M15/SC-M15.md) | Xem thống kê nội dung | `statistics` | [statistics/content-statistics](statistics/content-statistics/) |
| [SC-M15-003](../../../../../docs/specs/scenarios/M15/SC-M15.md) | Xem thống kê kiểm duyệt | `statistics` | [statistics/moderation-statistics](statistics/moderation-statistics/) |
| [SC-M16-001](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Bắt đầu hoặc mở lại trò chuyện 1-1 | `chat` | [chat/open-direct-conversation](chat/open-direct-conversation/design.md) |
| [SC-M16-002](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Xem hộp thư Chat | `chat` | [chat/view-inbox](chat/view-inbox/design.md) |
| [SC-M16-003](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Xem cuộc trò chuyện và lịch sử | `chat` | [chat/read-conversation-history](chat/read-conversation-history/design.md) |
| [SC-M16-004](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Gửi tin nhắn văn bản | `chat` | [chat/send-message](../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_send-message) |
| [SC-M16-005](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Thu hồi tin nhắn của mình | `chat` | [chat/recall-message](../../../../.gemini/system_analysis/output/class-design/M16-messaging/M16_recall-message) |
| [SC-M16-006](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Tạo nhóm chat | `chat` | [chat/create-chat-group](chat/create-chat-group/design.md) |
| [SC-M16-007](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Thêm hoặc đề nghị thêm thành viên | `chat` | [chat/add-propose-chat-members](chat/add-propose-chat-members/design.md) |
| [SC-M16-008](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Lấy link mời nhóm chat | `chat` | [chat/get-chat-invite-link](chat/get-chat-invite-link/design.md) |
| [SC-M16-009](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Xin gia nhập qua link mời | `chat` | [chat/join-chat-by-invite](chat/join-chat-by-invite/design.md) |
| [SC-M16-010](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Duyệt người chờ vào nhóm chat | `chat` | [chat/review-chat-join-requests](chat/review-chat-join-requests/design.md) |
| [SC-M16-011](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Bật hoặc tắt duyệt thành viên mới | `chat` | [chat/change-chat-approval-policy](chat/change-chat-approval-policy/design.md) |
| [SC-M16-012](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Xóa Member khỏi nhóm chat | `chat` | [chat/remove-chat-member](chat/remove-chat-member/design.md) |
| [SC-M16-013](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Đổi tên nhóm chat | `chat` | [chat/rename-chat-group](chat/rename-chat-group/design.md) |
| [SC-M16-014](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Chuyển quyền Admin nhóm chat | `chat` | [chat/transfer-chat-admin](chat/transfer-chat-admin/design.md) |
| [SC-M16-015](../../../../../docs/specs/scenarios/M16/SC-M16.md) | Rời nhóm chat | `chat` | [chat/leave-chat-group](chat/leave-chat-group/design.md) |

## AUT chủ trì TV2

AUT là bước tự động/guard/internal command hoặc job theo source, không tự chuyển tất cả thành cron.

| AUT | Hành vi nguồn | Module code | Luồng chịu trách nhiệm |
|---|---|---|---|
| [AUT-M01-004](../../../../../docs/specs/us/US-M01.md) | Hết hạn ban tạm thời | `administration` | `administration/expire-temporary-bans` |
| [AUT-M02-002](../../../../../docs/specs/us/US-M02.md) | Phản ánh tổng điểm tức thời trên hồ sơ | `statistics` | `statistics/view-profile-achievements` |
| [AUT-M02-003](../../../../../docs/specs/us/US-M02.md) | Xóa bookmark khi nội dung không còn được giữ | `interaction` | [interaction/cleanup-and-transfer-relations](interaction/cleanup-and-transfer-relations/design.md) |
| [AUT-M05-002](../../../../../docs/specs/us/US-M05.md) | Ghi và bảo toàn phản hồi gợi ý | `topic` | `topic/assign-topic-to-own-post`, `topic/suggest-and-confirm-topic` |
| [AUT-M05-003](../../../../../docs/specs/us/US-M05.md) | Ghi nhật ký kiểm duyệt phân loại | `topic` | `topic/create-topic`, `topic/merge-topics`, `topic/delete-unused-topic`, `topic/moderate-post-classification`, `topic/tag-enable-disable` |
| [AUT-M05-004](../../../../../docs/specs/us/US-M05.md) | Đánh dấu gợi ý Topic lỗi thời | `topic` | `topic/suggest-and-confirm-topic` |
| [AUT-M08-001](../../../../../docs/specs/us/US-M08.md) | Tự nhả quyền giữ vụ khi không thao tác | `administration` | `administration/release-idle-claims` |
| [AUT-M08-003](../../../../../docs/specs/us/US-M08.md) | Áp nhánh cảnh cáo trên kết quả AI | `administration` | `administration/apply-ai-sanctions-and-probation` |
| [AUT-M08-004](../../../../../docs/specs/us/US-M08.md) | Đưa mục AI và yêu cầu ban vào vụ | `administration` | `administration/ingest-ai-findings` |
| [AUT-M08-005](../../../../../docs/specs/us/US-M08.md) | Giảm mức khi hết thử thách | `administration` | `administration/apply-ai-sanctions-and-probation` |
| [AUT-M08-006](../../../../../docs/specs/us/US-M08.md) | Ghi nhật ký kiểm duyệt bất biến | `administration` | `administration/handle-post-report`, `administration/handle-comment-report`, `administration/handle-user-report`, `administration/handle-group-report`, `administration/review-system-pending-content`, `administration/remove-ai-warning`, `administration/lift-active-ban`, `administration/unlock-moderated-group`, `administration/resolve-post-appeal`, `administration/resolve-ai-rejected-post-appeal`, `administration/resolve-warning-appeal`, `administration/resolve-ban-appeal` |
| [AUT-M08-007](../../../../../docs/specs/us/US-M08.md) | Phát thông báo đúng người nhận và mức thông tin | `administration` | `administration/handle-post-report`, `administration/handle-comment-report`, `administration/handle-user-report`, `administration/handle-group-report`, `administration/review-system-pending-content`, `administration/remove-ai-warning`, `administration/lift-active-ban`, `administration/unlock-moderated-group` |
| [AUT-M08-008](../../../../../docs/specs/us/US-M08.md) | Kết thúc ban tạm thời đến hạn | `administration` | `administration/expire-temporary-bans` |
| [AUT-M09-001](../../../../../docs/specs/us/US-M09.md) | Tạo thông báo gộp AI từ chối bài và cảnh cáo | `administration` | `administration/ingest-ai-findings` |
| [AUT-M09-002](../../../../../docs/specs/us/US-M09.md) | Tự nhả khiếu nại khi người giữ không thao tác | `administration` | `administration/release-idle-claims` |
| [AUT-M09-003](../../../../../docs/specs/us/US-M09.md) | Phát thông báo kết luận khiếu nại | `administration` | `administration/resolve-post-appeal`, `administration/resolve-ai-rejected-post-appeal`, `administration/resolve-warning-appeal`, `administration/resolve-ban-appeal` |
| [AUT-M10-001](../../../../../docs/specs/us/US-M10.md) | Khởi tạo tài khoản gốc và cấu hình | `administration` | `administration/bootstrap-root-configuration` |
| [AUT-M10-002](../../../../../docs/specs/us/US-M10.md) | Hết hiệu lực đề xuất đúng hạn | `administration` | `administration/propose-mod-admin`, `administration/respond-role-proposal` |
| [AUT-M10-003](../../../../../docs/specs/us/US-M10.md) | Thu hồi vai trò Mod do ban | `administration` | `administration/expire-temporary-bans` |
| [AUT-M10-004](../../../../../docs/specs/us/US-M10.md) | Ghi nhật ký thao tác Admin và thay đổi vai trò | `administration` | `administration/propose-mod-admin`, `administration/respond-role-proposal`, `administration/demote-revoke-roles`, `administration/resign-role`, `administration/configure-ai-scopes`, `administration/toggle-maintenance`, `administration/toggle-registration`, `administration/toggle-feature-flags`, `administration/manage-global-banner` |
| [AUT-M11-004](../../../../../docs/specs/us/US-M11.md) | Tiếp tục bài nhóm sau chấp nhận khiếu nại AI | `administration` | `administration/resolve-ai-rejected-post-appeal` |
| [AUT-M12-001](../../../../../docs/specs/us/US-M12.md) | Trừ hoặc giữ điểm theo nguyên nhân nội dung mất đi | `statistics` | `statistics/apply-reverse-reward-points` |
| [AUT-M12-002](../../../../../docs/specs/us/US-M12.md) | Hoàn điểm bài theo khiếu nại được chấp nhận | `statistics` | `statistics/apply-reverse-reward-points` |
| [AUT-M12-003](../../../../../docs/specs/us/US-M12.md) | Trao huy hiệu theo tổng điểm | `statistics` | `statistics/award-threshold-badges` |
| [AUT-M12-004](../../../../../docs/specs/us/US-M12.md) | Tính bảng toàn thời gian mỗi 60 phút | `statistics` | `statistics/refresh-all-time-ranking` |
| [AUT-M12-005](../../../../../docs/specs/us/US-M12.md) | Chốt tuần, tháng và trao Ngôi sao tuần | `statistics` | `statistics/close-period-award-weekly-star` |
| [AUT-M12-006](../../../../../docs/specs/us/US-M12.md) | Phát sự kiện thông báo upvote và thành tích | `statistics` | `statistics/apply-reverse-reward-points` |
| [AUT-M13-003](../../../../../docs/specs/us/US-M13.md) | Ghi nhật ký quyết định AI theo lời gọi | `ai` | `ai/record-ai-decision-log` |
| [AUT-M13-004](../../../../../docs/specs/us/US-M13.md) | Bỏ tóm tắt hết hạn hoặc lỗi thời | `ai` | `ai/summarize-and-invalidate-cache` |
| [AUT-M16-001](../../../../../docs/specs/us/US-M16.md) | Xử lý Admin nhóm chat không thể khôi phục | `chat` | [chat/recover-unavailable-chat-admin](chat/recover-unavailable-chat-admin/design.md) |
| [AUT-M16-002](../../../../../docs/specs/us/US-M16.md) | Giao và cập nhật tin/receipt thời gian thực | `chat` | [chat/read-conversation-history](chat/read-conversation-history/design.md), `chat/send-message`, `chat/recall-message` |
| [AUT-M16-003](../../../../../docs/specs/us/US-M16.md) | Ghi nhận đọc theo trạng thái cửa sổ và vị trí | `chat` | [chat/read-conversation-history](chat/read-conversation-history/design.md), `chat/send-message` |

## Phần phối hợp không chuyển ownership

Các SC của TV1 được ghi supplementary trong manifest (ví dụ AI embedding/tóm tắt, upvote→Reward, Topicmerge→Interaction). Không cộng lại vào77SC. AUT của TV1 như embedding/backfill, Notification popup/email/cleanupmute, Accountcleanup và Trending giữ owner cũ; TV2 cung cấp internal ports và owner writes, không tạo job thứhai. RULE chi tiết phải đọc từ US tương ứng và PhụlụcC PLAN002 ở từng lượt thiết kế.

## Walkthrough Topic hoàn tất ở mức tài liệu — 07/12/2026

8luồng mới đã trace122E/121terminal; Tag007/008 bổ sung13E/15terminal tại [Tag contract alignment](topic/tag-contract-alignment/design.md). Tổng135E/136terminal,3AUTTopic đã nối. [Review và các DR/NOTE](topic/REVIEW.md); các module TV2 ngoài Topic/Interaction/Chat vẫn inventory/fullwalkthroughpending. AUT-M05-001 Trending tiếp tục DiscoveryTV1.

## Walkthrough Interaction hoàn tất ở mức tài liệu — 07/12/2026

Đã nối6SC primary (M02-002/005/006/007, M07-001/002), trace đủ31E/37terminal và AUT-M02-003. Năm design.md có22SVG/13sequence,52IMP dự kiến chưa chạy runtime. [Review Interaction](interaction/REVIEW.md) và checklist ghi riêng trạng thái tài liệu/user review/runtime.

Supplementary lifecycle: SC-M05-005 merge, SC-M05-006 deleteTopic; SC-M01-022 **chỉ temporary deactivation/no-cleanup**. Xóa User vĩnh viễn căn cứ FR-M01-12.08/AUT-M01-002 thuộc User TV1, không chuyển primaryownership. Ba điểm mở GAP-SC-M07-002, NOTE-M02-04 và DR-TOPIC-CATALOG-GUARD chưa tự đóng. Các số77SC/32AUT primary và72luồng mới TV2 giữ nguyên; hiện13đãsoạn,59chưa.

## Walkthrough Chat hoàn tất ở mức tài liệu — 07/12/2026

14luồng mới/completion trace120E/133terminal. Hai SC đại diện004/005 có [bản rà ADR](chat/messaging-contract-alignment/design.md):27E/29terminal. Tổng15SC/147E/162terminal và3AUT giữ đúng ownership,65SVG/36sequence,143IMP dự kiến chưa chạy runtime. [Review Chat](chat/REVIEW.md) liệt kê6GAP nguồn, proposedroute/ownerports và trạngthái từngluồng. Không cộng alignment thànhjourney mới hoặc chuyển Notification popup/mute/badge khỏiTV1. TV2 tổng27/72luồng đãsoạn,45chưa; số77SC/32AUT primary không đổi.


## Cập nhật Administration — 07/12/2026

Đã viết29 luồng mới/hoàn thiện và4 alignment cho report baseline: [index Administration](administration/README.md), [review](administration/REVIEW.md), [hợp đồng gen code](administration/CONTRACTS.md). Tổng123 SVG (61 class,62 sequence);8 luồng được tick sau tự kiểm tài liệu,21 luồng giữ quyết định nguồn mở. Chưa triển khai runtime, mọi tài liệu chờ người dùng review.

Tiến độ TV2 hiện tại56/72 luồng mới đã có tài liệu,16 luồng chưa viết (AI6,Statistics10);13 đủ điều kiện hoàn tất tài liệu kỹ thuật,43 có quyết định mở. Inventory79 journey/7 legacy không đổi;6 tài liệu alignment bổ sung không tăng số journey. TV1 manifest49 luồng giữ nguyên. Các con số trong phần cập nhật Topic/Interaction/Chat trước đó là snapshot tại thời điểm chạy.


## Cập nhật AI — 07/12/2026

Đã soạn6/6 luồng AI: [index](ai/README.md), [hợp đồng gen code](ai/CONTRACTS.md), [review/GAP](ai/REVIEW.md). Tổng17 SVG gồm7 class diagrams và10 sequence diagrams. Đã kiểm render, authored walkthrough, method/số tham số, link và hash nguồn. Cả6 flow còn quyết định nguồn mở nên giữ [ ] trong checklist; user review pending, runtime false.

Tiến độ TV2 hiện tại62/72 luồng mới đã có tài liệu; còn10 luồng Statistics chưa viết. Có13 luồng đủ điều kiện hoàn tất tài liệu kỹ thuật và49 luồng có quyết định mở. Inventory79 journey/7 legacy và6 tài liệu alignment bổ sung giữ nguyên. Sáu SC-M13-001..006 là supplementary trace, không đổi primary ownership; AUT log003/cache004 thuộc AI, embedding001/002 vẫn Post. Những cập nhật module trước là snapshot lịch sử, không phải tiến độ hiện tại.

## Cập nhật Statistics — 07/12/2026

Đã viết và tự review 10/10 luồng Statistics: 16 class diagrams, 21 sequences, 37 SVG. Xem [index Statistics](statistics/README.md) và [các quyết định còn mở](statistics/REVIEW.md). Mốc hiện tại TV2: 72/72 luồng new/completion đã có tài liệu, 0 luồng chưa viết; 13 luồng có trạng thái verified_documentation và 59 luồng reviewed_with_open_decisions. Inventory vẫn 79 journeys gồm 7 legacy variants; 6 tài liệu alignment không cộng thêm primary journey. Các số đếm ở mục cập nhật trước là lịch sử. Checkbox Statistics giữ mở do GAP/decision chưa chốt; tất cả chờ người dùng review, runtime false.
