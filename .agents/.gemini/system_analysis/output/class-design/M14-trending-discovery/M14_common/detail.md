<!-- [Vietnamese Doc] Tài liệu thiết kế chung cho toàn bộ tính năng M14 — Khám phá nội dung thịnh hành. -->

# M14-00 — Khám phá nội dung thịnh hành (thiết kế dùng chung)

Tài liệu này gom các hợp đồng dùng chung, giai đoạn phân tích – thiết kế tái sử dụng và các sơ đồ chuẩn của tính năng **M14 — Khám phá nội dung thịnh hành** (`M14-trending-discovery`), gồm cả hai hành trình đọc phía người xem trên tab Thịnh hành (`SCR-M14-01`) và hai tác vụ nền tính điểm thịnh hành định kỳ (`TrendingJob` cho Bài viết theo M14 và cho Chủ đề/Tag theo M05).

## 1. Danh mục luồng biến thể đã chốt

Tính năng **Khám phá nội dung thịnh hành** được tách thành **4 biến thể làm thay đổi thiết kế** dựa trên sự khác biệt về tác nhân/kích hoạt (tương tác người xem qua SPA vs tác vụ nền `@Scheduled` không có client), đối tượng dữ liệu và công thức tính điểm (suy giảm hàm mũ 28 ngày cho Bài viết vs cửa sổ trượt 7 ngày cộng điểm nguyên cho Chủ đề/Tag), nguồn lọc đọc thời gian thực (`VisiblePostSql` vs trạng thái `topics.deleted_at`/`tags.status`), và đích điều hướng (`SCR-M03-02` vs `SCR-M06-02`).

| Luồng biến thể | Tác nhân, điểm vào và kết quả nghiệp vụ | Khác biệt làm thay đổi thiết kế | Phạm vi SC / US / FR | Tài liệu chi tiết & báo cáo |
|---|---|---|---|---|
| **M14_trending-posts** — Xem bài viết thịnh hành | Guest (`ACT-001`), User (`ACT-002`), Mod (`ACT-008`), Admin (`ACT-007`) mở trang chủ `/` (mặc định tab Thịnh hành › Bài viết) hoặc quay lại tab Thịnh hành; nhận tối đa 20 bài/lần theo điểm giảm dần của lần tính hiện hành và cuộn tải tiếp trong cùng lượt xem. | Có client (`PostCard`, `PostMeta`), giữ nguyên kết quả lần tính `computedAt` suốt một lượt xem (`TrendingSnapshotCache`), lọc `VisiblePostSql` + tuổi thực ≤ 28 ngày lúc đọc, hiển thị nhãn BANNED (`BR-M14-15`), không có banner "Có bài mới", mở bài nhóm chịu cổng M11. | `UC-M14-020`, `UC-M14-001`, `UC-M14-003`, `UC-M14-004`; `SC-M14-001` (M1–M6, E1–E16); `FR-M14-01`, `FR-M14-02`, `FR-M14-07` | [Phân tích & thiết kế tĩnh](../M14_trending-posts/analysis-design.md) · [Chi tiết thực thi](../M14_trending-posts/detail.md) · [Báo cáo](../M14_trending-posts/report.md) |
| **M14_trending-topics-tags** — Xem Chủ đề & Tag thịnh hành | Guest, User, Mod, Admin trong tab Thịnh hành chọn mục con `Chủ đề` (`/?sub=topic`) hoặc `Tag` (`/?sub=tag`); xem mọi mục điểm > 0 (tối đa 20 mục/lần, cuộn tải tiếp) và bấm dòng để chuyển sang `SCR-M06-02` lọc bài theo Chủ đề/Tag. | Có client (`List ordered` + `TrendingRow` dùng chung theo `DD-UI-49`), không gọi `VisiblePostSql`/`PostCardAssembler`, lọc bỏ Topic đã xóa (`deleted_at IS NULL`) và Tag `DISABLED` lúc đọc, tính `rank` dẫn xuất lúc đọc (`DB-M05` §5.1, `DD-M05-01`), điều hướng sang `/search?topic=` hoặc `?tag=`. | `UC-M14-020`, `UC-M14-002`, `UC-M14-004`; `SC-M14-002` (M1–M4, E1–E7); `FR-M14-02.01/.02/.06/.07/.10/.11/.12`, `FR-M05-05.07/.09/.10/.14`, `BR-M14-24`, `BR-M05-26/31` | [Phân tích & thiết kế tĩnh](../M14_trending-topics-tags/analysis-design.md) · [Chi tiết thực thi](../M14_trending-topics-tags/detail.md) · [Báo cáo](../M14_trending-topics-tags/report.md) |
| **M14_post-trending-job** — Tác vụ nền tính điểm Bài viết thịnh hành | Bộ lập lịch Spring `@Scheduled(fixedDelay = 900_000L)` (không có client); tính lại điểm cho mọi bài feed chính có tuổi thực `≤ 28` ngày bằng công thức suy giảm `0.5^(t/7) × (1 + 2U + C + B)`, thay toàn bộ `post_trending_stats` trong một giao dịch và cập nhật `TrendingSnapshotCache` sau commit. | Không có client/HTTP; thao tác ghi DB (`PostTrendingStatRepository`) kết hợp SQL đọc xuyên module (`TrendingReadRepository`); dùng công thức thực `double` theo tuổi liên tục (giữ phần lẻ), không ngưỡng tối thiểu (`BR-M14-12`), không loại BANNED/HEAVY (`BR-M14-15`), không phụ thuộc cờ `GAMIFICATION_ENABLED`/`GROUP_ENABLED`. | `AUT-M14-001`, `RULE-M14-003`; `FR-M14-03.01..15`, `BR-M14-04/05/10/11/12/13/14/15/22`; `DEC-259` | [Phân tích & thiết kế tĩnh](../M14_post-trending-job/analysis-design.md) · [Chi tiết thực thi](../M14_post-trending-job/detail.md) · [Báo cáo](../M14_post-trending-job/report.md) |
| **M14_topic-tag-trending-job** — Tác vụ nền tính điểm Chủ đề & Tag thịnh hành | Bộ lập lịch Spring `@Scheduled(fixedDelay = 900_000L)` (không có client); tính điểm nguyên trên cửa sổ trượt `7 × 24` giờ cho mọi Topic còn hoạt động và Tag `ACTIVE` trên bài feed chính, chỉ ghi mục `score > 0` vào `topic_trending_stats`/`tag_trending_stats` trong một giao dịch và cập nhật `TrendingSnapshotCache` sau commit. | Không có client/HTTP; tính trên mọi bài feed chính bất kể ngày đăng nếu có tương tác trong 7 ngày (`FR-M05-05.04`); bài nhiều Topic/Tag cộng đủ điểm cho từng mục (`FR-M05-05.06`); giữ upvote của tài khoản `DELETED` và loại bookmark đã xóa (`BR-M05-29`); không lưu cột `rank` (`DD-M05-01`). | `AUT-M05-001`, `RULE-M05-002`; `FR-M05-05.01..14`, `BR-M05-26/29/30/31`; `FR-M01-12.08/.09` | [Phân tích & thiết kế tĩnh](../M14_topic-tag-trending-job/analysis-design.md) · [Chi tiết thực thi](../M14_topic-tag-trending-job/detail.md) · [Báo cáo](../M14_topic-tag-trending-job/report.md) |

> **Phạm vi tách bạch:** Các tab thời gian (`Đang theo dõi`, `Nhóm`, `Mới nhất`) và banner `"Có bài mới"` (`SC-M14-003`..`006`) nằm trên cùng màn hình `SCR-M14-01` nhưng thuộc phạm vi bảng tin thời gian (không thuộc 4 biến thể Khám phá nội dung thịnh hành); ở đây chỉ giữ thanh 4 tab chính trên `HomeFeedPage` để phản ánh đúng `FR-M14-01.01..03` và chuyển ngữ cảnh khi rời/quay lại tab Thịnh hành (`SC-M14-001 E1`).

## 2. Nguồn tham chiếu, phiên bản và trạng thái phê duyệt

| Nguồn (từ gốc kho) | Phiên bản | Ngày | Trạng thái phê duyệt | Vai trò trong thiết kế |
|---|---|---|---|---|
| `docs/specs/fr/FR-M14.md` | 1.1 | 2026-10-24 | **Đã chốt** | Nguồn nghiệp vụ chính cho tab Thịnh hành, công thức Trending Post, phân trang, lượt xem (`BR-M14-01..24`). |
| `docs/specs/fr/FR-M05.md` | 1.7 | 2026-10-24 | **Đã chốt** | Nguồn nghiệp vụ chính cho tính điểm & xếp hạng Trending Topic / Trending Tag (`FR-M05-05`, `BR-M05-26/29/30/31`). |
| `docs/specs/us/US-M14.md` | skill 2.3 | 2026-11-24 | **Chờ duyệt** | Hợp đồng `UC-M14-020`, `UC-M14-001..004`, `AUT-M14-001`, `RULE-M14-001..006`, `NOTE-M14-01..06`. |
| `docs/specs/scenarios/M14/SC-M14.md` | v1.5 | 2026-11-29 | **Đang soạn** (6 GAP mở) | Kịch bản `SC-M14-001`, `SC-M14-002`, dữ liệu `D45`/`K0`/`K1`/`D-TOPIC`/`D-TAG`/`D-TIE`, `AUT-M14-001`. |
| `docs/specs/scenarios/M05/SC-M05.md` | v1.5 | 2026-11-29 | **Đang soạn** | Hành vi nền `AUT-M05-001`, `RULE-M05-002` về tính Trending Topic/Tag và Tag vô hiệu hóa. |
| `.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md` | 0.5 | 2026-12-05 | **Bản thiết kế v0.5 — chờ duyệt triển khai** | Phân tầng `discovery` (tầng 7), SQL đọc xuyên module (§5.6), quyền sở hữu 3 bảng `*_trending_stats` (§5.16, §9 #2, Phụ lục A), cổng chặn (§5.7.3), job `fixedDelay` (§5.20), HTTP (§6), FE (§7). |
| `.agents/.claude/system_analysis/output/architecture/review-v0.5/downstream-changes.md` | v0.5 | 2026-12-05 | **Danh sách chờ đồng bộ** | Thay đổi DB/CD/UI chờ cập nhật (`posts.inactive_tag_text`, tiêu đề bảng CD-M05/CD-M14). |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-M14.md`, `db/DB-M14.md` | 1.0 | 2026-11-20 / 22 | **Đã chốt** (lưu ý bảng đầu CD-M14 còn ghi nháp 0.1) | Lớp `PostTrendingStat`, bảng `post_trending_stats`, `DD-M14-01` (loại `age`), `DD-M14-02` (bộ nhớ đệm cho lượt xem). |
| `.agents/.claude/system_analysis/output/data-model/cd/CD-M05.md`, `db/DB-M05.md` | 1.0 | 2026-11-20 / 22 | **Đã chốt** (lưu ý bảng đầu CD-M05 còn ghi nháp 0.1) | Lớp `Topic`, `Tag`, `TopicTrendingStat`, `TagTrendingStat`, `DD-M05-01` (loại `rank`, tính lúc đọc). |
| `.agents/.claude/system_analysis/output/data-model/db/DB-M01.md`, `DB-M02.md`, `DB-M03.md`, `DB-M04.md`, `DB-M11.md`, `DB-M12.md` | 1.0 | 2026-11-22 | **Đã chốt** | Lược đồ chính xác các bảng đọc bởi `VisiblePostSql` & `TrendingReadRepository` (`posts`, `users`, `groups`, `comments`, `upvotes`, `bookmarks`). |
| `docs/specs/design/screen-inventory.md`, `handoff/routes.md`, `handoff/UI-KIT.md`, `DESIGN.md` | 1.1 / 1.1 / 1.2 / 1.3 | 2026-12-05 | **Đã chốt** | Đặc tả `SCR-M14-01`, `PostCard`, `TrendingRow`, `Tabs`, `DD-UI-13`, `DD-UI-49`. |
| `docs/resources/design/canvas/giao-dien/project/SCR-M14-01--*--desktop.dc.html` | 1.3 | 2026-12-05 | **Đã chốt** | 12 artboard thực tế của `SCR-M14-01` (`default`, `default--dark`, `trending-topics`, `loading`, `error`, `long`, `guest`, `guest-group`, `empty`, `empty-following`, `empty-group`, `empty-group-joined`). |
| `source/frontend/src/shared/api.ts`, `auth.ts`, `ui/PostCard.tsx`, `ui/PostMeta.tsx`, `ui/TrendingRow.tsx`, `ui/Tabs.tsx`, `features/discovery/routes.tsx` | hiện hành | 2026-12-05 | **Mã nguồn nền** | Hợp đồng `apiFetch`, `CursorPage<T>`, `ApiError`, `refreshOnce`, props thật của UI component. |

## 3. Các giai đoạn và hợp đồng dùng chung

### 3.1 Giai đoạn chung S1 — Khởi tạo khung Trang chủ (`SCR-M14-01`) & chuyển tab/mục con Thịnh hành

Áp dụng cho cả hai biến thể có client (`M14_trending-posts` và `M14_trending-topics-tags`).

| Bước SC và kết quả quan sát | Màn hình / hội thoại | Control vào / ra / gửi | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `SC-M14-001/M1–M2`, `E2.1–E2.2`, `E13–E15`: Mở `/` (hoặc tải lại trang) → hiện đủ 4 tab chính (`Thịnh hành`, `Đang theo dõi`, `Nhóm`, `Mới nhất`), mặc định mở `Thịnh hành` › `Bài viết` cho mọi vai trò. | `SCR-M14-01` (`HomeFeedBoundary`) | `mainTabs` (`out`/`sub`), `trendingSubTabs` (`out`/`sub`) | `A00` `resolveFeedTabContext(urlQuery, sessionStatus)` → `(activeTab, activeSubTab, trendingSessionId)` · Chủ sở hữu: `HomeFeedBoundary` (điều phối màn hình). |
| `SC-M14-001/E1.1`: Rời sang tab khác rồi chọn lại `Thịnh hành` → bắt đầu lượt xem Thịnh hành mới (xóa `computedAt` đã ghim cũ để nhận lần tính mới nhất `K1`). | `SCR-M14-01` (`HomeFeedBoundary`) | `mainTabs[trending]` (`sub`) | `A00b` `startNewTrendingSession()` → tạo `trendingSessionId` mới, đặt `pinnedComputedAt = null`, reset danh sách và con trỏ · Chủ sở hữu: `HomeFeedBoundary`. |
| `SC-M14-001/E3.1–E3.3`, `SC-M14-002/M1`, `E1.1`: Chuyển mục con giữa `Bài viết` / `Chủ đề` / `Tag` trong cùng lượt Thịnh hành → giữ nguyên `pinnedComputedAt` của `Bài viết` để quay lại không đổi lần tính. | `SCR-M14-01` (`TrendingTabBoundary`) | `trendingSubTabs[post\|topic\|tag]` (`sub`) | `A00c` `switchTrendingSubTab(subTab)` → cập nhật `?sub=`, giữ `trendingSessionId` và cache trang đã tải của mục con kia · Chủ sở hữu: `TrendingTabBoundary`. |

| Control và trạng thái FE handoff | Component và sự kiện | Dữ liệu hiển thị & trạng thái ẩn (kiểu, chủ sở hữu, nguồn, reset) | Request hoặc hành động cục bộ | Kết quả hoặc lỗi hiển thị |
|---|---|---|---|---|
| 4 tab chính (`default`, `guest`) | `Tabs` (`is-tabs`) · `onChange(tabId)` | **Hiển thị:** `tabs = [Thịnh hành, Đang theo dõi, Nhóm, Mới nhất]`, `value = activeTab`.<br>**Ẩn:** `activeTab: 'trending' \| 'following' \| 'group' \| 'newest'` (sở hữu `HomeFeedPage`, đọc từ URL `?tab=`, mặc định `'trending'`; normalize `?tab=trending` về `/`); `trendingSessionNonce: number` (sở hữu `HomeFeedPage`, khởi tạo `1`, tăng `+1` mỗi lần chuyển từ tab chính khác vào `'trending'` để bắt đầu lượt xem mới theo `BR-M14-19`). | `setSearchParams(...)`; nếu rời khỏi hoặc quay lại `'trending'` từ tab chính khác → tăng `trendingSessionNonce` và gọi `queryClient.removeQueries({ queryKey: ['discovery', 'trending'] })`. | Chuyển tab; khi vào lại `Thịnh hành` mở mặc định mục con `Bài viết` với kết quả tính mới nhất (`K1`). |
| 3 mục con Thịnh hành (`default`, `trending-topics`, `DD-UI-49`) | `Tabs` (`sub={true}`, `is-subtabs`) trong `TrendingTabs` · `onChange(subId)` | **Hiển thị:** `tabs = [Bài viết, Chủ đề, Tag]`, `value = activeSubTab` (chỉ hiện khi `activeTab === 'trending'`).<br>**Ẩn:** `activeSubTab: 'post' \| 'topic' \| 'tag'` (sở hữu `HomeFeedPage`, đọc từ URL `?sub=`, mặc định `'post'`). | `setSearchParams({ sub })` (xóa `sub` nếu `'post'`). **Không** tăng `trendingSessionNonce` và **không** xóa cache `['discovery', 'trending', 'posts', trendingSessionNonce]` (`SC-M14-001 E3`). | Đổi vùng danh sách giữa `FeedList` (`PostCard`) và `<List ordered>` (`TrendingRow`); quay lại `Bài viết` giữ đúng danh sách & con trỏ của `K0`. |
| Cổng phiên & lỗi toàn cục (`SCR-SHARED-03`, `SCR-SHARED-05`, `SCR-M01-10`) | `AppGate` lắng nghe `onGlobalError` từ `apiFetch` | **Ẩn:** `session: SessionState` (từ `useSession()` trong `shared/auth.ts`), `accessToken: string \| null` (bộ nhớ tab). | `apiFetch` tự gắn `Authorization: Bearer` nếu có token; gặp `401 TOKEN_EXPIRED` gọi `refreshOnce()` một lần rồi gửi lại request. | `503 MAINTENANCE` → `SCR-SHARED-03`; `403 ACCOUNT_BANNED` → `/banned`; `403 ONBOARDING_REQUIRED` → `/register/verify\|setup`; `403 POLICY_CONSENT_REQUIRED` → `SCR-M01-10`. |

### 3.2 Giai đoạn chung S2 — Cổng HTTP, SQL hiển thị (`VisiblePostSql`), bộ nhớ đệm 3 lượt tính (`TrendingSnapshotCache`) và con trỏ ổn định

Áp dụng cho tầng backend của cả 4 biến thể trong module `vn.ishare.discovery` (tầng 7).

| Thành phần dùng chung | Package & lớp triển khai | Quy tắc & hành vi chuẩn | Phụ thuộc & lỗi |
|---|---|---|---|
| **Cổng xác thực tùy chọn** | `vn.ishare.common.controller.RequestGateFilter` → `common.service.interfaces.AccountGate` (`user.service.impl.AccountGateImpl`) | Endpoint `GET /api/v1/trending/**` mở cho Guest (`permitAll`). Nếu request có JWT hợp lệ: kiểm `MAINTENANCE_MODE` (chặn mọi vai trò ≠ `ADMIN`), kiểm `sid` chưa thu hồi (`401 UNAUTHENTICATED`), nạp vai trò hiện tại từ DB, kiểm `BANNED` / `ONBOARDING_REQUIRED` / `POLICY_CONSENT_REQUIRED`. Nếu Guest (không JWT): chỉ kiểm `MAINTENANCE_MODE` (`503 MAINTENANCE`). **Không** gọi `FeatureSwitchService.requireOn` cho `GROUP_ENABLED` hay `GAMIFICATION_ENABLED` (`BR-M14-22`, `ARCH-001` §5.5). | `503 MAINTENANCE`, `401 TOKEN_EXPIRED` / `UNAUTHENTICATED`, `403 ACCOUNT_BANNED` / `ONBOARDING_REQUIRED` / `POLICY_CONSENT_REQUIRED`. |
| **`VisiblePostSql` (phạm vi feed chính)** | `vn.ishare.discovery.repository.VisiblePostSql` | Đoạn SQL điều kiện chung (`ARCH-001` §5.6 & §5.16): `p.publish_state = 'PUBLISHED' AND p.mod_state = 'NORMAL' AND p.is_removed_from_group = FALSE AND u.status NOT IN ('DEACTIVATED', 'DELETED') AND (p.group_id IS NULL OR (g.privacy = 'PUBLIC' AND g.is_deleted = FALSE AND g.mod_state <> 'HIDDEN'))`. Áp dụng **đồng nhất** cho Guest, User, Mod, Admin trên feed chung (`BR-M14-04`, `BR-M14-05`, `BR-M14-15`, `NOTE-M14-04`). | Chỉ đọc bảng `posts`, `users`, `groups` theo allowlist §5.6; không xét cờ `GROUP_ENABLED`. |
| **`TrendingSnapshotCache` (đề xuất kỹ thuật cho `DB-M14 DD-M14-02` & `BR-M14-19`)** | `vn.ishare.discovery.service.TrendingSnapshotCache` (`@Component`, thread-safe bằng `ConcurrentHashMap` + `Deque` cố định `MAX_RUNS = 3`) | Vì `post_trending_stats`, `topic_trending_stats`, `tag_trending_stats` dùng khóa chính bảng cha (`post_id`, `topic_id`, `tag_id`) nên mỗi lần chạy `TrendingJob` ghi đè bảng DB (`DD-M14-02`). Để một lượt xem đang mở (`K0`) không bị đổi sang lần tính mới (`K1`) khi cuộn (`BR-M14-19`), `TrendingSnapshotCache` lưu tối đa **3 lần tính gần nhất** (`~45–90` phút) dạng bất biến trong bộ nhớ (đơn instance theo `DEC-135`):<br>• `PostTrendingSnapshot(Instant computedAt, List<PostRankEntry> entries)` xếp `(score DESC, publishedAt DESC, postId DESC)`<br>• `TopicTrendingSnapshot(Instant computedAt, List<TaxonomyRankEntry> entries)` xếp `(score DESC, newPostCount DESC, name ASC, id ASC)`<br>• `TagTrendingSnapshot(Instant computedAt, List<TaxonomyRankEntry> entries)` xếp `(score DESC, newPostCount DESC, name ASC, id ASC)`<br>Khi server vừa khởi động (cache rỗng), lần đọc đầu tự nạp 1 snapshot từ bảng `*_trending_stats` trong PostgreSQL. | Nếu `computedAt` trong cursor đã bị đẩy khỏi cửa sổ 3 lượt tính (lượt xem treo quá lâu > 45–90 phút hoặc server vừa restart) → ném `BusinessException(CommonErrorCode.CONFLICT, "Danh sách thịnh hành đã được cập nhật, vui lòng tải lại")` (`409 CONFLICT`, `GAP-SC-M14-001`). |
| **`TrendingReadRepository`** | `vn.ishare.discovery.repository.TrendingReadRepository` (`@Repository`, `JdbcClient` — SQL đọc xuyên module đã duyệt tại `ARCH-001` §5.6) | Allowlist bảng/cột khai báo ở đầu lớp: `posts`, `users`, `groups`, `comments`, `upvotes`, `bookmarks`, `topics`, `tags`, `post_topics`, `post_tags`, `post_trending_stats`, `topic_trending_stats`, `tag_trending_stats`. Cung cấp truy vấn đọc cho cả 2 nhánh xem (lọc sống theo `VisiblePostSql` / `deleted_at IS NULL` / `status = 'ACTIVE'`) và 2 nhánh tính toán của `TrendingJob`. | Chỉ đọc (`SELECT`); không bao giờ thực hiện `INSERT`/`UPDATE`/`DELETE`. |
| **Mã hóa con trỏ & khóa hòa cuối** | `vn.ishare.common.Cursors` | Chuỗi base64url mờ đục mang `computedAt` + khóa sắp xếp + **`id` làm khóa hòa cuối cùng** (`đề xuất kỹ thuật` giải quyết `GAP-SC-M14-002`):<br>• Trending Post: `(computedAtEpochMilli, scoreBits, publishedAtEpochMilli, postId)`<br>• Trending Topic/Tag: `(computedAtEpochMilli, score, newPostCount, name, entityId, lastDisplayedRank)` | Cursor sai định dạng hoặc hỏng base64 → `400 VALIDATION_FAILED` (`Cursors.decode` ném `BusinessException`). |
| **Chốt sở hữu bảng thống kê (ARCH v0.5)** | `vn.ishare.discovery.entity.*` & `vn.ishare.discovery.repository.*` | Theo `ARCH-001` §5.16, §9 #2 và Phụ lục A, cả 3 bảng `post_trending_stats` (`PostTrendingStat`), `topic_trending_stats` (`TopicTrendingStat`), `tag_trending_stats` (`TagTrendingStat`) và 3 Spring Data JPA repository tương ứng thuộc quyền sở hữu mã nguồn của module **`discovery`** (tầng 7). | Không có module nào khác ghi vào 3 bảng này. |

### 3.3 Bảng hợp đồng kiểm lỗi và xử lý GAP dùng chung (`SC-M14`)

| Mã GAP / NOTE nguồn | Nội dung chưa chốt trong FR/SC | Quyết định kỹ thuật áp dụng (đánh dấu đề xuất) | Phạm vi ảnh hưởng |
|---|---|---|---|
| `GAP-SC-M14-001` (`NOTE-M14-01`) | Trước lần tính đầu tiên; trạng thái rỗng Trending Post/Topic/Tag; lỗi tải; con trỏ hết hiệu lực. | **(Đề xuất thiết kế):** (1) Trước lần tính đầu hoặc khi không có mục thỏa điều kiện → trả `200 OK { "items": [], "nextCursor": null }`, FE hiện `EmptyState` trung tính (không CTA điều hướng như Following/Group, không tính điểm on-demand). (2) Lỗi tải/mạng → hiện trạng thái `error` đã bàn giao (`"Chưa tải được bảng tin"`, nút `"Thử lại"`). (3) Cursor hỏng → `400 VALIDATION_FAILED`; cursor trỏ tới lần tính quá 3 lượt trước → `409 CONFLICT`, FE hiển thị thông báo và cho tải lại lượt mới. | `M14_trending-posts`, `M14_trending-topics-tags` |
| `GAP-SC-M14-002` (`NOTE-M14-02`) | Hòa cả điểm và thời điểm đăng (Post); giữ kết quả M05 ổn định giữa các lần cuộn khi danh mục đổi. | **(Đề xuất thiết kế):** (1) Khóa hòa cuối cùng của Post là `post_id DESC`, của Topic/Tag là `id ASC` (ổn định tuyệt đối cho keyset pagination). (2) Giữ tối đa 3 lượt tính trong `TrendingSnapshotCache` cho cả Post, Topic và Tag; mỗi lần cuộn lọc lại trạng thái sống từ DB (`deleted_at IS NULL`, `tags.status = 'ACTIVE'`) rồi tính lại `rank` hiển thị tuần tự. | Cả 4 biến thể |
| `GAP-SC-M14-004` (`NOTE-M14-04`) | Phạm vi quyền Mod/Admin xem bài tác giả `DEACTIVATED` hoặc danh tính thật của bài ẩn danh trên feed chung; nhãn BANNED trên bài ẩn danh. | Áp đúng hợp đồng feed M14: `VisiblePostSql` loại bài của tác giả `DEACTIVATED`/`DELETED` với mọi vai trò trên feed chung (`SC-M14-001 E14/E15`); bài ẩn danh trả `author = null` trên thẻ `PostCard` (không lộ tác giả và không kèm nhãn BANNED để tránh suy luận danh tính). Quyền xem riêng của Mod/Admin thực hiện tại màn hình owner/kiểm duyệt (`M03`/`M08`). | `M14_trending-posts`, `M14_post-trending-job` |
| `GAP-SC-M14-005` (`NOTE-M14-05`) | Lỗi trong lúc job tính điểm hoặc thay đổi dữ liệu đồng thời trong lúc đọc trang. | **(Đề xuất thiết kế):** (1) Job chạy trong một giao dịch PostgreSQL (`deleteAllInBatch` + `saveAll`), nhờ MVCC người đọc không thấy trạng thái nửa vời; nếu lỗi, rollback giữ nguyên dữ liệu cũ và thử lại ở chu kỳ `fixedDelay` kế tiếp (15 phút). (2) `TrendingSnapshotCache` chỉ được cập nhật **sau khi giao dịch DB commit**. (3) Mỗi yêu cầu tải trang là một truy vấn đọc duy nhất theo `READ COMMITTED`, phản ánh trạng thái hợp lệ tại thời điểm đọc. | Cả 4 biến thể |
| `GAP-SC-M14-006` (`NOTE-M14-06`) | Bài vượt tuổi thực 28 ngày trong khi người xem đang giữ kết quả `K0`. | Đã đối chiếu theo `US-M14 NOTE-M14-06` (`FR-M14-03.05`, `BR-M14-11`, `BR-M14-19`): truy vấn đọc trang Trending Post luôn kèm điều kiện `p.published_at >= :nowMinus28Days` song song `VisiblePostSql`; các bài còn lại giữ nguyên điểm và thứ tự của `K0`. Ghi nhận là điểm cần bổ sung rõ vào `ARCH-001` §5.16. | `M14_trending-posts` |

### 3.4 Điểm lệch giữa các nguồn hiện hành và quyết định xử lý

1. **`BookmarkToggle` trên `PostCard` (`ARCH-001` §5.16 & §7.5.4 vs `UI-KIT.md` / `DESIGN.md DD-UI-13` / `PostCard.tsx` / artboard `SCR-M14-01`):**
   - `ARCH-001` §7.5.4 liệt kê `BookmarkToggle` dùng trong `PostCard` và §5.16 nêu `PostCardAssembler` gọi `InteractionQueryService.bookmarkedAmong`.
   - Tuy nhiên, bản bàn giao UI đã chốt (`DESIGN.md DD-UI-13`, `UI-KIT.md` §4.2, `source/frontend/src/shared/ui/PostCard.tsx`, 12 artboard `SCR-M14-01`) **không có** nút hay trạng thái Lưu trên `PostCard` (chỉ có số upvote và bình luận chỉ để xem).
   - **Quyết định:** Theo bàn giao FE đã chốt cho `SCR-M14-01`; `PostCard` không hiển thị `BookmarkToggle`. `PostCardAssembler` vẫn có thể giữ tùy chọn `includeBookmarked` cho nơi khác nếu cần, nhưng ở nhánh Trending Post không cần truy vấn `bookmarks` khi dựng `PostCardView`.
2. **Nhãn `"Tài khoản đã bị khóa"` trên `PostMeta.tsx` (`BR-M14-15` & artboard `SCR-M14-01--long--desktop.dc.html` vs `PostMeta.tsx`):**
   - Artboard `SCR-M14-01--long--desktop.dc.html` và `BR-M14-15` yêu cầu hiện `<span class="is-status is-status--danger">Tài khoản đã bị khóa</span>` cạnh tên tác giả bị ban.
   - `source/frontend/src/shared/ui/PostMeta.tsx` hiện mới có `PostAuthor { displayName, username, avatarUrl? }`, chưa có cờ `banned?: boolean`.
   - **Quyết định:** Đề xuất bổ sung `banned?: boolean` vào `PostAuthor` trong `PostMeta.tsx` và trả `author.banned` trong `PostCardView` từ `UserQueryService.publicAuthor`.
3. **Query string trên URL Trang chủ (`routes.md` / `ARCH-001` §7.5.8 vs cách gọi `?tab=trending`):**
   - `routes.md` v1.1 và `ARCH-001` §7.5.8 định nghĩa `/` là mặc định Thịnh hành › Bài viết, `/?sub=topic`, `/?sub=tag` cho hai mục con và `/?tab=following|group|newest` cho 3 tab còn lại.
   - **Quyết định:** Tuân thủ `routes.md` v1.1 (`/` + `?sub=topic|tag`); nếu người dùng truy cập `/?tab=trending`, `HomeFeedPage` chuẩn hóa về tab Thịnh hành mặc định.

## 4. Sơ đồ phân tích dùng chung (cho hai luồng đọc phía người xem)

Biểu đồ lớp phân tích chuẩn dưới đây bao quát toàn bộ lớp biên, thực thể và quan hệ (giữ nguyên mã quan hệ `R-Mxx-nn` của CD/EC) dùng chung cho cả `M14_trending-posts` và `M14_trending-topics-tags`, không pha tên framework hay kiểu triển khai.

```mermaid
classDiagram
    class HomeFeedBoundary {
        <<boundary>>
        +mainTabs
        +activeTab
        +selectMainTab()
        +reloadFeed()
    }
    class TrendingTabBoundary {
        <<boundary>>
        +trendingSubTabs
        +activeSubTab
        +pinnedSnapshotTime
        +selectSubTab()
        +loadNextPage()
    }
    class TrendingPostListBoundary {
        <<boundary>>
        +postCards
        +hasMorePosts
        +openPostDetail()
        +openAuthorProfile()
        +openGroupPage()
        +openTopicOrTagFilter()
    }
    class TrendingTaxonomyListBoundary {
        <<boundary>>
        +trendingRows
        +hasMoreItems
        +openSearchFilter()
    }
    class TrendingDiscoveryControl {
        <<control>>
        +loadTrendingPosts()
        +loadTrendingTopics()
        +loadTrendingTags()
    }
    class PostTrendingStat {
        <<entity>>
        +score
        +age
        +computedAt
    }
    class Post {
        <<entity>>
        +id
        +title
        +contentText
        +gradeLevel
        +publishedAt
        +publishState
        +modState
        +isAnonymous
        +isRemovedFromGroup
        +upvoteCount
        +commentCount
    }
    class User {
        <<entity>>
        +id
        +username
        +displayName
        +avatar
        +status
    }
    class Group {
        <<entity>>
        +id
        +name
        +privacy
        +modState
        +isDeleted
    }
    class Topic {
        <<entity>>
        +id
        +name
        +deletedAt
    }
    class Tag {
        <<entity>>
        +id
        +name
        +status
    }
    class PostTopic {
        <<entity>>
        +id
    }
    class PostTag {
        <<entity>>
        +id
    }
    class TopicTrendingStat {
        <<entity>>
        +score
        +newPostCount
        +rank
        +computedAt
    }
    class TagTrendingStat {
        <<entity>>
        +score
        +newPostCount
        +rank
        +computedAt
    }

    HomeFeedBoundary "1" *-- "1" TrendingTabBoundary : hosts trending tab
    TrendingTabBoundary "1" *-- "0..1" TrendingPostListBoundary : shows posts subtab
    TrendingTabBoundary "1" *-- "0..1" TrendingTaxonomyListBoundary : shows topic or tag subtab
    TrendingPostListBoundary --> TrendingDiscoveryControl : requests post pages
    TrendingTaxonomyListBoundary --> TrendingDiscoveryControl : requests topic or tag pages
    TrendingDiscoveryControl --> PostTrendingStat : reads ranked posts
    TrendingDiscoveryControl --> TopicTrendingStat : reads ranked topics
    TrendingDiscoveryControl --> TagTrendingStat : reads ranked tags
    Post <|-- PostTrendingStat : R-M14-01
    User "1" -- "0..*" Post : R-M03-05
    Group "0..1" -- "0..*" Post : R-M03-06
    Post "1" o-- "0..3" PostTopic : R-M05-02
    Topic "1" -- "0..*" PostTopic : R-M05-01
    Post "1" o-- "0..5" PostTag : R-M05-04
    Tag "1" -- "0..*" PostTag : R-M05-03
    Topic <|-- TopicTrendingStat : R-M05-15
    Tag <|-- TagTrendingStat : R-M05-16
```

![Biểu đồ lớp phân tích dùng chung — M14 Khám phá nội dung thịnh hành](diagrams/common-analysis-classes.svg)

## 5. Sơ đồ lớp Client dùng chung

Cả hai biến thể phía người xem (`M14_trending-posts` và `M14_trending-topics-tags`) dùng chung trang `HomeFeedPage` (`SCR-M14-01`), thanh tab chính/phụ (`Tabs`, `TrendingTabs`), cổng gọi API (`discoveryApi`, `apiFetch`, `useSession`) và xử lý lỗi tập trung (`AppGate`). Biểu đồ lớp Client chuẩn dưới đây được định nghĩa một lần và nhúng lại trong tài liệu chi tiết và báo cáo của hai biến thể đọc.

```mermaid
classDiagram
    class HomeFeedPage {
        <<page>>
        -activeTab: FeedTab
        -activeSubTab: TrendingSubTab
        -trendingSessionNonce: number
        -searchParams: URLSearchParams
        +handleMainTabChange(tab: FeedTab) void
        +handleSubTabChange(sub: TrendingSubTab) void
        +render() JSX.Element
    }
    class TrendingTabs {
        <<component>>
        +subTab: TrendingSubTab
        +sessionNonce: number
        +onSubTabChange(sub: TrendingSubTab) void
        +render() JSX.Element
    }
    class Tabs {
        <<shared/ui>>
        +label: string
        +tabs: TabItem[]
        +value: string
        +sub: boolean
        +onChange(id: string) void
    }
    class FeedList {
        <<component>>
        +items: PostCardView[]
        +isLoading: boolean
        +isFetchingNextPage: boolean
        +hasNextPage: boolean
        +error: ApiError | null
        +onLoadMore() void
        +onRetry() void
    }
    class PostCard {
        <<shared/ui>>
        +title: string
        +href: string
        +excerpt: string | null
        +author: PostAuthor | null
        +time: string
        +grade: 10 | 11 | 12 | null
        +group: GroupLink | null
        +topics: TopicLink[]
        +tags: string[]
        +upvotes: number
        +comments: number
        +headingLevel: 2 | 3
    }
    class PostMeta {
        <<shared/ui>>
        +author: PostAuthor | null
        +time: string
        +showUsername: boolean
    }
    class TrendingTaxonomyList {
        <<component>>
        +kind: 'topic' | 'tag'
        +items: TrendingTaxonomyItem[]
        +isLoading: boolean
        +isFetchingNextPage: boolean
        +hasNextPage: boolean
        +error: ApiError | null
        +onLoadMore() void
        +onRetry() void
    }
    class List {
        <<shared/ui>>
        +ordered: boolean
        +label: string
    }
    class TrendingRow {
        <<shared/ui>>
        +rank: number
        +kind: 'topic' | 'tag'
        +name: string
        +href: string
        +points: number
    }
    class EmptyState {
        <<shared/ui>>
        +icon: IconName
        +title: string
        +description: string
        +actionLabel: string | null
        +onAction() void
    }
    class Skeleton {
        <<shared/ui>>
        +variant: 'avatar' | 'title' | 'line'
    }
    class discoveryHooks {
        <<hooks>>
        +useTrendingPosts(sessionNonce: number) UseInfiniteQueryResult~CursorPage~PostCardView~~
        +useTrendingTopics(sessionNonce: number) UseInfiniteQueryResult~CursorPage~TrendingTopicView~~
        +useTrendingTags(sessionNonce: number) UseInfiniteQueryResult~CursorPage~TrendingTagView~~
    }
    class discoveryApi {
        <<api>>
        +getTrendingPosts(cursor?: string, signal?: AbortSignal) Promise~CursorPage~PostCardView~~
        +getTrendingTopics(cursor?: string, signal?: AbortSignal) Promise~CursorPage~TrendingTopicView~~
        +getTrendingTags(cursor?: string, signal?: AbortSignal) Promise~CursorPage~TrendingTagView~~
    }
    class SharedApi {
        <<shared/api>>
        +apiFetch~T~(path: string, options?: RequestOptions) Promise~T~
        +onGlobalError(listener: GlobalErrorListener) void
    }
    class SharedAuth {
        <<shared/auth>>
        +useSession() SessionState
        +getToken() string | null
        +refreshOnce() Promise~boolean~
    }
    class CursorPage~T~ {
        <<dto>>
        +items: T[]
        +nextCursor: string | null
    }
    class ApiError {
        <<error>>
        +status: number
        +code: string
        +detail: string | null
        +errors: FieldError[]
    }

    HomeFeedPage --> Tabs : renders 4 main tabs
    HomeFeedPage --> TrendingTabs : renders when activeTab is trending
    HomeFeedPage --> SharedAuth : reads viewer session
    TrendingTabs --> Tabs : renders 3 subtabs
    TrendingTabs --> FeedList : mounts for posts subtab
    TrendingTabs --> TrendingTaxonomyList : mounts for topic or tag subtab
    TrendingTabs --> discoveryHooks : queries infinite pages
    FeedList --> PostCard : renders each post
    FeedList --> EmptyState : renders error or empty
    FeedList --> Skeleton : renders initial loading
    PostCard --> PostMeta : renders author and banned badge
    TrendingTaxonomyList --> List : renders ordered list
    TrendingTaxonomyList --> TrendingRow : renders each ranked item
    TrendingTaxonomyList --> EmptyState : renders error or empty
    TrendingTaxonomyList --> Skeleton : renders initial loading
    discoveryHooks --> discoveryApi : invokes fetchers
    discoveryApi --> SharedApi : calls apiFetch
    discoveryApi ..> CursorPage~T~ : returns
    SharedApi --> SharedAuth : attaches bearer or refreshes
    SharedApi ..> ApiError : throws on HTTP error
```

![Biểu đồ lớp Client dùng chung — SCR-M14-01 Tab Thịnh hành](diagrams/common-client-classes.svg)

## 6. Sơ đồ tuần tự cổng đọc dùng chung phía Server

Hai biến thể đọc (`M14_trending-posts` và `M14_trending-topics-tags`) cùng đi qua cổng `RequestGateFilter` (xác thực JWT tùy chọn + kiểm `MAINTENANCE_MODE` và trạng thái tài khoản qua `AccountGate`) trước khi vào `TrendingController`. Sơ đồ dưới đây chuẩn hóa đoạn tiền xử lý chung này để các biến thể tham chiếu ngắn gọn.

```mermaid
sequenceDiagram
    autonumber
    participant Client as SPA Client (apiFetch)
    participant Filter as RequestGateFilter
    participant Switch as FeatureSwitchService
    participant Gate as AccountGate (AccountGateImpl)
    participant Ctrl as TrendingController
    participant Handler as ApiExceptionHandler

    Client->>Filter: GET /api/v1/trending/{posts|topics|tags}?cursor=... (optional Bearer JWT)
    Filter->>Switch: isOn(ConfigSwitchName.MAINTENANCE_MODE)
    Switch-->>Filter: maintenanceOn

    alt Đã xác thực JWT (User / Mod / Admin)
        Filter->>Gate: check(jwtUserId, jwtSessionId, requestPath)
        Gate-->>Filter: GateResult(decision, currentRole)
        alt maintenanceOn == true && currentRole != ADMIN
            Filter-->>Client: 503 application/problem+json (code = MAINTENANCE)
        else decision == SESSION_REVOKED
            Filter-->>Client: 401 application/problem+json (code = UNAUTHENTICATED)
        else decision == BANNED / ONBOARDING_REQUIRED / POLICY_CONSENT_REQUIRED
            Filter-->>Client: 403 application/problem+json (code tương ứng)
        else decision == ALLOW
            Note over Filter: Cập nhật SecurityContext theo currentRole từ DB,<br/>không kiểm GROUP_ENABLED hay GAMIFICATION_ENABLED (BR-M14-22)
            Filter->>Ctrl: tiếp tục chuỗi filter vào TrendingController
            Ctrl-->>Client: 200 OK CursorPage<T>
        end
    else Guest (không gửi JWT)
        alt maintenanceOn == true
            Filter-->>Client: 503 application/problem+json (code = MAINTENANCE)
        else maintenanceOn == false
            Filter->>Ctrl: tiếp tục chuỗi filter (viewerId = null)
            Ctrl-->>Client: 200 OK CursorPage<T>
        end
    end

    Note over Ctrl,Handler: Nếu controller/service ném BusinessException (400 VALIDATION_FAILED, 409 CONFLICT),<br/>Spring MVC chuyển cho @RestControllerAdvice ApiExceptionHandler trả ProblemDetail
```

![Sơ đồ tuần tự cổng đọc dùng chung phía Server — RequestGateFilter và TrendingController](diagrams/common-server-gate-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Tiếp nhận yêu cầu đọc bảng xếp hạng thịnh hành:** `SPA Client (apiFetch)` gửi `GET /api/v1/trending/{posts|topics|tags}?cursor=...` tới `RequestGateFilter` (có thể kèm header `Authorization: Bearer <accessToken>` nếu người xem đã đăng nhập, hoặc không kèm token nếu là Guest do endpoint mở `permitAll`).
2. **Kiểm tra trạng thái bảo trì hệ thống:** `RequestGateFilter` gọi `FeatureSwitchService.isOn(ConfigSwitchName.MAINTENANCE_MODE)` trước khi vào logic nghiệp vụ để quyết định có chặn lưu lượng chung trong thời gian bảo trì hay không.
3. **Nhận cờ bảo trì hiện hành:** `FeatureSwitchService` trả giá trị boolean `maintenanceOn` về cho `RequestGateFilter`.
4. **Kiểm tra phiên và tài khoản đối với người xem đã đăng nhập (`Nhánh Đã xác thực JWT`):** Khi request mang JWT hợp lệ, `RequestGateFilter` gọi `AccountGateImpl.check(jwtUserId, jwtSessionId, requestPath)` để xác minh phiên `sid` chưa bị thu hồi, nạp vai trò thực tế hiện tại từ DB (`currentRole`) và kiểm tra các điều kiện chặn tài khoản.
5. **Nhận kết quả cổng tài khoản:** `AccountGateImpl` trả bản ghi `GateResult(decision, currentRole)` về cho `RequestGateFilter` làm căn cứ quyết định cho đi tiếp hay từ chối.
6. **Chặn non-Admin khi hệ thống đang bảo trì (`Nhánh maintenanceOn == true && currentRole != ADMIN`):** Nếu hệ thống bật chế độ bảo trì và vai trò thực tế trong DB không phải `ADMIN`, `RequestGateFilter` ngắt ngay chuỗi xử lý và trả `503 Service Unavailable` dạng `application/problem+json` (`code = MAINTENANCE`) về cho `SPA Client` để `AppGate` chuyển sang màn hình bảo trì `SCR-SHARED-03`.
7. **Từ chối phiên đã bị thu hồi (`Nhánh decision == SESSION_REVOKED`):** Nếu phiên `sid` đã bị đăng xuất hoặc thu hồi từ máy chủ, `RequestGateFilter` trả ngay `401 Unauthorized` (`code = UNAUTHENTICATED`) về cho `SPA Client`.
8. **Chặn tài khoản chưa đủ điều kiện sử dụng (`Nhánh decision == BANNED / ONBOARDING_REQUIRED / POLICY_CONSENT_REQUIRED`):** Khi tài khoản đang bị khóa, chưa hoàn tất bước thiết lập ban đầu hoặc chưa đồng ý phiên bản chính sách hiện hành, `RequestGateFilter` chặn request và trả `403 Forbidden` kèm `code` tương ứng để `AppGate` chuyển tới `/banned`, `/register/verify|setup` hoặc `SCR-M01-10`.
9. **Cho phép người xem đã đăng nhập đi tiếp vào controller (`Nhánh decision == ALLOW`):** `RequestGateFilter` ghi nhận vai trò `currentRole` từ DB vào `SecurityContext` — đồng thời cố ý **không** kiểm cờ `GROUP_ENABLED` hay `GAMIFICATION_ENABLED` theo `BR-M14-22` — rồi chuyển request qua chuỗi filter vào `TrendingController`.
10. **Trả kết quả thịnh hành cho người xem đã đăng nhập:** `TrendingController` ủy thác xuống `TrendingService` và trả phản hồi `200 OK` chứa JSON `CursorPage<T>` (danh sách mục thịnh hành và `nextCursor`) về cho `SPA Client`.
11. **Chặn Guest khi hệ thống đang bảo trì (`Nhánh Guest → maintenanceOn == true`):** Với người xem không gửi JWT, khi `MAINTENANCE_MODE` đang bật thì không có ngoại lệ `ADMIN`, nên `RequestGateFilter` trả ngay `503 Service Unavailable` (`code = MAINTENANCE`) về cho `SPA Client`.
12. **Cho phép Guest đi tiếp khi hệ thống bình thường (`Nhánh Guest → maintenanceOn == false`):** `RequestGateFilter` cho phép yêu cầu công khai đi tiếp vào `TrendingController` với ngữ cảnh `viewerId = null`.
13. **Trả kết quả thịnh hành công khai cho Guest:** `TrendingController` hoàn tất đọc bảng xếp hạng chung (giống hệt dữ liệu dành cho người xem đã đăng nhập) và trả `200 OK` kèm JSON `CursorPage<T>` về cho `SPA Client`. Nếu trong quá trình xử lý controller hoặc service ném `BusinessException` (`400 VALIDATION_FAILED` do con trỏ hỏng hoặc `409 CONFLICT` do snapshot quá 3 lượt tính), Spring MVC sẽ tự động chuyển ngoại lệ sang `@RestControllerAdvice` `ApiExceptionHandler` để ánh xạ thành phản hồi RFC 9457 `ProblemDetail`.

<!-- sequence-steps:authored:end -->
