<!-- [Vietnamese Doc] Chi tiết thực thi cho biến thể M14_trending-posts — Xem bài viết thịnh hành. -->

# M14 — Xem bài viết thịnh hành (`M14_trending-posts`): chi tiết thực thi

- **Biến thể đã chốt:** `M14_trending-posts` (`UC-M14-001`, `SC-M14-001`).
- **Tác nhân:** Guest (`ACT-001`), User (`ACT-002`), Mod (`ACT-008`), Admin (`ACT-007`).
- **Kích hoạt:** Truy cập trang chủ `/`, tải lại trang, chuyển lại tab `Thịnh hành` từ tab khác, hoặc cuộn tới cuối danh sách bài viết thịnh hành đã tải.
- **Tiền điều kiện:** Hệ thống không ở chế độ bảo trì (hoặc người xem là `ADMIN`); nếu đã đăng nhập thì phiên `sid` còn hiệu lực và tài khoản vượt qua `AccountGate` (`ACTIVE`, đã hoàn tất thiết lập và đồng ý chính sách hiện hành). Nếu chưa có lần tính đầu tiên, trả danh sách rỗng hợp lệ (`GAP-SC-M14-001`).
- **Kết quả nghiệp vụ:** Hiển thị tối đa 20 bài viết đủ điều kiện hiển thị mỗi lần tải theo đúng điểm và thứ tự của lần tính đã ghim lúc mở tab (`K0`), không lặp và không bỏ sót khi cuộn dù có lần tính mới (`K1`), bỏ qua các bài mất điều kiện hiển thị hoặc vượt 28 ngày tại thời điểm đọc, hiển thị nhãn BANNED và không lộ mức cảnh cáo `HEAVY`.
- **Liên kết:** [Thiết kế chung M14-00](../M14_common/detail.md) · [Phân tích & thiết kế tĩnh](analysis-design.md) · [Báo cáo thiết kế](report.md).

## 1. Yêu cầu và hợp đồng thiết kế

### 1.1 Truy vết nhánh kịch bản sang yêu cầu và thao tác

| Nhánh `SC-M14-001` | Yêu cầu nguồn | Thao tác & cơ chế thiết kế |
|---|---|---|
| `M1`–`M2` (mở trang chủ, 20 bài đầu `K0`) | `FR-M14-01.01..09`, `FR-M14-02.01..04/.07`, `FR-M14-07.01`, `BR-M14-01..05/13/19` | `A00` + `A01`: `HomeFeedPage` mount ở `activeTab='trending'`, `activeSubTab='post'`, gọi `GET /api/v1/trending/posts` (không `cursor`); `TrendingServiceImpl.posts(viewerId, null)` lấy snapshot mới nhất `K0` từ `TrendingSnapshotCache`, lọc `VisiblePostSql` + `≤ 28` ngày, trả `P01`–`P20` và `nextCursor` ghim `K0`. |
| `M3`–`M6` (cuộn tải tiếp qua thời điểm `K1`, kết thúc ở bài 45) | `FR-M14-02.11`, `FR-M14-07.02/.03/.05`, `BR-M14-15/16/19` | `A02`: `FeedList` kích hoạt `fetchNextPage()` gửi `cursor` ghim `K0`; `TrendingServiceImpl` tra đúng snapshot `K0` trong `TrendingSnapshotCache` (bỏ qua `K1`), trả `P21`–`P40` (`P22` có `author.banned = true`, `P23` không hiện `HEAVY`), lần cuộn cuối trả `P41`–`P45` với `nextCursor = null`. |
| `E1`, `E2` (rời tab quay lại / reload lúc 10:25) | `FR-M14-02.12`, `BR-M14-19` | `A00b` + `A01`: `HomeFeedPage` tăng `trendingSessionNonce` (hoặc reload khởi tạo lại), gọi `GET /api/v1/trending/posts` không `cursor` → ghim `K1` (`P21` đứng hạng 5). |
| `E3` (đổi sang Chủ đề rồi quay lại Bài viết) | `FR-M14-02.01/.11`, `BR-M14-19` | `A00c`: đổi `?sub=topic` rồi `?sub=post` giữ nguyên `trendingSessionNonce` và cache TanStack Query (`staleTime: Infinity`), cuộn tiếp vẫn dùng `cursor` của `K0`. |
| `E4`–`E8` (`P21` xóa mềm / Mod ẩn / tác giả `DEACTIVATED` hoặc `DELETED` / nhóm `GJ` chuyển `Private`) | `FR-M14-02.05/.09`, `BR-M14-04/05/23`, `FR-M01-13.01`, `FR-M03-07.01/.15.02` | `A03`: `TrendingReadRepository.findEligiblePostRows` lọc sống theo `VisiblePostSql` tại thời điểm cuộn → bỏ `P21`, lấy bù tới đủ 20 bài hợp lệ (`P22`–`P41`), lần cuối trả `P42`–`P45`. Bài `P02` đã tải sẵn trên DOM không bị xóa khỏi màn hình (`BR-M11-15`). |
| `E9` (chỉ có 12 bài hợp lệ) | `FR-M14-07.01/.03`, `BR-M14-16` | Truy vấn lấy tối đa `21` dòng chỉ nhận `12` → trả 12 bài và `nextCursor = null`, dừng tải thêm. |
| `E10`, `E11`, `E16` (cờ `GROUP_ENABLED`/`GAMIFICATION_ENABLED` Tắt) | `FR-M14-01.07`, `FR-M14-02.08`, `BR-M14-22`, `FR-M11-17.03/.08` | `TrendingController` không kiểm cờ nên vẫn trả `P01`–`P20` gồm `P02` và số upvote (`E10`). Bấm `P02` điều hướng `/p/P02` (`A05`): `PostController` gọi `FeatureSwitchService.requireOn(GROUP_ENABLED, user)` → non-ADMIN nhận `403 FEATURE_DISABLED` (`"Hệ thống đang bận, vui lòng thử lại sau"`, `E11`); `ADMIN` qua cổng mở bài `S01` (`E16`). |
| `E12` (mở lại `P02` bằng link sau khi `GJ` đổi `Private`) | `BR-M14-23`, `BR-M11-15`, `FR-M11-03.06` | `A05`: điều hướng `/p/P02`, cổng M03/M11 (`GroupPostPolicy.canView`) trả `404 NOT_FOUND` → `SCR-SHARED-04` (`"Nội dung không tồn tại"`). |
| `E13`–`E15` (User An, Mod Minh, Admin Hòa) | `FR-M14-01.08`, `FR-M14-02.04`, `BR-M14-03/13` | Cùng đường đọc `GET /api/v1/trending/posts`, có xác thực JWT qua `RequestGateFilter` + `AccountGate`; nhận cùng danh sách `K0` như Guest (`NOTE-M14-04`). |

### 1.2 Sơ đồ lớp thiết kế

#### Client (tái sử dụng từ `M14_common`)

Chi tiết định nghĩa và thuộc tính hiển thị/ẩn của Client xem tại [M14-00 §5](../M14_common/detail.md#5-sơ-đồ-lớp-client-dùng-chung) và [Phân tích & thiết kế tĩnh §2.2](analysis-design.md#22-các-lớp-client-cụ-thể-và-thuộc-tính).

[![Biểu đồ lớp Client dùng chung — SCR-M14-01 Tab Thịnh hành](../M14_common/diagrams/common-client-classes.svg)](../M14_common/diagrams/common-client-classes.svg)

#### Backend hợp nhất (`M14_trending-posts`)

```mermaid
classDiagram
    class RequestGateFilter {
        <<common.controller>>
        -featureSwitchService: FeatureSwitchService
        -accountGate: AccountGate
        +doFilterInternal(req: HttpServletRequest, res: HttpServletResponse, chain: FilterChain) void
    }
    class AccountGate {
        <<interface common.service>>
        +check(userId: long, sessionId: long, path: String) GateResult
    }
    class TrendingController {
        <<discovery.controller>>
        -trendingService: TrendingService
        +posts(cursor: String) ResponseEntity~CursorPage~PostCardView~~
    }
    class TrendingService {
        <<interface discovery.service>>
        +posts(viewerId: Long, cursor: String) CursorPage~PostCardView~
    }
    class TrendingServiceImpl {
        <<discovery.service.impl>>
        -snapshotCache: TrendingSnapshotCache
        -readRepository: TrendingReadRepository
        -postCardAssembler: PostCardAssembler
        -clock: Clock
        +posts(viewerId: Long, cursor: String) CursorPage~PostCardView~
        -resolveSnapshot(decoded: PostTrendingCursor) PostTrendingSnapshot
    }
    class TrendingSnapshotCache {
        <<discovery.service proposed>>
        -postRuns: ConcurrentHashMap~Instant, PostTrendingSnapshot~
        -postRunOrder: Deque~Instant~
        +MAX_RETAINED_RUNS: int
        +latestPostSnapshot() Optional~PostTrendingSnapshot~
        +findPostSnapshot(computedAt: Instant) Optional~PostTrendingSnapshot~
        +seedPostSnapshotIfAbsent(snapshot: PostTrendingSnapshot) PostTrendingSnapshot
    }
    class PostTrendingSnapshot {
        <<record>>
        +computedAt: Instant
        +entries: List~PostRankEntry~
    }
    class PostRankEntry {
        <<record>>
        +postId: long
        +score: double
        +publishedAt: Instant
    }
    class TrendingReadRepository {
        <<discovery.repository JdbcClient>>
        -jdbc: JdbcClient
        +loadLatestPostSnapshot() Optional~PostTrendingSnapshot~
        +findEligiblePostRows(candidateIds: List~Long~, cutoff28d: Instant, limit: int) List~PostCardRow~
    }
    class VisiblePostSql {
        <<discovery.repository>>
        +MAIN_FEED_PREDICATE: String
    }
    class PostCardAssembler {
        <<discovery.service>>
        -userQueryService: UserQueryService
        -classificationService: ClassificationService
        -groupQueryService: GroupQueryService
        +assemble(rows: List~PostCardRow~) List~PostCardView~
    }
    class UserQueryService {
        <<interface user.service>>
        +publicAuthors(userIds: Collection~Long~) Map~Long, PublicAuthor~
    }
    class ClassificationService {
        <<interface topic.service>>
        +getClassifications(postIds: Collection~Long~) Map~Long, PostClassification~
    }
    class GroupQueryService {
        <<interface group.service>>
        +findGroups(groupIds: Collection~Long~) Map~Long, GroupRef~
    }
    class Cursors {
        <<common>>
        +encodePostTrending(computedAt: Instant, score: double, publishedAt: Instant, postId: long) String
        +decodePostTrending(cursor: String) PostTrendingCursor
    }
    class PostTrendingStat {
        <<discovery.entity>>
        +postId: Long
        +score: double
        +computedAt: Instant
    }
    class Post {
        <<post.entity read-only>>
        +id: Long
        +title: String
        +content: String
        +gradeLevel: GradeLevel
        +publishedAt: Instant
        +publishState: PublishState
        +modState: ModState
        +anonymous: boolean
        +removedFromGroup: boolean
        +authorId: Long
        +groupId: Long
    }
    class User {
        <<user.entity read-only>>
        +id: Long
        +username: String
        +displayName: String
        +status: AccountStatus
    }
    class Group {
        <<group.entity read-only>>
        +id: Long
        +name: String
        +privacy: GroupPrivacy
        +modState: GroupModState
        +deleted: boolean
    }
    class PostCardView {
        <<record dto>>
        +id: long
        +title: String
        +excerpt: String
        +author: PostAuthorView
        +publishedAt: Instant
        +gradeLevel: GradeLevel
        +group: GroupLinkView
        +topics: List~TopicLinkView~
        +tags: List~String~
        +upvoteCount: int
        +commentCount: int
    }

    RequestGateFilter --> AccountGate : checks authenticated principal
    RequestGateFilter ..> TrendingController : passes request
    TrendingController --> TrendingService : invokes
    TrendingService <|.. TrendingServiceImpl : implements
    TrendingServiceImpl --> TrendingSnapshotCache : reads pinned snapshot
    TrendingServiceImpl --> TrendingReadRepository : filters eligible posts
    TrendingServiceImpl --> PostCardAssembler : builds cards
    TrendingServiceImpl ..> Cursors : encodes and decodes cursor
    TrendingSnapshotCache "1" o-- "0..3" PostTrendingSnapshot : retains last 3 runs
    PostTrendingSnapshot "1" *-- "0..*" PostRankEntry : ordered entries
    TrendingReadRepository ..> VisiblePostSql : applies main feed filter
    TrendingReadRepository ..> PostTrendingStat : reads table on cold start
    TrendingReadRepository ..> Post : reads table
    TrendingReadRepository ..> User : reads table
    TrendingReadRepository ..> Group : reads table
    PostCardAssembler --> UserQueryService : fetches authors
    PostCardAssembler --> ClassificationService : fetches topics and active tags
    PostCardAssembler --> GroupQueryService : fetches group names
    PostCardAssembler ..> PostCardView : constructs
```

![Biểu đồ lớp thiết kế Backend hợp nhất — M14 Xem bài viết thịnh hành](diagrams/server-classes.svg)

### 1.3 Hợp đồng HTTP, JSON và lỗi (RFC 9457)

**Request:**

```http
GET /api/v1/trending/posts?cursor=eyJjIjoxNzkyNDg2ODAwMDAwLCJzIjo0Nzk0MDY3NywicCI6MTc5MjQwMDQ2MDAwMCwiaWQiOjIwOTR9
Accept: application/json
Authorization: Bearer <accessToken>   # tùy chọn; Guest không gửi
```

**Response `200 OK`:**

```json
{
  "items": [
    {
      "id": 2095,
      "title": "Đề luyện tập hình học không gian tuần này (có lời giải)",
      "excerpt": "Tuần này CLB chọn 5 bài về quan hệ vuông góc trong không gian. Lời giải chi tiết ở tệp PDF đính kèm…",
      "author": {
        "username": "duc_tran",
        "displayName": "Trần Minh Đức",
        "avatarUrl": "https://res.cloudinary.com/ishare/image/upload/v1/avatars/duc.webp",
        "banned": false
      },
      "publishedAt": "2026-11-10T12:00:00Z",
      "gradeLevel": "GRADE_11",
      "group": { "id": 12, "name": "CLB Toán" },
      "topics": [ { "id": 1, "name": "Toán học" } ],
      "tags": [ "hinhkhonggian" ],
      "upvoteCount": 15,
      "commentCount": 4
    },
    {
      "id": 2096,
      "title": "Giải thích giúp mình vì sao range(0, n, 2) lại bỏ qua số n khi n chẵn",
      "excerpt": "Mình chạy thử với n = 10 thì vòng lặp chỉ in đến 8…",
      "author": {
        "username": "binh_le",
        "displayName": "Lê Văn Bình",
        "avatarUrl": null,
        "banned": true
      },
      "publishedAt": "2026-11-10T14:50:00Z",
      "gradeLevel": "GRADE_11",
      "group": null,
      "topics": [ { "id": 6, "name": "Tin học" } ],
      "tags": [ "python", "vonglap" ],
      "upvoteCount": 4,
      "commentCount": 2
    }
  ],
  "nextCursor": "eyJjIjoxNzkyNDg2ODAwMDAwLCJzIjo0Nzk0MDY3NywicCI6MTc5MjQwMDQ2MDAwMCwiaWQiOjIwOTZ9"
}
```

> Bài ẩn danh trả `"author": null` (không lộ danh tính, không hiện nhãn BANNED theo `GAP-SC-M14-004`). `nextCursor = null` khi đã hết bài.

**Ví dụ lỗi `409 CONFLICT` (snapshot trong `cursor` đã quá 3 lượt tính — `GAP-SC-M14-001`):**

```json
{
  "type": "about:blank",
  "title": "Xung đột dữ liệu",
  "status": 409,
  "detail": "Danh sách thịnh hành đã được cập nhật, vui lòng tải lại",
  "instance": "/api/v1/trending/posts",
  "code": "CONFLICT"
}
```

**Ví dụ lỗi `400 VALIDATION_FAILED` (con trỏ bị sửa hỏng):**

```json
{
  "type": "about:blank",
  "title": "Dữ liệu gửi lên không hợp lệ",
  "status": 400,
  "detail": "Con trỏ phân trang không hợp lệ",
  "instance": "/api/v1/trending/posts",
  "code": "VALIDATION_FAILED",
  "errors": [ { "field": "cursor", "message": "Con trỏ phân trang không hợp lệ" } ]
}
```

## 2. Thực thi theo thứ tự lời gọi

Toàn bộ biến thể `M14_trending-posts` là luồng **chỉ đọc** (không ghi cơ sở dữ liệu, không phát sinh rollback ghi). Giao dịch trên `TrendingServiceImpl.posts` dùng `@Transactional(readOnly = true)` để bảo đảm các truy vấn lọc bài và ghép chi tiết chạy nhất quán trong cùng kết nối đọc. Trường hợp lỗi cụ thể được minh họa ở bước 14–16 (con trỏ hết hạn snapshot `409 CONFLICT` và con trỏ sai định dạng `400 VALIDATION_FAILED`).

| Thứ tự & chủ thể | Lời gọi, tham số và dữ liệu đọc | Điều kiện, gán trường & phạm vi giao dịch | Kết quả hoặc lỗi |
|---|---|---|---|
| 1 · `HomeFeedPage` | Mount `/` (hoặc đổi tab sang `'trending'`). Đọc `searchParams` → `activeTab = 'trending'`, `activeSubTab = 'post'`. | Nếu từ tab khác quay lại `'trending'` (`E1`): tăng `trendingSessionNonce += 1`, xóa cache `['discovery', 'trending']`. | Render `Tabs` (4 tab chính) + `TrendingTabs` (`Bài viết` chọn). |
| 2 · `useTrendingPosts` | `discoveryApi.getTrendingPosts(undefined, signal)` (trang đầu) hoặc `(pageParam, signal)` (khi cuộn). | `staleTime: Infinity`, `refetchOnWindowFocus: false` giữ cố định lượt `K0`. | Gọi `apiFetch<CursorPage<PostCardView>>('/trending/posts', { query: { cursor }, signal })`. |
| 3 · `apiFetch` (`shared/api.ts`) | `GET /api/v1/trending/posts?cursor=...` (nếu `getToken() != null` gắn `Authorization: Bearer`). | Nếu nhận `401 TOKEN_EXPIRED` → gọi `refreshOnce()` (`navigator.locks("ishare-refresh")`) một lần rồi gửi lại request. | Chuyển request HTTP vào `RequestGateFilter`. |
| 4 · `RequestGateFilter` | Kiểm `FeatureSwitchService.isOn(MAINTENANCE_MODE)`; nếu có JWT, gọi `AccountGate.check(uid, sid, path)`. | `MAINTENANCE_MODE = ON` và vai trò `≠ ADMIN` → `503 MAINTENANCE`. Tài khoản `BANNED`/`ONBOARDING_REQUIRED`/`POLICY_CONSENT_REQUIRED` → `403`. Phiên thu hồi → `401 UNAUTHENTICATED`. Không kiểm `GROUP_ENABLED`/`GAMIFICATION_ENABLED`. | Cho phép đi tiếp vào `TrendingController.posts(cursor)`. |
| 5 · `TrendingController` | `trendingService.posts(CurrentUser.viewerIdOrNull(), cursor)`. | Mở giao dịch chỉ đọc `@Transactional(readOnly = true)` tại proxy `TrendingServiceImpl`. | Chuyển xử lý cho `TrendingServiceImpl`. |
| 6 · `TrendingServiceImpl` | Phân nhánh `cursor == null` (trang đầu) vs `cursor != null` (trang sau). | **Trang đầu:** `snapshotCache.latestPostSnapshot()`; nếu rỗng (cold start) gọi `readRepository.loadLatestPostSnapshot()` rồi `seedPostSnapshotIfAbsent`. Nếu bảng `post_trending_stats` cũng trống (`GAP-SC-M14-001`) → trả ngay `CursorPage.last(List.of())`. | Có `PostTrendingSnapshot(computedAt = K0, entries)`. |
| 7 · `TrendingServiceImpl` (khi `cursor != null`) | `Cursors.decodePostTrending(cursor)` → `PostTrendingCursor(computedAt, score, publishedAt, postId)`. | Nếu chuỗi base64/JSON sai → ném `BusinessException(VALIDATION_FAILED)` (**Ca lỗi 1**: không đọc DB, `ApiExceptionHandler` trả `400`). Sau đó gọi `snapshotCache.findPostSnapshot(decoded.computedAt())`. Nếu không còn trong 3 lượt gần nhất → ném `BusinessException(CONFLICT)` (**Ca lỗi 2**: không ghi DB, trả `409 CONFLICT`; FE giữ nguyên bài đã tải và hiện nút `"Tải danh sách mới"`). | Có đúng `PostTrendingSnapshot` của `K0` (dù `K1` đã được lưu vào cache). |
| 8 · `TrendingServiceImpl` | Lọc vị trí trong `snapshot.entries()` bằng tìm kiếm nhị phân theo bộ khóa `(score DESC, publishedAt DESC, postId DESC)` sau vị trí con trỏ. | Lấy lô ứng viên `candidateIds` (bắt đầu bằng lô 60 ID, mở rộng nếu bị lọc bớt do mất điều kiện hiển thị, tối đa hết danh sách `snapshot.entries()`). | Danh sách `candidateIds` giữ đúng thứ tự `K0`. |
| 9 · `TrendingReadRepository` | `findEligiblePostRows(candidateIds, now.minus(28 days), 21)` qua `JdbcClient`. | Áp `VisiblePostSql.MAIN_FEED_PREDICATE` (loại xóa mềm `E4`, Mod ẩn `E5`, tác giả `DEACTIVATED`/`DELETED` `E6`/`E7`, nhóm `Private`/ẩn/xóa `E8`) **và** `p.published_at >= :cutoff28d` (`NOTE-M14-06`). Giữ nguyên thứ tự `K0` theo `WITH ORDINALITY`. Đếm live `upvoteCount` và `commentCount` bình thường. | Trả `List<PostCardRow>` (0..21 dòng). Nếu chưa đủ 21 dòng mà `snapshot.entries()` vẫn còn phần sau, bước 8 lặp lấy lô kế tiếp. |
| 10 · `TrendingServiceImpl` | Xác định `hasMore = rows.size() > 20`; cắt `pageRows = rows.subList(0, min(20, rows.size()))`. | Nếu `pageRows.isEmpty()` → trả `CursorPage.last(List.of())`. | Có tối đa 20 dòng hợp lệ của trang. |
| 11 · `PostCardAssembler` | Gọi theo lô: `UserQueryService.publicAuthors(nonAnonAuthorIds)`, `ClassificationService.getClassifications(postIds)`, `GroupQueryService.findGroups(groupIds)`. | Bài `isAnonymous == true` → `author = null` (ẩn tên & không nhãn BANNED); bài thường → `PostAuthorView(..., banned = author.banned())`, không trả `warningLevel`. Rút `excerpt` 150 ký tự bằng `ContentDocument.plainText`. Chỉ gắn Tag `ACTIVE`. | Trả `List<PostCardView>` giữ đúng thứ tự `pageRows`. |
| 12 · `TrendingServiceImpl` | Nếu `hasMore == true`: lấy phần tử cuối `last = pageRows.getLast()`, tra `score` trong `snapshot` và gọi `Cursors.encodePostTrending(K0, score, last.publishedAt(), last.id())`. | Kết thúc `@Transactional(readOnly = true)`, đóng kết nối đọc. | Trả `CursorPage(cards, nextCursor)` → `TrendingController` trả `200 OK`. |
| 13 · `FeedList` (`HomeFeedPage`) | TanStack Query lưu trang vào cache key `['discovery', 'trending', 'posts', sessionNonce]` và render `PostCard[]`. | Khi `nextCursor === null`: `hasNextPage = false`, ngưng gọi `IntersectionObserver` (`M6`, `E9`). | Người xem thấy danh sách bài đúng thứ tự `K0`; chuyển sang mục con `Chủ đề`/`Tag` rồi quay lại vẫn giữ cache này (`E3`). |
| 14 · **Ca lỗi cụ thể (`409 CONFLICT` khi cuộn)** | Người xem để tab mở quá 3 lần tính (ví dụ 60 phút sau mới cuộn) → `TrendingServiceImpl` ném `BusinessException(CONFLICT)` ở bước 7. | Không có thao tác ghi DB; `ApiExceptionHandler` chuyển thành `409 application/problem+json { code: "CONFLICT" }`. `apiFetch` ném `ApiError(409, 'CONFLICT')` (không thuộc `GLOBAL_ERROR_CODES` nên rơi về màn hình gọi). | `FeedList` giữ nguyên các bài `P01`–`P20` đã hiển thị trên màn hình, hiện `InlineAlert` ở cuối danh sách kèm nút `"Tải danh sách mới"`. |
| 15 · **Ca lỗi cụ thể (mất mạng / `5xx` lúc tải đầu hoặc cuộn)** | `fetch` lỗi mạng (`NETWORK_ERROR`) hoặc server trả `500` → `apiFetch` ném `ApiError`. | Không ghi DB; trạng thái trang đầu chuyển sang `error`, trạng thái cuộn giữ các bài đã có. | Trang đầu hiện `"Chưa tải được bảng tin"` + nút `"Thử lại"` (`SCR-M14-01--error--desktop`); cuộn trang sau hiện dòng thử lại ở chân danh sách. |

## 3. Sơ đồ tuần tự chi tiết

### 3.1 Sơ đồ tuần tự Client

```mermaid
sequenceDiagram
    autonumber
    actor Viewer as Người xem (Guest/User/Mod/Admin)
    participant Page as HomeFeedPage
    participant List as FeedList
    participant Query as useTrendingPosts (TanStack Query)
    participant Api as discoveryApi
    participant Fetch as apiFetch (shared/api)
    participant Auth as shared/auth
    participant Server as Server (/api/v1/trending/posts)

    Viewer->>Page: Mở "/" (hoặc tải lại trang)
    Page->>Page: Khởi tạo activeTab="trending", activeSubTab="post", sessionNonce=1
    Page->>List: Render FeedList (isLoading=true, 4 Skeleton)
    Page->>Query: useTrendingPosts(sessionNonce=1)
    Query->>Api: getTrendingPosts(cursor=undefined, signal)
    Api->>Fetch: apiFetch("/trending/posts", { signal })
    Fetch->>Auth: getToken()
    Auth-->>Fetch: accessToken (hoặc null nếu Guest)
    Fetch->>Server: GET /api/v1/trending/posts

    alt 401 TOKEN_EXPIRED (đã đăng nhập)
        Server-->>Fetch: 401 ProblemDetail (code=TOKEN_EXPIRED)
        Fetch->>Auth: refreshOnce()
        Auth-->>Fetch: refreshed (true/false)
        alt refreshed == true
            Fetch->>Server: Gửi lại GET /api/v1/trending/posts với accessToken mới
        else refreshed == false
            Fetch-->>Page: emitGlobal(UNAUTHENTICATED) và ném ApiError(401)
        end
    end

    alt 200 OK (có bài hoặc danh sách rỗng)
        Server-->>Fetch: 200 OK CursorPage<PostCardView> (P01..P20, nextCursor=K0:P20)
        Fetch-->>Api: CursorPage<PostCardView>
        Api-->>Query: Lưu trang 1 vào cache ["discovery","trending","posts",1]
        Query-->>List: items=[P01..P20], hasNextPage=true
        List-->>Viewer: Hiển thị 20 PostCard (không banner "Có bài mới")
    else 503 MAINTENANCE / 403 ACCOUNT_BANNED / ONBOARDING / POLICY
        Server-->>Fetch: 503 hoặc 403 ProblemDetail
        Fetch-->>Page: emitGlobal(ApiError) → AppGate chuyển trang chặn tương ứng
    else Lỗi mạng / 5xx
        Server-->>Fetch: NETWORK_ERROR hoặc 500
        Fetch-->>Query: Ném ApiError
        Query-->>List: error != null
        List-->>Viewer: Hiện "Chưa tải được bảng tin" + nút "Thử lại"
    end

    opt Chuyển mục con sang Chủ đề rồi quay lại Bài viết (E3)
        Viewer->>Page: Bấm mục con "Chủ đề" rồi bấm lại "Bài viết"
        Page->>Page: Đổi ?sub=topic → ?sub=post (giữ sessionNonce=1, không xóa cache K0)
        Query-->>List: Trả ngay [P01..P20] và cursor K0:P20 từ cache
    end

    Viewer->>List: Cuộn xuống cuối danh sách (lúc 10:22, sau khi K1 đã tính)
    List->>Query: fetchNextPage() (hiện "Đang tải thêm bài…")
    Query->>Api: getTrendingPosts(cursor=K0:P20, signal)
    Api->>Fetch: apiFetch("/trending/posts", { query: { cursor: K0:P20 } })
    Fetch->>Server: GET /api/v1/trending/posts?cursor=K0:P20

    alt 200 OK (vẫn dùng K0, lọc bỏ bài mất quyền nếu có)
        Server-->>Fetch: 200 OK CursorPage<PostCardView> (P21..P40, nextCursor=K0:P40 hoặc null)
        Fetch-->>Query: Nối trang 2 vào cache
        Query-->>List: items=[P01..P40], hasNextPage=(nextCursor!=null)
        List-->>Viewer: Hiển thị thêm các PostCard (nhãn BANNED cho P22, ẩn mức HEAVY P23)
    else 409 CONFLICT (lượt xem treo quá 3 lần tính)
        Server-->>Fetch: 409 ProblemDetail (code=CONFLICT)
        Fetch-->>Query: Ném ApiError(409)
        Query-->>List: Giữ [P01..P20], báo "Danh sách thịnh hành đã được cập nhật"
        List-->>Viewer: Hiện InlineAlert + nút "Tải danh sách mới"
    end

    opt Rời sang tab khác rồi chọn lại "Thịnh hành" (E1)
        Viewer->>Page: Chọn tab "Mới nhất" rồi chọn lại "Thịnh hành"
        Page->>Page: Tăng sessionNonce=2, xóa cache ["discovery","trending"]
        Page->>Query: Tải trang đầu mới (cursor=undefined → nhận K1)
    end
```

![Sơ đồ tuần tự Client — M14 Xem bài viết thịnh hành](diagrams/client-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Mở trang chủ hoặc tải lại trang:** Người xem (`Guest`, `User`, `Mod` hoặc `Admin`) truy cập đường dẫn `/` (hoặc tải lại trình duyệt), kích hoạt khởi tạo màn hình `HomeFeedPage` (`SCR-M14-01`).
2. **Khởi tạo ngữ cảnh lượt xem Thịnh hành:** `HomeFeedPage` thiết lập `activeTab = "trending"`, `activeSubTab = "post"` làm mặc định cho mọi vai trò và gán `sessionNonce = 1` để gắn cố định bộ nhớ đệm của lượt xem hiện tại (`BR-M14-19`).
3. **Hiển thị khung chờ tải trang đầu:** `HomeFeedPage` render `FeedList` với `isLoading = true` kèm 4 thẻ `Skeleton` tạo cảm giác tải mượt trong lúc chờ máy chủ phản hồi.
4. **Kích hoạt hook tải bài viết thịnh hành:** `HomeFeedPage` gọi `useTrendingPosts(sessionNonce = 1)` (TanStack Query với `staleTime: Infinity` và `refetchOnWindowFocus: false`) để giữ cố định lần tính `K0` suốt lượt xem.
5. **Gọi hàm đọc trang đầu ở tầng API tính năng:** `useTrendingPosts` gọi `discoveryApi.getTrendingPosts(cursor = undefined, signal)` với `AbortSignal` nhằm hủy request nếu người dùng rời màn hình giữa chừng.
6. **Ủy thác lớp gửi HTTP dùng chung:** `discoveryApi` chuyển yêu cầu `GET /trending/posts` sang `apiFetch` trong `shared/api`.
7. **Lấy access token hiện tại trong bộ nhớ tab:** `apiFetch` gọi `shared/auth.getToken()` để xác định người xem đang ở trạng thái đã đăng nhập hay Guest.
8. **Nhận token hoặc giá trị `null`:** `shared/auth` trả về chuỗi `accessToken` nếu có phiên đăng nhập, hoặc `null` đối với Guest.
9. **Gửi request lấy 20 bài viết thịnh hành đầu tiên:** `apiFetch` gắn `Authorization: Bearer` (nếu có) và gửi `GET /api/v1/trending/posts` tới `Server`.
10. **Nhận lỗi hết hạn access token (`Nhánh 401 TOKEN_EXPIRED`):** Đối với người dùng đã đăng nhập có access token hết hạn, `Server` trả `401 Unauthorized` dạng `ProblemDetail` (`code = TOKEN_EXPIRED`).
11. **Kích hoạt làm mới token đơn luồng:** `apiFetch` gọi `shared/auth.refreshOnce()` (dùng `navigator.locks("ishare-refresh")` để tránh nhiều request đồng thời cùng gọi refresh).
12. **Nhận kết quả làm mới phiên:** `shared/auth` trả cờ boolean `refreshed` (`true` nếu đổi được token mới từ cookie `ISHARE_RT`, ngược lại `false`).
13. **Gửi lại request với access token mới (`Nhánh refreshed == true`):** `apiFetch` tự động phát lại `GET /api/v1/trending/posts` với token mới một cách trong suốt cho người xem.
14. **Báo hết phiên toàn cục khi refresh thất bại (`Nhánh refreshed == false`):** `apiFetch` phát sự kiện `emitGlobal(UNAUTHENTICATED)` về `HomeFeedPage` / `AppGate` và ném `ApiError(401)` để đưa người dùng về trạng thái cần đăng nhập lại.
15. **Nhận trang bài viết đầu tiên của lượt tính `K0` (`Nhánh 200 OK`):** `Server` trả `200 OK` chứa `CursorPage<PostCardView>` gồm tối đa 20 bài đầu (`P01..P20`) và con trỏ `nextCursor = K0:P20` (hoặc mảng rỗng kèm `nextCursor = null` nếu chưa có lần tính nào).
16. **Giải mã payload `CursorPage<PostCardView>`:** `apiFetch` chuyển đổi JSON phản hồi thành đối tượng kiểu `CursorPage<PostCardView>` trả về cho `discoveryApi`.
17. **Lưu trang 1 vào cache theo `sessionNonce`:** `discoveryApi` trả dữ liệu cho `useTrendingPosts` để TanStack Query lưu dưới khóa `["discovery", "trending", "posts", 1]`.
18. **Truyền danh sách bài và cờ phân trang sang `FeedList`:** `useTrendingPosts` cung cấp `items = [P01..P20]` và `hasNextPage = true` (do `nextCursor != null`) cho `FeedList`.
19. **Hiển thị 20 thẻ bài viết thịnh hành:** `FeedList` render 20 `PostCard` đúng thứ tự `K0` cho người xem và cố ý **không** hiển thị banner `"Có bài mới"` theo hợp đồng tab Thịnh hành.
20. **Nhận phản hồi chặn toàn cục từ cổng bảo mật (`Nhánh 503 MAINTENANCE / 403 Gate`):** `Server` trả `503` (bảo trì) hoặc `403` (`ACCOUNT_BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`) dạng `ProblemDetail`.
21. **Chuyển hướng trang chặn qua `AppGate`:** `apiFetch` phát `emitGlobal(ApiError)` để `AppGate` điều hướng người xem sang màn hình chặn tương ứng (`SCR-SHARED-03`, `/banned`, `/register/verify|setup` hoặc `SCR-M01-10`).
22. **Gặp lỗi mạng hoặc lỗi máy chủ (`Nhánh Lỗi mạng / 5xx`):** `Server` trả `500` hoặc lớp mạng phát sinh `NETWORK_ERROR`.
23. **Ném `ApiError` về tầng query:** `apiFetch` đóng gói lỗi thành `ApiError` và ném về `useTrendingPosts`.
24. **Bật trạng thái lỗi trên `FeedList`:** `useTrendingPosts` truyền `error != null` xuống `FeedList`.
25. **Hiển thị màn hình lỗi kèm nút thử lại:** `FeedList` render `EmptyState` lỗi với thông điệp `"Chưa tải được bảng tin"` và nút `"Thử lại"` khớp artboard `SCR-M14-01--error--desktop`.
26. **Chuyển sang mục con Chủ đề rồi quay lại Bài viết (`Nhánh tùy chọn E3`):** Người xem bấm mục con `"Chủ đề"` rồi bấm lại `"Bài viết"` ngay trong cùng tab Thịnh hành.
27. **Đổi query string mà giữ nguyên phiên Thịnh hành:** `HomeFeedPage` cập nhật URL `?sub=topic → ?sub=post` nhưng **không** tăng `sessionNonce = 1` và **không** xóa cache `K0`.
28. **Phục hồi tức thì danh sách `K0` từ cache:** `useTrendingPosts` trả ngay `[P01..P20]` cùng con trỏ `K0:P20` cho `FeedList` mà không gọi lại API, giữ nguyên kết quả lần tính cũ.
29. **Cuộn xuống cuối danh sách sau thời điểm có lần tính `K1`:** Người xem cuộn chạm chân danh sách (ví dụ lúc 10:22, sau khi job nền đã tính `K1` lúc 10:20).
30. **Kích hoạt tải trang tiếp theo:** `FeedList` (qua `IntersectionObserver`) gọi `useTrendingPosts.fetchNextPage()` và hiển thị trạng thái `"Đang tải thêm bài…"` ở chân danh sách.
31. **Gửi con trỏ `K0:P20` sang tầng API:** `useTrendingPosts` gọi `discoveryApi.getTrendingPosts(cursor = K0:P20, signal)` mang theo `computedAt = K0` đã ghim.
32. **Tạo yêu cầu `GET` có tham số `cursor`:** `discoveryApi` chuyển tiếp sang `apiFetch("/trending/posts", { query: { cursor: K0:P20 } })`.
33. **Gửi request tải trang tiếp tới máy chủ:** `apiFetch` gửi `GET /api/v1/trending/posts?cursor=K0:P20` lên `Server`.
34. **Nhận trang bài viết tiếp theo vẫn thuộc `K0` (`Nhánh 200 OK`):** `Server` tra đúng snapshot `K0` (không nhảy sang `K1`), lọc sống các bài mất quyền hoặc quá 28 ngày và trả `200 OK CursorPage<PostCardView>` (`P21..P40`, kèm `nextCursor = K0:P40` hoặc `null` nếu hết).
35. **Nối trang 2 vào cache hiện tại:** `apiFetch` trả dữ liệu về `useTrendingPosts` để nối `P21..P40` vào danh sách trang trong cache `sessionNonce = 1`.
36. **Cập nhật danh sách tích lũy xuống `FeedList`:** `useTrendingPosts` truyền `items = [P01..P40]` và `hasNextPage = (nextCursor != null)` cho `FeedList`.
37. **Hiển thị tiếp các thẻ bài mới nối:** `FeedList` render bổ sung các `PostCard` mới, gồm nhãn `"Tài khoản đã bị khóa"` cho tác giả `BANNED` (`P22`) và hiển thị bình thường (không lộ mức cảnh cáo `HEAVY`) cho `P23`.
38. **Nhận lỗi hết hạn snapshot khi treo tab quá lâu (`Nhánh 409 CONFLICT`):** Nếu người xem để tab quá 3 lần tính (snapshot `K0` đã bị đẩy khỏi bộ nhớ đệm), `Server` trả `409 Conflict` dạng `ProblemDetail` (`code = CONFLICT`).
39. **Ném `ApiError(409)` cục bộ:** `apiFetch` ném `ApiError(409)` về `useTrendingPosts` (vì `CONFLICT` không nằm trong nhóm lỗi chuyển trang toàn cục của `AppGate`).
40. **Giữ nguyên danh sách đã tải và báo hết hạn lượt xem:** `useTrendingPosts` giữ nguyên `[P01..P20]` trên DOM và chuyển trạng thái lỗi cuộn kèm thông điệp `"Danh sách thịnh hành đã được cập nhật"` xuống `FeedList`.
41. **Hiện cảnh báo kèm nút làm mới ở chân danh sách:** `FeedList` render `InlineAlert` cùng nút `"Tải danh sách mới"` để người xem chủ động mở lượt mới khi muốn.
42. **Rời sang tab chính khác rồi quay lại Thịnh hành (`Nhánh tùy chọn E1`):** Người xem chọn tab `"Mới nhất"` (hoặc tab chính khác) rồi chọn lại tab `"Thịnh hành"`.
43. **Khởi tạo lượt xem Thịnh hành mới:** `HomeFeedPage` tăng `sessionNonce = 2` và xóa toàn bộ cache `["discovery", "trending"]` của lượt cũ (`BR-M14-19`).
44. **Tải trang đầu mới nhất theo `K1`:** `HomeFeedPage` kích hoạt `useTrendingPosts` với `cursor = undefined` để máy chủ ghim lần tính mới nhất `K1`.

<!-- sequence-steps:authored:end -->

### 3.2 Sơ đồ tuần tự Server

```mermaid
sequenceDiagram
    autonumber
    participant Filter as RequestGateFilter
    participant Ctrl as TrendingController
    participant Svc as TrendingServiceImpl
    participant Cursors as Cursors
    participant Cache as TrendingSnapshotCache
    participant Repo as TrendingReadRepository
    participant Asm as PostCardAssembler
    participant Owners as User/Topic/Group QueryServices
    participant Handler as ApiExceptionHandler

    Note over Filter: Đã qua cổng xác thực tùy chọn & MAINTENANCE_MODE<br/>(chi tiết tại M14-00 §6), không kiểm GROUP_ENABLED/GAMIFICATION_ENABLED
    Filter->>Ctrl: GET /api/v1/trending/posts?cursor=...
    Ctrl->>Svc: posts(viewerIdOrNull, cursor)
    Note over Svc: Mở @Transactional(readOnly = true)

    alt cursor == null (lần tải đầu của lượt xem)
        Svc->>Cache: latestPostSnapshot()
        Cache-->>Svc: Optional<PostTrendingSnapshot>
        opt Cache rỗng sau khi khởi động server
            Svc->>Repo: loadLatestPostSnapshot()
            Repo-->>Svc: Optional<PostTrendingSnapshot> từ post_trending_stats
            opt Có dữ liệu trong DB
                Svc->>Cache: seedPostSnapshotIfAbsent(snapshot)
                Cache-->>Svc: snapshot
            end
        end
        alt Chưa có lần tính nào khả dụng (GAP-SC-M14-001)
            Svc-->>Ctrl: CursorPage.last(List.of())
            Ctrl-->>Filter: 200 OK { items: [], nextCursor: null }
        end
    else cursor != null (cuộn tải tiếp trong lượt xem)
        Svc->>Cursors: decodePostTrending(cursor)
        alt Cursor sai định dạng
            Cursors--xSvc: throw BusinessException(VALIDATION_FAILED)
            Note over Svc,Handler: Spring MVC chuyển ngoại lệ sang ApiExceptionHandler
            Handler-->>Filter: 400 application/problem+json (VALIDATION_FAILED)
        else Cursor hợp lệ
            Cursors-->>Svc: PostTrendingCursor(computedAt, score, publishedAt, postId)
            Svc->>Cache: findPostSnapshot(computedAt)
            Cache-->>Svc: Optional<PostTrendingSnapshot>
            alt Không còn trong 3 lần tính gần nhất (hết hạn snapshot)
                Svc--xHandler: throw BusinessException(CONFLICT)
                Handler-->>Filter: 409 application/problem+json (CONFLICT)
            end
        end
    end

    Note over Svc: Xác định vị trí sau cursor trong snapshot.entries()<br/>theo khóa (score DESC, publishedAt DESC, postId DESC)
    loop Lặp cho tới khi đủ 21 bài hợp lệ hoặc hết snapshot.entries()
        Svc->>Repo: findEligiblePostRows(candidateBatchIds, now.minus(28d), remainingNeeded)
        Note over Repo: SQL JdbcClient áp VisiblePostSql (feed chính)<br/>+ published_at >= cutoff28d (NOTE-M14-06) + đếm live upvote/comment
        Repo-->>Svc: List<PostCardRow> (giữ nguyên thứ tự snapshot)
    end

    Note over Svc: hasMore = rows.size() > 20, pageRows = 20 dòng đầu
    Svc->>Asm: assemble(pageRows)
    Asm->>Owners: publicAuthors(nonAnonAuthorIds), getClassifications(postIds), findGroups(groupIds)
    Owners-->>Asm: Map tác giả (gồm banned), Map Chủ đề + Tag ACTIVE, Map nhóm Public
    Note over Asm: Bài ẩn danh → author=null, rút excerpt 150 ký tự bằng ContentDocument.plainText
    Asm-->>Svc: List<PostCardView>

    opt hasMore == true
        Svc->>Cursors: encodePostTrending(computedAt, lastScore, lastPublishedAt, lastPostId)
        Cursors-->>Svc: nextCursor (base64url)
    end

    Note over Svc: Kết thúc giao dịch chỉ đọc
    Svc-->>Ctrl: CursorPage<PostCardView>(cards, nextCursor)
    Ctrl-->>Filter: 200 OK JSON CursorPage<PostCardView>
```

![Sơ đồ tuần tự Server — M14 Xem bài viết thịnh hành](diagrams/server-sequence.svg)

<!-- sequence-steps:authored:start -->

**Thuyết minh các bước theo số trên sơ đồ**

1. **Chuyển yêu cầu đã qua cổng bảo mật vào controller:** Sau khi hoàn tất kiểm `MAINTENANCE_MODE` và xác thực JWT/`AccountGate` (chi tiết tại `M14-00 §6`, không kiểm cờ `GROUP_ENABLED`/`GAMIFICATION_ENABLED`), `RequestGateFilter` chuyển `GET /api/v1/trending/posts?cursor=...` tới `TrendingController`.
2. **Ủy thác xử lý nghiệp vụ đọc trang:** `TrendingController` gọi `TrendingServiceImpl.posts(viewerIdOrNull, cursor)`; proxy Spring mở giao dịch chỉ đọc `@Transactional(readOnly = true)` để bảo đảm các truy vấn lọc và ghép thẻ bài nhất quán trên cùng kết nối đọc.
3. **Tra bản chụp bài viết mới nhất (`Nhánh cursor == null — trang đầu`):** `TrendingServiceImpl` gọi `TrendingSnapshotCache.latestPostSnapshot()` nhằm lấy ngay bảng xếp hạng `K0` gần nhất từ bộ nhớ đệm.
4. **Nhận kết quả tra cứu từ bộ nhớ đệm:** `TrendingSnapshotCache` trả `Optional<PostTrendingSnapshot>` (có sẵn nếu job đã chạy, hoặc rỗng khi server vừa khởi động).
5. **Nạp khởi động lạnh từ DB (`Nhánh tùy chọn Cache rỗng`):** Khi cache chưa có dữ liệu sau khi khởi động lại máy chủ, `TrendingServiceImpl` gọi `TrendingReadRepository.loadLatestPostSnapshot()` để đọc bảng `post_trending_stats`.
6. **Nhận bản chụp nạp từ PostgreSQL:** `TrendingReadRepository` trả `Optional<PostTrendingSnapshot>` đã xếp đúng khóa từ `post_trending_stats`.
7. **Gieo bản chụp vừa nạp vào bộ nhớ đệm (`Nhánh tùy chọn Có dữ liệu trong DB`):** `TrendingServiceImpl` gọi `TrendingSnapshotCache.seedPostSnapshotIfAbsent(snapshot)` để lưu bản chụp đầu tiên cho các request kế tiếp dùng chung.
8. **Xác nhận bản chụp đã sẵn sàng trong cache:** `TrendingSnapshotCache` trả về bản chụp `snapshot` thống nhất.
9. **Trả trang rỗng khi chưa từng có lần tính nào (`Nhánh Chưa có lần tính khả dụng — GAP-SC-M14-001`):** Nếu cả cache lẫn `post_trending_stats` đều trống (trước lần chạy đầu của job), `TrendingServiceImpl` trả ngay `CursorPage.last(List.of())` mà không tính điểm on-demand.
10. **Phản hồi `200 OK` danh sách rỗng:** `TrendingController` trả `200 OK { items: [], nextCursor: null }` qua `RequestGateFilter` để FE hiển thị `EmptyState` trung tính.
11. **Giải mã con trỏ phân trang (`Nhánh cursor != null — cuộn tải tiếp`):** `TrendingServiceImpl` gọi `Cursors.decodePostTrending(cursor)` để trích xuất `computedAt` đã ghim và bộ khóa vị trí cuối của trang trước.
12. **Ném lỗi xác thực khi con trỏ sai định dạng (`Nhánh Cursor sai định dạng`):** `Cursors` phát hiện chuỗi base64/JSON hỏng và ném `BusinessException(VALIDATION_FAILED)` ngay trước khi chạm DB.
13. **Ánh xạ ngoại lệ `400 VALIDATION_FAILED`:** Ngoại lệ thoát ra tầng web được Spring MVC chuyển cho `@RestControllerAdvice` `ApiExceptionHandler` trả `400 application/problem+json` về cho `RequestGateFilter` / Client.
14. **Nhận bản ghi con trỏ đã giải mã (`Nhánh Cursor hợp lệ`):** `Cursors` trả `PostTrendingCursor(computedAt, score, publishedAt, postId)` về cho `TrendingServiceImpl`.
15. **Tra đúng bản chụp của lượt xem đã ghim:** `TrendingServiceImpl` gọi `TrendingSnapshotCache.findPostSnapshot(computedAt)` để tìm lại chính xác bản chụp `K0` bất chấp `K1` đã xuất hiện (`BR-M14-19`).
16. **Nhận kết quả tra cứu snapshot `K0`:** `TrendingSnapshotCache` trả `Optional<PostTrendingSnapshot>` (tồn tại nếu `K0` còn trong cửa sổ 3 lượt gần nhất).
17. **Ném lỗi xung đột khi snapshot quá hạn (`Nhánh Không còn trong 3 lần tính gần nhất`):** `TrendingServiceImpl` ném `BusinessException(CONFLICT)` để báo lượt xem treo quá lâu cần tải lại từ đầu (`GAP-SC-M14-001`).
18. **Ánh xạ ngoại lệ `409 CONFLICT`:** `ApiExceptionHandler` chuyển thành `409 application/problem+json (code = CONFLICT)` trả về cho Client.
19. **Lọc bài viết hợp lệ theo lô (`Vòng lặp tới khi đủ 21 bài hoặc hết snapshot`):** Sau khi định vị phần tử đứng sau con trỏ theo `(score DESC, publishedAt DESC, postId DESC)`, `TrendingServiceImpl` gọi `TrendingReadRepository.findEligiblePostRows(candidateBatchIds, now.minus(28d), remainingNeeded)` với SQL `JdbcClient` áp `VisiblePostSql` (loại bài xóa mềm, bị ẩn, tác giả `DEACTIVATED`/`DELETED`, nhóm `Private`/ẩn/xóa), điều kiện tuổi thực `published_at >= cutoff28d` (`NOTE-M14-06`) và đếm live upvote/comment.
20. **Nhận danh sách `PostCardRow` hợp lệ giữ nguyên thứ tự `K0`:** `TrendingReadRepository` trả `List<PostCardRow>` bảo toàn đúng thứ tự xếp hạng của snapshot nhờ `WITH ORDINALITY`.
21. **Chuyển tối đa 20 dòng đầu sang bộ lắp ráp thẻ bài:** `TrendingServiceImpl` xác định `hasMore = rows.size() > 20`, cắt tối đa 20 dòng `pageRows` và gọi `PostCardAssembler.assemble(pageRows)`.
22. **Truy vấn theo lô thông tin liên kết từ các module sở hữu:** `PostCardAssembler` gọi một lần theo lô `UserQueryService.publicAuthors(nonAnonAuthorIds)`, `ClassificationService.getClassifications(postIds)` và `GroupQueryService.findGroups(groupIds)` để tránh truy vấn N+1 và tuân thủ ranh giới module.
23. **Nhận các bản đồ dữ liệu tác giả, phân loại và nhóm:** Các query service trả về `Map` tác giả (kèm cờ `banned`, không có `warningLevel`), `Map` Chủ đề + Tag `ACTIVE`, và `Map` nhóm `Public`.
24. **Nhận danh sách `PostCardView` hoàn chỉnh:** `PostCardAssembler` đặt `author = null` cho bài ẩn danh (không lộ danh tính hay nhãn `BANNED`), rút gọn `excerpt` 150 ký tự qua `ContentDocument.plainText`, rồi trả `List<PostCardView>` về cho `TrendingServiceImpl`.
25. **Mã hóa con trỏ trang kế tiếp (`Nhánh tùy chọn hasMore == true`):** Khi có bài thứ 21 hợp lệ chứng tỏ vẫn còn trang sau, `TrendingServiceImpl` gọi `Cursors.encodePostTrending(computedAt, lastScore, lastPublishedAt, lastPostId)` với `postId DESC` làm khóa hòa cuối (`GAP-SC-M14-002`).
26. **Nhận chuỗi `nextCursor` mờ đục:** `Cursors` trả chuỗi base64url `nextCursor` về cho `TrendingServiceImpl`.
27. **Đóng giao dịch chỉ đọc và trả trang kết quả về controller:** Giao dịch `@Transactional(readOnly = true)` kết thúc; `TrendingServiceImpl` trả `CursorPage<PostCardView>(cards, nextCursor)` về cho `TrendingController`.
28. **Phản hồi `200 OK` về trình duyệt:** `TrendingController` trả `200 OK` kèm JSON `CursorPage<PostCardView>` qua `RequestGateFilter` về cho Client.

<!-- sequence-steps:authored:end -->

## 4. Ma trận kiểm chứng và các quyết định mở

### 4.1 Ma trận kiểm chứng kịch bản nghiệp vụ (`SC-M14-001`)

| Mã SC & bước / nhánh | Đầu vào | HTTP status & `code` | Trạng thái lưu trữ, hiệu ứng & giao diện kỳ vọng |
|---|---|---|---|
| `SC-M14-001/M1–M2` | Guest mở `/` lúc 10:10 (`D45`, `K0` lúc 10:00). | `200 OK` | Không ghi DB; hiện 4 tab, mở `Thịnh hành` › `Bài viết`, trả `P01`–`P20` (gồm `P02` nhóm Public `GJ`), `nextCursor` ghim `K0`, không có banner `"Có bài mới"`. |
| `SC-M14-001/M3–M4` | Guest cuộn lúc 10:22 (sau `K1` lúc 10:20), gửi `cursor` ghim `K0`. | `200 OK` | Không ghi DB; vẫn trả `P21`–`P40` theo `K0` (không nhảy `P21` lên vị trí 5), `P22` hiện nhãn `"Tài khoản đã bị khóa"`, `P23` (`HEAVY`) hiện như bài thường. |
| `SC-M14-001/M5–M6` | Guest cuộn lần 3 sau `P40`. | `200 OK` | Trả `P41`–`P45`, `nextCursor = null`, dừng tải thêm. |
| `SC-M14-001/E1` | Guest rời sang tab khác rồi chọn lại `Thịnh hành` lúc 10:25. | `200 OK` | Tăng `trendingSessionNonce`, gọi không `cursor` → nhận `K1` (`P01..P04, P21, P05..P19`), `P21` ở hạng 5. |
| `SC-M14-001/E2` | Guest tải lại trang `/` lúc 10:25. | `200 OK` | Mở mặc định `Thịnh hành` › `Bài viết`, gọi không `cursor` → nhận 20 bài đầu của `K1`. |
| `SC-M14-001/E3` | Guest đổi sang mục con `Chủ đề` (`T01`–`T20`) rồi quay lại `Bài viết` và cuộn sau `P20`. | `200 OK` | Không tăng `trendingSessionNonce`; giữ nguyên cache `K0`, cuộn tiếp trả `P21`–`P40` của `K0`. |
| `SC-M14-001/E4`–`E8` | Trước lúc cuộn sau `P20`: `P21` bị xóa mềm (`E4`), Mod ẩn (`E5`), tác giả `DEACTIVATED` (`E6`), tác giả `DELETED` (`E7`), hoặc `GJ` đổi `Private` (`E8`). | `200 OK` | `VisiblePostSql` loại `P21` lúc đọc → trả `P22`–`P41` (20 bài), cuộn cuối trả `P42`–`P45` (4 bài); `P02` đã hiển thị trên màn hình vẫn giữ nguyên cho tới khi tải lại (`BR-M11-15`). |
| `SC-M14-001/E9` | Lần tính chỉ có 12 bài hợp lệ (`D-SMALL`). | `200 OK` | Trả đủ 12 bài `P01`–`P12`, `nextCursor = null`, dừng tải thêm. |
| `SC-M14-001/E10` | Mọi cờ `GROUP_ENABLED`, `CHAT_ENABLED`, `GAMIFICATION_ENABLED` = `OFF`. | `200 OK` | Feed vẫn trả `P01`–`P20` (gồm `P02` của `GJ` Public và số upvote hiện có). |
| `SC-M14-001/E11` | `GROUP_ENABLED = OFF`, Guest bấm mở bài nhóm `P02`. | `403 FEATURE_DISABLED` (tại cổng `GET /api/v1/posts/P02` của M03/M11) | `SCR-SHARED-04` hiện `"Hệ thống đang bận, vui lòng thử lại sau"`. |
| `SC-M14-001/E12` | `GJ` đã đổi `Private`, Guest mở lại `P02` bằng link. | `404 NOT_FOUND` (tại cổng M03/M11) | `SCR-SHARED-04` hiện `"Nội dung không tồn tại"`. |
| `SC-M14-001/E13`–`E15` | An (`USER`), Minh (`MODERATOR`), Hòa (`ADMIN`) mở `/` và cuộn hết `D45`. | `200 OK` | Qua `RequestGateFilter` + `AccountGate`, nhận đúng cùng danh sách `P01`–`P45` của `K0` như Guest. |
| `SC-M14-001/E16` | `GROUP_ENABLED = OFF`, Hòa (`ADMIN`) bấm mở bài nhóm `S01`. | `200 OK` (tại cổng M03/M11 nhờ ngoại lệ `ADMIN`) | Mở thành công chi tiết bài `S01` với ngữ cảnh nhóm `GJ`. |

### 4.2 Ma trận kiểm chứng mức triển khai (`IMP-xx`)

| Mã kiểm chứng & nguồn thiết kế | Tình huống & đầu vào | HTTP status & `code` | Kết quả kỳ vọng |
|---|---|---|---|
| `IMP-01` (`GAP-SC-M14-001`) | Mở `/` trước khi `TrendingJob` chạy lần đầu (`post_trending_stats` rỗng). | `200 OK` | Trả `{ "items": [], "nextCursor": null }`; không tính điểm on-demand; FE hiện `EmptyState` trung tính. |
| `IMP-02` (`GAP-SC-M14-001` & `TrendingSnapshotCache`) | Cuộn gửi `cursor` có `computedAt` cũ hơn 3 lượt tính gần nhất. | `409 CONFLICT` | Không ghi DB; FE giữ danh sách đã tải và hiện `InlineAlert` + nút `"Tải danh sách mới"`. |
| `IMP-03` (`ARCH-001` §6.5) | Gửi `cursor` bị cắt hỏng chuỗi base64. | `400 VALIDATION_FAILED` | Không truy vấn DB; trả `ProblemDetail` có `errors[0].field = "cursor"`. |
| `IMP-04` (`NOTE-M14-06`, `FR-M14-03.05`) | Bài nằm trong `K0` có tuổi thực vượt 28 ngày tại thời điểm người xem cuộn sau 15 phút. | `200 OK` | Bị lọc bỏ bởi điều kiện `p.published_at >= :cutoff28d` lúc đọc; các bài còn lại giữ nguyên thứ tự `K0`. |
| `IMP-05` (`ARCH-001` §5.7.3 & §6.6) | Người dùng đăng nhập có access token hết hạn mở `/` hoặc cuộn. | `401 TOKEN_EXPIRED` → `200 OK` sau `refreshOnce()` | `apiFetch` tự refresh cookie `ISHARE_RT` một lần rồi gửi lại `GET /api/v1/trending/posts` trong suốt, không gián đoạn người xem. |
| `IMP-06` (`ARCH-001` §5.7.3) | Hệ thống bật `MAINTENANCE_MODE = ON`; Guest hoặc User mở `/`. | `503 MAINTENANCE` | `RequestGateFilter` chặn trước controller; `AppGate` chuyển sang `SCR-SHARED-03`. |

### 4.3 Xung đột SC–ARCH và phụ thuộc mở

1. **Xung đột SC–ARCH #1 (`ARCH-001` §5.16 & §7.5.4 vs `DESIGN.md DD-UI-13` / `PostCard.tsx`):** `ARCH-001` nêu `PostCardAssembler` gọi `InteractionQueryService.bookmarkedAmong` để gắn trạng thái Lưu trên `PostCard`, trong khi bản bàn giao UI đã chốt không có nút Lưu trên `PostCard`. Thiết kế này theo bàn giao UI đã chốt và đề xuất chỉnh `ARCH-001` §5.16 & §7.5.4.
2. **Xung đột SC–ARCH #2 (`NOTE-M14-06` vs `ARCH-001` §5.16):** `ARCH-001` §5.16 mới ghi lọc lại `VisiblePostSql` khi đọc trang từ snapshot mà chưa ghi điều kiện tuổi thực `≤ 28` ngày. Thiết kế này bổ sung `published_at >= now - 28 days` theo `NOTE-M14-06` và đề xuất cập nhật `ARCH-001` §5.16.
3. **Bổ sung kỹ thuật cho `ARCH-001` §5.16 (`DB-M14 DD-M14-02`):** Đề xuất thêm thành phần `TrendingSnapshotCache` (lưu tối đa 3 lượt tính trong bộ nhớ) vào danh mục lớp `discovery.service` để đáp ứng `BR-M14-19` mà không sửa lược đồ 1 dòng/bài của `DB-M14`.
4. **Cập nhật mã FE nền:** Bổ sung `banned?: boolean` vào `PostAuthor` trong `source/frontend/src/shared/ui/PostMeta.tsx` để khớp `BR-M14-15` và artboard `SCR-M14-01--long--desktop.dc.html`.
