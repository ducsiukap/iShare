<!-- [Vietnamese Doc] Phân tích và thiết kế tĩnh cho biến thể M14_trending-topics-tags — Xem Chủ đề & Tag thịnh hành. -->

# M14 — Xem Chủ đề & Tag thịnh hành (`M14_trending-topics-tags`): phân tích và thiết kế tĩnh

- **Biến thể đã chốt:** `M14_trending-topics-tags` (`UC-M14-020`, `UC-M14-002`, `UC-M14-004`; `SC-M14-002`).
- **Tài liệu liên quan:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Chi tiết thực thi](detail.md) · [Báo cáo thiết kế](report.md).
- **Trạng thái nguồn:** `FR-M14 v1.1` (Đã chốt), `FR-M05 v1.7` (Đã chốt), `US-M14` (Chờ duyệt), `SC-M14 v1.5` (Đang soạn — `GAP-SC-M14-001/002/005`), `ARCH-001 v0.5` (Chờ duyệt triển khai), `DB-M05 v1.0` & `CD-M05 v1.0` (Đã chốt, lưu ý bảng đầu `CD-M05` còn ghi bản nháp 0.1), `UI-KIT v1.2` / `DESIGN v1.3` / artboard `SCR-M14-01--trending-topics--desktop.dc.html` (Đã chốt).

---

## 1. Phân tích

### 1.1 Đọc theo từng bước kịch bản (`SC-M14-002`)

Các bước mở khung Trang chủ, chuyển tab chính và chuyển mục con dùng chung (`A00`–`A00c`) đã phân tích tại [M14-00 §3.1](../M14_common/detail.md#31-giai-đoạn-chung-s1--khởi-tạo-khung-trang-chủ-scr-m14-01--chuyển-tabmục-con-thịnh-hành). Bảng dưới đây phân rã các bước đặc thù của `SC-M14-002` (M1–M4 và các nhánh E1–E7):

| Bước SC và kết quả quan sát | Màn hình / hội thoại | Control vào / ra / gửi | Thao tác logic, đầu vào, kết quả và chủ sở hữu |
|---|---|---|---|
| `SC-M14-002/M1–M2`, `E2.1`, `E3.1`, `E5.1–E5.2`, `E6.1–E6.2`, `E7.1–E7.2`: Guest/User/Mod/Admin đang ở tab Thịnh hành chọn mục con `Chủ đề` → nhận tối đa 20 Chủ đề có `score > 0`, chưa bị xóa khỏi danh mục (`deleted_at IS NULL`), xếp đúng thứ tự M05 (`score DESC`, `newPostCount DESC`, `name ASC`, `id ASC`), gắn thứ hạng `1..20` không trùng nhau. | `SCR-M14-01` (`TrendingTabBoundary` → `TrendingTaxonomyListBoundary`) | `trendingSubTabs[topic]` (`sub`), `trendingRows` (`out`), `hasMoreItems` (`out`) | `A06` `loadTrendingTopics(cursor = null)` → `(items[1..20], nextCursor)` từ bản chụp `TopicTrendingStat` hiện hành, lọc bỏ Topic `deleted_at != null` và `score <= 0`, tính `rank` tuần tự lúc đọc · Chủ sở hữu: `TrendingDiscoveryControl`. |
| `SC-M14-002/M3–M4`, `E2.2–E2.3`, `E5.3–E5.4`, `E6.3–E6.4`, `E7.3–E7.4`: Cuộn tới cuối 20 Chủ đề đầu (`D-TOPIC` gồm `T01`–`T23`) → tải tiếp phần sau `T20` trong cùng lần tính, trả `T21`–`T23` (hạng `21..23`) và `nextCursor = null`, dừng tải thêm. | `SCR-M14-01` (`TrendingTaxonomyListBoundary`) | `scrollSentinel` (`in`), `trendingRows` (`out`) | `A07` `loadNextTrendingTopics(cursor)` → `(items[21..23], nextCursor = null)` tiếp nối đúng snapshot đã ghim, lọc lại `deleted_at IS NULL` và đánh tiếp hạng `lastDisplayedRank + 1` · Chủ sở hữu: `TrendingDiscoveryControl`. |
| `SC-M14-002/E1.1–E1.4`, `E4.1–E4.4`: Chọn mục con `Tag` (`D-TAG` gồm `TG01`–`TG23` hoạt động, `TG-DISABLED` vô hiệu hóa, `TG00` điểm 0) → chỉ nhận Tag `ACTIVE` và `score > 0`, tối đa 20 mục/lần, cuộn nhận tiếp `TG21`–`TG23` rồi dừng. | `SCR-M14-01` (`TrendingTaxonomyListBoundary`) | `trendingSubTabs[tag]` (`sub`), `trendingRows` (`out`) | `A08` `loadTrendingTags(cursor)` → `(items, nextCursor)` từ bản chụp `TagTrendingStat`, lọc sống `tags.status = 'ACTIVE'` và `score > 0`, tính `rank` tuần tự lúc đọc · Chủ sở hữu: `TrendingDiscoveryControl`. |
| `SC-M14-002` (mở rộng từ `FR-M14-02.06`, `UI-KIT` §4.4, `DD-UI-49`): Bấm một dòng Chủ đề hoặc Tag trên danh sách → điều hướng sang trang tìm kiếm & duyệt lọc `SCR-M06-02` với bộ lọc tương ứng. | `SCR-M14-01` → `SCR-M06-02` | `trendingRowLink` (`sub`) | `A09` `openTaxonomySearchFilter(kind, idOrName)` → chuyển hướng sang `/search?topic={id}` (nếu `kind = topic`) hoặc `/search?tag={name}` (nếu `kind = tag`, không mang ký tự `#` trên URL) · Chủ sở hữu: `TrendingTaxonomyListBoundary`. |
| `GAP-SC-M14-001` (`NOTE-M14-01`): Chưa có lần tính đầu tiên, không có Chủ đề/Tag nào có `score > 0`, lỗi tải hoặc con trỏ quá 3 lượt tính (`409 CONFLICT`). | `SCR-M14-01` (`TrendingTaxonomyListBoundary`) | `emptyState` (`out`), `errorAlert` (`out`), `retryButton` (`sub`) | `A10` `handleEmptyOrErrorState(reason)` → hiển thị trạng thái rỗng trung tính (không CTA), thông báo lỗi kèm `"Thử lại"`, hoặc cảnh báo snapshot cũ kèm `"Tải danh sách mới"` · Chủ sở hữu: `TrendingTaxonomyListBoundary`. |

> **Khác biệt bản chất với `M14_trending-posts`:** Nhánh Chủ đề & Tag **không** gọi `UC-M14-003` (`VisiblePostSql`) và **không** gọi `PostCardAssembler` (`SC-M14` §3 bảng `Quan hệ US`). Quy tắc lọc bài hợp lệ đã được thực hiện trong tác vụ nền `M14_topic-tag-trending-job` (`AUT-M05-001`); lúc đọc, server chỉ kiểm tra lại danh mục sống (`topics.deleted_at IS NULL` hoặc `tags.status = 'ACTIVE'`) và điều kiện `score > 0`, đồng thời tính `rank` tại thời điểm đọc theo `DB-M05` §5.1 (`DD-M05-01`).

### 1.2 Sơ đồ lớp phân tích

Biến thể `M14_trending-topics-tags` tái sử dụng trực tiếp biểu đồ lớp phân tích chuẩn của toàn tính năng tại [M14-00 §4](../M14_common/detail.md#4-sơ-đồ-phân-tích-dùng-chung-cho-hai-luồng-đọc-phía-người-xem) (tập trung vào `HomeFeedBoundary`, `TrendingTabBoundary`, `TrendingTaxonomyListBoundary`, `TrendingDiscoveryControl`, `Topic`, `Tag`, `TopicTrendingStat` với quan hệ `R-M05-15`, và `TagTrendingStat` với quan hệ `R-M05-16`).

![Biểu đồ lớp phân tích dùng chung — M14 Khám phá nội dung thịnh hành](../M14_common/diagrams/common-analysis-classes.svg)

### 1.3 Kiểm tra quy tắc phân tích

- **Độc lập công nghệ:** Sơ đồ phân tích chỉ gồm stereotype `<<boundary>>`, `<<control>>`, `<<entity>>`, giữ nguyên mã quan hệ `R-M05-15` (`Topic <|-- TopicTrendingStat`) và `R-M05-16` (`Tag <|-- TagTrendingStat`) theo `CD-M05`.
- **Thuộc tính phân tích vs triển khai (`DD-M05-01`):** Trong `CD-M05` mức phân tích, `TopicTrendingStat` và `TagTrendingStat` có thuộc tính khái niệm `rank`; khi sang thiết kế vật lý (`DB-M05` §5.1), cột `rank` bị loại khỏi DB để tránh lệch thứ hạng khi Tag bị vô hiệu hóa giữa kỳ — `rank` được tính dẫn xuất tuần tự lúc đọc (`BR-M05-31`).
- **Tách phạm vi điều phối:** Không ghép luồng vô hiệu hóa Tag (`UC-M05-009`), kích hoạt lại Tag (`UC-M05-010`) hay lọc bài tại trang tìm kiếm (`M06`) vào sơ đồ này; chỉ dừng ở điểm điều hướng `SCR-M06-02`.

### 1.4 Quy tắc nghiệp vụ và điều kiện biên cần bảo toàn sang thiết kế

| Quy tắc nguồn | Yêu cầu bất biến | Cách bảo toàn trong thiết kế |
|---|---|---|
| `FR-M14-02.06`, `FR-M05-05.14`, `BR-M14-24` | Chỉ hiển thị mọi Chủ đề / Tag có `score > 0`; không có mục điểm `0` và không áp giới hạn Top-N cố định (hiển thị hết mọi mục điểm dương theo từng trang 20 mục). | `TrendingJob` chỉ ghi dòng `score > 0`; truy vấn đọc vẫn chặn `s.score > 0` để phòng ngừa dữ liệu bẩn; phân trang keyset tải tiếp tới hết (`nextCursor = null`). |
| `FR-M05-05.07`, `FR-M05-05.10`, `BR-M05-26`, `DB-M05` §5.1 | Tag bị vô hiệu hóa (`DISABLED`) và Topic đã bị xóa khỏi danh mục (`deleted_at IS NOT NULL`) không được xuất hiện trên Trending ngay lập tức kể cả giữa chu kỳ tính. | `TrendingReadRepository.findActiveTopicStates` / `findActiveTagStates` lọc sống `t.deleted_at IS NULL` và `t.status = 'ACTIVE'` ngay tại thời điểm đọc từng trang. |
| `FR-M05-05.09`, `BR-M05-31`, `DD-M05-01` | Xếp hạng: `score DESC` → `new_post_count DESC` → tên `A–Z` (tiếng Việt/Unicode) → mỗi mục một thứ hạng duy nhất (`1, 2, 3…`), không đồng hạng. | Snapshot sắp xếp `(score DESC, newPostCount DESC, name ASC, id ASC)` (khóa hòa cuối `id ASC` đề xuất cho `GAP-SC-M14-002`); `rank` tính dẫn xuất `lastDisplayedRank + 1, +2…` sau khi đã lọc sống các mục còn hợp lệ. |
| `FR-M14-02.10/.11/.12`, `BR-M14-19`, `GAP-SC-M14-002` | Cuộn tải tiếp giữ ổn định một lần tính trong cùng lượt xem; tối đa 20 mục/lần; không lặp hoặc bỏ sót khi có lần tính mới. | `TrendingSnapshotCache` lưu tối đa 3 lượt tính gần nhất cho cả Topic và Tag; con trỏ ghim `computedAt` + khóa sắp xếp + `lastDisplayedRank`; nếu quá 3 lượt trả `409 CONFLICT`. |
| `FR-M14-02.07`, `BR-M14-22` | Không có banner "Có bài mới"; không phụ thuộc cờ `GROUP_ENABLED` / `GAMIFICATION_ENABLED`; mọi vai trò Guest/User/Mod/Admin thấy cùng bảng xếp hạng. | Endpoint `permitAll` qua `RequestGateFilter` (chỉ kiểm `MAINTENANCE_MODE` và `AccountGate` khi có JWT), không cá nhân hóa theo `viewerId`. |

---

## 2. Thiết kế tĩnh

### 2.1 Bố cục và trạng thái màn hình (`SCR-M14-01` — mục con `Chủ đề` và `Tag`)

Đối chiếu trực tiếp từ artboard `SCR-M14-01--trending-topics--desktop.dc.html`, `DESIGN.md` (`DD-UI-49`) và `source/frontend/src/shared/ui/TrendingRow.tsx`:

- **Bố cục chuẩn (một cột đọc `680px`):**
  1. **Thanh 4 tab chính (`Tabs`):** `Thịnh hành` (đang chọn), `Đang theo dõi`, `Nhóm`, `Mới nhất`.
  2. **Thanh 3 mục con (`Tabs sub={true}`):** `Bài viết`, `Chủ đề` (URL `/?sub=topic`), `Tag` (URL `/?sub=tag`).
  3. **Danh sách có thứ tự (`<List ordered>`):** Mỗi dòng là một `<TrendingRow>` gồm 3 phần thẳng hàng:
     - Cột hạng trái (số thứ tự `1`, `2`, `3…` kiểu `tabular-nums`, chiều rộng cố định `24px`);
     - Nhãn giữa: nếu `kind="topic"` hiển thị `<Icon name="category" size="sm" />` + tên Chủ đề (ví dụ `Toán học`); nếu `kind="tag"` hiển thị `#${name}` (ví dụ `#toán12`, theo `DD-UI-49` dùng chung component `TrendingRow`);
     - Điểm phải (`tabular-nums`): `${points} điểm` (ví dụ `142 điểm`, `12 điểm`).
  4. **Hành vi bấm dòng:** Cả dòng `<TrendingRow>` là `<a class="is-list-item is-list-item--link">` dẫn tới `SCR-M06-02` (`/search?topic={id}` hoặc `/search?tag={name}`).
- **Các trạng thái màn hình:**
  - `loading` (tải trang đầu): hiện 5 dòng `Skeleton` mảnh dạng danh sách;
  - `default` (có dữ liệu): danh sách `TrendingRow`, tự động tải tiếp qua `IntersectionObserver` khi cuộn gần cuối (`hasNextPage = true`);
  - `loading-more`: hiện dòng chờ mảnh ở cuối danh sách trong lúc gọi trang tiếp theo;
  - `empty` (chưa có lần tính đầu hoặc không có Chủ đề/Tag nào đạt `score > 0`): `EmptyState` trung tính (`"Chưa có chủ đề thịnh hành"` / `"Chưa có tag thịnh hành"`, không CTA);
  - `error` (lỗi tải đầu): `EmptyState` `"Chưa tải được danh sách thịnh hành"` kèm nút `"Thử lại"`;
  - `stale-snapshot` (`409 CONFLICT` khi cuộn sau quá 3 lần tính): giữ nguyên các dòng đã tải, hiện `InlineAlert` ở chân danh sách kèm nút `"Tải danh sách mới"` (`GAP-SC-M14-001`).

### 2.2 Các lớp Client cụ thể và thuộc tính

Biến thể dùng chung bộ lớp Client đã định nghĩa tại [M14-00 §5](../M14_common/detail.md#5-sơ-đồ-lớp-client-dùng-chung) (`HomeFeedPage`, `TrendingTabs`, `Tabs`, `TrendingTaxonomyList`, `List`, `TrendingRow`, `EmptyState`, `Skeleton`, `discoveryHooks`, `discoveryApi`, `SharedApi`, `SharedAuth`). Dưới đây là tách rõ **thuộc tính hiển thị** và **trạng thái ẩn** cho nhánh Chủ đề & Tag:

#### Bảng 2.2a — Dữ liệu hiển thị trên màn hình (nhánh Chủ đề & Tag)

| Thành phần UI (`shared/ui` / `features/discovery`) | Thuộc tính hiển thị & kiểu | Nguồn dữ liệu | Quy tắc hiển thị & tương tác |
|---|---|---|---|
| `TrendingTaxonomyList` (`features/discovery/components`) | `kind: 'topic' \| 'tag'`, `items: TrendingTaxonomyItem[]`, `isLoading: boolean`, `isFetchingNextPage: boolean` | `useTrendingTopics(sessionNonce)` hoặc `useTrendingTags(sessionNonce)` | Render `<List ordered label={kind === 'topic' ? 'Chủ đề thịnh hành' : 'Tag thịnh hành'}>` chứa các `TrendingRow`. |
| `TrendingRow` (`shared/ui/TrendingRow.tsx`) | `rank: number`, `kind: 'topic' \| 'tag'`, `name: string`, `href: string`, `points: number` | Ánh xạ từ `TrendingTopicView` (`href = '/search?topic=' + item.id`) hoặc `TrendingTagView` (`href = '/search?tag=' + encodeURIComponent(item.name)`) | `rank` hiển thị số nguyên dương không trùng (`1..N`); `kind='topic'` gắn icon `category`, `kind='tag'` ghép tiền tố `#` (`DD-UI-49`); `points` định dạng `${points} điểm`. Bấm dòng điều hướng `SCR-M06-02`. |
| `EmptyState` / `InlineAlert` (`shared/ui`) | `icon`, `title`, `description`, `actionLabel` | Trạng thái `items.length === 0` hoặc `error` từ hook | Rỗng → thông báo trung tính không CTA; lỗi tải đầu → `"Thử lại"`; lỗi `409 CONFLICT` khi cuộn → `"Tải danh sách mới"` ở chân danh sách. |

#### Bảng 2.2b — Trạng thái ẩn và dữ liệu điều phối (không vẽ trực tiếp lên DOM)

| Trạng thái ẩn & kiểu | Lớp sở hữu | Khởi tạo & nguồn cập nhật | Điều kiện reset / hủy |
|---|---|---|---|
| `activeSubTab: 'post' \| 'topic' \| 'tag'` | `HomeFeedPage` | Đọc từ `searchParams.get('sub')`; `'topic'` → `/?sub=topic`, `'tag'` → `/?sub=tag`. | Reset về `'post'` khi người dùng rời sang tab chính khác rồi quay lại `Thịnh hành`. |
| `trendingSessionNonce: number` | `HomeFeedPage` | Khởi tạo `1`; **không** thay đổi khi đổi giữa `post` / `topic` / `tag` (`SC-M14-001 E3`). | Tăng `+1` khi rời tab chính `Thịnh hành` rồi quay lại, hoặc khi người dùng bấm `"Tải danh sách mới"` sau `409 CONFLICT`. |
| `topicPagesCache` (`['discovery', 'trending', 'topics', sessionNonce]`) và `tagPagesCache` (`['discovery', 'trending', 'tags', sessionNonce]`) | TanStack Query (`useTrendingTopics`, `useTrendingTags`) | Lưu mảng `CursorPage<TrendingTopicView \| TrendingTagView>`, `pageParam = lastPage.nextCursor`, `staleTime: Infinity`, `refetchOnWindowFocus: false`. | Bị xóa khi `trendingSessionNonce` tăng hoặc reload trang. |
| `abortController.signal: AbortSignal` | TanStack Query truyền vào `discoveryApi` | Tự tạo cho mỗi lần gọi `getTrendingTopics` / `getTrendingTags`. | Tự hủy khi chuyển nhanh giữa `Chủ đề` ↔ `Tag` hoặc unmount trang. |
| `scrollSentinelRef: RefObject<HTMLDivElement>` | `TrendingTaxonomyList` | Gắn với `IntersectionObserver` (`rootMargin: '200px'`). | Chỉ gọi `fetchNextPage()` khi `hasNextPage && !isFetchingNextPage && !isFetchNextPageError`. |

### 2.3 Phân bổ tầng Backend và phạm vi module

Mọi thành phần đọc Chủ đề & Tag thịnh hành nằm trong **`vn.ishare.discovery`** (tầng 7 — `ARCH-001` §5.16 & Phụ lục A), dùng hạ tầng cổng chung của **`vn.ishare.common`** (tầng 1):

| Tầng | Lớp / Interface (`package`) | Trách nhiệm chính trong `M14_trending-topics-tags` |
|---|---|---|
| **Cổng HTTP chung** | `RequestGateFilter` (`vn.ishare.common.controller`) → `AccountGate` (`vn.ishare.common.service.interfaces`) | Cổng `permitAll` cho `GET /api/v1/trending/topics` và `GET /api/v1/trending/tags`; kiểm `MAINTENANCE_MODE` (`503`) và `AccountGate` nếu có Bearer JWT (`401`/`403`). Không kiểm `GROUP_ENABLED`/`GAMIFICATION_ENABLED`. |
| **Controller** | `TrendingController` (`vn.ishare.discovery.controller`) | Tiếp nhận `GET /api/v1/trending/topics?cursor=` và `GET /api/v1/trending/tags?cursor=`, ủy quyền `TrendingService.topics(cursor)` và `TrendingService.tags(cursor)`, trả `200 OK` bọc `CursorPage<TrendingTopicView>` / `CursorPage<TrendingTagView>`. |
| **Service Interface** | `TrendingService` (`vn.ishare.discovery.service.interfaces`) | Khai báo hợp đồng `topics(String cursor)` và `tags(String cursor)` (cùng `posts(...)` của nhánh bài viết). |
| **Service Impl** | `TrendingServiceImpl` (`vn.ishare.discovery.service.impl`) | `@Transactional(readOnly = true)`: giải mã con trỏ `TaxonomyTrendingCursor`, tra snapshot trong `TrendingSnapshotCache` (nạp cold-start từ DB nếu cache rỗng), cắt phần ứng viên sau con trỏ, gọi `TrendingReadRepository` lọc sống (`deleted_at IS NULL` / `status = 'ACTIVE'`), tính `rank` tuần tự từ `lastDisplayedRank + 1`, dựng tối đa 20 DTO và mã hóa `nextCursor`. |
| **Cache (đề xuất)** | `TrendingSnapshotCache` (`vn.ishare.discovery.service`) | Giữ tối đa 3 lượt tính bất biến gần nhất (`TopicTrendingSnapshot`, `TagTrendingSnapshot`), mỗi snapshot chứa `computedAt` và danh sách `TaxonomyRankEntry(id, name, score, newPostCount)` đã xếp sẵn `(score DESC, newPostCount DESC, name ASC, id ASC)`. |
| **SQL Read-Only Repo** | `TrendingReadRepository` (`vn.ishare.discovery.repository`, `JdbcClient`) | Allowlist `topics`, `tags`, `topic_trending_stats`, `tag_trending_stats`. Cung cấp `loadLatestTopicSnapshot()`, `loadLatestTagSnapshot()`, `findActiveTopicIds(candidateIds)`, `findActiveTagIds(candidateIds)`. |
| **Cursor Utility** | `Cursors` (`vn.ishare.common`) | `encodeTaxonomyTrending(computedAt, score, newPostCount, name, entityId, lastDisplayedRank)` và `decodeTaxonomyTrending(cursor)` (base64url mờ đục; hỏng định dạng → ném `BusinessException(VALIDATION_FAILED)`). |
| **Entity (sở hữu bởi `discovery`)** | `TopicTrendingStat`, `TagTrendingStat` (`vn.ishare.discovery.entity`); đọc `Topic`, `Tag` (`vn.ishare.topic.entity`) | Ánh xạ bảng `topic_trending_stats(topic_id, score, new_post_count, computed_at)` và `tag_trending_stats(tag_id, score, new_post_count, computed_at)` — không có cột `rank` theo `DB-M05` §5.1 (`DD-M05-01`). |

### 2.4 Ánh xạ thao tác phân tích sang thiết kế

| Mã thao tác phân tích | Đầu vào / đầu ra phân tích | Thiết kế Client | Thiết kế Backend & CSDL |
|---|---|---|---|
| `A00`–`A00c` (từ `M14_common`) | Chuyển mục con `Chủ đề` / `Tag` trong cùng lượt Thịnh hành | `HomeFeedPage.handleSubTabChange` + `TrendingTabs` cập nhật `?sub=topic\|tag`, giữ nguyên `trendingSessionNonce`. | Không tạo request mới cho mục con khác; chỉ kích hoạt query của mục con đang mở nếu chưa có trong cache. |
| `A06` `loadTrendingTopics(null)` | Trang đầu 20 Chủ đề điểm dương | `useTrendingTopics(sessionNonce)` → `discoveryApi.getTrendingTopics(undefined, signal)` → `GET /api/v1/trending/topics`. | `TrendingController.topics(null)` → `TrendingServiceImpl.topics(null)` → `TrendingSnapshotCache.latestTopicSnapshot()` (cold start: `loadLatestTopicSnapshot()`) → `TrendingReadRepository.findActiveTopicIds` (`deleted_at IS NULL`) → gán `rank = 1..20`, trả `CursorPage<TrendingTopicView>`. |
| `A07` `loadNextTrendingTopics(cursor)` | Trang tiếp nối sau `T20` (`T21`–`T23`) | `TrendingTaxonomyList` (`IntersectionObserver`) → `fetchNextPage()` → `GET /api/v1/trending/topics?cursor=...`. | `Cursors.decodeTaxonomyTrending(cursor)` → `TrendingSnapshotCache.findTopicSnapshot(computedAt)` → cắt ứng viên sau `(score, newPostCount, name, id)` → `findActiveTopicIds` → gán `rank = lastDisplayedRank + 1..` → trả trang tiếp và `nextCursor` (hoặc `null`). |
| `A08` `loadTrendingTags(cursor)` | Trang đầu & cuộn tiếp Tag `ACTIVE` điểm dương (`TG01`–`TG23`) | `useTrendingTags(sessionNonce)` → `discoveryApi.getTrendingTags(cursor, signal)` → `GET /api/v1/trending/tags?cursor=...`. | `TrendingController.tags(cursor)` → `TrendingServiceImpl.tags(cursor)` → `TrendingSnapshotCache.latestTagSnapshot / findTagSnapshot` → `TrendingReadRepository.findActiveTagIds` (`status = 'ACTIVE'`) → gán `rank` tuần tự, trả `CursorPage<TrendingTagView>`. |
| `A09` `openTaxonomySearchFilter` | Bấm dòng Chủ đề hoặc Tag để duyệt bài | `TrendingRow` (`<a href="/search?topic={id}">` hoặc `/search?tag={name}`) → React Router điều hướng tới `SCR-M06-02` (`SearchPage`). | Do module `search` (`M06`) xử lý độc lập ở yêu cầu tiếp theo (`GET /api/v1/search?topic=...` hoặc `?tag=...`). |
| `A10` `handleEmptyOrErrorState` | Xử lý rỗng, lỗi mạng, `400`, `409` | `TrendingTaxonomyList` hiển thị `EmptyState` / `InlineAlert`; nút `"Tải danh sách mới"` tăng `trendingSessionNonce` để mở lượt mới. | `TrendingServiceImpl` trả `CursorPage.last([])` khi chưa có dữ liệu; ném `BusinessException(VALIDATION_FAILED / CONFLICT)` để `ApiExceptionHandler` trả `400` / `409` RFC 9457. |
