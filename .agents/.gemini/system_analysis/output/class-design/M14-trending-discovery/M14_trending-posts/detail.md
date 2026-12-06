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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `Người xem (Guest/User/Mod/Admin)` → `HomeFeedPage` — `Mở "/" (hoặc tải lại trang)`
2. `HomeFeedPage` → `HomeFeedPage` — `Khởi tạo activeTab="trending", activeSubTab="post", sessionNonce=1`
3. `HomeFeedPage` → `FeedList` — `Render FeedList (isLoading=true, 4 Skeleton)`
4. `HomeFeedPage` → `useTrendingPosts (TanStack Query)` — `useTrendingPosts(sessionNonce=1)`
5. `useTrendingPosts (TanStack Query)` → `discoveryApi` — `getTrendingPosts(cursor=undefined, signal)`
6. `discoveryApi` → `apiFetch (shared/api)` — `apiFetch("/trending/posts", { signal })`
7. `apiFetch (shared/api)` → `shared/auth` — `getToken()`
8. `shared/auth` → `apiFetch (shared/api)` — `accessToken (hoặc null nếu Guest)`
9. `apiFetch (shared/api)` → `Server (/api/v1/trending/posts)` — `GET /api/v1/trending/posts`
10. `Server (/api/v1/trending/posts)` → `apiFetch (shared/api)` — `401 ProblemDetail (code=TOKEN_EXPIRED)` · Nhánh `401 TOKEN_EXPIRED (đã đăng nhập)`
11. `apiFetch (shared/api)` → `shared/auth` — `refreshOnce()`
12. `shared/auth` → `apiFetch (shared/api)` — `refreshed (true/false)`
13. `apiFetch (shared/api)` → `Server (/api/v1/trending/posts)` — `Gửi lại GET /api/v1/trending/posts với accessToken mới` · Nhánh `401 TOKEN_EXPIRED (đã đăng nhập)` → `refreshed == true`
14. `apiFetch (shared/api)` → `HomeFeedPage` — `emitGlobal(UNAUTHENTICATED) và ném ApiError(401)` · Nhánh `401 TOKEN_EXPIRED (đã đăng nhập)` → `refreshed == false`
15. `Server (/api/v1/trending/posts)` → `apiFetch (shared/api)` — `200 OK CursorPage<PostCardView> (P01..P20, nextCursor=K0:P20)` · Nhánh `200 OK (có bài hoặc danh sách rỗng)`
16. `apiFetch (shared/api)` → `discoveryApi` — `CursorPage<PostCardView>`
17. `discoveryApi` → `useTrendingPosts (TanStack Query)` — `Lưu trang 1 vào cache ["discovery","trending","posts",1]`
18. `useTrendingPosts (TanStack Query)` → `FeedList` — `items=[P01..P20], hasNextPage=true`
19. `FeedList` → `Người xem (Guest/User/Mod/Admin)` — `Hiển thị 20 PostCard (không banner "Có bài mới")`
20. `Server (/api/v1/trending/posts)` → `apiFetch (shared/api)` — `503 hoặc 403 ProblemDetail` · Nhánh `503 MAINTENANCE / 403 ACCOUNT_BANNED / ONBOARDING / POLICY`
21. `apiFetch (shared/api)` → `HomeFeedPage` — `emitGlobal(ApiError) → AppGate chuyển trang chặn tương ứng`
22. `Server (/api/v1/trending/posts)` → `apiFetch (shared/api)` — `NETWORK_ERROR hoặc 500` · Nhánh `Lỗi mạng / 5xx`
23. `apiFetch (shared/api)` → `useTrendingPosts (TanStack Query)` — `Ném ApiError`
24. `useTrendingPosts (TanStack Query)` → `FeedList` — `error != null`
25. `FeedList` → `Người xem (Guest/User/Mod/Admin)` — `Hiện "Chưa tải được bảng tin" + nút "Thử lại"`
26. `Người xem (Guest/User/Mod/Admin)` → `HomeFeedPage` — `Bấm mục con "Chủ đề" rồi bấm lại "Bài viết"` · Nhánh `Chuyển mục con sang Chủ đề rồi quay lại Bài viết (E3)`
27. `HomeFeedPage` → `HomeFeedPage` — `Đổi ?sub=topic → ?sub=post (giữ sessionNonce=1, không xóa cache K0)`
28. `useTrendingPosts (TanStack Query)` → `FeedList` — `Trả ngay [P01..P20] và cursor K0:P20 từ cache`
29. `Người xem (Guest/User/Mod/Admin)` → `FeedList` — `Cuộn xuống cuối danh sách (lúc 10:22, sau khi K1 đã tính)`
30. `FeedList` → `useTrendingPosts (TanStack Query)` — `fetchNextPage() (hiện "Đang tải thêm bài…")`
31. `useTrendingPosts (TanStack Query)` → `discoveryApi` — `getTrendingPosts(cursor=K0:P20, signal)`
32. `discoveryApi` → `apiFetch (shared/api)` — `apiFetch("/trending/posts", { query: { cursor: K0:P20 } })`
33. `apiFetch (shared/api)` → `Server (/api/v1/trending/posts)` — `GET /api/v1/trending/posts?cursor=K0:P20`
34. `Server (/api/v1/trending/posts)` → `apiFetch (shared/api)` — `200 OK CursorPage<PostCardView> (P21..P40, nextCursor=K0:P40 hoặc null)` · Nhánh `200 OK (vẫn dùng K0, lọc bỏ bài mất quyền nếu có)`
35. `apiFetch (shared/api)` → `useTrendingPosts (TanStack Query)` — `Nối trang 2 vào cache`
36. `useTrendingPosts (TanStack Query)` → `FeedList` — `items=[P01..P40], hasNextPage=(nextCursor!=null)`
37. `FeedList` → `Người xem (Guest/User/Mod/Admin)` — `Hiển thị thêm các PostCard (nhãn BANNED cho P22, ẩn mức HEAVY P23)`
38. `Server (/api/v1/trending/posts)` → `apiFetch (shared/api)` — `409 ProblemDetail (code=CONFLICT)` · Nhánh `409 CONFLICT (lượt xem treo quá 3 lần tính)`
39. `apiFetch (shared/api)` → `useTrendingPosts (TanStack Query)` — `Ném ApiError(409)`
40. `useTrendingPosts (TanStack Query)` → `FeedList` — `Giữ [P01..P20], báo "Danh sách thịnh hành đã được cập nhật"`
41. `FeedList` → `Người xem (Guest/User/Mod/Admin)` — `Hiện InlineAlert + nút "Tải danh sách mới"`
42. `Người xem (Guest/User/Mod/Admin)` → `HomeFeedPage` — `Chọn tab "Mới nhất" rồi chọn lại "Thịnh hành"` · Nhánh `Rời sang tab khác rồi chọn lại "Thịnh hành" (E1)`
43. `HomeFeedPage` → `HomeFeedPage` — `Tăng sessionNonce=2, xóa cache ["discovery","trending"]`
44. `HomeFeedPage` → `useTrendingPosts (TanStack Query)` — `Tải trang đầu mới (cursor=undefined → nhận K1)`

<!-- sequence-steps:end -->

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

<!-- sequence-steps:start -->

**Các bước theo số trên sơ đồ**

1. `RequestGateFilter` → `TrendingController` — `GET /api/v1/trending/posts?cursor=...`
   - Ngữ cảnh: `Đã qua cổng xác thực tùy chọn & MAINTENANCE_MODE / (chi tiết tại M14-00 §6), không kiểm GROUP_ENABLED/GAMIFICATION_ENABLED`
2. `TrendingController` → `TrendingServiceImpl` — `posts(viewerIdOrNull, cursor)`
3. `TrendingServiceImpl` → `TrendingSnapshotCache` — `latestPostSnapshot()` · Nhánh `cursor == null (lần tải đầu của lượt xem)`
   - Ngữ cảnh: `Mở @Transactional(readOnly = true)`
4. `TrendingSnapshotCache` → `TrendingServiceImpl` — `Optional<PostTrendingSnapshot>`
5. `TrendingServiceImpl` → `TrendingReadRepository` — `loadLatestPostSnapshot()` · Nhánh `cursor == null (lần tải đầu của lượt xem)` → `Cache rỗng sau khi khởi động server`
6. `TrendingReadRepository` → `TrendingServiceImpl` — `Optional<PostTrendingSnapshot> từ post_trending_stats`
7. `TrendingServiceImpl` → `TrendingSnapshotCache` — `seedPostSnapshotIfAbsent(snapshot)` · Nhánh `cursor == null (lần tải đầu của lượt xem)` → `Cache rỗng sau khi khởi động server` → `Có dữ liệu trong DB`
8. `TrendingSnapshotCache` → `TrendingServiceImpl` — `snapshot`
9. `TrendingServiceImpl` → `TrendingController` — `CursorPage.last(List.of())` · Nhánh `cursor == null (lần tải đầu của lượt xem)` → `Chưa có lần tính nào khả dụng (GAP-SC-M14-001)`
10. `TrendingController` → `RequestGateFilter` — `200 OK { items: [], nextCursor: null }`
11. `TrendingServiceImpl` → `Cursors` — `decodePostTrending(cursor)` · Nhánh `cursor != null (cuộn tải tiếp trong lượt xem)`
12. `Cursors` → `TrendingServiceImpl` — `throw BusinessException(VALIDATION_FAILED)` · Nhánh `cursor != null (cuộn tải tiếp trong lượt xem)` → `Cursor sai định dạng`
13. `ApiExceptionHandler` → `RequestGateFilter` — `400 application/problem+json (VALIDATION_FAILED)`
   - Ngữ cảnh: `Spring MVC chuyển ngoại lệ sang ApiExceptionHandler`
14. `Cursors` → `TrendingServiceImpl` — `PostTrendingCursor(computedAt, score, publishedAt, postId)` · Nhánh `cursor != null (cuộn tải tiếp trong lượt xem)` → `Cursor hợp lệ`
15. `TrendingServiceImpl` → `TrendingSnapshotCache` — `findPostSnapshot(computedAt)`
16. `TrendingSnapshotCache` → `TrendingServiceImpl` — `Optional<PostTrendingSnapshot>`
17. `TrendingServiceImpl` → `ApiExceptionHandler` — `throw BusinessException(CONFLICT)` · Nhánh `cursor != null (cuộn tải tiếp trong lượt xem)` → `Cursor hợp lệ` → `Không còn trong 3 lần tính gần nhất (hết hạn snapshot)`
18. `ApiExceptionHandler` → `RequestGateFilter` — `409 application/problem+json (CONFLICT)`
19. `TrendingServiceImpl` → `TrendingReadRepository` — `findEligiblePostRows(candidateBatchIds, now.minus(28d), remainingNeeded)` · Nhánh `Lặp cho tới khi đủ 21 bài hợp lệ hoặc hết snapshot.entries()`
   - Ngữ cảnh: `Xác định vị trí sau cursor trong snapshot.entries() / theo khóa (score DESC, publishedAt DESC, postId DESC)`
20. `TrendingReadRepository` → `TrendingServiceImpl` — `List<PostCardRow> (giữ nguyên thứ tự snapshot)`
   - Ngữ cảnh: `SQL JdbcClient áp VisiblePostSql (feed chính) / + published_at >= cutoff28d (NOTE-M14-06) + đếm live upvote/comment`
21. `TrendingServiceImpl` → `PostCardAssembler` — `assemble(pageRows)`
   - Ngữ cảnh: `hasMore = rows.size() > 20, pageRows = 20 dòng đầu`
22. `PostCardAssembler` → `User/Topic/Group QueryServices` — `publicAuthors(nonAnonAuthorIds), getClassifications(postIds), findGroups(groupIds)`
23. `User/Topic/Group QueryServices` → `PostCardAssembler` — `Map tác giả (gồm banned), Map Chủ đề + Tag ACTIVE, Map nhóm Public`
24. `PostCardAssembler` → `TrendingServiceImpl` — `List<PostCardView>`
   - Ngữ cảnh: `Bài ẩn danh → author=null, rút excerpt 150 ký tự bằng ContentDocument.plainText`
25. `TrendingServiceImpl` → `Cursors` — `encodePostTrending(computedAt, lastScore, lastPublishedAt, lastPostId)` · Nhánh `hasMore == true`
26. `Cursors` → `TrendingServiceImpl` — `nextCursor (base64url)`
27. `TrendingServiceImpl` → `TrendingController` — `CursorPage<PostCardView>(cards, nextCursor)`
   - Ngữ cảnh: `Kết thúc giao dịch chỉ đọc`
28. `TrendingController` → `RequestGateFilter` — `200 OK JSON CursorPage<PostCardView>`

<!-- sequence-steps:end -->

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
