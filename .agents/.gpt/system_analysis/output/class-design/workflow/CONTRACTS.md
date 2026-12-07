# Workflow — hợp đồng điều phối của TV1 và TV2

[Vietnamese Doc] — 07/12/2026. Thiết kế phục vụ gen code, không sửa yêu cầu hoặc triển khai application. Scope là 8 workflow theo PLAN-002 §5.2, không bao gồm việc làm lại Common C1–C6.

## Ownership và cấu trúc gen

TV1 chủ trì Account, Content, Group. TV2 chủ trì Topic, Interaction, Chat, Moderation, Reward. Người còn lại implement owner ports và review tích hợp. Package workflow chưa tồn tại trong source khi rà soát; phải tạo controller, service.interfaces, service.impl và transaction beans theo ARCH. Workflow không có bảng hoặc repository riêng; DTO điều phối đặt ở workflow.dto, chỉ khi cần mang nhiều giá trị sang bước sau. Domain module không import workflow. Job/controller có thể gọi cùng interface điều phối; domain service tầng thấp không gọi ngược coordinator.

Đặt orchestration trong workflow, invariant/query/write trong module sở hữu. Không lặp một transaction cho từng owner. Không inject foreign repository, query bảng ngoài owner hoặc dùng association entity để sửa dữ liệu của owner khác. Interface/impl trong sơ đồ là hợp đồng cần implement, không bằng chứng skeleton đã có method. Service implementation chi tiết và entity constructors nằm trong design canonical của module; workflow nhận projection/ref/outcome, không xây User/Post/Notification trực tiếp.

## Transaction và commit

Một HTTP command là một đơn vị commit; một tick job không giữ transaction toàn bộ bảng. Coordinator không transactional gọi bean transaction riêng qua Spring proxy, transaction unit gọi owner services propagation REQUIRED cùng datasource. Không REQUIRES_NEW cho required Notification, điểm, cleanup, warning, email history hoặc inverse appeal. Không nuốt lỗi rồi trả success. Result từ transaction unit chỉ trở thành committed envelope sau proxy commit thành công. Flush không phải commit. Controller map HTTP sau proxy; đây là nơi phân biệt lỗi không ghi dữ liệu với non-2xx có ghi dữ liệu.

Committed envelope nội bộ gồm outcome typed, status đề xuất, delivery references tối thiểu và affected resource keys. Không serialize envelope này trực tiếp. Public ApiResponse giữ code số bằng HTTP, message và data; data.errors là lỗi field, data.reason chỉ dùng khi schema command đã định nghĩa. BAN_REQUIRED có thể commit ban-request rồi trả 409; lazy proposal expiry có thể commit EXPIRED rồi trả 409. Không throw rollback exception sau ghi bắt buộc của hai nhánh này. Các rejection validation/permission/stale claim thông thường không ghi dữ liệu.

AI, SMTP và Cloudinary không nằm trong write transaction. Scan gồm claim/snapshot bền → call AI ngoài transaction → apply qua proxy với version/state fence. Retry budget có một owner theo AI CONTRACTS; không nhân retry ở SDK, workflow và cron. Email queue row được ghi cùng nghiệp vụ khi bắt buộc; worker gửi SMTP sau commit. Lifecycle asset cleanup plan thuộc User, không tạo bảng workflow/outbox; cơ chế retry cleanup ngoài DB còn proposal của User.

## Lock protocol và phân loại failure

Preflight chỉ lập plan IDs/current revision, không là quyền commit. Owner recheck dưới lock, mọi User cần viết khóa theo ID tăng dần trước content/group/conversation và case/appeal/sanction rows. Đọc lại tập cần khóa; thay đổi tập thì rollback/refetch/replan, không lấy User lock muộn sau target. Topic catalog guard là ngoại lệ đã thiết kế: exclusive try-lock fail-fast, không chờ tạo vòng Post→guard; mọi Post classification writer phải dùng protocol tương ứng. SELECT FOR UPDATE không khóa được row chưa có; pair/period/catalog cần stable owner key hoặc constraint đúng.

Không tuyên bố một thứ tự tuyến tính đơn giản đã loại mọi deadlock: Topic guard, Group succession, multi-measure appeal, Notification FK và batch fanout cần kiểm PostgreSQL thật. Lock timeout/deadlock là lỗi command chưa commit; không tự replay mutation unknown từ FE. Idempotency theo action identity hiện có hoặc proposed receipt riêng của owner, không tạo một workflow eventId bắt buộc cho mọi endpoint.

## Notification và realtime

Required Notification/email/history được prepare trong transaction, SSE/ChatRealtime/provider delivery sau commit. Coordinator bắt lỗi dispatch riêng, ghi log an toàn; dispatch thất bại không đổi committed outcome thành rollback hoặc khuyến khích FE replay POST. Không @Async, eventbus, broker, outbox, durable SSE replay hoặc stream thứ hai. Shared SSE của TV1 là transport; workflow chỉ cung cấp typed event theo registry Notification/Chat. Tải lại dữ liệu owner qua HTTP là phục hồi khi mất sự kiện.

Follow chỉ thông báo lần đầu trong đời cho cặp người dùng, không mỗi re-follow; Topic follow không thông báo. Upvote chỉ một pipeline batching 5 phút, Badge mới mỗi cái một in-app notice, không milestone notice thứ hai. Chat không tạo bell/email history cho từng tin; mute chỉ điều khiển popup, không chặn message delivery hoặc unread-conversation count. Leave/kick phải clear mute riêng nhóm trong transaction. Recheck current recipient access trước private dispatch, ưu tiên minimal invalidation; dữ liệu đã gửi trước revoke không thể thu hồi.

## Ánh xạ tên từ thiết kế cũ sang entry thống nhất

| Tên trong tài liệu hiện có | Cách gộp khi gen |
|---|---|
| AccountLifecycleWorkflow, GroupLeaveWorkflow, GroupSettingsWorkflow | Method/transaction helper dưới AccountWorkflowService hoặc GroupWorkflowService; chỉ một handler/lệnh, không thêm endpoint alias |
| ContentWriteWorkflow, UpvoteWorkflow, GroupQueueWorkflow | ContentWorkflowService hoặc GroupWorkflowService theo PLAN-002; publication effects là helper workflow dùng chung, không Group domain import Content workflow |
| StatisticsService.applyUpvoteDelta | Facade compatibility delegate PointsService.applyVote + BadgeService.checkThresholds từ Statistics design; chỉ một lần ghi điểm và một lần check badge |
| InteractionErasureService, BookmarkCleanupService, InteractionLifecycleService | Một bộ owner commands của Interaction; facade alias delegate, không chạy cả facade và implementation như hai cleanup |
| InteractionTopicService.transferFollows / FollowService.moveTopicFollows | Cùng một owner operation transfer/dedup; tên adapter chọn khi gen, không nhân đôi mutation |
| FollowWorkflow / TopicWorkflow | Method thuộc InteractionWorkflowService / TopicWorkflowService, giữ input/result của canonical design |
| RewardWorkflow và LeaderboardCloseWorkflow | Points/badge helper dùng bởi Content/Moderation; RewardWorkflowService chỉ chủ trì scheduler close/refresh theo PLAN. Không Content→Reward workflow→Content tạo vòng coordinator |
| Notification.recordEarnedBadges, recordOwnerTransferred, passwordChanged | Typed adapter tới NotificationService.create/owner-specific facade, event whitelist và transaction theo Notification canonical; không tạo một bảng notification khác |

## HTTP handler và DTO

Giữ URL hiện có trong từng design; không prefix /workflow. Khi chuyển handler sang workflow.controller phải gỡ mapping cũ khỏi controller owner, không đăng ký hai lần. Read thuần vẫn ở owner. Chat PATCH /conversations/{id} là một union handler rename hoặc approval, không hai mappings. Account profile/rewards read không bắt buộc chuyển vào mutation controller. Reward job không có HTTP mới. Không đưa actorId, role, root, recipient list hoặc audit disposition từ body vào trusted context.

Record chung: ActorContext lấy từ principal/current User; ResourceKey(kind,id); LockPlan là danh sách IDs/version của owner, immutable và không là grant; DeliveryRefs là Notification IDs/Chat event reference tối thiểu; CommittedResult<T> là internal outcome + delivery refs + response status. Public typed payload giữ schema owner, không field state generic thay toàn bộ DTO trong production. Boundary class generic trong client diagram là cách nhìn tích hợp các feature sẵn có, không yêu cầu tạo component hoặc api.submit generic.

## Source conflict và quyết định mở

- WF-01: ARCH §8.3 nói cập nhật điểm khi bật Gamification. FR-M12-08 và Statistics design giữ cộng/trừ/hoàn và badge khi cờ tắt; chỉ access/gamification UI bị gate theo actor. Theo FR, cần đồng bộ ví dụ ARCH; chưa sửa nguồn.
- WF-02: Bảng lịch ARCH §5.20 có ngày/giờ cho lifecycle và sanction, trong khi canonical User/Administration đã dùng deadline-aware tick. Dùng deadline nguồn và schedule tại design tương ứng như proposal, không tự coi lịch vận hành đã phê duyệt. Đúng hạn không phụ thuộc việc cron đã dọn row.
- WF-03: Canonical receipt RewardOperation đối chiếu Post vote-history trước gen schema. Không hai ledger tính cùng một delta.
- WF-04: Canonical names và owner ports cần được cả hai người nghiệm thu khi implement; source không có workflow hoặc full use-case services.
- WF-05: Required fanout lớn (publication/followers, succession, awards, Topic merge) giữ atomicity theo nguồn nhưng có thể giữ lock lâu. Batch query không đồng nghĩa batch commit. Phải đo và review thay đổi kiến trúc nếu vượt budget.
- WF-06: Chính sách audit phải liệt kê theo command. Admin/Moderation command có audit required theo design thì lỗi rollback; lỗi auth audit tùy User contract. Không áp mặc định toàn dự án.
- WF-07: Source GAP trong từng module vẫn mở; technical fail-safe, cursor/version/locks không tự đóng quyết định nghiệp vụ hoặc cho phép biến proposal thành FR.

Các lựa chọn direct service/same transaction ít hạ tầng và giữ invariant tốt, đổi lại coupling contract và lock budget. Sự kiện bất đồng bộ/outbox giảm coupling và latency fanout nhưng cần delivery semantics/schema/ADR mới; không nằm trong scope hiện tại. Runtime integration tests phải xác minh proxy commit, rollback, locks và recovery, không chỉ mock thứ tự gọi.
