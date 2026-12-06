# 5.1. Khám phá nội dung thịnh hành

[Vietnamese Doc] · [Phân tích](analysis-design.md) · [Chi tiết](detail.md)

Một lượt Trending dùng chung kỳ tính cho Post, Topic và Tag; khách xem được cả ba mục. Dữ liệu đã bị ẩn hoặc mất quyền bị lọc ở lần tải tiếp. Tác vụ 15 phút tính kỳ mới và chỉ công bố sau khi ghi thành công.

## 5.1.2. Biểu đồ lớp

### Phía client

[![Lớp phía client](diagrams/client-class.svg)](diagrams/client-class.svg)

### Phía server

[![Lớp phía server](diagrams/server-class.svg)](diagrams/server-class.svg)

## 5.1.3. Biểu đồ tuần tự

### Phía client

[![Tuần tự client Trending](diagrams/client-read.svg)](diagrams/client-read.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người xem` → `TrendingTabs / TrendingList` — `mở tab hoặc đổi mục hoặc cuộn cuối`
2. `TrendingTabs / TrendingList` → `HomeFeedPage` — `load(section,view,cursor)`
3. `HomeFeedPage` → `DiscoveryFeatureApi` — `getTrending(section,view,cursor)`
4. `DiscoveryFeatureApi` → `SharedApi.apiFetch` — `apiFetch(path,GET,query)`
5. `SharedApi.apiFetch` → `Server` — `GET /api/v1/trending/{section}`
6. `Server` → `SharedApi.apiFetch` — `TrendingPage` · Nhánh `HTTP 200`
7. `SharedApi.apiFetch` → `DiscoveryFeatureApi` — `TrendingPage`
8. `DiscoveryFeatureApi` → `HomeFeedPage` — `items, view, nextCursor, computedAt`
9. `HomeFeedPage` → `HomeFeedPage` — `giữ view của visit và cập nhật cache theo mục`
10. `HomeFeedPage` → `TrendingTabs / TrendingList` — `render(items,nextCursor)`
11. `Server` → `SharedApi.apiFetch` — `INVALID_TRENDING_CURSOR hoặc TRENDING_VIEW_EXPIRED` · Nhánh `HTTP 400 hoặc 410`
12. `SharedApi.apiFetch` → `DiscoveryFeatureApi` — `ApiError`
13. `DiscoveryFeatureApi` → `HomeFeedPage` — `ApiError`
14. `HomeFeedPage` → `TrendingTabs / TrendingList` — `giữ kết quả hiện tại, cho mở lượt mới`
15. `Server` → `SharedApi.apiFetch` — `Problem` · Nhánh `HTTP 5xx`
16. `SharedApi.apiFetch` → `DiscoveryFeatureApi` — `ApiError`
17. `DiscoveryFeatureApi` → `HomeFeedPage` — `ApiError`
18. `HomeFeedPage` → `TrendingTabs / TrendingList` — `giữ cursor, cho thử lại`

<!-- sequence-steps:end -->

### Phía server

[![Tuần tự server đọc Trending](diagrams/server-read.svg)](diagrams/server-read.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `HTTP client` → `TrendingController` — `GET section, view, cursor`
2. `TrendingController` → `TrendingServiceImpl` — `page(section,view,cursor,viewerId)`
3. `TrendingServiceImpl` → `TrendingController` — `InvalidTrendingCursor` · Nhánh `Token sai hoặc cursor khác section hoặc run`
4. `TrendingController` → `HTTP client` — `HTTP 400 INVALID_TRENDING_CURSOR`
5. `TrendingServiceImpl` → `RunCache` — `latest()` · Nhánh `Lượt mới`
6. `TrendingServiceImpl` → `RunCache` — `get(runId)` · Nhánh `Lượt đã cấp view`
7. `RunCache` → `TrendingServiceImpl` — `RankingRun hoặc rỗng`
8. `TrendingServiceImpl` → `TrendingController` — `TrendingViewExpired` · Nhánh `View đã cấp nhưng run không còn`
9. `TrendingController` → `HTTP client` — `HTTP 410 TRENDING_VIEW_EXPIRED`
10. `TrendingServiceImpl` → `RankingProjectionRepository` — `posts(ids,viewerId)` · Nhánh `Còn ứng viên và trang chưa đủ 20 mục` → `Post`
11. `RankingProjectionRepository` → `TrendingServiceImpl` — `List PostRow`
12. `TrendingServiceImpl` → `PostCardAssembler` — `assemble(rows,viewerId)`
13. `PostCardAssembler` → `TrendingServiceImpl` — `List PostCardView`
14. `TrendingServiceImpl` → `RankingProjectionRepository` — `taxonomy(section,ids)` · Nhánh `Còn ứng viên và trang chưa đủ 20 mục` → `Topic hoặc Tag`
15. `RankingProjectionRepository` → `TrendingServiceImpl` — `List TaxonomyRow`
16. `TrendingServiceImpl` → `TrendingServiceImpl` — `TrendingItem từ row và điểm của run`
17. `TrendingServiceImpl` → `TrendingServiceImpl` — `giữ thứ tự run và tăng offset theo số ID đã xét` · Nhánh `Còn ứng viên và trang chưa đủ 20 mục`
18. `TrendingServiceImpl` → `TrendingController` — `TrendingPage(items,view,nextCursor,computedAt)`
19. `TrendingController` → `HTTP client` — `HTTP 200`

<!-- sequence-steps:end -->

[![Tuần tự tính kỳ Trending](diagrams/server-job.svg)](diagrams/server-job.svg)

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `TrendingJob` → `TrendingServiceImpl` — `recompute(asOf)`
2. `TrendingServiceImpl` → `RankingProjectionRepository` — `activity(asOf,asOf trừ 7 ngày)`
3. `RankingProjectionRepository` → `TrendingServiceImpl` — `PostActivity và WindowActivity cùng snapshot`
4. `TrendingServiceImpl` → `TrendingCalculator` — `postScore(activity,asOf)` · Nhánh `Bài đủ điều kiện và tuổi không quá 28`
5. `TrendingCalculator` → `TrendingServiceImpl` — `score`
6. `TrendingServiceImpl` → `PostTrendingStat` — `of(postId,score,asOf)`
7. `PostTrendingStat` → `TrendingServiceImpl` — `postStat`
8. `TrendingServiceImpl` → `TrendingCalculator` — `topicOrTagScore(windowActivity)` · Nhánh `Mỗi nhãn còn hoạt động`
9. `TrendingCalculator` → `TrendingServiceImpl` — `score`
10. `TrendingServiceImpl` → `TopicTrendingStat` — `of(topicId,score,newPostCount,asOf)` · Nhánh `Mỗi nhãn còn hoạt động` → `Score dương` → `Topic`
11. `TopicTrendingStat` → `TrendingServiceImpl` — `topicStat`
12. `TrendingServiceImpl` → `TagTrendingStat` — `of(tagId,score,newPostCount,asOf)` · Nhánh `Mỗi nhãn còn hoạt động` → `Score dương` → `Tag`
13. `TagTrendingStat` → `TrendingServiceImpl` — `tagStat`
14. `TrendingServiceImpl` → `TrendingStatisticRepository` — `replaceLatest(posts,topics,tags)`
15. `TrendingStatisticRepository` → `TrendingServiceImpl` — `committed` · Nhánh `Ghi và commit thành công`
16. `TrendingServiceImpl` → `RunCache` — `publish(run)`
17. `TrendingServiceImpl` → `TrendingJob` — `thành công kỳ asOf`
18. `TrendingStatisticRepository` → `TrendingServiceImpl` — `rollback` · Nhánh `Ghi hoặc commit thất bại`
19. `TrendingServiceImpl` → `TrendingJob` — `lỗi kỳ tính, giữ run hiện hành`

<!-- sequence-steps:end -->
