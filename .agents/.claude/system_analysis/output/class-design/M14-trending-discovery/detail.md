# Chi tiết triển khai — Khám phá thịnh hành M14

[Vietnamese Doc] · [Phân tích](analysis-design.md) · [Report](report.md)

## Hợp đồng và trường dữ liệu

Ba route theo ARCH §5.16/7.5.4 là GET `/api/v1/trending/posts|topics|tags`. Đề xuất mở rộng cả ba với `view?`, `cursor?`, giữ cách phân trang 20 của FR thay vì trả `List` một lần đối với taxonomy. `view` là token ký chứa `runId`; `cursor` ký chứa `runId, section, nextOffset`. Không nhận viewer ID từ query. Principal hợp lệ là viewer, Guest dùng null. HTTP 200 trả `{items,view,nextCursor,computedAt}`; cùng run kể cả khi đợt tính mới hoàn tất. Khi chưa có run, trả 200 với danh sách rỗng, view/cursor/computedAt null và chỉ tải lại theo thao tác mở lại. Token sai trả 400 `INVALID_TRENDING_CURSOR`; token đúng nhưng hết cache trả 410 `TRENDING_VIEW_EXPIRED`; lỗi tải 5xx cho phép yêu cầu lại. Các mã và TTL là đề xuất theo GAP-SC-M14-001/002. Đổi mục dùng view hiện hành và khởi tạo cursor riêng; rời tab, mở lại hoặc refresh lấy view mới. Không có banner bài mới.

| Owner và chữ ký thiết kế | Đọc, gán hoặc trả |
|---|---|
| `HomeFeedPage.load(section,view,cursor)` | Giữ `visitId` theo vòng đời tab, loại response từ lượt cũ; khóa in-flight theo mục. Trên 200, gán view của lượt đầu, nối bằng ID và thay cursor mục. Trên 400/410 giữ danh sách đang có và cho tạo lượt mới. Khi 5xx giữ cursor để thử lại. |
| `TrendingController.get(section,view,cursor,principal)` | Ánh xạ section từ route, `viewerId=principal?.userId`, gọi service rồi map HTTP. |
| `TrendingServiceImpl.page(section,view,cursor,viewerId): TrendingPage` | Xác thực token, lấy run hiện hành hoặc đúng run đã ký. Đọc thứ tự và metadata từ `RankingRun`, duyệt từng batch ID liên tiếp. Repository trả projection keyed by ID. Đi qua vector theo chỉ số và tăng offset **cho mỗi ID đã xét**, kể cả bị loại. Dừng ngay khi nhận mục thứ 20 hoặc hết; ký cursor từ offset sau ID cuối đã xét. Không nhảy qua phần batch chưa xét. |
| `RankingProjectionRepository.posts(ids,viewerId): List<PostRow>` | Lấy bài đã đăng còn hiển thị, loại bị xóa/ẩn tự thân/ẩn kiểm duyệt/gỡ và tác giả DEACTIVATED/DELETED. Chỉ site hoặc nhóm Public, kiểm lại trạng thái hiện tại dù run cố định; M11 xử lý quyền mở bài, cờ Group không tự loại bài Public. Bài ẩn danh vẫn có quyền hiển thị nhưng `PostCardAssembler.assemble(rows,viewerId)` không chiếu danh tính thật; ghép phân loại và tương tác qua cổng owner. |
| `RankingProjectionRepository.taxonomy(section,ids): List<TaxonomyRow>` | Chiếu id, name từ Topic chưa xóa mềm hoặc Tag ACTIVE. Service dựng `TrendingItem(id,name,score,newPostCount)`, lấy score/count từ run. Tên hiện hành có thể cập nhật nhưng không tái xếp trong lượt (giả định GAP-SC-M14-002). |
| `TrendingJob.run()`, `TrendingServiceImpl.recompute(asOf)` | Một job mỗi 15 phút theo ARCH; giữ khóa chạy chồng, mốc UTC lấy một lần. Đọc toàn bộ batch đếm đủ điều kiện trong một snapshot đọc, tính điểm, sắp tập và xác nhận run trước khi ghi. Đo độ trễ so với hạn tương tác 30 phút. |

`PostTrendingStat.of(postId,score,computedAt)` gán ba trường tương ứng `post_id,score,computed_at`. `TopicTrendingStat.of(topicId,score,newPostCount,computedAt)` và `TagTrendingStat.of(tagId,score,newPostCount,computedAt)` gán FK đích, score, số bài mới, mốc tính. Đây là factory đề xuất, không lưu rank, age hay tạo ID khác. Score bài: tuổi liên tục `t=(asOf-publishedAt)/86400 giây`, nhận đến đúng 28 ngày, điểm `0.5^(t/7)*(1+2*upvotes+commentsIncludingReplies+bookmarks)`, chỉ tương tác còn hiệu lực. Sắp score giảm, publishedAt giảm, ID giảm nếu hòa hoàn toàn. Taxonomy dùng cửa sổ 7×24 giờ, trọng số bài mới 1/upvote bài 2/comment và reply 1/bookmark 1. Bài cũ vẫn góp tương tác xảy ra trong cửa sổ. Mỗi nhãn của bài hợp lệ nhận đóng góp, loại lượt xem, upvote comment, dữ liệu đã rút, Tag vô hiệu, bài nhóm Private. Score > 0, sort score giảm, newPostCount giảm, name A–Z, id để phá hòa kỹ thuật.

Đề xuất `TrendingStatisticRepository.replaceLatest(posts,topics,tags)` phối hợp các repository ghi bảng của đúng owner theo ARCH và cùng transaction. Trong từng bảng upsert theo FK đích và xóa các hàng ngoài kỳ mới. Gọi `RunCache.publish(run)` **sau commit** bằng đổi tham chiếu nguyên tử, không sửa run cũ trong cache. Giao dịch lỗi giữ nguyên cả ba bảng và run đã công bố. Khởi động lại nạp kết quả hiện hành từ DB, run cũ đã mất trả 410. Không tái công bố tác vụ cũ sau kỳ mới, job chỉ thử lại bằng kỳ mới có snapshot mới. Hạn tối đa 30 phút phải đo; bộ nhớ giữ nhiều run cần kiểm thử tải. Giả định theo GAP-SC-M14-006 là tuổi được chốt lúc tính và bài già đi trong lượt vẫn theo run nếu còn đủ khả kiến.

## Biểu đồ lớp

```mermaid
classDiagram
    class HomeFeedPage {
        -String visitId
        -String view
        -Section section
        +load(section,view,cursor)
    }
    class TrendingTabs {
        +select(section)
    }
    class TrendingList {
        +render(items,nextCursor)
    }
    class DiscoveryFeatureApi {
        +getTrending(section,view,cursor) TrendingPage
    }
    class SharedApi {
        +apiFetch(path,options)
    }
    HomeFeedPage *-- TrendingTabs
    HomeFeedPage *-- TrendingList
    HomeFeedPage --> DiscoveryFeatureApi
    DiscoveryFeatureApi --> SharedApi
```

![Lớp phía client](diagrams/client-class.svg)

```mermaid
classDiagram
    class TrendingController {
        +get(section,view,cursor,principal)
    }
    class TrendingServiceImpl {
        +page(section,view,cursor,viewerId) TrendingPage
        +recompute(asOf)
    }
    class RunCache {
        +latest() RankingRun
        +get(runId) RankingRun
        +publish(run)
    }
    class RankingProjectionRepository {
        +posts(ids,viewerId)
        +taxonomy(section,ids)
        +activity(asOf,since)
    }
    class PostCardAssembler {
        +assemble(rows,viewerId)
    }
    class TrendingJob {
        +run()
    }
    class TrendingCalculator {
        +postScore(activity,asOf)
        +topicOrTagScore(activity)
    }
    class TrendingStatisticRepository {
        +replaceLatest(posts,topics,tags)
    }
    class PostTrendingStat {
        -long postId
        -double score
        -Instant computedAt
        +of(postId,score,computedAt)
    }
    class TopicTrendingStat {
        -long topicId
        -int score
        -int newPostCount
        -Instant computedAt
        +of(topicId,score,newPostCount,computedAt)
    }
    class TagTrendingStat {
        -long tagId
        -int score
        -int newPostCount
        -Instant computedAt
        +of(tagId,score,newPostCount,computedAt)
    }
    TrendingController --> TrendingServiceImpl
    TrendingJob --> TrendingServiceImpl
    TrendingServiceImpl --> RunCache
    TrendingServiceImpl --> RankingProjectionRepository
    TrendingServiceImpl --> PostCardAssembler
    TrendingServiceImpl --> TrendingCalculator
    TrendingServiceImpl --> TrendingStatisticRepository
    TrendingStatisticRepository --> PostTrendingStat
    TrendingStatisticRepository --> TopicTrendingStat
    TrendingStatisticRepository --> TagTrendingStat
```

![Lớp phía server](diagrams/server-class.svg)

## Tuần tự phía client

```mermaid
sequenceDiagram
    autonumber
    actor V as Người xem
    participant T as TrendingTabs / TrendingList
    participant P as HomeFeedPage
    participant A as DiscoveryFeatureApi
    participant H as SharedApi.apiFetch
    participant S as Server
    V->>T: mở tab hoặc đổi mục hoặc cuộn cuối
    T->>P: load(section,view,cursor)
    P->>A: getTrending(section,view,cursor)
    A->>H: apiFetch(path,GET,query)
    H->>S: GET /api/v1/trending/{section}
    alt HTTP 200
        S-->>H: TrendingPage
        H-->>A: TrendingPage
        A-->>P: items, view, nextCursor, computedAt
        P->>P: giữ view của visit và cập nhật cache theo mục
        P->>T: render(items,nextCursor)
    else HTTP 400 hoặc 410
        S-->>H: INVALID_TRENDING_CURSOR hoặc TRENDING_VIEW_EXPIRED
        H-->>A: ApiError
        A-->>P: ApiError
        P->>T: giữ kết quả hiện tại, cho mở lượt mới
    else HTTP 5xx
        S-->>H: Problem
        H-->>A: ApiError
        A-->>P: ApiError
        P->>T: giữ cursor, cho thử lại
    end
```

![Tuần tự client Trending](diagrams/client-read.svg)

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

## Tuần tự đọc phía server

```mermaid
sequenceDiagram
    autonumber
    participant H as HTTP client
    participant C as TrendingController
    participant S as TrendingServiceImpl
    participant K as RunCache
    participant R as RankingProjectionRepository
    participant A as PostCardAssembler
    H->>C: GET section, view, cursor
    C->>S: page(section,view,cursor,viewerId)
    break Token sai hoặc cursor khác section hoặc run
        S-->>C: InvalidTrendingCursor
        C-->>H: HTTP 400 INVALID_TRENDING_CURSOR
    end
    alt Lượt mới
        S->>K: latest()
    else Lượt đã cấp view
        S->>K: get(runId)
    end
    K-->>S: RankingRun hoặc rỗng
    break View đã cấp nhưng run không còn
        S-->>C: TrendingViewExpired
        C-->>H: HTTP 410 TRENDING_VIEW_EXPIRED
    end
    loop Còn ứng viên và trang chưa đủ 20 mục
        alt Post
            S->>R: posts(ids,viewerId)
            R-->>S: List PostRow
            S->>A: assemble(rows,viewerId)
            A-->>S: List PostCardView
        else Topic hoặc Tag
            S->>R: taxonomy(section,ids)
            R-->>S: List TaxonomyRow
            S->>S: TrendingItem từ row và điểm của run
        end
        S->>S: giữ thứ tự run và tăng offset theo số ID đã xét
    end
    S-->>C: TrendingPage(items,view,nextCursor,computedAt)
    C-->>H: HTTP 200
```

![Tuần tự server đọc Trending](diagrams/server-read.svg)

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

## Tuần tự job tính điểm

```mermaid
sequenceDiagram
    autonumber
    participant J as TrendingJob
    participant S as TrendingServiceImpl
    participant Q as RankingProjectionRepository
    participant C as TrendingCalculator
    participant P as PostTrendingStat
    participant T as TopicTrendingStat
    participant A as TagTrendingStat
    participant R as TrendingStatisticRepository
    participant K as RunCache
    J->>S: recompute(asOf)
    S->>Q: activity(asOf,asOf trừ 7 ngày)
    Q-->>S: PostActivity và WindowActivity cùng snapshot
    loop Bài đủ điều kiện và tuổi không quá 28
        S->>C: postScore(activity,asOf)
        C-->>S: score
        S->>P: of(postId,score,asOf)
        P-->>S: postStat
    end
    loop Mỗi nhãn còn hoạt động
        S->>C: topicOrTagScore(windowActivity)
        C-->>S: score
        opt Score dương
            alt Topic
                S->>T: of(topicId,score,newPostCount,asOf)
                T-->>S: topicStat
            else Tag
                S->>A: of(tagId,score,newPostCount,asOf)
                A-->>S: tagStat
            end
        end
    end
    S->>R: replaceLatest(posts,topics,tags)
    alt Ghi và commit thành công
        R-->>S: committed
        S->>K: publish(run)
        S-->>J: thành công kỳ asOf
    else Ghi hoặc commit thất bại
        R-->>S: rollback
        S-->>J: lỗi kỳ tính, giữ run hiện hành
    end
```

![Tuần tự tính kỳ Trending](diagrams/server-job.svg)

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

## Đối chiếu

| SC/FR | Input | HTTP, DB và UI dự kiến |
|---|---|---|
| SC-M14-001 M2–M6, BR-M14-19 | Mở sau kỳ 10:00, kỳ 10:20 đưa bài hạng 21 lên 5, cuộn 10:22 | 200 cùng run 10:00, bài xuất hiện trang 2, không ghi DB. Tải lại lấy 10:20. |
| SC-M14-001 E4–E8 | Bài xóa hoặc nhóm đổi Private giữa trang | Loại ID lúc đọc, bù cùng run. |
| SC-M14-002 M2–M4 | 23 Tag điểm dương, một Tag bị tắt trước tải | Không hiện Tag tắt, không lặp, page kế còn đúng số đủ điều kiện. |
| AUT-M14-001, BR-M14-10/11 | Bài 7 ngày có 3 upvote và 2 bình luận; bài vượt 28 ngày | Score 4,5; bài quá tuổi không vào lần tính mới. Không publish cache nếu transaction lỗi. |
| GAP-SC-M14-001/002/005/006 | Snapshot hết hạn, tie hoàn toàn, job trễ, bài già trong lượt | Giữ quyết định kỹ thuật ghi ở trên; xác minh TTL và SLA tải trước lập trình. |
