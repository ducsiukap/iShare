# Statistics — hợp đồng triển khai dùng chung

[Vietnamese Doc] — 07/12/2026. Dùng cùng10 design.md của module code statistics. FR-M12/M15 v1.1 và FR-M13 v1.3 đã chốt; US chờ duyệt, SC/GAP giữ nguyên trạng thái nguồn. Đây là thiết kế phục vụ gen code, chưa triển khai application hoặc schema.

## Ownership và ranh giới

Statistics gồm reward và dashboard theo ARCH §5.17/ADR-001/PLAN-002. Statistics sở hữu Badge, EarnedBadge, EarnedTitle, Leaderboard, LeaderboardEntry. User sở hữu totalPoints/role/account/grade/warning; Post sở hữu Upvote, Post/Comment và state trừ điểm; Topic sở hữu classification và feedback; Administration sở hữu report/case/warning/ban/appeal; Common sở hữu audit và thời gian. Workflow phối hợp các owner services. Không query SQL/repository hoặc đi xuyên JPA graph của owner khác để thay nghiệp vụ.

Các lớp query/command bổ sung là hợp đồng cần implement tại owner được ghi tên, không khẳng định source đã có. Skeleton Statistics hiện có5 entity và enum LeaderboardPeriod, chưa có service/repository use cases;4 frontend pages là khung. Interface/impl cần gộp theo package reward/dashboard của ARCH, không tạo một class trùng tên cho mỗi folder. `StatisticsService.applyUpvoteDelta` trong Post design là facade tương thích, delegate PointsService/BadgeService; không một ledger thứ hai.

## HTTP, client và cờ

HTTP dùng numeric ApiResponse `{code:number,message:string,data:T}`, code bằng status thực. Validation trong data.errors; data.reason là chi tiết typed đề xuất, không thay code bằng chuỗi. Shared apiFetch unwrap data, feature không unwrap hai lần. IDs theo convention số hiện tại, phải kiểm JS safe integer khi implement; không đổi kiểu toàn dự án ở lượt tài liệu.

| Boundary | Hợp đồng |
|---|---|
| Leaderboard | GET `/api/v1/leaderboards?period=week\|month\|all&grade=10\|11\|12&cursor=`; Guest đọc được khi flagON, ADMIN bypass flag nhưng vẫn authority gate |
| Profile rewards | GET `/api/v1/users/{username}/rewards`; User/Profile owner kiểm visibility, không tạo ProfilePage thứ hai, không chịu cờ Gamification |
| Dashboard | GET `/api/v1/admin/stats/users`, `/content`, `/moderation`, query range=today\|7d\|30d\|all; ADMIN only, không phụ thuộc feature flags |

Prefix dashboard `/api/v1/admin/stats` là lựa chọn kỹ thuật cụ thể hóa các path rút gọn ở ARCH; FE route `/admin/stats/*` không đồng nghĩa HTTP thiếu `/api/v1`. Tỷ lệ Topic nằm trong ContentStats response; không tạo HTTP riêng chỉ cho một ô tỷ lệ nếu không cần. Không date picker tùy ý, export file, DAU/WAU/MAU, Tag phổ biến, bảng xếp hạng Mod hoặc chất lượng AI moderation.

FE dùng typed state: selected period/range/filter, DTO, cursor, pending, error, request generation và viewerEpoch. Đổi target/filter reset cursor/generation; response cũ không ghi đè selection mới. Mở mới dashboard mặc định ALL_TIME, không tự lưu filter cũ toàn cục. URL range của phiên trang là state kỹ thuật; quay lại trang theo “mở mới” reset như SC, không mặc định localStorage. Khi quyền mất thì clear private DTO, không chỉ ẩn menu.

GAMIFICATION_ENABLED=false chặn upvote/rút/leaderboard của nonADMIN, trả503 theo thông điệp nguồn; giữ lối vào. Không chặn points maintenance, badge, close jobs, thông báo badge/title, số upvote, rewards/profile hoặc nhãn banned. Không replay request bị từ chối khi bật lại. ADMIN bypass flag không bypass tự-upvote, khóa bài, Private membership hoặc account gate.

## Thời gian dashboard và consistency

Common StatPeriod thực: TODAY, LAST_7_DAYS, LAST_30_DAYS, ALL_TIME. Chụp `asOf=Clock.instant()` một lần cho request; adapter tạo BusinessTime với Clock.fixed(asOf,zone) để `from(period)` không trượt ngày giữa các lần gọi. TODAY từ00:00 VN,7 ngày trừ6 ngày,30 ngày trừ29 ngày; ALL_TIME.from=null nghĩa bỏ lower predicate, không `timestamp>=NULL`. Cận trên tới asOf; đề xuất predicate `timestamp<=asOf` cho snapshot request, các chu kỳ reward dùng `[start,end)` riêng.

Dashboard đọc trực tiếp mỗi open/range change, không lấy leaderboard snapshot hoặc cache batch. Đề xuất transaction read-only REPEATABLE_READ mở tại workflow/service outer boundary trước mọi owner query; tất cả owner ports REQUIRED, không REQUIRES_NEW hoặc async. Các owner chạy cùng database modular monolith mới dùng được cùng MVCC snapshot. Phải test isolation/propagation thật, không tuyên bố “cùng asOf” tự bảo đảm mọi current-state reads nhất quán.

Trend grid TODAY đủ giờ00..giờ hiện tại,7/30 ngày đủ từng ngày gồm hôm nay,ALL_TIME theo tháng đầu đã xác định..tháng hiện tại. Mọi bucket và enum group thiếu data được điền0; numerator0/denominator>0 là tỷ lệ0 thật, khác no-feedback. Không cắt mất bucket cuối còn đang diễn ra. Mốc tháng đầu ALL_TIME khi hệ thống rỗng chưa chốt GAP-M15-002: origin config/derive-first-event là các phương án cần review, không tự hardcode03/2026 từ fixture vào runtime.

Statistics nhận owner aggregates/keyset streams, không load toàn bộ User/Post/Report graphs vào RAM. Owner phải query GROUP BY/conditional aggregates trên bảng của mình, tính distinct đúng grain trước joins để tránh nhân bản. Result chứa scalar counts/IDs/time buckets, không PII/email/report evidence. Current enum distributions khác historical event dimensions phải tách rõ trong từng flow.

## Dashboard cohort và numerator

- User: cohort theo users.createdAt trong range; status hiện tại có6 nhóm, current status DEACTIVATED/BANNED/DELETED ưu tiên trước ACTIVE verification. ACTIVE/NONE là chờ email, ACTIVE/EMAIL_VERIFIED là chờ profile, ACTIVE/SETUP_COMPLETED là ACTIVE. Role/grade/warning chỉ completed và chưa DELETED; warning group BANNED riêng, ADMIN là CLEAN. Registration trend đếm mọi created user, kể cả incomplete/deleted. Không tự lọc chỉ ACTIVE.
- Content: loại current DRAFT ở mọi metric. State/moderation/Topic cohort theo Post.createdAt, trend post theo publishedAt, comment theo created/sentAt của owner. Giữ hidden/deleted, anonymous/group, tác giả deactivated/deleted và parent/group-hidden; không dùng public feed visibility filter. Topic dùng current catalog/current PostTopic, mỗi Post một lần mỗi Topic; merge target dedup. Không dùng current Topic cho feedback lịch sử.
- Moderation: count từng Report theo reportedAt, gồm AI items, state/conclusion effective qua ReportCase hiện tại; không count vụ. Reason key gồm targetType+ReportReason, đủ8/7/2/4 options. Warning cohort issuedAt theo levelAfter lịch sử, kể cả REMOVED/OVERTURNED. Ban startedAt/kind, mọi trạng thái kể cả OVERTURNED. Manual unban chỉ Common ModerationLog UNBAN do staff, không EXPIRED/OVERTURNED. Appeal submittedAt/type/result, combined AI post appeal thuộc POST.
- Quality: Topic owner aggregate theo feedback.recordedAt, `numerator=Σ|suggested∩chosen|`, `denominator=Σ|suggested|`, dùng sets theo từng feedback, không trung bình các tỷ lệ và không join chéo làm nhân counts. Giữ feedback sau DELETED/anonymization, không join-author filter. Không feedback→NO_DATA; records>0 denominator0 còn GAP-M13-004/M15-004, không tự gán0%,100% hoặc no-data như đã chốt. Dashboard metadata/display error cho nhánh đó cần stakeholder review.

Administration phải cung cấp actual Report rows cho AI item/yêu cầu ban theo source; isBanRequest trên case không được Statistics đếm thêm thành report nếu đã có item, hoặc dùng để bịa một row chưa tồn tại. Mapping AI categories sang reason catalog và historical manual unban/levelAfter còn GAP-M15-003; dùng owner projection với các field đã được lưu, không suy từ trạng thái hiện tại để dựng quá khứ.

## Điểm: command, receipt và transaction

PointRules: POST_UPVOTE=2, COMMENT_UPVOTE=1. Chỉ actual upvote transition hợp lệ từ Post owner mới tạo point delta. User totalPoints cập nhật tức thời qua AccountService.addPoints, không tự update UserRepository tại Statistics. Người bị loại leaderboard vẫn nhận điểm. Upvoter DELETED không làm mất điểm đã cho; không decay điểm theo thời gian, không API sửa điểm/trao thưởng tay.

Workflow khóa User liên quan theo ID tăng dần qua User owner → Post/Comment/Upvote rows qua Post owner → reward receipts/badge rows. Preplan đủ actor/author trước lock, recheck IDs/roles/target dưới lock, không lấy User write lock muộn sau content. PointsService nhận trusted context đã khóa; AccountService.addPoints có thể recheck lock đang giữ, không đổi protocol. Không network/provider/email trong transaction. Points, content accounting flags, receipt, new badges và Notification persistence là required writes cùng database transaction; DB failure rollback toàn command. SSE sau commit, delivery lỗi không chứng minh points rollback.

Schema đề xuất `RewardOperation` tại Statistics là canonical receipt/history duy nhất: sourceEventId unique, targetKind/contentId, beneficiaryId, operationKind, effectiveAt, changedAt, originalRemovalId?, amount, resultingTotal, reversalOf?. Giữ original upvote effectiveAt riêng với withdrawal changedAt. Không tạo Post.UpvoteChange và Statistics.RewardOperation làm hai nguồn history độc lập. DR-POST-UPVOTE-HISTORY trong caller cũ phải review theo lựa chọn canonical này; source hiện chưa có entity/constraint mới. Ownership receipt không cho Statistics query foreign SQL.

Single original debit/restore đã rõ: Post tự xóa chỉ trừ lúc Đã xóa hẳn, comment tự xóa trừ ngay, staff hide vi phạm trừ ngay; AI comment high trừ ngay, medium chỉ trừ lúc kết luận vi phạm. Các nguyên nhân gián tiếp (group delete/leave/kick/group-moderator removal/parent hide) giữ điểm. Số trừ bằng effective upvote count tại thời điểm trừ×weight; Post owner gán isPointsDeducted và deductedPoints trong cùng tx. Comment có isPointsDeducted nhưng không deductedPoints trong source; receipt lưu amount khi cần chứng cứ, không bịa column đã có.

Appeal POST accepted hoàn đúng stored amount của original removal, một lần, không tính lại bằng current stars, không hoàn comment hoặc post self-final-delete. Nội dung đã trừ không bị trừ lại; nhiều removal/restore độc lập và rút trong staff-retained context còn GAP-M12-003. Technical receipt chống replay cùng event không tự quyết chu kỳ business mới. Không âm hóa/clamp tổng để che duplicate/mismatch. Tổng source là int; tính intermediates long và kiểm overflow trước commit, không silent wrap.

Mọi actual tăng totalPoints, kể cả hoàn điểm, kiểm tất cả badge thresholds chưa có. Badge vĩnh viễn, không revoke khi giảm và không đổi achievedAt lần đầu. Nếu retry cùng receipt, không lại addPoints/check/notify. Unique badge(user,badge),title(user,week) là constraint bổ sung cần implement, không hiện trong entity mapping source. Badge catalog có5 rows constants:25/100/300/600/1000 và tên nguồn; bootstrap idempotent validates fixed inventory, không Admin CRUD mới.

## Leaderboard compute, publish và read

Chỉ3 Leaderboard rows theo enum WEEK/MONTH/ALL_TIME; period unique đã có trong source. Entries chứa points/rank/gradeLevel snapshot. Source chưa có snapshotVersion, sortUsernameSnapshot hoặc receipt history; nếu dùng phải bổ sung rõ. Constructor source Leaderboard(period,periodStart,computedAt), Entry(points,rank,grade,leaderboard,user), EarnedTitle(week,user), Badge(name,threshold), EarnedBadge(achievedAt,user,badge). Hydration managed rows implicit, constructors chỉ new rows.

ALL_TIME mỗi60 phút đọc User.totalPoints tại batch; chỉ total>0 và loại HEAVY/BANNED/DEACTIVATED/DELETED trước RANK. WEEK/MONTH chốt đầu kỳ vừa kết thúc, điểm từ upvotes có upvotedAt trong `[start,end)`, còn hiệu lực và content chưa deducted theo policy source. Không lấy current total làm điểm tuần hoặc gán khoản hoàn/trừ vào tuần hiện tại. Sự kiện giữa cutoff và batch còn GAP-M12-002; history schema giúp giữ chứng cứ nhưng không tự chốt policy “as-of cutoff hay batch” còn thiếu.

LeaderboardJob theo ARCH cron `0 0 * * * *` zone VN. ALL_TIME, close WEEK, close MONTH có transaction riêng với snapshot read-consistency và khóa period row; WEEK publish entries+periodStart/computedAt+EarnedTitle+Notification persistence nguyên tử. Month chỉ snapshot, không award/notify. Thiếu tuần cũ do downtime không tự backfill mọi kỳ: expectedStart là đầu kỳ liền trước theo ARCH; giữ GAP/ops review khi deadline≤60 phút không đạt, không cam kết scheduler chống downtime.

RANK theo points DESC, không DENSE_RANK. Equal points→same rank, người sau nhảy số. Weekly awards dựa global rank≤3 và positive points, mọi tie ở rank3 đều nhận; grade-filter rank không tạo thêm winners. EarnedTitle history được giữ, nhưng chỉ current WEEK.periodStart được xuất weeklyStar; không số lần/lịch sử. Batch không chạy vì người dùng mở trang.

Publish thay entries trong transaction, version tăng và computedAt sau các owner reads; readers thấy old hoặc new committed snapshot, không nửa bảng. Old entries không được giữ thành lịch sử nhiều kỳ. Cursor bind period/grade/snapshotId+version/position, HMAC đề xuất; khi snapshot bị thay phải409 yêu cầu refetch, không query snapshot cũ đã xóa. New response cùng period không tự trộn với old pages.

Grade filtering dùng entry.gradeLevel lúc compute, RANK lại trong tập lọc, sau đó hide current HEAVY/BANNED/DEACTIVATED qua User batch presentation; không nén rank còn lại sau hide. Source có GAP-M12-004 cho thứ tự giao nhau và DELETED+HEAVY; giữ proposal pipeline và không tuyên bố đã chốt. Live username/avatar/banned label lấy User owner; deleted WEEK/MONTH hiện placeholder mờ và profile link được owner chặn404.

Để keyset owner-local mà không join User SQL hoặc load toàn board, đề xuất thêm sortUsernameSnapshot khi compute; query sort `(rank,sortUsernameSnapshot,userId)`, cursor theo last scanned row để scan/fill20 visible rows. Display username vẫn current. Việc username đổi giữa pages còn trade-off và DR-STATS-SNAPSHOT-USERNAME cần review; không coi frozen sort là yêu cầu đã có trong FR. Không biến Top20/100 thành cap; load tới hết mọi positive eligible entries.

UI handoff 05/12 đã cho before-first-close dùng empty chung. Response đề xuất phân biệt snapshotState=NOT_BUILT với BUILT_EMPTY, computedAt nullable, không bịa snapshot0 đã chốt. GAP-M12-001 về default tab/khoảng chuyển kỳ vẫn mở; request nên chỉ rõ period. Cờ tắt khi load-more giữ rows đã tải theo handoff, chặn request mới, không báo success hoặc tự replay khi bật.

## Notification và integrity

Workflow nhận newBadgeRefs/newTitleRefs từ Statistics rồi gọi Notification owner chuẩn bị in-app rows trong cùng tx. Mỗi actual badge/title mới một sự kiện, không thêm “mốc điểm” riêng, không email thành tích hoặc month close notice. Upvote delta chỉ một sự kiện vào M07 batching5 phút, không PointsService tự phát bản thứ hai. Required persistence rollback cùng points/award khi lỗi; SSE sau commit, không thêm eventbus/outbox/@Async khác ADR.

Source GAP-M12-006/M15-001 về concurrency/partial failure vẫn mở dù thiết kế chọn transaction/isolation cụ thể để review. Tests phải kiểm PostgreSQL/FK lock/unique thật, nguồn skeleton không chứng minh đã chạy. Mọi flow chờ user review và runtime false.

## Shared record shapes

Các record dưới đây là hợp đồng bổ sung để implement, không phải class đã tồn tại trong skeleton. JSON dùng camelCase; enum là string, Instant là ISO-8601 UTC, count backend long không âm. Frontend number chỉ nhận số nguyên an toàn; vượt giới hạn phải trả lỗi kỹ thuật, không làm tròn âm thầm. Query range today/7d/30d/all map lần lượt TODAY/LAST_7_DAYS/LAST_30_DAYS/ALL_TIME, không dùng Enum.valueOf trực tiếp trên wire value.

| Record | Fields |
|---|---|
| StateCount | key: UserStatsState, count: long |
| RoleCount | role: Role, count: long |
| GradeCount | grade: GradeLevel hoặc UNDECLARED, count: long |
| WarningCount | level: WarningLevel hoặc BANNED, count: long |
| TimeBucket | key: string ổn định theo zone/granularity, start: Instant, count: long |
| TopicCount | topicId: long, name: string, count: long |
| WarningSeries | level: historical levelAfter, buckets: List<TimeBucket> |
| BanSeries | kind: BanKind, buckets: List<TimeBucket> |
| ReportStateCount | state: case-derived report state, count: long |
| TargetReasonCount | targetType: ReportTargetType, reason: reason của đúng targetType, count: long |
| AppealTypeCount | type: BAN/WARNING/POST, count: long |
| AppealResultCount | result: PENDING/ACCEPTED/REJECTED, count: long |
| TopicQualityView | state: AVAILABLE/NO_DATA/UNRESOLVED_DENOMINATOR, feedbackCount: long, retainedCount: long, suggestedCount: long, ratio: decimal nullable |
| CloseKey | period: WEEK/MONTH, periodStart: Instant |
| PreparedClose | changed: boolean, closeKey: CloseKey, snapshotVersion: long, awards: AwardCursor, receipt: CloseReceipt, deliveryPlan: DeliveryPlan |
| CloseReceipt | period: LeaderboardPeriod, periodStart: Instant nullable, snapshotId: long, snapshotVersion: long, computedAt: Instant, awardCount: long |
| DeliveryPlan | closeKey: CloseKey, persisted notice/award cursor reference; bounded stream, không chứa toàn bộ payload trong RAM |

ratio thuộc [0,1], chỉ format phần trăm ở UI. Không feedback trả NO_DATA/null; có feedback nhưng tổng suggested bằng0 là GAP nguồn, UNRESOLVED_DENOMINATOR là proposal cần review. Không tự trả 0% hoặc 100%. Các record count phải zero-fill đúng danh mục source kể cả nhóm không có row; không trộn count Report với count Case. PreparedClose.changed=false trả receipt cũ và không đổi metadata, version, awards hoặc notices. Trong luồng close, proxy transaction commit trước workflow dispatchAfterCommit; receipt nội bộ trước commit không được hiểu là đã publish ra ngoài.
