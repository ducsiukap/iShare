# Workflow — bàn giao triển khai giữa hai thành viên

[Vietnamese Doc] — 07/12/2026. Dùng với CONTRACTS và 8 design.md. Chưa code/runtime; checklist nghiệm thu tích hợp đang mở.

## Chia file và thứ tự triển khai

| Gói | Chủ trì | Người phối hợp | Đầu ra cần implement sau review |
|---|---|---|---|
| Account | TV1 | TV2 Interaction/Topic | AccountWorkflowController/Service/Impl, lifecycle transaction units; User/Group/Notification ports; erasure adapters |
| Content | TV1 | TV2 AI/Topic/Statistics/Administration/Interaction | ContentWorkflowController/Service/Impl, submit/applyScan/upvote/lifecycle transaction units, network coordinator và publication-effect helper |
| Group | TV1 | TV2 moderation caller | GroupWorkflowController/Service/Impl, settings/member/queue transactions; OwnerSuccessionService do Group owner cung cấp cho Account/Moderation |
| Topic | TV2 | TV1 Post/User | TopicWorkflowController/Service/Impl, catalog transaction và guard integration; Follow transfer qua Interaction |
| Interaction | TV2 | TV1 User/Post/Notification | InteractionWorkflowController/Service/Impl, relation transaction; cleanup owner services dùng trong caller transaction |
| Chat | TV2 | TV1 User/Notification/SSE | ChatWorkflowController/Service/Impl, send/mutate/recovery transactions; TV1 NotificationChatDispatcher/User/SSE adapters |
| Moderation | TV2 | TV1 User/Post/Group/Notification | ModerationWorkflowController/Service/Impl, command-specific measures/appeals/roles/expiry transactions; inverse effect orchestration |
| Reward | TV2 | TV1 User/Post/Notification | RewardWorkflowService/Impl, LeaderboardJob, close/refresh transaction proxies; Notification delivery sau commit |

Tên transaction classes trong UML có thể tách theo command để giữ nhỏ; method/owner/atomicity không đổi. Mỗi verb/path chỉ một handler. Trước khi di chuyển mapping, liệt kê handler cũ và remove mapping tương ứng; không xóa owner service/query controller. Job có thể dùng cùng service entry nhưng principal hệ thống được tạo ở server, không do HTTP body cung cấp.

1. Hai người thống nhất facade/DTO/schema delta của owner và vị trí file trước code caller; giữ aliases bằng delegation nếu cần, không chạy hai implementation.
2. Gen/implement owner queries, invariants, locks, receipt và unique constraints trước; kiểm schema trên PostgreSQL thực. Workflow không vá thiếu owner port bằng foreign SQL.
3. Implement command-specific transaction beans và integration mapper, proxy commit, audit disposition; thêm handler duy nhất vào route hiện có.
4. Nối post-commit Notification/Chat/Session/asset adapters; chúng nhận committed refs, không sửa lại outcome nghiệp vụ.
5. Nối feature FE hiện có: typed API, pending/generation/epoch, committed/non-committed errors và recovery bằng GET có quyền.
6. Chạy acceptance theo từng canonical flow và các ca liên module dưới đây khi được triển khai. Không đánh pass chỉ vì mock chứng minh thứ tự gọi.

## Các record và dispatcher cần chốt

WorkflowInput chỉ là tên khái niệm trong phần diễn giải, production dùng subtype cụ thể trong method signatures. RelationInput = UserFollowInput hoặc TopicFollowInput hoặc BookmarkInput; MeasureInput = CaseCommand hoặc BanInput; RoleOrExpiryInput = RoleCommand hoặc LiftBanInput hoặc ExpiryInput; ChatMutationInput = ReadInput hoặc RecallInput hoặc ConversationInput; ContentLifecycleInput = CommentInput hoặc PollCloseInput hoặc PurgeInput hoặc direct CommentDeleteInput. Discriminator do handler và whitelist schema xác định; body không nhận một Map tùy ý. Union validation phải từ chối fields của biến thể khác và không chạy nhiều action trong một command.

CommittedResult<T> nội bộ gồm status, committed, outcome:T và side-effect references. T là owner result cụ thể trong bảng mỗi design, không serialize OwnerOutcome generic vào public API. Side effects tách Notification refs, Chat realtime refs, revoked session refs và User asset cleanup ref. Mỗi loại có thể rỗng độc lập; không điều kiện hóa việc đóng session hoặc xóa assets vào việc có Notification. Dispatch adapter nhận refs rỗng thì no-op, không tạo notice giả để kích hoạt callback.

WorkflowPreflight là helper theo command, không một service có quyền đọc mọi repository: gọi User/target/Group/Case projections qua owner interface để tạo LockPlan. Đối với reset-password và job không có actor đăng nhập, trusted system/anonymous context theo User contract, không giả User ACTIVE. Preflight User IDs của recipient chỉ đưa vào write-lock set khi owner transaction thực sự yêu cầu, không load toàn follower base vào RAM. Fanout query theo batch; nếu required lock set/fanout không thể giữ atomicity hiện hành trong budget thì WF-05 cần review, không tùy ý thêm batch commit.

## Ma trận nghiệm thu liên module

| Ca | Chủ trì | Tiền điều kiện / fault | Điều phải chứng minh |
|---|---|---|---|
| E2E-WF-01 Account deactivate | TV1 | Owner nhiều nhóm, target candidate đổi sau preview | User/session + actual Group succession + required notices atomic; stream đóng kể cả không có succession notice |
| E2E-WF-02 Lifecycle | TV1 | Reactivate cạnh tranh purge, email/cleanup failure | Cycle cũ skip, queue marker atomic; assets không xóa trước commit; Cloudinary fail không undo DELETED |
| E2E-WF-03 Publish nhóm | TV1 | AI xong nhưng revision/group policy đổi | Fence current state; đúng system/group queue; publication/mentions/notices đúng một lần |
| E2E-WF-04 Upvote | TV1 + TV2 review | Desired-state trùng, Gamification OFF/bypass, fail badge notice | Một delta/receipt/total, badge đúng mốc, một batching caller; rollback mọi required writes nếu failure |
| E2E-WF-05 Direct removal/appeal | TV2 | Original debit đã restore hoặc có nhiều sanction cùng case | Chỉ đúng action bị đảo; không hoàn current stars hoặc Comment; không double debit/restore |
| E2E-WF-06 Ban Owner/Mod | TV2 | Failure Group succession/Notification/audit required | Ban/User role/session/Group/required notices rollback chung; sau commit close đúng streams |
| E2E-WF-07 Topic merge/delete | TV2 | Post assignment/follow cạnh tranh; fail transfer | Guard protocol, no orphan/duplicate; history feedback giữ, no partial tombstone |
| E2E-WF-08 Chat | TV2 | Leave/kick, mute, send/recall/read và SSE đảo thứ tự | DB truth, former cutoff, recalled text không leak; mute không chặn chat delivery/count, cleanup rollback chung |
| E2E-WF-09 Reward | TV2 | Winners vượt batch vì tie; fail Notification, cron trùng | Toàn bộ winners được xử lý; month không award; old/new snapshot atomic, no-op version giữ nguyên |
| E2E-WF-10 Committed409 | TV2 | HEAVY warn hoặc proposal expired | Ban-request/expiry được commit trước409; khác validation rejection không ghi dữ liệu |
| E2E-WF-11 Network unknown | Cả hai | Ngắt HTTP sau DB commit, delivery fail | FE không replay mutation; GET đúng committed state, delivery lỗi không báo DB rollback |
| E2E-WF-12 Ownership | Cả hai | Static dependency + SQL instrumentation | Không module import workflow, không foreign repository/SQL/N+1/whole-table RAM; đúng handler duy nhất |

## Audit disposition

Topic catalog admin mutation dùng required AdminLog trong canonical Topic design. Moderation measure/appeal/manual unban/role dùng required audit khi canonical command quy định. Claim/view/auto-release không thêm audit giả. Auth reject/login/reset audit theo User contract, không mặc định failure audit rollback hoặc được bỏ qua. Account lifecycle/Content/Group không tự thêm audit row chỉ vì workflow chạy. Provider log do AI, SMTP history do Notification owner; workflow không lưu token/password/raw private content vào log.

## Phạm vi chưa nghiệm thu

Nguồn GAP, schema delta và proposed owner ports vẫn cần review; 8 nhóm workflow không thêm 8 SC hoặc biến 160 SC thành 8 hành trình. C1–C6 Common/shared FE, UI-kit, build/OpenAPI/types là checklist khác; tài liệu này không đánh chúng hoàn thành. Các tài liệu module và manifest primary inventory giữ nguyên, xem workflow-manifest.json cho tiến độ riêng của bộ tích hợp.
