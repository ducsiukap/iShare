---
ma_tai_lieu: ARCH-001
phien_ban: 0.3
ngon_ngu: Tiếng Việt, tiếp nối ARCH-001 v0.1
trang_thai: Bản thiết kế v0.3 — chờ duyệt triển khai
ngay: 2026-12-01
tac_gia: Phạm Văn Đức
nguon: ADR-001 (chia module); ADR-002 (bốn layer backend); DEC-134..DEC-137 (tech stack); DB-SYS v1.0; CD-SYS v1.0; module-registry; routes.md v1.0; UI-KIT.md v1.1
---
# Kiến trúc hệ thống và skeleton — iShare

| Mã tài liệu | ARCH-001 |
|---|---|
| Dự án | iShare — Nền tảng chia sẻ tri thức dạng forum hỏi đáp, có AI hỗ trợ |
| Phạm vi | Toàn hệ thống: kiến trúc Client–Server qua HTTP, backend modular monolith (11 module nghiệp vụ + common), frontend SPA |
| Trạng thái | Bản thiết kế v0.3 — chờ duyệt triển khai |
| Phiên bản | 0.3 |
| Ngày | 2026-12-01 |
| Tác giả | Phạm Văn Đức |

> v0.3 chốt gọi trực tiếp cho backend và áp dụng [ADR-001](../adr/ADR-001-chia-module-he-thong.md) và [ADR-002](../adr/ADR-002-four-layer-backend-modules.md). Xem [review và kế hoạch](ARCH-001-review-and-update-plan.md) để truy vết thay đổi.
>
> **Cách đọc.** Mục 1–4: bức tranh tổng thể và công nghệ. Mục 5: backend (quy ước chung → module `common` →
> từng module nghiệp vụ, mỗi module có cây lớp theo phạm vi nghiệp vụ và các hành vi cần hỗ trợ). Mục 6: hợp đồng HTTP giữa
> frontend và backend. Mục 7: frontend. Mục 8: các luồng mẫu đi xuyên module. Mục 9–11: điểm lệch so với tài liệu
> trước, điểm chưa chốt, việc tiếp theo. Phụ lục: bảng sở hữu 65 bảng, 54 kiểu liệt kê, nguồn tham khảo.
>
> **Về "hàm".** Chữ ký hàm và tên thành phần trong các luồng là ví dụ thiết kế. Chúng mô tả hành vi cần hỗ trợ. Các cây ở §5.7–5.18 mô tả lớp cần thiết để hoàn tất phạm vi mỗi module. Khi dựng dự án, tạo lớp theo thứ tự của luồng đang triển khai. Kiểu
> trả về và tham số sẽ chốt lại khi viết hợp đồng API (OpenAPI) và khi code. Hàm nào gắn với một quyết định thì ghi
> mã DEC/BR ngay bên cạnh để truy vết; hàm không ghi nguồn là hàm kỹ thuật.

---

## 1. Mục đích và phạm vi

Tài liệu này thống nhất **cách dựng hệ thống** trước khi hai thành viên chia nhau code theo module:

1. Kiến trúc tổng thể: các thành phần, cách chúng nói chuyện với nhau (HTTP/JSON, SSE), bên thứ ba.
2. Skeleton backend: cách tổ chức một module (layer, package, tên lớp), cấu trúc lớp và trách nhiệm của từng
   module, bảng nào thuộc module nào, các module gọi service nào.
3. Hợp đồng HTTP chung: đường dẫn, định dạng JSON, lỗi, phân trang, xác thực, SSE — để frontend và backend làm
   song song không vênh nhau.
4. Skeleton frontend: cấu trúc thư mục, ý nghĩa từng lớp, ánh xạ 75 màn hình vào feature, các hàm nền (gọi API,
   phiên đăng nhập, realtime, giao diện).

Ngoài phạm vi: đặc tả từng endpoint (sẽ làm ở tài liệu API Contract — Task 3 của skill technical-design), yêu cầu
phi chức năng có số đo (Phase 7), triển khai lên máy chủ (MS1 không deploy — QA-002).

## 2. Đầu vào và những gì đã chốt

| Nguồn | Nội dung dùng trong tài liệu này |
|---|---|
| [ADR-001](../adr/ADR-001-chia-module-he-thong.md) | 11 module nghiệp vụ + `common`, phân tầng và gọi service trực tiếp. Package kỹ thuật `workflow` điều phối luồng liên module; upvote ở `post`; gợi ý @mention ở `discovery`; trạng thái hạn chế đọc qua `user`; `group → post` một chiều; audit log ở `common`; frontend tự ghép trang |
| [ADR-002](../adr/ADR-002-four-layer-backend-modules.md) | Mỗi module backend có bốn layer `controller`, `service`, `repository`, `entity`. Service và repository có cặp interface/implementation ngay trong layer. Module gọi trực tiếp interface service theo thao tác. |
| DEC-134, DEC-137 | Java + Spring Boot; React + Vite SPA, không SSR ở MS1 (OPEN-006); PostgreSQL + pgvector; Cloudinary; OpenAI; Tiptap; JWT + refresh xoay vòng |
| DEC-135 | SSE cho mọi realtime (chat + thông báo), gửi tin bằng POST; pub/sub trong bộ nhớ, một instance |
| DEC-136 | Spring Mail qua SMTP |
| DEC-127, DEC-128 | Lưu UTC, tính mốc theo Asia/Ho_Chi_Minh; giao diện tiếng Việt nhưng sẵn khóa i18n |
| DB-SYS v1.0 | 74 lớp: 65 bảng có cột + 9 lớp thống kê dẫn xuất (không có bảng) |
| CD-SYS v1.0 | 54 kiểu liệt kê và giá trị |
| routes.md v1.0, UI-KIT.md v1.1 | 75 màn hình (49 có đường dẫn riêng), 68 component; CSS `is-*`, token CSS, không Tailwind (DD-UI-45) |

## 3. Kiến trúc tổng thể (Client–Server qua HTTP)

### 3.1 Sơ đồ thành phần

```mermaid
flowchart LR
  subgraph Browser["Trình duyệt (máy tính)"]
    SPA["iShare Web — React SPA<br/>(Vite build, TypeScript)"]
  end

  subgraph Server["Máy chủ ứng dụng — 1 tiến trình"]
    API["iShare Backend — Spring Boot<br/>modular monolith (11 module nghiệp vụ + common)"]
  end

  DB[("PostgreSQL 17<br/>+ pgvector, pg_trgm, unaccent")]
  OAI["OpenAI API<br/>Moderation · Embedding · GPT-4o-mini"]
  CDN["Cloudinary<br/>(ảnh, tài liệu)"]
  SMTP["SMTP<br/>(email)"]
  GG["Google Identity<br/>(đăng nhập Google)"]

  SPA -- "HTTPS REST JSON /api/v1/**" --> API
  API -- "SSE text/event-stream /api/v1/stream" --> SPA
  SPA -. "ảnh/tài liệu qua URL CDN" .-> CDN
  SPA -- "lấy Google ID token" --> GG
  API -- "JDBC" --> DB
  API -- "HTTPS" --> OAI
  API -- "HTTPS upload" --> CDN
  API -- "SMTP" --> SMTP
```

### 3.2 Thành phần

| Thành phần | Vai trò | Ghi chú |
|---|---|---|
| **iShare Web** (frontend) | Toàn bộ giao diện; chạy hoàn toàn ở trình duyệt; gọi API qua HTTP | SPA, không SSR (OPEN-006). Chỉ bản máy tính (DD-UI-02) |
| **iShare Backend** | Mọi nghiệp vụ, phân quyền, lưu trữ, gọi bên thứ ba | Một ứng dụng Spring Boot, chia 11 module nghiệp vụ + `common` (ADR-001). Một instance (DEC-135) |
| **PostgreSQL** | Nguồn sự thật duy nhất | `pgvector` cho tìm kiếm ngữ nghĩa (DEC-095), `pg_trgm` cho gợi ý tên (DEC-053), `unaccent` cho tìm không dấu (DEC-057) |
| **OpenAI** | Chấm điểm kiểm duyệt, embedding, gợi ý chủ đề, tóm tắt | Chỉ backend gọi; khóa API không bao giờ ra frontend. Có công tắc tắt (DEC-093) và fallback (DEC-099) |
| **Cloudinary** | Lưu ảnh/tài liệu, trả URL CDN | Backend upload; frontend chỉ hiển thị URL |
| **SMTP** | Email magic link, mã kích hoạt lại, email thông báo giới hạn (DEC-065) | Mailpit khi phát triển |
| **Google Identity** | Đăng nhập bằng Google (DEC-010) | Frontend lấy **ID token** từ Google; backend kiểm chữ ký rồi phát token của iShare (xem 6.6) |

### 3.3 Kênh giao tiếp

| Kênh | Chiều | Dùng cho | Định dạng |
|---|---|---|---|
| REST | Client → Server (request/response) | Mọi thao tác đọc/ghi, kể cả **gửi tin nhắn** (POST — DEC-135) | JSON UTF-8; lỗi `application/problem+json` (RFC 9457) |
| SSE | Server → Client (luồng một chiều) | Thông báo mới, số chưa đọc, tin nhắn chat, đã đọc, banner | `text/event-stream`, **một luồng cho mỗi tab** (`GET /api/v1/stream`) |
| Polling | Client hỏi định kỳ | Banner "có bài mới" ở bảng tin (QA-239) | REST |
| Upload | Client → Server | Avatar, tệp đính kèm, bằng chứng | `multipart/form-data`, **mỗi request một tệp** |

**Phát triển cục bộ.** Frontend chạy ở `http://localhost:5173` (Vite dev server) và **proxy** mọi đường dẫn
`/api/**` sang backend `http://localhost:8080`. Nhờ proxy, trình duyệt thấy frontend và backend **cùng origin**:
không phải cấu hình CORS phức tạp, cookie refresh token (SameSite=Strict) hoạt động bình thường. Khi có máy chủ
thật, một reverse proxy (Nginx/Caddy) phục vụ file tĩnh của SPA và chuyển `/api/**` vào backend — vẫn cùng origin.

### 3.4 Đường đi của một request

1. Người dùng bấm nút trên một trang (feature `post`, ví dụ "Đăng bài").
2. Hàm của feature gọi `apiClient` (lớp `shared/api`) → gắn `Authorization: Bearer <access token>`.
3. Backend: Spring Security kiểm chữ ký và hạn của JWT → `RequestGateFilter` kiểm bảo trì, tài khoản bị khóa,
   chưa xong đăng ký, chưa đồng ý chính sách → vào `PostController` (layer `controller` của module `post`).
4. Controller kiểm dữ liệu vào (Bean Validation), gọi `PostService` (layer `service`) — nơi mở giao dịch DB,
   áp luật nghiệp vụ, gọi module tầng dưới (`topic`, `ai`, `user`) qua interface công khai của chúng.
5. Service gọi trực tiếp lớp trong cùng module hoặc interface service của module tầng dưới, rồi lưu qua `repository` theo giao dịch của use case.
6. Sau commit, tác vụ nội bộ gọi service phụ trách. Với luồng liên module, `workflow` gọi các API theo thứ tự cần thiết. Khi thông báo đã commit, backend có thể đẩy SSE.
7. Frontend cập nhật cache (TanStack Query) và giao diện; khi có sự kiện SSE thì làm mới phần liên quan.

## 4. Công nghệ và phiên bản

Phiên bản tra cứu ngày 2026-12-01. Nguyên tắc chọn: dòng **ổn định, đang được hỗ trợ**, ưu tiên ổn định hơn mới
nhất vì MS1 chỉ còn khoảng 3 tuần.

### 4.1 Backend

| Thành phần | Phiên bản đề xuất | Lý do / ghi chú |
|---|---|---|
| Java | 21 (LTS) | Virtual threads (nhiều kết nối SSE không tốn thread nền tảng). Java 25 LTS cũng chạy được với Boot 4 nếu nhóm muốn |
| Spring Boot | **4.1.x** (bản vá mới nhất khi khởi tạo) | 4.1 phát hành 10/06/2026, hỗ trợ OSS tới 31/07/2027. 4.2.0 vừa ra 19/11/2026 — mới quá, thư viện đi kèm (springdoc...) chưa kịp kiểm chứng |
| Spring Modulith | 2.1.x | Đi cặp với Boot 4.1. Đề xuất chỉ dùng để kiểm ranh giới module |
| Spring Security | 7.x (theo Boot) | Resource server JWT; tự phát hành access token (HS256) |
| Hibernate ORM | 7.x (theo Boot) + `hibernate-vector` | Map cột `vector(1536)` |
| PostgreSQL | 17 + pgvector | Image `pgvector/pgvector:pg17` khi chạy bằng Docker |
| Flyway | theo Boot (`spring-boot-starter-flyway` + `flyway-database-postgresql`) | Lược đồ DB do migration quản lý; JPA chỉ `validate` |
| springdoc-openapi | 3.1.x | Sinh OpenAPI 3.1 từ controller → frontend sinh kiểu TypeScript |
| Build | Maven | Quen thuộc; Gradle cũng được |

Lưu ý khi khởi tạo với Spring Boot 4: tên starter đổi (`spring-boot-starter-webmvc` thay `-web`,
`spring-boot-starter-security-oauth2-resource-server` thay `-oauth2-resource-server`), Flyway cần starter riêng,
Jackson 3 đổi package sang `tools.jackson` (riêng annotation vẫn `com.fasterxml.jackson.annotation`), `@MockBean`
đổi thành `@MockitoBean`.

**Không dùng:** Lombok (DTO viết bằng `record` của Java; entity sinh getter/setter bằng IDE — tránh phép màu khi
debug), MapStruct (mapper viết tay, ít lớp), Redis/message broker (một instance, DEC-135), thư viện JWT riêng (Spring
Security đã có Nimbus).

### 4.2 Frontend

| Thành phần | Phiên bản | Lý do / ghi chú |
|---|---|---|
| React | 19.3 | Bản hiện hành |
| Vite | 8.4 | Template `react-ts` chính thức hiện dùng TypeScript 7 và oxlint |
| TypeScript | 7.0 (theo template) | Nếu công cụ nào chưa hỗ trợ TS 7 thì hạ về 6.x — không ảnh hưởng thiết kế |
| React Router | 8.x | Định tuyến phía client, lazy load từng trang |
| TanStack Query | 5.x | Cache dữ liệu từ server, phân trang vô hạn, làm mới khi có sự kiện SSE |
| i18next + react-i18next | 27.x / 18.x | DEC-128: một locale `vi`, mọi chữ giao diện theo khóa |
| openapi-typescript (+ openapi-fetch tùy chọn) | 7.x / 0.17 | Sinh kiểu TypeScript từ `/v3/api-docs` của backend |
| oxlint | theo template | Lint nhanh; thêm luật chặn import chéo feature (7.9) |
| Thư viện headless cho Dialog/Menu/Combobox... | **Chưa chốt (OPEN-007)**: Base UI 1.x hoặc React Aria Components 1.x | UI-KIT mục 2 đề xuất dạng headless, giữ nguyên class `is-*` |
| Tiptap, KaTeX | thêm khi làm feature `post` | Theo FR (DEC-029, DEC-039) |

**Không dùng:** Tailwind (DD-UI-45), thư viện UI có sẵn giao diện (MUI...) vì design system đã có `components.css`
riêng, `EventSource` gốc của trình duyệt (không gửi được header Authorization — xem 6.9), thư viện ngày giờ
(dùng `Intl.DateTimeFormat` có sẵn với múi giờ Asia/Ho_Chi_Minh).

---

## 5. Backend

### 5.1 Modular monolith và ranh giới module

Backend chạy một ứng dụng Spring Boot với PostgreSQL. Mỗi package nghiệp vụ có bốn layer theo [ADR-002](../adr/ADR-002-four-layer-backend-modules.md). `IshareApplication` nằm tại `com.ishare`. `workflow` tập hợp các điểm vào cần điều phối nhiều module.

- Dùng constructor injection theo interface của service trực tiếp xử lý thao tác, ví dụ `topic.service.interfaces.ClassificationService`. `ClassificationServiceImpl` là class Spring triển khai ở `topic.service.impl`. Mỗi service có interface riêng trong layer. Luồng gọi thẳng service theo phương thức cần dùng, bỏ lớp bọc tổng cấp module.
- Chỉ cho phép phụ thuộc từ tầng trên xuống service cần dùng của tầng thấp. `repository` và kiểu JPA do module chủ quản lý. Chia sẻ ID, enum hoặc record kết quả khi cần trao đổi vài trường. Nếu cần dữ liệu bền dùng chung, gán một module sở hữu rồi gọi service của module đó. Ví dụ `ConfigSwitch` thuộc `common.entity`, các module đọc qua `FeatureSwitchService`.
- Giữ interface nhỏ ở hai điểm đảo chiều đã có: `GroupPostPolicy` và `AccountGate`. Các interface này mô tả truy vấn quyền mà module tầng dưới cần, với implementation ở tầng trên. Kiểm đồ thị và phạm vi import bằng test kiến trúc. Việc chọn công cụ kiểm tra vẫn mở.

### 5.2 Phân tầng và phụ thuộc được phép

Các module nghiệp vụ gọi trực tiếp service cần dùng của tầng thấp hơn. Khi một use case cần kết quả từ nhiều module, lớp điều phối gọi các module đó từ trên xuống. Bảng dưới đây là allowlist dự kiến theo luồng. Chỉ khai các phụ thuộc thực sự dùng khi dựng code.

| Tầng | Module hoặc vị trí điều phối | Phụ thuộc theo luồng |
|---|---|---|
| 1 | `common` | — |
| 2 | `user`, `ai` | `common` |
| 3 | `topic` | `common`, `user`, `ai` |
| 4 | `post` | `common`, `user`, `ai`, `topic` |
| 5 | `group` | `common`, `user`, `post` |
| 5 | `interaction` | `common`, `user`, `topic`, `post` |
| 5 | `chat` | `common`, `user` |
| 6 | `administration` | `common`, `user`, `ai`, `post`, `group` |
| 7 | `discovery` | `common`, `user`, `ai`, `topic`, `post`, `interaction`, `group` |
| 7 | `statistics` | `common`, `user`, `post` |
| 7 | `notification` | `common`, `user`, `post`, `interaction`, `group`, `chat` |
| Điều phối | `workflow` | Service của các module cần cho luồng ở §5.19. Các module không import `workflow`. |

```mermaid
flowchart TB
  workflow --> post & administration & statistics & notification
  workflow --> user & topic & interaction & group & chat
  statistics --> post & user
  notification --> post & user & group & chat
  administration --> post & group & user
  group --> post
  post --> topic & user & ai
  topic --> ai & user
  discovery --> post & topic & group & interaction
  user --> common
  ai --> common
```

Mũi tên chỉ chiều phụ thuộc mã nguồn, với các cạnh chính được minh họa. Module tầng thấp có thể khai policy interface để tầng cao cài đặt, ví dụ `GroupPostPolicy` do `post` sở hữu. `workflow` là package điều phối kỹ thuật, không sở hữu bảng hay feature frontend. Khi bật kiểm tra bằng Spring Modulith, công cụ có thể nhận diện package này như một node kỹ thuật. Danh sách package nghiệp vụ của ADR-001 vẫn gồm 11 module và `common`.

### 5.3 Bốn layer trong mỗi module

```text
com.ishare.common/
├── controller/  PublicConfigController.java
├── service/
│   ├── interfaces/
│   │   └── FeatureSwitchService.java [interface]
│   └── impl/
│       └── FeatureSwitchServiceImpl.java [class]
├── repository/
│   ├── interfaces/
│   │   └── ConfigSwitchRepository.java [interface]
│   └── impl/
│       └── ConfigSwitchRepositoryImpl.java [class]
└── entity/      ConfigSwitch.java
```

| Layer | Trách nhiệm | Phụ thuộc trực tiếp trong module |
|---|---|---|
| `controller` | Route HTTP, lấy principal, kiểm tra đầu vào, ánh xạ response. DTO HTTP nằm cạnh controller. | `service` |
| `service` | Use case, kiểm quyền theo dữ liệu, giao dịch, điều phối, mapping kết quả, lỗi nghiệp vụ, job và client tích hợp. | `repository`, `entity` |
| `repository` | JPA, truy vấn và projection đọc. | `entity` |
| `entity` | JPA entity, enum lưu trữ nội bộ và bất biến trạng thái đơn giản. | Các kiểu dữ liệu cần cho entity |

Dùng constructor injection theo interface của lớp được gọi. Service trả record hoặc giá trị đơn giản cho controller và module khác. Repository và entity độc lập với service và controller. Module khác gọi các service được chọn theo §5.1.

Trong `service` và `repository`, đặt interface ở `interfaces/` và lớp triển khai ở `impl/`. Ví dụ `common.service.interfaces.FeatureSwitchService` và `common.service.impl.FeatureSwitchServiceImpl`. Repository tương tự: `common.repository.interfaces.ConfigSwitchRepository` và `common.repository.impl.ConfigSwitchRepositoryImpl`. Java dành riêng từ `interface`, nên dùng tên package `interfaces`. Class triển khai dùng `@Service` hoặc `@Repository`. Đặt giao dịch ở public method của service implementation chịu trách nhiệm. Quy ước cặp lớp cũng áp dụng cho các workflow service. Repository implementation dùng JPA `EntityManager` hoặc công cụ SQL phù hợp với truy vấn đã duyệt. Controller, job, client, record và hàm tiện ích có thể là class trực tiếp.

Bốn layer quy định vị trí và chiều phụ thuộc. DTO HTTP, cookie, cấu hình bảo mật HTTP và filter thuộc `controller`. Job, policy nội bộ và client tích hợp thuộc `service`. Projection SQL thuộc `repository`. Kiểu thể hiện trạng thái lưu trữ thuộc `entity` nếu chỉ dùng nội bộ. Số lớp trong từng layer do các luồng nghiệp vụ quyết định. Tách controller khi nhóm endpoint có vai trò hoặc hợp đồng riêng. Tách service theo ranh giới giao dịch, luật và vòng đời, ví dụ xử lý bài, bình luận, upvote và bình chọn. Giữ quy tắc ngắn và ánh xạ nhỏ ngay tại nơi sử dụng. Dùng repository riêng khi có truy vấn, khóa hoặc vòng đời lưu trữ riêng. Dữ liệu con cùng vòng đời có thể được lưu qua repository của đối tượng chính.

Các cây ở §5.7–5.18 bao phủ phạm vi đã chốt và đánh dấu thành phần phụ thuộc quyết định còn mở. Chỉ tạo package hay lớp khi triển khai luồng dùng nó. Module nội bộ có thể thiếu controller. Chỉ tạo package con khi có nhóm lớp cùng trách nhiệm cần tách rõ, ví dụ `administration.service.interfaces.appeal` và `administration.service.impl.appeal`. Lớp hỗ trợ có thể ở layer hoặc package con theo nghiệp vụ. Đặt record kết quả hoặc enum dùng chung gần nơi định nghĩa. Chỉ dùng package gốc khi kiểu được dùng qua nhiều layer hoặc có điểm đảo chiều theo §5.1. Bước mở đầu ở §11 chỉ là lát cắt kiểm tra skeleton.

### 5.4 Quy ước dữ liệu và JPA

1. **Lược đồ do Flyway quản lý.** `V1__init_schema.sql` sinh nguyên văn từ DB-SYS mục 6.1 (65 bảng, khóa chính,
   khóa ngoại, NOT NULL, UNIQUE) + bật extension `vector`, `pg_trgm`, `unaccent`. Migration seed thêm dữ liệu tham chiếu (9 công tắc, 5 huy hiệu, 11 Chủ đề ban đầu, chính sách đầu tiên). Thay đổi về sau luôn là
   migration mới; Hibernate chạy `ddl-auto: validate` để báo lệch giữa entity và bảng.
2. **Một bảng nghiệp vụ thuộc đúng một module** (Phụ lục A). Đặt JPA entity ở `entity` và repository ở `repository` của module sở hữu khi có use case cần map bảng. Các lớp dẫn xuất dùng projection. Ngoại lệ truy vấn đọc là đề xuất tại §5.6.
3. **Khóa chính** `bigint GENERATED BY DEFAULT AS IDENTITY` ↔ `@Id @GeneratedValue(strategy = IDENTITY) Long id`.
   Ba bảng thống kê "lớp con" (`post_trending_stats`, `topic_trending_stats`, `tag_trending_stats`) dùng khóa
   của bảng cha làm khóa chính (không tự tăng).
4. **Khóa ngoại trong cùng module** → `@ManyToOne(fetch = LAZY)` (ví dụ `Comment.post`, `Warning.reportCase`).
   **Khóa ngoại sang module khác** → chỉ giữ cột id kiểu `Long` (ví dụ `Post.authorId`, `Bookmark.postId`):
   không có quan hệ JPA xuyên module, không cascade xuyên module. Ràng buộc FK vẫn có ở DB.
5. **Kiểu cột**: `timestamptz` ↔ `Instant` (luôn UTC, DEC-127); `varchar(30)` có kiểu liệt kê ↔
   `@Enumerated(EnumType.STRING)`; `boolean is_xxx` ↔ trường `xxx` + getter `isXxx()`; `vector(1536)` ↔
   `@JdbcTypeCode(SqlTypes.VECTOR) @Array(length = 1536) float[]`; `text` ↔ `String`.
6. **Kiểu liệt kê** (54 kiểu của CD-SYS, Phụ lục B): kiểu chỉ một module dùng đặt ở `<module>.entity`; kiểu xuất
   hiện trong hợp đồng service liên module đặt ở package gốc của module sở hữu hợp đồng (ví dụ `GradeLevel` dùng ở
   user, post, statistics → `com.ishare.user.GradeLevel`).
7. **Không `open-in-view`**: service đọc đủ dữ liệu trong giao dịch và trả DTO; controller không chạm entity.
8. **Thời gian**: lấy giờ hiện tại qua `Clock` (bean chung) để test các mốc 7/14/30 ngày bằng `Clock.fixed`.
   Mốc ngày/tuần/tháng (tuần bắt đầu thứ Hai) tính theo Asia/Ho_Chi_Minh qua `BusinessTime` (5.7.6).
9. **Xóa mềm/xóa cứng** theo DEC-129: chỉ xóa cứng khi an toàn (dữ liệu người dùng tự xóa, PII khi tài khoản DELETED);
   log, chat, thông báo giữ vĩnh viễn.

### 5.5 Gọi service và giao dịch

**Một module hoặc chỉ cần gọi xuống.** Gọi trực tiếp interface service trong cùng module hoặc ở tầng thấp hơn. Ví dụ `PostService` gọi `ClassificationService` trong cùng giao dịch gửi bài. Nếu gán Topic thất bại, thao tác gửi bài rollback.

**Luồng gọi nhiều module.** Controller của lệnh hoặc điểm vào job gọi service trong `workflow`. Service đó gọi các interface service theo thứ tự rõ ràng và truyền ID hoặc kết quả cần cho bước tiếp theo. Repository, JPA entity và luật nghiệp vụ thuộc module sở hữu. Với hiệu ứng ghi bắt buộc trong PostgreSQL, dùng cùng giao dịch do workflow điều phối, gồm thay đổi chính, điểm, thông báo đã lưu và xếp email nếu use case yêu cầu. Nếu một ghi bắt buộc thất bại, rollback cả lệnh.

**Công việc chạy nền.** Gọi AI ngoài giao dịch ghi. Dựa trên trạng thái công việc đã lưu (bài PENDING chưa vào hàng duyệt hoặc `needs_embedding`) để chạy lại khi bị gián đoạn. Trước khi ghi kết quả, kiểm trạng thái và phiên bản nội dung, rồi gọi các bước ghi cần thiết trong một giao dịch. Với xử lý theo lịch như hết hạn xóa, xét kỳ bảng xếp hạng và hoàn/trừ điểm, chọn và khóa hoặc cập nhật có điều kiện theo trạng thái nghiệp vụ để thao tác cùng đối tượng chỉ có hiệu lực một lần.

**Chính sách truy cập.** `post.service.interfaces.GroupPostPolicy` do `post` sở hữu. `group.service.impl.GroupPostPolicyImpl` đọc dữ liệu nhóm. `GroupQueueService` gọi `PostModerationService` khi xử lý hàng chờ, tách khỏi bean chính sách. Khi tính năng nhóm vắng mặt, bài độc lập vẫn dùng được và thao tác vào bài trong nhóm bị từ chối. `common.service.interfaces.AccountGate` và `user.service.impl.AccountGateImpl` cùng áp hướng này cho trạng thái tài khoản/phiên.

**SSE và SMTP.** Gọi đường đẩy SSE sau commit từ workflow hoặc service sở hữu thao tác. SSE là best-effort và client tải lại dữ liệu khi kết nối lại. `EmailQueueJob` trong `notification` gửi SMTP từ `notification_emails` sau khi hàng đợi đã commit, dùng quy tắc thử lại của M07. DEC-135 tiếp tục quy định kênh SSE tới trình duyệt.

### 5.6 Truy vấn đọc và đề xuất ngoại lệ

Theo ADR-001, mỗi bảng có đúng một module sở hữu. Giữ FK PostgreSQL xuyên module dưới dạng ID trong Java. Module sở hữu thực hiện các thao tác ghi và cung cấp hợp đồng đọc khi cần.

Ba nhóm truy vấn được đề xuất dùng SQL chỉ đọc xuyên bảng để thực thi phép lọc, xếp hạng và phân trang trong DB:

| Vị trí dự kiến | Mục đích |
|---|---|
| `discovery.repository.impl` | Search, feed và trending: lọc, xếp hạng và phân trang keyset trên nguồn post, topic, group, interaction và user. |
| `statistics.repository.impl.reward` | Tính bảng xếp hạng từ dữ liệu upvote theo chu kỳ của DEC-242/243. |
| `statistics.repository.impl.dashboard` | Tổng hợp ba trang Admin Stats, gồm tỷ lệ Topic AI được giữ theo DEC-203. |

Chờ chốt §9 trước khi đưa truy vấn xuyên module vào code. Khi được duyệt, ghi allowlist bảng/cột cho từng repository và dùng JDBC projection chỉ đọc. Repo riêng của module vẫn quản các ghi đích như `*_trending_stats`. Test SQL trên PostgreSQL kể cả Guest và thành viên/không thành viên nhóm Private, bài ẩn danh, thứ tự ổn định khi trùng điểm và con trỏ qua nhiều trang. Dùng `EXPLAIN` với dữ liệu đại diện khi chọn chỉ mục. Kiểm tra từng truy vấn trong review vì kiểm ranh giới import Java chỉ thấy phụ thuộc kiểu.

### 5.7 Module `common` — Nền dùng chung (tầng 1)

**Mục đích.** `common` cung cấp bảo mật, lỗi, phân trang, SSE, vận chuyển mail, lưu tệp, rate limit, công tắc cấu hình, audit log, thời gian và cơ chế claim. Các chính sách nghiệp vụ ở module sở hữu. Ví dụ `common.service.interfaces.AccountGate` khai hợp đồng, còn `user.service.impl.AccountGateImpl` dùng trạng thái tài khoản để trả kết quả. Các lớp gọi `common` dùng trực tiếp service kỹ thuật tương ứng.

**Bảng sở hữu:** `config_switches` (ConfigSwitch), `moderation_logs` (ModerationLog), `admin_logs` (AdminLog).

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.common/
├── ConfigSwitchName, SwitchStatus, ModerationActionType, AdminActionType, StatPeriod, ModerationEntry, AdminEntry, SseMessage, UploadPolicy, StoredFile, RateLimitRule, ErrorCode, CommonErrorCode, BusinessException, CursorPage, PageResponse, CurrentUser, ApiPaths, Cursors
├── controller/    PublicConfigController, StreamController, ApiExceptionHandler, SecurityConfig, JwtConfig, RequestGateFilter, ProblemAuthenticationEntryPoint, ProblemWriter
├── service/
│   ├── interfaces/
│   │   ├── FeatureSwitchService.java [interface]
│   │   ├── SseService.java [interface]
│   │   ├── AuditService.java [interface]
│   │   └── AccountGate.java [interface]
│   ├── impl/
│   │   ├── FeatureSwitchServiceImpl.java [class]
│   │   ├── SseServiceImpl.java [class]
│   │   └── AuditServiceImpl.java [class]
│   ├── IshareProperties
│   ├── SmtpMailGateway
│   ├── CloudinaryFileStorage
│   ├── InMemoryRateLimiter
│   ├── BusinessTime
│   └── ClaimRules
├── repository/
│   ├── interfaces/
│   │   ├── ConfigSwitchRepository.java [interface]
│   │   ├── ModerationLogRepository.java [interface]
│   │   └── AdminLogRepository.java [interface]
│   └── impl/
│       ├── ConfigSwitchRepositoryImpl.java [class]
│       ├── ModerationLogRepositoryImpl.java [class]
│       └── AdminLogRepositoryImpl.java [class]
└── entity/        ConfigSwitch, ModerationLog, AdminLog
```

**Các lớp phối hợp theo luồng.** Cấu hình: `PublicConfigController → FeatureSwitchService → ConfigSwitchRepository → ConfigSwitch`. Bảo mật và lỗi đi qua bộ lọc và handler HTTP. Các luồng SSE, SMTP, lưu tệp, rate limit và audit có service/adapter theo tài nguyên kỹ thuật mà chúng quản lý. `AuditService` thực hiện đọc và ghi log.

#### 5.7.1 Cấu hình và công tắc hệ thống

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Gom cấu hình riêng của iShare đọc từ `application.yml`/biến môi trường: múi giờ nghiệp vụ, JWT, CORS, mail, OpenAI, Cloudinary. **Hằng số nghiệp vụ không đặt ở đây** (DEC-090: viết cứng ở module sở hữu) | — (record: `security()`, `openai()`…) |
| Một công tắc: `name` (ConfigSwitchName), `status` (ON/OFF) | getter/setter |
| 9 công tắc: AI_ENABLED, AI_SEARCH, AI_MODERATION, AI_TOPIC_SUGGESTION, MAINTENANCE_MODE, REGISTRATION_PAUSED, GROUP_ENABLED, CHAT_ENABLED, GAMIFICATION_ENABLED (CD-M10) | — |
| Đọc công tắc cho mọi module, có cache trong bộ nhớ (một instance). Chỉ luồng quản trị hệ thống được gọi thao tác đổi công tắc | `boolean isOn(ConfigSwitchName name)`<br>`boolean isAiOn(ConfigSwitchName moduleSwitch)` — công tắc AI hai tầng: tổng AND riêng (DEC-093)<br>`Map<ConfigSwitchName, Boolean> snapshot()`<br>`void set(ConfigSwitchName name, SwitchStatus status)` — cập nhật DB, đồng bộ cache sau commit<br>`void requireOn(ConfigSwitchName name)` — ném `FEATURE_DISABLED` nếu đang tắt (Group/Chat/Gamification) |
| `GET /api/v1/config/public` — frontend nạp khi khởi động để ẩn/hiện tính năng, nút "Gợi ý chủ đề" | `Map<ConfigSwitchName, Boolean> publicConfig()` |

#### 5.7.2 Quy ước HTTP chung

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Hằng số tiền tố: `V1 = "/api/v1"`, `MOD = "/api/v1/mod"`, `ADMIN = "/api/v1/admin"` | — |
| Mã lỗi nghiệp vụ; mỗi module có enum riêng cài đặt (`PostErrorCode`…) | `String code()`, `HttpStatus status()`, `String defaultMessage()` |
| Mã lỗi dùng chung (bảng ở mục 6.5) | — |
| Ngoại lệ duy nhất service ném ra khi vi phạm luật | `BusinessException(ErrorCode code)`, `(ErrorCode code, String detail)`<br>`BusinessException with(String key, Object value)` — thêm thuộc tính cho frontend (ví dụ `step`, `retryAfterSeconds`)<br>`static notFound(String what)`, `static notImplemented(String what)` |
| Đổi mọi lỗi thành `application/problem+json` cùng cấu trúc (6.5) | `handleBusiness(BusinessException)`, `handleAccessDenied(AccessDeniedException)` → 403, `handleMethodArgumentNotValid(...)` → 400 + `errors[]`, `handleUnexpected(Exception)` → 500 (ghi log) |
| Trang cuộn vô hạn: `items`, `nextCursor` (null = hết) | `static <T> CursorPage<T> last(List<T> items)` |
| Trang đánh số cho bảng quản trị: `items, page, size, totalItems, totalPages` | `static <T> PageResponse<T> from(Page<T> page)` |
| Mã hóa con trỏ keyset `(thời điểm, id)` → chuỗi base64url mờ đục | `String encode(Instant time, long id)`, `Position decode(String cursor)` |

#### 5.7.3 Xác thực, phân quyền, cổng chặn

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Chuỗi filter: stateless, JWT resource server, quy tắc đường dẫn (Guest đọc công khai; `/mod/**` cần MODERATOR; `/admin/**` cần ADMIN; còn lại cần đăng nhập), CORS, gắn `RequestGateFilter` sau bước xác thực | `SecurityFilterChain apiSecurity(HttpSecurity …)`<br>`RoleHierarchy roleHierarchy()` — ADMIN ⊃ MODERATOR ⊃ USER<br>`JwtAuthenticationConverter jwtAuthenticationConverter()` — claim `roles` → `ROLE_*`<br>`CorsConfigurationSource corsConfigurationSource(...)` |
| Khóa ký HS256 từ `ISHARE_JWT_SECRET` (≥ 32 byte); bean `JwtEncoder`, `JwtDecoder`, `Clock` | `SecretKey jwtSecretKey(...)`, `JwtDecoder jwtDecoder(...)`, `JwtEncoder jwtEncoder(...)`, `Clock clock()` |
| `user.service.interfaces.AccessTokenService` phát access token 1 giờ (DEC-017). Claim: `sub` = userId, `roles` = [vai trò], `sid` = id phiên (`login_sessions.id`) | `IssuedToken issue(long userId, String role, long sessionId)` |
| `user.service.TokenHasher` băm refresh token/magic link token (SHA-256) trước khi lưu DB — DB không giữ token gốc | `String hash(String raw)`, `String newOpaqueToken()` (32 byte ngẫu nhiên, base64url) |
| `user.controller.RefreshCookies` quản lý cookie refresh token: HttpOnly, Secure, SameSite=Strict, `Path=/api/v1/auth`, 30 ngày | `ResponseCookie issue(String refreshToken)`, `ResponseCookie clear()`, `String name()` |
| `user.service.GoogleIdTokenVerifier` kiểm ID token Google (chữ ký theo JWKS của Google, `aud` = client id iShare, email đã xác minh) — DEC-010 | `GoogleIdentity verify(String idToken)` → `(googleSubject, email, emailVerified, name)` |
| Người dùng của request: `id`, `role`, `sessionId` (đọc từ JWT). Controller lấy rồi truyền `userId` vào service | `static Optional<CurrentUser> find()`, `static CurrentUser require()`, `static Long viewerIdOrNull()`, `boolean isModerator()`, `boolean isAdmin()` |
| `common` hỏi `user`: tài khoản còn được đi tiếp không | `GateDecision check(long userId, String path)` → `ALLOW, BANNED, ONBOARDING_REQUIRED, POLICY_CONSENT_REQUIRED, INVALID_ACCOUNT` |
| Cổng chặn chung sau khi xác thực, theo thứ tự: (1) bảo trì — chặn mọi người trừ ADMIN (SCR-SHARED-03); (2) `AccountGate` — BANNED chỉ đi qua các thao tác phục vụ màn hình khóa, đăng xuất, đặt lại mật khẩu và khiếu nại lệnh ban hiện tại theo FR-M01/M09; chưa xong bước 2/3 đăng ký (DEC-014); chưa đồng ý chính sách mới (SCR-M01-10) | `doFilterInternal(...)` |
| 401 dạng ProblemDetail: token hết hạn → `TOKEN_EXPIRED`, thiếu/sai → `UNAUTHENTICATED` | `commence(...)` |
| Ghi ProblemDetail ra response cho lỗi xảy ra trong filter | `void write(HttpServletResponse, ErrorCode, String detail)` |

Giữ `JwtConfig` ở `common.controller` để gắn các bean bảo mật HTTP. `IssuedToken` và `GoogleIdentity` có thể là record lồng trong lớp ở `user.service` sử dụng chúng. `GateDecision` nằm trong hợp đồng `AccountGate`.

#### 5.7.4 Đẩy sự kiện thời gian thực

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Giữ kết nối SSE đang mở theo người dùng (`Map<userId, Set<SseEmitter>>`, đa thiết bị — DEC-017). Gửi là best-effort: nguồn sự thật vẫn là DB (DEC-069) | `SseEmitter open(long userId)`<br>`void send(long userId, SseMessage msg)`<br>`void sendToAll(Iterable<Long> userIds, SseMessage msg)`<br>`void broadcast(SseMessage msg)` — ví dụ banner thay đổi<br>`boolean isOnline(long userId)`<br>`heartbeat()` — `@Scheduled` 25 giây gửi comment `ping` để proxy không cắt luồng |
| `type` (tên sự kiện, ví dụ `chat.message`) + `data` (JSON) | — |
| `GET /api/v1/stream` (`text/event-stream`) — một luồng/tab cho mọi loại sự kiện | `SseEmitter stream()` |

#### 5.7.5 Vận chuyển email, lưu tệp và giới hạn tần suất

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Gửi email qua SMTP (DEC-136). Chỉ là đường ống: `user` gửi magic link/mã kích hoạt trực tiếp; email thông báo đi qua hàng đợi của `notification` (DEC-068) | `void send(String to, String subject, String text)` |
| Lưu tệp lên Cloudinary (DEC-021, DEC-035; không quét virus — DEC-130) | `StoredFile store(MultipartFile file, UploadPolicy policy, String folder)`, `void delete(String publicId)` |
| Ràng buộc do **module gọi** truyền vào (luật nghiệp vụ): `maxBytes`, `contentTypes`. Hằng: `IMAGE_TYPES` (JPEG/PNG/WebP), `DOCUMENT_TYPES` (PDF/DOCX/XLSX/PPTX), `MB` | — |
| `url, publicId, bytes, contentType, originalName` | — |
| Cài đặt: kiểm `UploadPolicy` (rỗng, quá dung lượng → `PAYLOAD_TOO_LARGE`, sai định dạng) rồi upload | `store(...)`, `delete(...)` |
| Giới hạn tần suất cửa sổ trượt, trong bộ nhớ (một instance) | `void check(String key, RateLimitRule rule)` → ném `RATE_LIMITED` kèm `retryAfterSeconds`<br>`boolean tryAcquire(String key, RateLimitRule rule)` |
| `limit`, `window`. Module khai hằng của mình: tìm kiếm Guest 30/10 mỗi phút, User 45/20 (DEC-063); gợi ý chủ đề 10/60 giây (DEC-100, DEC-144); tạo nhóm 5/ngày (DEC-101) | — |

#### 5.7.6 Mốc thời gian

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Mọi mốc ngày/tuần/tháng theo **Asia/Ho_Chi_Minh** (DEC-127), không DST. Dùng cho bảng xếp hạng tuần/tháng (M12), bộ lọc Hôm nay/7/30 ngày (M15), "tuần" của Ngôi sao tuần | `ZoneId zone()`<br>`LocalDate today()`<br>`Instant startOfDay(Instant t)`<br>`Instant startOfWeek(Instant t)` — thứ Hai 00:00 giờ VN<br>`Instant startOfMonth(Instant t)`<br>`Instant from(StatPeriod period)` — mốc bắt đầu của bộ lọc |
| TODAY, LAST_7_DAYS, LAST_30_DAYS, ALL_TIME (CD-M13) | — |

#### 5.7.7 Nhật ký thao tác (append-only)

Đặt ở `common` vì nhiều module cùng ghi (DEC-146: `topic` và `post` ghi khi Mod đổi Topic/Tag, vô hiệu hóa Tag).
Màn hình xem nhật ký (`/mod/logs`, `/admin/logs`) thuộc `administration.system`.

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Bảng `moderation_logs` — thao tác kiểm duyệt của Mod/Admin/AI (DEC-081) | getter |
| Bảng `admin_logs` — thao tác Admin (DEC-094), chỉ xem, không sửa/xóa | getter |
| 12 và 27 loại thao tác (CD-M08, CD-M10) | — |
| Dữ liệu một dòng log: actor, loại thao tác, lý do, đối tượng (target user/post/comment/group/tag/case...), `byAi`/`bySystem` | builder tĩnh: `ModerationEntry.of(actorId, type, reason).post(postId)`… |
| Hợp đồng đọc log cho `administration.service.interfaces.system.AuditQueryService` | Trả projection theo bộ lọc đã kiểm quyền, triển khai trong `common.service` |
| Ghi log trong **cùng giao dịch** với thao tác (thao tác rollback thì log cũng rollback) | `void moderation(ModerationEntry e)`<br>`void admin(AdminEntry e)`<br>`void both(ModerationEntry m, AdminEntry a)` — thao tác kiểm duyệt do ADMIN làm ghi cả hai log (DEC-146) |

#### 5.7.8 Hàng đợi "nhận xử lý" (claim)

Bốn hàng đợi dùng cùng một cơ chế (DEC-075, DEC-088, DEC-104): báo cáo (`report_cases`), khiếu nại (`appeals`),
duyệt bài hệ thống và duyệt bài nhóm (`posts`). Mỗi bảng có sẵn cột `holder_id` + `last_holder_action_at`.

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Luật chung: tự nhả sau **30 phút** không thao tác | `static final Duration TIMEOUT = 30 phút`<br>`static boolean isHeldByOther(Long holderId, Instant lastActionAt, long me, Instant now)`<br>`static boolean isExpired(Instant lastActionAt, Instant now)` |

Không cần job nhả claim: "hết hạn" được tính lúc đọc hàng đợi (`last_holder_action_at < now − 30 phút` coi như
không ai giữ).

### 5.8 Module `user` — Tài khoản & Hồ sơ (tầng 2)

**Mục đích.** Đăng ký 3 bước, đăng nhập (mật khẩu, Google), phiên đăng nhập và refresh token, email xác minh/quên
mật khẩu, vòng đời tài khoản (ACTIVE/DEACTIVATED/DELETED/BANNED), hồ sơ `/u/{username}`, đồng ý chính sách, và **lưu
trạng thái hạn chế** (mức cảnh cáo, ban) để mọi module đọc (ADR-001 §2.3).
**Nguồn BA:** M01, M02; trạng thái cảnh cáo từ M08. **Phụ thuộc:** `common`.

**Bảng sở hữu:** `users` (User), `profiles` (Profile), `login_sessions` (LoginSession), `magic_links` (MagicLink),
`reactivation_codes` (ReactivationCode), `policy_versions` (PolicyVersion), `policy_consents` (PolicyConsent),
`user_warning_statuses` (UserWarningStatus — chuyển từ M08).
**Kiểu liệt kê:** công khai `UserRole`, `AccountStatus`, `GradeLevel`, `WarningLevel`; nội bộ `VerificationLevel`,
`MagicLinkPurpose`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.user/
├── UserSummary, UserRestriction, UserAdminView, UserSearchCriteria, UserRole, AccountStatus, GradeLevel, WarningLevel
├── controller/    AuthController, MeController, UserProfileController, PolicyController, RefreshCookies và DTO HTTP
├── service/
│   ├── interfaces/
│   │   ├── AuthService.java [interface]
│   │   ├── SessionService.java [interface]
│   │   ├── EmailVerificationService.java [interface]
│   │   ├── PasswordService.java [interface]
│   │   ├── AccountService.java [interface]
│   │   ├── ProfileService.java [interface]
│   │   ├── PolicyService.java [interface]
│   │   ├── UserQueryService.java [interface]
│   │   └── AccessTokenService.java [interface]
│   ├── impl/
│   │   ├── AuthServiceImpl.java [class]
│   │   ├── SessionServiceImpl.java [class]
│   │   ├── EmailVerificationServiceImpl.java [class]
│   │   ├── PasswordServiceImpl.java [class]
│   │   ├── AccountServiceImpl.java [class]
│   │   ├── ProfileServiceImpl.java [class]
│   │   ├── PolicyServiceImpl.java [class]
│   │   ├── UserQueryServiceImpl.java [class]
│   │   ├── AccountGateImpl.java [class]
│   │   └── AccessTokenServiceImpl.java [class]
│   ├── TokenHasher
│   ├── GoogleIdTokenVerifier
│   └── UserErrorCode
├── repository/
│   ├── interfaces/
│   │   ├── UserRepository.java [interface]
│   │   ├── ProfileRepository.java [interface]
│   │   ├── LoginSessionRepository.java [interface]
│   │   ├── MagicLinkRepository.java [interface]
│   │   ├── ReactivationCodeRepository.java [interface]
│   │   ├── PolicyVersionRepository.java [interface]
│   │   ├── PolicyConsentRepository.java [interface]
│   │   └── UserWarningStatusRepository.java [interface]
│   └── impl/
│       ├── UserRepositoryImpl.java [class]
│       ├── ProfileRepositoryImpl.java [class]
│       ├── LoginSessionRepositoryImpl.java [class]
│       ├── MagicLinkRepositoryImpl.java [class]
│       ├── ReactivationCodeRepositoryImpl.java [class]
│       ├── PolicyVersionRepositoryImpl.java [class]
│       ├── PolicyConsentRepositoryImpl.java [class]
│       └── UserWarningStatusRepositoryImpl.java [class]
└── entity/        User, Profile, LoginSession, MagicLink, ReactivationCode, PolicyVersion, PolicyConsent, UserWarningStatus, VerificationLevel, MagicLinkPurpose
```

**Các lớp phối hợp theo luồng.** `AuthService` xử lý đăng ký và đăng nhập, `SessionService` quản lý phiên và xoay refresh token. `EmailVerificationService` và `PasswordService` có vòng đời token khác nhau. `AccountService`, `ProfileService`, `PolicyService` xử lý trạng thái, hồ sơ, chính sách. `AccountLifecycleJob` gọi service cho mốc xóa; `AccountGateImpl` kiểm trạng thái/phiên qua dữ liệu do user sở hữu.

**Phương thức service được module khác gọi**

| Service và hàm | Ai gọi | Ý nghĩa |
|---|---|---|
| `UserQueryService` · `Optional<UserSummary> findSummary(long userId)` | hầu hết module | Thông tin hiển thị tối thiểu: id, username, displayName, avatarUrl, status, role, gradeLevel |
| `UserQueryService` · `Map<Long, UserSummary> findSummaries(Collection<Long> userIds)` | post, notification, discovery... | Lấy theo lô, tránh N+1 khi dựng danh sách |
| `UserQueryService` · `UserRestriction getRestriction(long userId)` | post, discovery, statistics | Mức cảnh cáo + thời hạn + bị ban. Hàm tiện: `canCreatePost()` (cấm khi MEDIUM/HEAVY/BANNED), `canComment()` (cấm khi HEAVY/BANNED), `isSearchDownranked()` (HEAVY ×0.5), `isHiddenFromLeaderboard()` (HEAVY/BANNED) — DEC-079, DEC-118, DEC-122 |
| `AccountService` · `void applyWarningStatus(long userId, int warningCount, Instant probationEndsAt)` | administration | Ghi lại `user_warning_statuses` sau khi cảnh cáo/bỏ cảnh cáo/hết thử thách |
| `AccountService` · `void changeStatus(long userId, AccountStatus to, String reason)` | administration | Ban/gỡ ban (DEC-080, DEC-089); thu hồi mọi phiên khi ban; trả thay đổi trạng thái cho luồng gọi |
| `AccountService` · `void changeRole(long userId, UserRole to)` | administration | Chấp nhận đề xuất Mod/Admin, giáng/thu hồi (DEC-091) |
| `AccountService` · `void addPoints(long userId, int delta)` | statistics | Cập nhật `users.total_points` (điểm cá nhân real-time — DEC-121) |
| `UserQueryService` · `PageResponse<UserAdminView> search(UserSearchCriteria c, int page, int size)` | administration | Danh sách người dùng ở Admin Panel (SCR-M10-01) |
| `UserQueryService` · `Optional<Long> findIdByUsername(String username)` | discovery, post | Đổi `@username` → id |

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

**Năng lực cần hỗ trợ theo phạm vi module**

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Không cần đăng nhập. Cookie refresh chỉ gửi tới đường dẫn này | `POST /register`, `POST /register/resend`, `POST /verify-email`, `POST /login`, `POST /google`, `POST /refresh`, `POST /logout`, `POST /password/forgot`, `POST /password/reset`, `POST /reactivate/request`, `POST /reactivate` |
| Thao tác của chính người dùng | `GET /me`, `PUT /me/setup` (bước 3), `PATCH /me/profile`, `PUT /me/avatar`, `PUT /me/password`, `POST /me/deactivate`, `POST /me/policy-consent`, `GET /me/warning-status` (SCR-M08-05), `GET /me/sessions`, `DELETE /me/sessions/{id}` |
| Hồ sơ công khai | `GET /api/v1/users/{username}` |
| Chính sách hiện hành (SCR-M01-09) | `GET /api/v1/policies/current` |
| Bước 1 đăng ký, đăng nhập | `RegisterResult register(email, password, policyVersionId)` — bắt buộc đồng ý chính sách (DEC-138), chặn khi REGISTRATION_PAUSED<br>`LoginResult login(email, password, device)` — cổng: DELETED bị từ chối, DEACTIVATED đi qua luồng kích hoạt lại, BANNED có phiên giới hạn cho màn hình khóa và khiếu nại lệnh ban hiện tại, ACTIVE chưa hoàn tất xác minh thì tiếp tục bước còn thiếu (BR-M01-18, DEC-085)<br>`LoginResult loginWithGoogle(idToken, device)` — kiểm ID token, tự liên kết email đã xác minh (DEC-010), tài khoản mới bắt đầu ở EMAIL_VERIFIED (DEC-014) |
| Phiên đăng nhập + refresh token xoay vòng (DEC-017) | `IssuedSession open(userId, device)` — tạo `login_sessions`, lưu **băm** refresh token<br>`IssuedSession rotate(rawRefreshToken)` — đổi token mới, vô hiệu token cũ; token cũ dùng lại → thu hồi cả phiên (phát hiện đánh cắp)<br>`void revoke(sessionId)`, `void revokeAllExcept(userId, keepSessionId)` (quên mật khẩu — DEC-016), `void revokeAll(userId)` (ban) — sau commit đẩy SSE `session.revoked` tới các tab của người đó |
| Bước 2: magic link 1 giờ, gửi lại sau 60 giây (DEC-016) | `void sendVerification(userId)`, `void resend(userId)`, `void verify(rawToken)` |
| Quên/đặt lại/đổi mật khẩu | `void requestReset(email)` — magic link 15 phút<br>`LoginResult reset(rawToken, newPassword)` — thu hồi phiên khác, tự đăng nhập<br>`void change(userId, oldPassword, newPassword)` — không thu hồi phiên; tài khoản Google không có mật khẩu → lỗi hướng dẫn |
| Vòng đời tài khoản (DEC-019) | `void completeSetup(userId, SetupCommand)` — username 3–20 ký tự chữ/số/gạch dưới, duy nhất (DEC-015)<br>`void deactivate(userId)` — bắt đầu 14 ngày<br>`void requestReactivation(email)`, `LoginResult reactivate(email, code)` — đếm số lần nhập sai<br>`void consentToPolicy(userId, policyVersionId)` |
| Hồ sơ (M02) | `ProfileView getProfile(username, viewerId)` — hai ngữ cảnh chủ/khách (DEC-023)<br>`void updateProfile(userId, displayName, bio, gradeLevel)` — bio tối đa 155 ký tự (DEC-022)<br>`String changeAvatar(userId, MultipartFile)` — ảnh JPEG/PNG/WebP ≤ 5MB, xóa ảnh cũ (DEC-021) |
| Phiên bản chính sách | `PolicyVersion current()`, `boolean hasConsentedToCurrent(userId)` |
| Cài đặt SPI `AccountGate` cho `RequestGateFilter`; có cache ngắn theo userId, xóa cache khi trạng thái đổi | `GateDecision check(userId, path)` |
| Hằng ngày (giờ VN) | `deleteExpiredDeactivations()` — DEACTIVATED quá 14 ngày → DELETED, xóa PII (DEC-019, DEC-129)<br>`warnUpcomingDeletion()` — trả danh sách tài khoản đến mốc cảnh báo |
| Mã lỗi riêng | `EMAIL_TAKEN`, `USERNAME_TAKEN`, `USERNAME_INVALID`, `INVALID_CREDENTIALS`, `MAGIC_LINK_EXPIRED`, `MAGIC_LINK_USED`, `RESEND_TOO_SOON`, `GOOGLE_ACCOUNT_NO_PASSWORD`, `REACTIVATION_CODE_INVALID`, `REFRESH_TOKEN_INVALID` |

### 5.9 Module `ai` — AI (tầng 2)

**Mục đích.** Lớp hỗ trợ gọi OpenAI: chấm điểm kiểm duyệt, embedding, gợi ý chủ đề, tóm tắt; ghi nhật ký mọi lần
gọi; tôn trọng công tắc AI và xử lý lỗi tạm thời. **Không quyết định nghiệp vụ**: `ai` chỉ trả điểm/kết quả, module gọi
tự quyết (DEC-005). Không có endpoint HTTP riêng (tóm tắt đi qua `post`).
**Nguồn BA:** M13. **Phụ thuộc:** `common`.

**Bảng sở hữu:** `ai_decision_logs` (AiDecisionLog — DEC-133), `post_summaries` (PostSummary).
**Kiểu liệt kê:** công khai `ViolationCategory`, `ScoreBand`; nội bộ `AiCallType`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.ai/
├── ModerationResult, TopicSuggestionResult, AiSubject, AiFeature, ViolationCategory, ScoreBand
├── service/
│   ├── interfaces/
│   │   ├── AiService.java [interface]
│   │   └── SummaryService.java [interface]
│   ├── impl/
│   │   ├── AiServiceImpl.java [class]
│   │   └── SummaryServiceImpl.java [class]
│   ├── OpenAiClient
│   └── OpenAiProperties
├── repository/
│   ├── interfaces/
│   │   ├── AiDecisionLogRepository.java [interface]
│   │   └── PostSummaryRepository.java [interface]
│   └── impl/
│       ├── AiDecisionLogRepositoryImpl.java [class]
│       └── PostSummaryRepositoryImpl.java [class]
└── entity/        AiDecisionLog, PostSummary, AiCallType
```

**Các lớp phối hợp theo luồng.** `AiService` xử lý kiểm duyệt, embedding và gợi ý, điều phối cấu hình, retry/fallback và ghi quyết định. `OpenAiClient` chịu trách nhiệm gọi nhà cung cấp. `SummaryService` quản lý tóm tắt và cache lưu trữ. Module dùng các điểm vào nội bộ.

**Phương thức của `AiService` được module khác gọi**

| Hàm | Ai gọi | Ý nghĩa |
|---|---|---|
| `ModerationResult scan(String text, AiSubject subject)` | post (bài, bình luận) | Một lần gọi Moderation API → điểm cao nhất trong 4 nhóm (DEC-097) và **băng điểm**: ≥ 0.9 HIGH, 0.5–0.9 SUSPICIOUS, < 0.5 CLEAN (DEC-098). `outcome`: `SCORED` / `AI_OFF` (Admin tắt — module gọi dùng fallback) / `FAILED` (lỗi tạm thời sau 1 lần thử lại — DEC-099) |
| `Optional<float[]> embed(String text, AiSubject subject)` | post (lúc đăng/sửa), discovery (câu truy vấn) | Vector 1536 chiều (text-embedding-3-small — DEC-095); rỗng khi AI tắt/lỗi → discovery chuyển sang full-text |
| `TopicSuggestionResult suggestTopics(String title, String content, List<String> catalog, AiSubject subject)` | topic | GPT-4o-mini chọn tối đa 3 tên trong danh mục hiện tại; bỏ tên ngoài danh mục, giữ tên đúng; không còn tên nào → `failed` (DEC-132, DEC-144) |
| `Optional<String> summarize(long postId, String content)` | post | Tóm tắt bài dài (SCR-M13-01); có bản lưu trong `post_summaries` thì trả luôn |
| `boolean isAvailable(AiFeature feature)` | post, topic, discovery | Đọc công tắc hai tầng qua `FeatureSwitchService.isAiOn(...)` |
| `List<AiDecisionView> decisionsFor(AiSubject subject)` | administration | Nhật ký AI của một bài/bình luận — bằng chứng khi xét khiếu nại (DEC-133) |

`AiSubject(Long postId, Long commentId)` — đối tượng để ghi `ai_decision_logs`. `AiFeature`: SEARCH, MODERATION,
TOPIC_SUGGESTION (ánh xạ sang công tắc AI_SEARCH/AI_MODERATION/AI_TOPIC_SUGGESTION).

**Năng lực cần hỗ trợ theo phạm vi module**

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Đổi điểm 4 nhóm → `ViolationCategory` + `ScoreBand`; ngưỡng 0.9/0.5 là hằng có tên (`HIGH_THRESHOLD`, `SUSPICIOUS_THRESHOLD`) để chỉnh sau khi có dữ liệu thật | `ModerationResult score(String text, AiSubject s)` |
| Gọi embedding | `Optional<float[]> embed(String text, AiSubject s)` |
| Dựng prompt, đối chiếu kết quả với danh mục | `TopicSuggestionResult suggest(title, content, catalog, s)` |
| Tóm tắt và lưu | `Optional<String> summarize(postId, content)`, `void invalidate(postId)` (bài sửa nội dung) |
| Ghi **mọi** lần gọi (thành công/thất bại, đầu ra thô, băng điểm) — dữ liệu để chỉnh ngưỡng và làm bằng chứng khi khiếu nại (DEC-133) | `void log(AiCallType type, AiSubject s, boolean success, String rawOutput, ScoreBand band)` |
| HTTP tới OpenAI bằng `RestClient`; timeout 5 giây cho Moderation/Embedding, 10 giây cho LLM; thử lại đúng 1 lần sau 2 giây (DEC-099) | `ModerationResponse moderate(String text)`, `float[] embedding(String text)`, `String chat(String system, String user)` |

### 5.10 Module `topic` — Chủ đề & Tag (tầng 3)

**Mục đích.** Danh mục Chủ đề (Admin thêm/gộp/xóa — DEC-141), Tag tự do (vô hiệu hóa/kích hoạt lại khi khủng
hoảng — DEC-051, DEC-143), gán Chủ đề/Tag cho bài, gợi ý Chủ đề bằng AI và ghi phản hồi. Phần **Trending
Chủ đề/Tag** chuyển sang `discovery` (ADR-001).
**Nguồn BA:** M05. **Phụ thuộc:** `common`, `user`, `ai`.

**Bảng sở hữu:** `topics` (Topic), `tags` (Tag), `post_topics` (PostTopic), `post_tags` (PostTag),
`topic_suggestions` (TopicSuggestion), `suggested_topics` (SuggestedTopic), `topic_suggestion_feedbacks`
(TopicSuggestionFeedback), `chosen_topics` (ChosenTopic).
**Kiểu liệt kê (nội bộ):** `TagStatus`, `TopicSuggestionStatus`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.topic/
├── TopicRef, TagRef, PostClassification, TopicSuggestionView
├── controller/    TopicController, AdminTopicController, ModTagController và DTO HTTP
├── service/
│   ├── interfaces/
│   │   ├── ClassificationService.java [interface]
│   │   ├── TopicCatalogService.java [interface]
│   │   ├── TagService.java [interface]
│   │   └── TopicSuggestionService.java [interface]
│   ├── impl/
│   │   ├── ClassificationServiceImpl.java [class]
│   │   ├── TopicCatalogServiceImpl.java [class]
│   │   ├── TagServiceImpl.java [class]
│   │   └── TopicSuggestionServiceImpl.java [class]
│   ├── TopicErrorCode
│   └── TagNames
├── repository/
│   ├── interfaces/
│   │   ├── TopicRepository.java [interface]
│   │   ├── TagRepository.java [interface]
│   │   ├── PostTopicRepository.java [interface]
│   │   ├── PostTagRepository.java [interface]
│   │   ├── TopicSuggestionRepository.java [interface]
│   │   └── TopicSuggestionFeedbackRepository.java [interface]
│   └── impl/
│       ├── TopicRepositoryImpl.java [class]
│       ├── TagRepositoryImpl.java [class]
│       ├── PostTopicRepositoryImpl.java [class]
│       ├── PostTagRepositoryImpl.java [class]
│       ├── TopicSuggestionRepositoryImpl.java [class]
│       └── TopicSuggestionFeedbackRepositoryImpl.java [class]
└── entity/        Topic, Tag, PostTopic, PostTag, TopicSuggestion, SuggestedTopic, TopicSuggestionFeedback, ChosenTopic, TagStatus, TopicSuggestionStatus
```

**Các lớp phối hợp theo luồng.** `TopicCatalogService` quản lý danh mục, gộp/xóa và trả kết quả cho luồng gọi. `TagService` chuẩn hóa, kiểm trạng thái và ghi audit. `ClassificationService` cập nhật phân loại bài khi `PostService` gọi trực tiếp. `TopicSuggestionService` gọi AI và lưu kết quả, trạng thái stale và feedback.

**Phương thức service được module khác gọi** (chủ yếu `post`)

| Service và hàm | Ý nghĩa |
|---|---|
| `TopicCatalogService` · `List<TopicRef> listCatalog()` | Danh mục Chủ đề hiện tại (11 chủ đề ban đầu — DEC-048) |
| `ClassificationService` · `void assignToPost(long postId, Set<Long> topicIds, List<String> tagNames, boolean submitting)` | Ghi `post_topics`/`post_tags`. Khi `submitting`: bắt buộc 1–3 Chủ đề; nháp được 0 (DEC-142). Tag ≤ 5, ≤ 30 ký tự không tính "#", chỉ chữ/số/gạch dưới và có ít nhất một chữ, chuẩn hóa chữ thường, tự tạo nếu chưa có (DEC-051, DEC-143). Tag đang vô hiệu hóa thì không gắn |
| `ClassificationService` · `PostClassification getClassification(long postId)` / `Map<Long, PostClassification> getClassifications(Collection<Long> postIds)` | Chủ đề + Tag (đang hoạt động) của bài, lấy theo lô cho danh sách |
| `TopicSuggestionService` · `TopicSuggestionView suggestForPost(long postId, Long authorId, String title, String content)` | Gợi ý tối đa 3 Chủ đề (DEC-050): nội dung < 20 từ (đếm trên tiêu đề + nội dung — DEC-144) → `CONTENT_TOO_SHORT`; giới hạn 10 lần/60 giây/người (DEC-100, DEC-144); AI tắt → `FEATURE_DISABLED`; lỗi → thông báo không chặn (DEC-132) |
| `TopicSuggestionService` · `void markSuggestionOutdated(long postId)` | Nội dung đổi sau khi gợi ý → OUTDATED (cờ "lỗi thời", không chặn đăng) |
| `TopicSuggestionService` · `void recordFeedback(long postId, Set<Long> finalTopicIds)` | Ghi phản hồi khi đăng, **chỉ khi gợi ý còn VALID** (DEC-050) — dữ liệu cho vòng đánh giá AI |
| `ClassificationService` · `void changeByModerator(long actorId, long postId, Set<Long> topicIds, List<String> tagNames)` | Mod/Admin đổi Chủ đề/Tag bài người khác: không báo tác giả, không vào lịch sử sửa công khai, **ghi audit** CHANGE_POST_TOPIC_TAG (DEC-142, DEC-146) |

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

**Năng lực cần hỗ trợ theo phạm vi module**

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Công khai: danh sách Chủ đề và Tag (SCR-M05-01) | `GET /api/v1/topics`, `GET /api/v1/tags?query=&cursor=` |
| Quản lý danh mục (SCR-M05-02/03) | `POST /` (thêm), `POST /{id}/merge` (gộp vào Chủ đề đích), `DELETE /{id}` |
| Quản lý Tag (SCR-M05-04) | `GET /`, `POST /{id}/disable`, `POST /{id}/enable` |
| Luật danh mục (DEC-141) | `TopicRef add(actorId, name)` — tên duy nhất, so sánh bỏ hoa/thường và khoảng trắng thừa, giữ dấu<br>`void merge(actorId, sourceId, targetId)` — chuyển bài sang đích (bài có cả hai giữ đích một lần), xóa nguồn<br>`void delete(actorId, topicId)` — chỉ khi không còn bài khác nháp; nháp mất Chủ đề đó<br>Mọi thao tác ghi admin log (ADD/MERGE/DELETE_TOPIC) |
| Vô hiệu hóa/kích hoạt lại Tag (Mod/Admin) | `void disable(actorId, tagId, reason)`, `void enable(actorId, tagId)` — ghi moderation log (DISABLE_TAG/ENABLE_TAG) |
| Luồng gợi ý | `TopicSuggestionView suggest(...)`, `void outdate(postId)`, `void feedback(postId, finalTopicIds)` |
| Chuẩn hóa và kiểm tên Tag | `static String normalize(String raw)`, `static boolean isValid(String normalized)` |
| Mã lỗi nghiệp vụ | `TOPIC_COUNT_INVALID`, `TOPIC_NAME_DUPLICATE`, `TOPIC_IN_USE`, `TAG_INVALID`, `TAG_LIMIT_EXCEEDED`, `CONTENT_TOO_SHORT` |

### 5.11 Module `post` — Bài viết & Bình luận (tầng 4)

**Mục đích.** Trái tim của forum: bài viết (nháp → chờ duyệt → đăng; tự ẩn; xóa mềm 7 ngày), trình soạn Tiptap,
tệp đính kèm, bình chọn, lịch sử sửa, khóa bình luận, kiểm duyệt trước khi đăng (pre-scan); bình luận 2 cấp,
quét theo tốc độ trả lời; **upvote** bài và bình luận (ADR-001 §2.3); **@mention** (lưu bảng `mentions`).
**Nguồn BA:** M03, M04; upvote từ M12; mention từ M01. **Phụ thuộc:** `common`, `user`, `ai`, `topic`.

**Bảng sở hữu:** `posts` (Post), `comments` (Comment), `polls` (Poll), `poll_options` (PollOption),
`poll_selections` (PollSelection), `post_attachments` (PostAttachment), `post_revisions` (PostRevision),
`upvotes` (Upvote), `mentions` (Mention).
**Kiểu liệt kê:** công khai `PublishState`, `ModState`; nội bộ `LockLevel`, `LockedBy`, `AttachmentKind`,
`FileFormat`, `CommentModState`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.post/
├── PostRef, CommentRef, ContentKind, PublishState, ModState
├── controller/    PostController, CommentController, PollController, UserPostsController, ModPostController và DTO HTTP
├── service/
│   ├── interfaces/
│   │   ├── PostService.java [interface]
│   │   ├── PostQueryService.java [interface]
│   │   ├── PostScanService.java [interface]
│   │   ├── PostEmbeddingService.java [interface]
│   │   ├── PostModerationService.java [interface]
│   │   ├── CommentService.java [interface]
│   │   ├── CommentScanService.java [interface]
│   │   ├── UpvoteService.java [interface]
│   │   ├── PollService.java [interface]
│   │   ├── AttachmentService.java [interface]
│   │   ├── MentionService.java [interface]
│   │   └── GroupPostPolicy.java [interface]
│   ├── impl/
│   │   ├── PostServiceImpl.java [class]
│   │   ├── PostQueryServiceImpl.java [class]
│   │   ├── PostScanServiceImpl.java [class]
│   │   ├── PostEmbeddingServiceImpl.java [class]
│   │   ├── PostModerationServiceImpl.java [class]
│   │   ├── CommentServiceImpl.java [class]
│   │   ├── CommentScanServiceImpl.java [class]
│   │   ├── UpvoteServiceImpl.java [class]
│   │   ├── PollServiceImpl.java [class]
│   │   ├── AttachmentServiceImpl.java [class]
│   │   ├── MentionServiceImpl.java [class]
│   │   └── NoGroupPostPolicy.java [class]
│   ├── ContentDocument
│   ├── PostErrorCode
│   └── EmbeddingRetryJob
├── repository/
│   ├── interfaces/
│   │   ├── PostRepository.java [interface]
│   │   ├── CommentRepository.java [interface]
│   │   ├── PollRepository.java [interface]
│   │   ├── PollSelectionRepository.java [interface]
│   │   ├── PostAttachmentRepository.java [interface]
│   │   ├── PostRevisionRepository.java [interface]
│   │   ├── UpvoteRepository.java [interface]
│   │   └── MentionRepository.java [interface]
│   └── impl/
│       ├── PostRepositoryImpl.java [class]
│       ├── CommentRepositoryImpl.java [class]
│       ├── PollRepositoryImpl.java [class]
│       ├── PollSelectionRepositoryImpl.java [class]
│       ├── PostAttachmentRepositoryImpl.java [class]
│       ├── PostRevisionRepositoryImpl.java [class]
│       ├── UpvoteRepositoryImpl.java [class]
│       └── MentionRepositoryImpl.java [class]
└── entity/        Post, Comment, Poll, PollOption, PollSelection, PostAttachment, PostRevision, Upvote, Mention, LockLevel, LockedBy, AttachmentKind, FileFormat, CommentModState
```

**Các lớp phối hợp theo luồng.** `PostService` quản lý nháp, nội dung và trạng thái bài. `PostQueryService` đọc dữ liệu hiển thị, `PostModerationService` xử lý lệnh kiểm duyệt liên module. `CommentService`, `UpvoteService`, `PollService` và `AttachmentService` có luật và dữ liệu riêng. `PostScanService` và `CommentScanService` xử lý quét. Luồng xuất bản hoặc đổi nội dung chữ đánh dấu `needs_embedding` trong giao dịch ghi. Sau commit, gọi trực tiếp `PostEmbeddingService`. `EmbeddingRetryJob` gọi lại khi cần. Các job trong `workflow` gọi `PostService` dọn bài hết cửa sổ khôi phục hoặc `PollService` đóng bình chọn hết hạn rồi xử lý điểm/thông báo theo kết quả.

**Quy tắc hiển thị** (một hàm duy nhất dùng mọi nơi — `Post.isPubliclyVisible()`): `publish_state = PUBLISHED` và
`mod_state = NORMAL` (DEC-033), cộng điều kiện nhóm (qua SPI) và tác giả không bị ẩn do DEACTIVATED (DEC-019).

**Phương thức service được module khác gọi** (group, administration, interaction, discovery, notification)

| Service và hàm | Ai gọi | Ý nghĩa |
|---|---|---|
| `PostQueryService` · `Optional<PostRef> findPost(long postId)` / `Map<Long, PostRef> findPosts(Collection<Long> ids)` | nhiều module | id, authorId, groupId, title, publishState, modState, anonymous |
| `CommentService` · `Optional<CommentRef> findComment(long commentId)` | administration, notification | id, postId, authorId, modState |
| `PostQueryService` · `boolean canView(long postId, Long viewerId)` | interaction (bookmark), administration (báo cáo) | Theo quy tắc hiển thị + quyền nhóm |
| `PostQueryService` · `CursorPage<PostRef> findAwaitingSystemReview(String cursor)` | administration | Hàng chờ duyệt bài của hệ thống (`is_in_review_queue`, SCR-M03-05) |
| `PostModerationService` · `void claimSystemReview(long postId, long reviewerId)` | administration | Nhận xử lý (cập nhật `last_holder_action_at` theo `ClaimRules`) |
| `PostModerationService` · `void concludeSystemReview(long postId, long reviewerId, boolean approve, String reason)` | administration | Duyệt bài đang PENDING: duyệt → PUBLISHED, từ chối → REJECTED + lý do (DEC-034) |
| `PostModerationService` · `void hideByModeration(long postId, long actorId, ViolationCategory category, String reason)` | administration | `mod_state = HIDDEN` (DEC-032); tác giả không tự gỡ được, phải khiếu nại |
| `PostModerationService` · `void hideCommentByModeration(long commentId, long actorId, String reason)` | administration | Bình luận `mod_state = HIDDEN` |
| `PostModerationService` · `void restoreAfterAppeal(long postId)` | administration | Khiếu nại xóa nội dung được chấp nhận → khôi phục (DEC-115) |
| `PostModerationService` · `void lockByModeration(long postId, long actorId)` / `unlock...` | administration | FULLY_LOCKED, `locked_by = MOD` (DEC-033) |
| `PostQueryService` · `CursorPage<PostRef> findAwaitingGroupReview(long groupId, String cursor)` | group | Hàng chờ duyệt bài của nhóm (SCR-M11-10) |
| `PostModerationService` · `void concludeGroupReview(long postId, long reviewerId, boolean approve, String reason)` | group | Kết luận duyệt bài nhóm (DEC-104) |
| `PostModerationService` · `void removeFromGroup(long postId, long actorId)` / `removeCommentFromGroup(...)` | group | Group Mod/Owner gỡ nội dung trong nhóm (`is_removed_from_group`) — không khiếu nại được (DEC-109) |
| `UpvoteService` · `int upvoteCount(ContentKind kind, long contentId)` | statistics | Số upvote hiện có của nội dung — để tính số điểm cần trừ/hoàn |
| `PostModerationService` · `void markPointsDeducted(ContentKind kind, long contentId, int points)` | statistics | Đánh dấu đã trừ điểm (chống trừ hai lần; cột `is_points_deducted`, `deducted_points`) |
| `PostModerationService` · `void refundPoints(ContentKind kind, long contentId)` | statistics | Bỏ đánh dấu khi hoàn điểm (DEC-115) |

**SPI `GroupPostPolicy`** (module `group` cài đặt; khi GROUP_ENABLED tắt dùng `NoGroupPostPolicy`)

| Hàm | Ý nghĩa |
|---|---|
| `boolean canPost(long userId, long groupId)` | Là thành viên, nhóm không bị khóa/ẩn |
| `boolean isAnonymousAllowed(long groupId)` | Công tắc ẩn danh của nhóm đang bật (DEC-009, DEC-112) |
| `boolean requiresPreApproval(long groupId)` | Công tắc duyệt trước (DEC-104) |
| `boolean canView(Long viewerId, long groupId)` | Nhóm công khai, hoặc người xem là thành viên; nhóm đã xóa → không ai xem (DEC-105) |
| `boolean canInteract(Long viewerId, long groupId)` | Bài nhóm chuyển Private: người ngoài vẫn thấy bài đã hiện ở bảng tin nhưng không tương tác được (DEC-108) |
| `boolean canSeeAnonymousAuthor(long viewerId, long groupId)` | Owner/Group Mod thấy tác giả thật (DEC-112) |

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

**Năng lực cần hỗ trợ theo phạm vi module**

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Bài viết | `POST /` (tạo nháp), `PUT /{id}` (sửa), `POST /{id}/submit`, `GET /{id}`, `DELETE /{id}` (xóa mềm), `POST /{id}/restore`, `POST /{id}/hide`, `POST /{id}/unhide`, `PUT /{id}/comment-lock`, `GET /{id}/revisions`, `POST /{id}/attachments`, `DELETE /{id}/attachments/{attachmentId}`, `POST /{id}/upvote` (bật/tắt), `GET /{id}/summary`, `POST /{id}/topic-suggestions` |
| Bình luận | `GET /api/v1/posts/{id}/comments?sort=top\|newest\|oldest&cursor=`, `POST /api/v1/posts/{id}/comments`, `PATCH /api/v1/comments/{id}`, `DELETE /api/v1/comments/{id}`, `POST /api/v1/comments/{id}/upvote`, `GET /api/v1/comments/{id}` (SCR-M04-02) |
| Bình chọn | `POST /{id}/votes`, `POST /{id}/close`, `PATCH /{id}` (gia hạn) |
| Tab Bài viết và tab Đã xóa trên hồ sơ | `GET /api/v1/users/{username}/posts?cursor=`, `GET /api/v1/me/posts?state=deleted` |
| Mod đổi Chủ đề/Tag bài (SCR-M05-05) | `PUT /{id}/classification` |
| Vòng đời bài (DEC-031, DEC-034, DEC-038) | `long createDraft(authorId, PostDraft)` — kiểm `UserRestriction.canCreatePost()` (DEC-079), quyền nhóm qua SPI<br>`void update(authorId, postId, PostDraft)` — bài đã đăng: lưu `post_revisions` (DEC-037), đánh dấu gợi ý lỗi thời, quét lại nền (DEC-013)<br>`void submit(authorId, postId)` — kiểm 1–3 Chủ đề. Nếu cần quét, lưu PENDING ở trạng thái chưa vào hàng duyệt và trả trạng thái cần quét để workflow gọi `PostScanService` sau commit<br>`void hide/unhide(authorId, postId)`<br>`void softDelete(authorId, postId)` / `restore(authorId, postId)` — trong 7 ngày (DEC-011)<br>`void setCommentLock(actorId, postId, boolean locked)` |
| Quét bài qua `AiService`, áp ma trận §8.2 (DEC-098/099/104, FR-M11) | Workflow gọi `PostScanService` sau commit. `PostScanService.scanPending(postId)` thực hiện bước quét. Khi cần khôi phục tác vụ sau gián đoạn, quét lại bài còn PENDING và chưa vào hàng duyệt hệ thống hoặc nhóm. Bước gọi AI trả kết quả cho workflow. Bước ghi kiểm trạng thái và lần gửi hiện tại trước khi cập nhật để kết quả cũ hoặc chạy lặp không làm đổi trạng thái lần hai. |
| Đọc chi tiết bài, lịch sử sửa, bài của một người | `PostDetail getDetail(postId, viewerId)` — ghép Chủ đề/Tag (ClassificationService), tác giả (UserQueryService, ẩn khi ẩn danh), đính kèm, bình chọn, số upvote, đã upvote chưa<br>`List<RevisionView> revisions(postId, viewerId)`<br>`CursorPage<PostCardView> byAuthor(username, viewerId, cursor)` |
| Bình luận 2 cấp (DEC-040, DEC-043) | `long create(authorId, postId, Long replyToCommentId, String content)` — trả lời bình luận con thì gắn vào bình luận gốc, ghi `replied_to`; kiểm khóa bình luận, `canComment()`, quyền nhóm<br>`void edit(authorId, commentId, content)` — không giới hạn, cập nhật `edited_at`<br>`void delete(authorId, commentId)` — gốc có trả lời → để dấu "[Bình luận đã bị xóa]"; còn lại xóa hẳn; trả dữ kiện trước khi xóa để xử lý điểm<br>`CursorPage<CommentView> list(postId, sort, viewerId, cursor)` — con luôn theo thời gian |
| Quét theo tốc độ (DEC-077): đếm trả lời trong cửa sổ trượt, vượt ngưỡng → quét cả luồng chưa quét | `void onReply(postId, rootCommentId)`, `void scanThread(rootCommentId)` — vi phạm → ẩn và trả kết quả quét cho workflow |
| Upvote bài/bình luận | `UpvoteState toggle(voterId, ContentKind kind, long id)` — cấm tự upvote (DEC-120), cấm khi FULLY_LOCKED (DEC-033), rút được (DEC-119); trả loại và chiều thay đổi điểm |
| Bình chọn (DEC-036) | `void createFor(postId, PollDraft)` — 2–10 lựa chọn, bắt buộc hạn<br>`void vote(voterId, pollId, Set<Long> optionIds)`<br>`void close(authorId, pollId)` (không mở lại), `void extend(authorId, pollId, Instant newExpiresAt)` |
| Đính kèm (DEC-035) | `AttachmentView upload(authorId, postId, MultipartFile)` — ảnh ≤ 5MB tối đa 10; tài liệu ≤ 20MB tối đa 3<br>`void remove(authorId, postId, attachmentId)` |
| Tách nút mention trong nội dung Tiptap (lưu user id — DEC-020), lưu bảng `mentions`, trả ID người mới được nhắc | `void sync(ContentKind kind, long contentId, long actorId, String contentJson)` |
| Tiện ích đọc JSON Tiptap | `static String plainText(String contentJson)` (dùng cho AI, tìm kiếm, đếm từ), `static Set<Long> mentionedUserIds(String contentJson)` |
| Hằng ngày: bài xóa mềm quá 7 ngày → xóa hẳn (`is_permanently_deleted`) và trả dữ kiện để tính điểm | `purgeExpiredSoftDeletes()` |
| Mỗi phút: bình chọn hết hạn → đóng và trả ID poll vừa đóng | `closeExpiredPolls()` |
| Tạo embedding cho phiên bản chữ hiện tại và chạy lại khi còn việc | Khi bài sang PUBLISHED hoặc đổi tiêu đề/nội dung chữ, đánh dấu `needs_embedding` trong cùng giao dịch. Sau commit, gọi trực tiếp `PostEmbeddingService`. `EmbeddingRetryJob` mỗi 10 phút nhặt bài vẫn cần tạo embedding. Chỉ xóa cờ khi đã lưu kết quả cho phiên bản hiện hành (FR-M13-03). |
| Mã lỗi nghiệp vụ | `POST_NOT_FOUND`, `POST_NOT_EDITABLE`, `POST_LOCKED`, `POSTING_RESTRICTED`, `COMMENTING_RESTRICTED`, `RESTORE_WINDOW_EXPIRED`, `SELF_UPVOTE_FORBIDDEN`, `POLL_CLOSED`, `ATTACHMENT_LIMIT_EXCEEDED`, `GROUP_POST_FORBIDDEN` |

### 5.12 Module `group` — Nhóm (tầng 5)

**Mục đích.** Nhóm công khai/riêng tư (thấy nhưng không vào được nội dung), vai trò Owner/Group Mod/Member, tham gia
theo ma trận công khai × câu hỏi tham gia, mời, chặn, duyệt bài trước, đăng ẩn danh, chuyển quyền Owner, xóa mềm.
Bài và bình luận trong nhóm **vẫn thuộc `post`** (DEC-003: dùng chung cơ chế forum, chỉ thêm `group_id`); `group`
trả lời các câu hỏi quyền qua `GroupPostPolicy`. `GroupQueueService` đọc hàng chờ qua `PostQueryService` và xử lý qua `PostModerationService`.
Toàn bộ module chịu cờ GROUP_ENABLED (`FeatureSwitchService.requireOn`).
**Nguồn BA:** M11. **Phụ thuộc:** `common`, `user` và `post` (các interface service được chọn).

**Bảng sở hữu:** `groups` (Group), `group_members` (GroupMember), `group_join_requests` (GroupJoinRequest),
`group_join_blocks` (GroupJoinBlock).
**Kiểu liệt kê:** công khai `GroupPrivacy`, `GroupModState`; nội bộ `GroupRole`, `GroupJoinRequestStatus`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.group/
├── GroupRef, GroupPrivacy, GroupModState
├── controller/    GroupController, GroupMemberController, GroupJoinController, GroupQueueController và DTO HTTP
├── service/
│   ├── interfaces/
│   │   ├── GroupService.java [interface]
│   │   ├── MembershipService.java [interface]
│   │   ├── JoinService.java [interface]
│   │   ├── GroupQueueService.java [interface]
│   │   ├── GroupQueryService.java [interface]
│   │   └── OwnerSuccessionService.java [interface]
│   ├── impl/
│   │   ├── GroupServiceImpl.java [class]
│   │   ├── MembershipServiceImpl.java [class]
│   │   ├── JoinServiceImpl.java [class]
│   │   ├── GroupQueueServiceImpl.java [class]
│   │   ├── GroupQueryServiceImpl.java [class]
│   │   ├── GroupPostPolicyImpl.java [class]
│   │   └── OwnerSuccessionServiceImpl.java [class]
│   ├── GroupPermissions
│   └── GroupErrorCode
├── repository/
│   ├── interfaces/
│   │   ├── GroupRepository.java [interface]
│   │   ├── GroupMemberRepository.java [interface]
│   │   ├── GroupJoinRequestRepository.java [interface]
│   │   └── GroupJoinBlockRepository.java [interface]
│   └── impl/
│       ├── GroupRepositoryImpl.java [class]
│       ├── GroupMemberRepositoryImpl.java [class]
│       ├── GroupJoinRequestRepositoryImpl.java [class]
│       └── GroupJoinBlockRepositoryImpl.java [class]
└── entity/        Group, GroupMember, GroupJoinRequest, GroupJoinBlock, GroupRole, GroupJoinRequestStatus
```

**Các lớp phối hợp theo luồng.** `GroupService` quản lý cài đặt và vòng đời nhóm. `MembershipService` và `JoinService` xử lý quyền thành viên và đơn tham gia. `GroupQueueService` gọi `PostModerationService` cho hàng chờ. `GroupPostPolicyImpl` đọc quyền nhóm độc lập với luồng hàng chờ. `OwnerSuccessionService` xử lý chuyển Owner khi workflow gọi với thay đổi trạng thái tài khoản.

**Phương thức service được module khác gọi**

| Service và hàm | Ai gọi | Ý nghĩa |
|---|---|---|
| `GroupQueryService` · `Optional<GroupRef> findGroup(long groupId)` / `Map<Long, GroupRef> findGroups(Collection<Long>)` | administration, discovery, notification | id, name, privacy, modState, deleted |
| `GroupQueryService` · `boolean isMember(long userId, long groupId)` | discovery | Lọc nội dung nhóm riêng tư |
| `GroupQueryService` · `Set<Long> joinedGroupIds(long userId)` | discovery | Tab Nhóm ở bảng tin (DEC-125), ưu tiên @mention "cùng nhóm" (DEC-020) |
| `GroupService` · `void applyModeration(long groupId, GroupModState state, long actorId, String reason)` | administration | Mod/Admin hệ thống khóa/ẩn/mở nhóm (HIDE_GROUP, LOCK_GROUP, UNLOCK_GROUP) |

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

**Năng lực cần hỗ trợ theo phạm vi module**

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Nhóm (SCR-M11-01/02/03/08) | `GET /` (danh sách — nhóm riêng tư không hiện trong tìm kiếm, DEC-110), `POST /`, `GET /{id}`, `PATCH /{id}/settings`, `DELETE /{id}` |
| Thành viên (SCR-M11-05/09) | `GET /{id}/members`, `POST /{id}/leave` (kèm người kế nhiệm), `DELETE /{id}/members/{userId}` (kick), `PUT /{id}/members/{userId}/role`, `POST /{id}/owner` (chuyển Owner) |
| Tham gia, mời, chặn (SCR-M11-04/06/07/11) | `POST /{id}/join`, `POST /{id}/join-requests`, `GET /{id}/join-requests`, `POST /{id}/join-requests/{rid}/approve`, `.../reject`, `DELETE /{id}/join-requests/mine`, `POST /{id}/invites`, `POST /api/v1/group-invites/{code}/accept`, `GET\|POST\|DELETE /{id}/blocks` |
| Hàng chờ duyệt bài của nhóm (SCR-M11-10) | `GET /{id}/queue`, `POST /{id}/queue/{postId}/claim`, `.../approve`, `.../reject`, `DELETE /{id}/posts/{postId}`, `DELETE /{id}/comments/{commentId}` |
| Tạo, cài đặt, xóa | `long create(creatorId, GroupDraft)` — giới hạn 5 nhóm/ngày (DEC-101); người tạo là Owner<br>`void updateSettings(ownerId, groupId, GroupSettings)` — công khai/riêng tư, duyệt trước, ẩn danh, câu hỏi tham gia (chỉ Owner — DEC-102)<br>`void delete(ownerId, groupId)` — xóa mềm, nội dung ẩn với mọi người (DEC-105) |
| Vai trò theo thứ bậc nghiêm (không ai tác động lên người ngang/cao hơn — DEC-102) | `void leave(userId, groupId, Long successorId)` — Owner phải chỉ định người kế nhiệm; thành viên duy nhất rời → xóa nhóm (DEC-107)<br>`void kick(actorId, groupId, targetId)`<br>`void setRole(ownerId, groupId, targetId, GroupRole role)`<br>`void transferOwnership(ownerId, groupId, newOwnerId)` |
| Ma trận tham gia (DEC-103) | `JoinOutcome join(userId, groupId)` — công khai không câu hỏi → vào ngay; còn lại → tạo yêu cầu<br>`void request(userId, groupId, String answer)` — bị chặn thì từ chối; bị từ chối được gửi lại ngay<br>`void approve/reject(actorId, requestId)`, `void withdraw(userId, groupId)`<br>`void invite(inviterId, groupId, inviteeId)` — mọi thành viên được mời (DEC-110)<br>`void acceptInviteLink(userId, String code)`<br>`void block/unblock(actorId, groupId, userId)` |
| Duyệt bài nhóm (DEC-104), Owner/Group Mod; quyết định là cuối cùng (DEC-109) | `CursorPage<PostRef> pending(actorId, groupId, cursor)`, `void claim(...)`, `void approve(...)`, `void reject(actorId, groupId, postId, reason)`, `void removeContent(actorId, groupId, ContentKind kind, long id)` → trả đối tượng và người nhận |
| Cài đặt SPI của `post` | các hàm `GroupPostPolicy` (5.11) |
| Khi workflow báo thay đổi trạng thái: Owner bị ban/vô hiệu hóa/xóa → tự nâng Group Mod lâu năm nhất, không có thì thành viên lâu năm nhất, không còn ai thì xóa nhóm (DEC-107) | `OwnerSuccessionService.handleOwnerUnavailable(userId)` |
| Hàm kiểm quyền dùng chung trong module | `GroupRole roleOf(userId, groupId)`, `void requireAtLeast(userId, groupId, GroupRole role)` |
| Mã lỗi nghiệp vụ | `GROUP_NOT_FOUND`, `GROUP_NOT_MEMBER`, `GROUP_ROLE_FORBIDDEN`, `GROUP_CREATE_LIMIT`, `JOIN_BLOCKED`, `SUCCESSOR_REQUIRED`, `GROUP_LOCKED` |

### 5.13 Module `interaction` — Tương tác (tầng 5)

**Mục đích.** Theo dõi (người dùng, Chủ đề) và lưu bài (bookmark). Tách thành module riêng vì nhiều module đọc:
bảng tin Following, thông báo người theo dõi, trending (bookmark tính 1 điểm — DEC-145), hồ sơ (số follower, tab
Đã lưu). Upvote **không** ở đây (ADR-001 §2.3).
**Nguồn BA:** Follow (M07), Bookmark (M02). **Phụ thuộc:** `common`, `user`, `topic`, `post`.

**Bảng sở hữu:** `follows` (Follow — cột `followed_user_id` hoặc `topic_id`), `bookmarks` (Bookmark).

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.interaction/
├── FollowCounts
├── controller/    FollowController, BookmarkController và DTO HTTP
├── service/
│   ├── interfaces/
│   │   ├── FollowService.java [interface]
│   │   ├── BookmarkService.java [interface]
│   │   └── InteractionQueryService.java [interface]
│   ├── impl/
│   │   ├── FollowServiceImpl.java [class]
│   │   ├── BookmarkServiceImpl.java [class]
│   │   └── InteractionQueryServiceImpl.java [class]
│   └── InteractionErrorCode
├── repository/
│   ├── interfaces/
│   │   ├── FollowRepository.java [interface]
│   │   └── BookmarkRepository.java [interface]
│   └── impl/
│       ├── FollowRepositoryImpl.java [class]
│       └── BookmarkRepositoryImpl.java [class]
└── entity/        Follow, Bookmark
```

**Các lớp phối hợp theo luồng.** `FollowService` xử lý theo dõi người dùng/Topic, `BookmarkService` xử lý bài đã lưu. `InteractionQueryService` cung cấp số đếm và truy vấn theo lô cho các module cần đọc. `FollowService` thực hiện chuyển/xóa lượt theo dõi khi workflow gọi trực tiếp.

| Hợp đồng hoặc trách nhiệm | Hành vi |
|---|---|
| **`InteractionQueryService`** | `Set<Long> followerIds(long userId)` (notification: báo người theo dõi khi có bài mới); `Set<Long> followedUserIds(long userId)`, `Set<Long> followedTopicIds(long userId)` (discovery: tab Following, ưu tiên @mention); `boolean isFollowing(long followerId, long userId)`; `FollowCounts counts(long userId)` (hồ sơ — công khai, DEC-025); `Set<Long> bookmarkedAmong(long userId, Collection<Long> postIds)` (đánh dấu "đã lưu" trong danh sách) |
| Endpoint theo dõi | `POST\|DELETE /api/v1/users/{username}/follow`, `GET /api/v1/users/{username}/followers?cursor=`, `GET /api/v1/users/{username}/following?cursor=` (hộp thoại SCR-M02-02), `POST\|DELETE /api/v1/topics/{id}/follow` |
| Endpoint lưu bài | `POST\|DELETE /api/v1/posts/{id}/bookmark`, `GET /api/v1/me/bookmarks?cursor=` (tab Đã lưu — chỉ chủ hồ sơ, DEC-024) |
| Quản lý lượt theo dõi | `void followUser(followerId, targetUserId)` (không tự theo dõi mình; trả kết quả theo dõi mới), `void unfollowUser(...)`, `void followTopic(userId, topicId)`, `void unfollowTopic(...)`, `CursorPage<UserSummary> followers(userId, cursor)`, `CursorPage<UserSummary> following(userId, cursor)` |
| Quản lý bài đã lưu | `void save(userId, postId)` — bài phải xem được (`PostQueryService.canView`); `void remove(userId, postId)`; `CursorPage<Long> listMine(userId, cursor)` (frontend lấy thẻ bài qua post) |
| Đồng bộ lượt theo dõi khi đổi Chủ đề | `on(TopicsMerged)` — chuyển lượt theo dõi sang Chủ đề đích, ai đã theo dõi đích thì giữ nguyên; `on(TopicDeleted)` — xóa lượt theo dõi (DEC-141) |
| Mã lỗi nghiệp vụ | `CANNOT_FOLLOW_SELF`, `POST_NOT_BOOKMARKABLE` |

### 5.14 Module `chat` — Nhắn tin (tầng 5)

**Mục đích.** Nhắn tin 1-1 (ai cũng nhắn được ai) và nhóm chat (≥ 3 người, độc lập với Group — ISS-163), chỉ văn bản
(DEC-002), gửi bằng POST và nhận qua SSE (DEC-135), đã đọc, thu hồi tin, quản trị nhóm chat (Admin nhóm chat, duyệt
tham gia qua link, đề nghị thêm thành viên). Chịu cờ CHAT_ENABLED. Chưa có chặn/báo cáo tin nhắn ở MS1 (OPEN-003).
**Nguồn BA:** M16. **Phụ thuộc:** `common`, `user`.

**Bảng sở hữu:** `conversations` (Conversation), `conversation_members` (ConversationMember), `messages` (Message),
`chat_join_requests` (ChatJoinRequest), `chat_member_proposals` (ChatMemberProposal).
**Kiểu liệt kê (nội bộ):** `ConversationType`, `ChatRole`, `ConversationMemberStatus`, `ChatRequestStatus`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.chat/
├── controller/    ConversationController, MessageController, ChatInviteController và DTO HTTP
├── service/
│   ├── interfaces/
│   │   ├── ConversationService.java [interface]
│   │   ├── GroupChatAdminService.java [interface]
│   │   └── MessageService.java [interface]
│   ├── impl/
│   │   ├── ConversationServiceImpl.java [class]
│   │   ├── GroupChatAdminServiceImpl.java [class]
│   │   └── MessageServiceImpl.java [class]
│   ├── ChatRealtime
│   └── ChatErrorCode
├── repository/
│   ├── interfaces/
│   │   ├── ConversationRepository.java [interface]
│   │   ├── ConversationMemberRepository.java [interface]
│   │   ├── MessageRepository.java [interface]
│   │   ├── ChatJoinRequestRepository.java [interface]
│   │   └── ChatMemberProposalRepository.java [interface]
│   └── impl/
│       ├── ConversationRepositoryImpl.java [class]
│       ├── ConversationMemberRepositoryImpl.java [class]
│       ├── MessageRepositoryImpl.java [class]
│       ├── ChatJoinRequestRepositoryImpl.java [class]
│       └── ChatMemberProposalRepositoryImpl.java [class]
└── entity/        Conversation, ConversationMember, Message, ChatJoinRequest, ChatMemberProposal, ConversationType, ChatRole, ConversationMemberStatus, ChatRequestStatus
```

**Các lớp phối hợp theo luồng.** `ConversationService` xử lý luồng hội thoại, `GroupChatAdminService` quản lý thành viên/yêu cầu nhóm chat, `MessageService` kiểm thành viên và lưu tin, thu hồi hoặc đánh dấu đã đọc. `ChatWorkflowService` gọi thẳng `ChatRealtime` để đẩy SSE sau commit. `MessageService` chỉ lưu và trả kết quả của lệnh gửi.

| Hợp đồng hoặc trách nhiệm | Hành vi |
|---|---|
| Endpoint cuộc trò chuyện (`/api/v1/conversations`) | `GET /` (hộp thư, kèm số chưa đọc), `POST /direct` (mở/tìm cuộc 1-1), `POST /group` (tạo nhóm chat — SCR-M16-03), `GET /{id}`, `PATCH /{id}` (đổi tên, bật duyệt tham gia), `POST /{id}/leave`, `DELETE /{id}/members/{userId}`, `POST /{id}/member-proposals`, `POST /{id}/member-proposals/{pid}/approve\|reject`, `GET /{id}/join-requests`, `POST /{id}/join-requests/{rid}/approve\|reject` |
| Endpoint tin nhắn | `GET /api/v1/conversations/{id}/messages?cursor=` (cũ hơn), `POST /api/v1/conversations/{id}/messages`, `POST /api/v1/messages/{id}/recall`, `POST /api/v1/conversations/{id}/read` |
| Endpoint link mời | `GET /api/v1/chat-invites/{code}` (xem nhóm chat qua link — SCR-M16-05), `POST /api/v1/chat-invites/{code}/requests` |
| Quản lý cuộc trò chuyện | `long openDirect(userId, otherUserId)`, `long createGroup(creatorId, name, Set<Long> memberIds)`, `CursorPage<ConversationView> inbox(userId, cursor)`, `void leave(userId, conversationId)` |
| Quản trị nhóm chat | `void rename(...)`, `void setApproval(...)`, `void removeMember(adminId, convId, userId)`, `void propose(memberId, convId, userId)`, `void decideProposal(adminId, proposalId, boolean approve)`, `void requestJoinByLink(userId, code)`, `void decideJoinRequest(adminId, requestId, boolean approve)` |
| Gửi, đọc và thu hồi tin | `MessageView send(senderId, conversationId, String content)` — chỉ thành viên ACTIVE, có giới hạn tần suất; lưu và trả dữ liệu tin nhắn cho workflow; workflow điều phối SSE sau commit<br>`void recall(senderId, messageId)` (`is_recalled`)<br>`CursorPage<MessageView> history(userId, conversationId, cursor)`<br>`void markRead(userId, conversationId, long lastMessageId)` — cập nhật `last_read_message_id` |
| Đẩy sự kiện chat | Đẩy SSE sau commit tới mọi thành viên đang mở trang chat: `chat.message`, `chat.recalled`, `chat.read` (QA-212) | `void pushMessage(...)`, `void pushRead(...)` |
| Mã lỗi nghiệp vụ | `NOT_CONVERSATION_MEMBER`, `GROUP_CHAT_TOO_SMALL`, `CHAT_ADMIN_REQUIRED`, `MESSAGE_RECALL_FORBIDDEN` |

### 5.15 Module `administration` — Quản trị (tầng 6)

**Mục đích.** Toàn bộ việc quản trị và kiểm duyệt của hệ thống: báo cáo vi phạm và hàng chờ (M08), duyệt bài
chờ của hệ thống (SCR-M03-05), cảnh cáo và ban (M08), khiếu nại (M09), phân quyền, cấu hình hệ thống, banner, xem
nhật ký (M10). Bốn nhóm chức năng của ADR-001 nằm bên trong các layer cần dùng.
**Nguồn BA:** M08, M09, M10. **Phụ thuộc:** `common`, `user`, `ai`, `post`, `group`.

`workflow` gọi trực tiếp service duyệt, xử lý vụ, áp biện pháp, khiếu nại hoặc đề xuất vai trò. Các kiểu kết quả dùng: `ReportConclusion`, `BanKind`, `AppealType`, `ProposalType`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.administration/
├── ReportConclusion, BanKind, AppealType, ProposalType
├── controller/
│   ├── report/ ReportController, ModReportController, ModReviewController
│   ├── appeal/ AppealController, ModAppealController
│   └── system/ AdminUserController, RoleProposalController, AdminSettingsController, BannerController, AdminBannerController, AuditLogController
├── service/
│   ├── interfaces/
│   │   ├── report/
│   │   │   ├── ReportService.java [interface]
│   │   │   ├── ReportQueueService.java [interface]
│   │   │   ├── CaseResolutionService.java [interface]
│   │   │   ├── SystemReviewService.java [interface]
│   │   │   └── AiFindingsService.java [interface]
│   │   ├── sanction/
│   │   │   └── SanctionService.java [interface]
│   │   ├── appeal/
│   │   │   ├── AppealService.java [interface]
│   │   │   ├── AppealQueueService.java [interface]
│   │   │   └── AppealDecisionService.java [interface]
│   │   └── system/
│   │       ├── RoleService.java [interface]
│   │       ├── SystemSettingsService.java [interface]
│   │       ├── BannerService.java [interface]
│   │       └── AuditQueryService.java [interface]
│   ├── impl/
│   │   ├── report/
│   │   │   ├── ReportServiceImpl.java [class]
│   │   │   ├── ReportQueueServiceImpl.java [class]
│   │   │   ├── CaseResolutionServiceImpl.java [class]
│   │   │   ├── SystemReviewServiceImpl.java [class]
│   │   │   └── AiFindingsServiceImpl.java [class]
│   │   ├── sanction/
│   │   │   └── SanctionServiceImpl.java [class]
│   │   ├── appeal/
│   │   │   ├── AppealServiceImpl.java [class]
│   │   │   ├── AppealQueueServiceImpl.java [class]
│   │   │   └── AppealDecisionServiceImpl.java [class]
│   │   └── system/
│   │       ├── RoleServiceImpl.java [class]
│   │       ├── SystemSettingsServiceImpl.java [class]
│   │       ├── BannerServiceImpl.java [class]
│   │       └── AuditQueryServiceImpl.java [class]
│   ├── report/
│   │   └── FalseReportMetric
│   ├── sanction/
│   │   └── SanctionPolicy
│   ├── appeal/
│   │   └── AppealDeadlines
│   ├── system/
│   │   └── RootAdminInitializer
│   └── AdministrationErrorCode
├── repository/
│   ├── interfaces/
│   │   ├── report/
│   │   │   ├── ReportRepository.java [interface]
│   │   │   └── ReportCaseRepository.java [interface]
│   │   ├── sanction/
│   │   │   ├── WarningRepository.java [interface]
│   │   │   └── BanRepository.java [interface]
│   │   ├── appeal/
│   │   │   └── AppealRepository.java [interface]
│   │   └── system/
│   │       ├── ProposalRepository.java [interface]
│   │       ├── BannerRepository.java [interface]
│   │       └── BannerDismissalRepository.java [interface]
│   └── impl/
│       ├── report/
│       │   ├── ReportRepositoryImpl.java [class]
│       │   └── ReportCaseRepositoryImpl.java [class]
│       ├── sanction/
│       │   ├── WarningRepositoryImpl.java [class]
│       │   └── BanRepositoryImpl.java [class]
│       ├── appeal/
│       │   └── AppealRepositoryImpl.java [class]
│       └── system/
│           ├── ProposalRepositoryImpl.java [class]
│           ├── BannerRepositoryImpl.java [class]
│           └── BannerDismissalRepositoryImpl.java [class]
└── entity/
    ├── report/ Report, ReportCase, ReportEvidence, ReportReason, ReportTargetType, ReportStatus
    ├── sanction/ Warning, Ban, WarningStatus, BanStatus
    ├── appeal/ Appeal, AppealEvidence, AppealStatus, AppealConclusion
    └── system/ Proposal, Banner, BannerDismissal, ProposalStatus, BannerStatus
```

**Các lớp phối hợp theo luồng.** `report` có tiếp nhận/gom vụ, claim, kết luận và duyệt hệ thống. `sanction` áp và hết hạn cảnh cáo/ban. `appeal` có tiếp nhận, claim và đảo biện pháp với giao dịch do `AppealDecisionService` điều phối. `system` quản lý vai trò, banner, cấu hình và audit. `ReportCaseRepository` và `AppealRepository` quản lý bằng chứng thuộc vòng đời của vụ hoặc khiếu nại.

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

#### 5.15.1 `report` — báo cáo, hàng chờ, duyệt bài chờ

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Người dùng báo cáo (SCR-M08-01) — phải đăng nhập (DEC-072) | `POST /api/v1/reports` (multipart: đối tượng, lý do, mô tả, tối đa 3 ảnh 5MB) |
| Hàng chờ và chi tiết vụ (SCR-M08-02/03/04) | `GET /` (theo ưu tiên), `GET /{caseId}` (kèm lịch sử vụ cũ của cùng đối tượng, chỉ số báo cáo sai), `POST /{caseId}/claim`, `POST /{caseId}/conclude` |
| Hàng chờ duyệt bài của hệ thống (SCR-M03-05): bài PENDING điểm nghi ngờ hoặc AI lỗi | `GET /`, `POST /{postId}/claim`, `POST /{postId}/approve`, `POST /{postId}/reject` (kèm tùy chọn cảnh cáo) |
| Tạo báo cáo, gom vụ (DEC-073, DEC-076) | `long submit(reporterId, ReportTarget target, ReportReason reason, String description, List<MultipartFile> evidences)` — lý do OTHER bắt buộc mô tả; kiểm đối tượng tồn tại và xem được qua `PostQueryService`, `CommentService`, `UserQueryService` hoặc `GroupQueryService`; gom vào vụ OPEN cùng đối tượng, không có thì mở vụ mới |
| Hàng chờ (DEC-075) | `CursorPage<CaseRow> queue(modId, filter, cursor)` — ưu tiên = mức nặng cao nhất của các lý do + số báo cáo × 2; vụ người khác đang giữ (chưa quá 30 phút) hiện là đang xử lý<br>`void claim(modId, caseId)` |
| Kết luận vụ — một giao dịch gồm mọi biện pháp | `void conclude(modId, caseId, CaseDecision d)` — `d`: kết luận (ACTION_TAKEN/DISMISSED), lý do, ẩn nội dung (PostModerationService), khóa/ẩn nhóm (`GroupService`), cảnh cáo hoặc ban (SanctionService); ghi audit và trả kết luận cùng các biện pháp trực tiếp |
| Duyệt bài chờ | `CursorPage<PostRef> queue(cursor)`, `void claim(modId, postId)`, `void approve(modId, postId)`, `void reject(modId, postId, String reason, WarningDraft optionalWarning)` — gọi `PostModerationService.concludeSystemReview`; cảnh cáo nhánh B khi điểm 0.5–0.9 do Mod quyết (DEC-098) |
| Xử lý kết quả AI do workflow truyền vào | `applyPostScan(result)` — điểm ≥ 0.9: AI tự cảnh cáo (nhánh B, DEC-078, DEC-098)<br>`applyCommentScan(result)` — mở vụ báo cáo do AI tạo (`reports.is_ai_created`, DEC-077) |
| Chỉ số tham khảo về báo cáo sai (DEC-082), không tự phạt | `double targetConcentration(reporterId)` — trên các báo cáo đã xử lý 90 ngày gần nhất |

#### 5.15.2 `sanction` — cảnh cáo và ban

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Hằng số và quy tắc tính mức, **viết cứng** (DEC-090) | `WarningLevel levelFor(int activeWarnings)` — 1–2 LIGHT, 3–4 MEDIUM, 5–6 HEAVY<br>`Duration probationFor(WarningLevel)` — 7/10/15 ngày (DEC-079)<br>`BanTerm nextBanTerm(int previousBans)` — 30 ngày → 90 ngày → vĩnh viễn (DEC-080) |
| Áp biện pháp, luôn ghi audit và cập nhật trạng thái hạn chế ở `user` | `long warn(actorId, userId, String reason, Long caseId, ContentKind kind, Long contentId)` — vi phạm khi đang HEAVY → chuyển thành ban (DEC-080); gọi `AccountService.applyWarningStatus`; trả biện pháp đã áp<br>`long warnByAi(userId, ContentKind kind, long contentId, ModerationResult score)`<br>`void removeAiWarning(modId, warningId)`<br>`long ban(actorId, userId, Long caseId, String reason)` — thời hạn tự leo thang<br>`long banPermanently(actorId, userId, Long caseId, String reason)`<br>`void unban(actorId, userId, String reason)`<br>Khi ban: `AccountService.changeStatus(BANNED)`, thu hồi vai trò Mod nếu có (REVOKE_MOD_ON_BAN); trả dữ kiện ban<br>`void overturn(warningId \| banId)` — dùng khi khiếu nại được chấp nhận (DEC-089) |
| Mỗi giờ | `expireProbations()` — hết thời hạn thử thách → cập nhật trạng thái cảnh cáo theo FR-M08, gọi `AccountService.applyWarningStatus`<br>`expireTemporaryBans()` — ban tạm hết hạn → EXPIRED, `AccountService.changeStatus(ACTIVE)` |

#### 5.15.3 `appeal` — khiếu nại

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Người bị xử lý (kể cả tài khoản BANNED — DEC-085) | `POST /api/v1/appeals` (multipart: mã biện pháp, giải thích, tối đa 3 ảnh), `GET /api/v1/appeals`, `GET /api/v1/appeals/{id}` (SCR-M09-01/02) |
| SCR-M09-03/04 | `GET /`, `GET /{id}` (kèm chi tiết biện pháp gốc, nhật ký AI liên quan), `POST /{id}/claim`, `POST /{id}/conclude` |
| Hạn khiếu nại (DEC-086, DEC-115) | `Instant deadlineFor(AppealType type, Instant actionAt, Duration actionDuration)` — cảnh cáo: hết thời hạn thử thách; ban tạm: hết thời hạn ban; ban vĩnh viễn: 90 ngày; gỡ bài: 30 ngày |
| Nộp khiếu nại | `long submit(appellantId, AppealTarget target, String explanation, List<MultipartFile> evidences)` — mỗi biện pháp khiếu nại một lần (DEC-087); chỉ bài, không bình luận (DEC-115) |
| Hàng chờ riêng (DEC-088) | `CursorPage<AppealRow> queue(modId, cursor)` — thứ tự Ban > Cảnh cáo > Gỡ bài, cùng loại thì đến trước xét trước; **ẩn khiếu nại về biện pháp do chính Mod đó làm**; nếu Mod duy nhất là người ra biện pháp → chuyển Admin<br>`void claim(modId, appealId)` |
| Kết luận và đảo ngược (DEC-089, DEC-115) | `void conclude(modId, appealId, boolean accept, String reason)` — chấp nhận ban: `AccountService.changeStatus(ACTIVE)`, ban OVERTURNED; chấp nhận cảnh cáo: OVERTURNED, giảm số cảnh cáo; chấp nhận gỡ bài: `PostModerationService.restoreAfterAppeal` và đảo các cảnh cáo/ban đi kèm; trả kết luận và dữ kiện hoàn điểm |

#### 5.15.4 `system` — phân quyền, cấu hình, banner, nhật ký

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| SCR-M10-01/02 | `GET /?query=&role=&status=&page=`, `GET /{id}`, `POST /{id}/proposals` (đề xuất Mod/Admin), `POST /{id}/demote`, `POST /{id}/revoke-admin` |
| Người được đề xuất, tự từ chức (SCR-M10-03) | `POST /api/v1/me/proposals/{id}/accept`, `.../decline`, `POST /api/v1/me/resign` |
| SCR-M10-04 | `GET /`, `PUT /{switchName}` |
| Banner toàn trang (SCR-SHARED-02, SCR-M10-05) | `GET /api/v1/banners/current`, `POST /api/v1/banners/{id}/dismiss`; `PUT /api/v1/admin/banner`, `DELETE /api/v1/admin/banner` |
| Nhật ký (SCR-M08-06, SCR-M10-06) | `GET /api/v1/mod/logs?actor=&page=`, `GET /api/v1/admin/logs?page=` |
| Đề xuất và giáng (DEC-091) | `long propose(adminId, nomineeId, ProposalType type)` — trả đề xuất mới<br>`void accept(userId, proposalId)` / `decline(...)` → `AccountService.changeRole`<br>`void demote(adminId, userId)` — trực tiếp, không cần đồng ý, không khiếu nại<br>`void resign(userId)`; root admin (DEC-007) không bị giáng |
| Công tắc hệ thống | `void change(adminId, ConfigSwitchName name, SwitchStatus status)` → `FeatureSwitchService.set` + admin log CHANGE_SWITCH |
| Một banner đang hiện | `void set(adminId, String content)` (≤ 200 ký tự), `void edit(...)`, `void remove(...)`, `void dismiss(userId, bannerId)`; đổi banner → `SseService.broadcast("banner.changed")` |
| Quyền xem nhật ký (DEC-081, DEC-094) | `PageResponse<LogRow> moderationLogs(viewer, filter, page)` — Mod chỉ thấy của mình (ngoại lệ: khi đang xét khiếu nại liên quan); Admin thấy tất cả<br>`PageResponse<LogRow> adminLogs(adminId, page)` |
| Khi khởi động: chưa có tài khoản root thì tạo từ biến môi trường (DEC-007) | `run(ApplicationArguments)` |

Mã lỗi `AdministrationErrorCode`: `CASE_HELD_BY_OTHER`, `CASE_ALREADY_CONCLUDED`, `REPORT_TARGET_INVALID`,
`APPEAL_WINDOW_EXPIRED`, `APPEAL_ALREADY_SUBMITTED`, `APPEAL_OWN_ACTION`, `PROPOSAL_NOT_PENDING`,
`ROOT_ADMIN_PROTECTED`.

### 5.16 Module `discovery` — Khám phá (tầng 7)

**Mục đích.** Mọi thứ "tìm và xem": tìm kiếm (ngữ nghĩa bằng pgvector, full-text khi AI tắt), gợi ý khi gõ, bảng tin
4 tab, Trending Bài/Chủ đề/Tag, gợi ý @mention (ADR-001 §2.3). Module chỉ **đọc** (trừ 3 bảng điểm trending của
chính nó); không ai phụ thuộc vào nó.
**Nguồn BA:** M06, M14, Trending của M05, gợi ý @mention của M01.
**Phụ thuộc:** `common`, `user`, `ai`, `topic`, `post`, `interaction`, `group`.

**Bảng sở hữu:** `post_trending_stats` (PostTrendingStat), `topic_trending_stats` (TopicTrendingStat),
`tag_trending_stats` (TagTrendingStat); lớp dẫn xuất `PostSearchStat` (không có bảng — điểm xếp hạng lúc truy vấn).

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.discovery/
├── controller/    SearchController, FeedController, TrendingController, MentionSuggestController và DTO HTTP
├── service/
│   ├── interfaces/
│   │   ├── SearchService.java [interface]
│   │   ├── EntitySuggestService.java [interface]
│   │   ├── FeedService.java [interface]
│   │   ├── TrendingService.java [interface]
│   │   └── MentionSuggestService.java [interface]
│   ├── impl/
│   │   ├── SearchServiceImpl.java [class]
│   │   ├── EntitySuggestServiceImpl.java [class]
│   │   ├── FeedServiceImpl.java [class]
│   │   ├── TrendingServiceImpl.java [class]
│   │   └── MentionSuggestServiceImpl.java [class]
│   ├── TrendingCalculator
│   ├── PostCardAssembler
│   ├── DiscoveryLimits
│   └── TrendingJob
├── repository/
│   ├── interfaces/
│   │   ├── PostTrendingStatRepository.java [interface]
│   │   ├── TopicTrendingStatRepository.java [interface]
│   │   ├── TagTrendingStatRepository.java [interface]
│   │   ├── SearchReadRepository.java [interface] (đề xuất §5.6)
│   │   ├── FeedReadRepository.java [interface] (đề xuất §5.6)
│   │   └── TrendingReadRepository.java [interface] (đề xuất §5.6)
│   ├── impl/
│   │   ├── PostTrendingStatRepositoryImpl.java [class]
│   │   ├── TopicTrendingStatRepositoryImpl.java [class]
│   │   ├── TagTrendingStatRepositoryImpl.java [class]
│   │   ├── SearchReadRepositoryImpl.java [class] (đề xuất §5.6)
│   │   ├── FeedReadRepositoryImpl.java [class] (đề xuất §5.6)
│   │   └── TrendingReadRepositoryImpl.java [class] (đề xuất §5.6)
│   └── PostSearchStat
└── entity/        PostTrendingStat, TopicTrendingStat, TagTrendingStat
```

**Các lớp phối hợp theo luồng.** `SearchService` xử lý tìm kiếm, xếp hạng và fallback; `EntitySuggestService` và `MentionSuggestService` xử lý hai luồng gợi ý có quy tắc khác nhau. `FeedService` và `TrendingService` triển khai tab đọc. `TrendingJob` gọi service để tính lại số liệu. Repository SQL chỉ đọc xuyên owner ở cây phụ thuộc phê duyệt §5.6.

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| SCR-M06-01/02 | `GET /posts?q=&topic=&tag=&time=&following=&sort=&cursor=` (chỉ khi bấm tìm — DEC-054), `GET /suggest?q=` (gõ tới đâu gợi ý tới đó, debounce 300ms ở frontend — DEC-058), `GET /entities?q=` (Người dùng/Tag/Chủ đề/Nhóm bổ sung, tối đa 3 mỗi loại — DEC-060) |
| Trang chủ SCR-M14-01 | `GET /?tab=following\|group\|newest&cursor=` (20 bài/lần), `GET /new-count?tab=&since=` (banner "có bài mới" — polling, QA-239). Guest chỉ xem Newest và Trending (DEC-126) |
| Tab Trending 3 nhánh | `GET /posts?cursor=`, `GET /topics`, `GET /tags` |
| Ô gợi ý khi gõ "@" | `GET /api/v1/mention-suggestions?q=&groupId=&postId=` → tối đa 5 người (DEC-020) |
| Tìm bài (DEC-053..057, DEC-062..064) | `CursorPage<PostCardView> searchPosts(String q, SearchFilter f, Long viewerId, String cursor)` — AI_SEARCH bật: `AiService.embed(q)` → lấy ứng viên theo cosine → điểm cuối = 0.8 × độ liên quan + 0.2 × tương tác; AI tắt hoặc lỗi: full-text `unaccent`; lọc bài nhóm riêng tư theo thành viên; bài của người đang HEAVY nhân 0.5 (DEC-079); 15 kết quả/lần, tối đa 120; giới hạn tần suất (Guest 30/10, User 45/20 mỗi phút — DEC-063) |
| Gợi ý tiền tố bằng `pg_trgm` | `SuggestResult suggest(String prefix)` — người dùng, Tag (đang hoạt động), Chủ đề, nhóm công khai (nhóm riêng tư không hiện — DEC-110) |
| Bảng tin 4 tab (DEC-125) | `CursorPage<PostCardView> following(viewerId, cursor)` — người và Chủ đề đang theo dõi (InteractionQueryService)<br>`CursorPage<PostCardView> groups(viewerId, cursor)` — các nhóm đã tham gia (GroupQueryService)<br>`CursorPage<PostCardView> newest(viewerId, cursor)` — toàn trang, **không** gồm bài nhóm<br>`long countNewSince(tab, viewerId, Instant since)` |
| Đọc bảng điểm đã tính | `CursorPage<PostCardView> posts(viewerId, cursor)`, `List<TrendingTopicView> topics()`, `List<TrendingTagView> tags()` — chỉ mục điểm > 0; hòa điểm xếp theo số bài mới rồi theo tên (DEC-145) |
| Công thức thuần (dễ test) | `double postScore(PostActivity a, Instant now)` — trọng số `0.5^(tuổi/7 ngày)`, bỏ bài quá 28 ngày (DEC-124)<br>`int topicOrTagScore(WindowActivity a)` — trong 7 ngày trượt: bài mới 1, upvote bài 2, bình luận 1, bookmark 1; tương tác đã rút không tính (DEC-145) |
| 15 phút/lần — mọi tương tác vào điểm trong ≤ 30 phút (DEC-145) | `recompute()` — ghi lại 3 bảng `*_trending_stats` |
| Thứ tự ưu tiên (DEC-020) | `List<UserSummary> suggest(String q, long viewerId, MentionContext ctx)` — trong nhóm: đang theo dõi > cùng nhóm > toàn trang; ngoài nhóm: đang theo dõi > có nhóm chung > toàn trang; tìm trên display_name và username |
| Dựng thẻ bài cho mọi danh sách: ghép tác giả (UserQueryService — ẩn nếu ẩn danh), Chủ đề/Tag (ClassificationService), số upvote/bình luận, đã lưu chưa (InteractionQueryService) | `List<PostCardView> assemble(List<PostRow> rows, Long viewerId)` |
| Hằng số: 15/120 kết quả, 20 bài/lần, quy tắc giới hạn tần suất | — |

### 5.17 Module `statistics` — Thống kê (tầng 7)

**Mục đích.** Hai phần cho hai nhóm người dùng (ADR-001): `reward` — điểm, huy hiệu, Ngôi sao tuần, bảng xếp hạng
(mọi người xem; chịu cờ GAMIFICATION_ENABLED); `dashboard` — 3 trang thống kê chỉ ADMIN xem.
**Nguồn BA:** M12, M15. **Phụ thuộc:** `common`, `user`, `post`. `workflow` gọi `PointsService`, `BadgeService` hoặc `LeaderboardService`.

**Bảng sở hữu:** `badges` (Badge), `earned_badges` (EarnedBadge), `earned_titles` (EarnedTitle), `leaderboards`
(Leaderboard), `leaderboard_entries` (LeaderboardEntry). Lớp dẫn xuất (không bảng): `UserStat`, `PostStat`,
`CommentStat`, `ReportStat`, `WarningStat`, `BanStat`, `AppealStat`, `TopicSuggestionStat`.
**Kiểu liệt kê:** `LeaderboardPeriod` (reward); `UserStatGroup`, `GradeLevelGroup`, `WarningLevelGroup`,
`PostStateGroup`, `ReportStatGroup`, `AppealResultGroup` (dashboard).

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.statistics/
├── controller/
│   ├── reward/ LeaderboardController, UserRewardController
│   └── dashboard/ AdminStatsController
├── service/
│   ├── interfaces/
│   │   ├── reward/
│   │   │   ├── PointsService.java [interface]
│   │   │   ├── BadgeService.java [interface]
│   │   │   └── LeaderboardService.java [interface]
│   │   └── dashboard/
│   │       └── DashboardService.java [interface]
│   ├── impl/
│   │   ├── reward/
│   │   │   ├── PointsServiceImpl.java [class]
│   │   │   ├── BadgeServiceImpl.java [class]
│   │   │   └── LeaderboardServiceImpl.java [class]
│   │   └── dashboard/
│   │       └── DashboardServiceImpl.java [class]
│   ├── reward/
│   │   └── PointRules
│   └── dashboard/
│       ├── UserStats
│       ├── ContentStats
│       └── ModerationStats
├── repository/
│   ├── interfaces/
│   │   ├── reward/
│   │   │   ├── BadgeRepository.java [interface]
│   │   │   ├── EarnedBadgeRepository.java [interface]
│   │   │   ├── EarnedTitleRepository.java [interface]
│   │   │   ├── LeaderboardRepository.java [interface]
│   │   │   └── LeaderboardReadRepository.java [interface] (đề xuất §5.6)
│   │   └── dashboard/
│   │       └── DashboardReadRepository.java [interface] (đề xuất §5.6)
│   ├── impl/
│   │   ├── reward/
│   │   │   ├── BadgeRepositoryImpl.java [class]
│   │   │   ├── EarnedBadgeRepositoryImpl.java [class]
│   │   │   ├── EarnedTitleRepositoryImpl.java [class]
│   │   │   ├── LeaderboardRepositoryImpl.java [class]
│   │   │   └── LeaderboardReadRepositoryImpl.java [class] (đề xuất §5.6)
│   │   └── dashboard/
│   │       └── DashboardReadRepositoryImpl.java [class] (đề xuất §5.6)
│   └── dashboard/
│       └── Projection theo Phụ lục A
└── entity/
    ├── reward/ Badge, EarnedBadge, EarnedTitle, Leaderboard, LeaderboardEntry, LeaderboardPeriod
    └── dashboard/ UserStatGroup, GradeLevelGroup, WarningLevelGroup, PostStateGroup, ReportStatGroup, AppealResultGroup
```

**Các lớp phối hợp theo luồng.** `reward` có service cập nhật điểm, nghiệp vụ huy hiệu, đọc và chốt bảng xếp hạng, và job chu kỳ. `dashboard` có service tổng hợp ba trang ADMIN và các projection đọc, gồm tỷ lệ Topic gợi ý được giữ. Các truy vấn xuyên owner vẫn theo §5.6.

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Hằng điểm (DEC-116) | `POST_UPVOTE = 2`, `COMMENT_UPVOTE = 1`, `int pointsFor(ContentKind kind, int upvotes)` |
| Điểm theo DEC-113/115/116/241 | `PointsService` dùng `AccountService` cập nhật điểm. Workflow gọi khi thêm/rút upvote, bình luận tự xóa, bài hết hạn khôi phục, nội dung bị gỡ do vi phạm trực tiếp hoặc khiếu nại đủ điều kiện hoàn điểm. Bình luận do AI ẩn từ 0.9 trừ ngay. Mức 0.5 đến dưới 0.9 chỉ trừ nếu kết luận giữ ẩn vì vi phạm. Kiểm điều kiện trừ/hoàn qua `PostModerationService` cùng giao dịch. |
| 5 mốc 25/100/300/600/1000 điểm, vĩnh viễn, không thu hồi (DEC-114) | `void checkThresholds(long userId, int totalPoints)` — đạt mốc mới → ghi `earned_badges` và trả huy hiệu mới<br>`List<EarnedBadgeView> badgesOf(userId)` (hiện ngày đạt) |
| Đọc bảng xếp hạng | `LeaderboardView get(LeaderboardPeriod period, GradeLevel grade)` — đồng hạng cùng số, người sau nhảy số (DEC-123) |
| Một job, 60 phút/lần (DEC-121) | `run()` làm mới All-time và chốt kỳ tuần/tháng vừa kết thúc. Trao Ngôi sao tuần theo điểm chu kỳ và đồng hạng tại hạng cắt. Khi hiển thị, ẩn người hiện HEAVY, BANNED hoặc DEACTIVATED và giữ hạng đã chốt của người còn lại (DEC-242/243). |
| SCR-M12-01 | `GET /api/v1/leaderboards?period=week\|month\|all&grade=10\|11\|12` |
| Khối điểm/huy hiệu trên hồ sơ (DEC-028) | `GET /api/v1/users/{username}/rewards` |
| 3 trang thống kê, tính khi mở trang (QA-241–QA-247), bộ lọc Hôm nay/7/30 ngày/Toàn thời gian theo giờ VN | `UserStats userStats(StatPeriod p)` — theo trạng thái, xu hướng đăng ký, vai trò, khối lớp, mức cảnh cáo<br>`ContentStats contentStats(StatPeriod p)` — bài theo trạng thái, xu hướng tạo bài, phân bố Chủ đề, xu hướng bình luận<br>`ModerationStats moderationStats(StatPeriod p)` — báo cáo theo trạng thái/lý do, cảnh cáo, ban/gỡ ban, khiếu nại theo loại/kết quả |
| SCR-M15-01/02/03 | `GET /users?range=`, `GET /content?range=`, `GET /moderation?range=` |

### 5.18 Module `notification` — Thông báo (tầng 7 theo ADR-001)

**Mục đích.** Lưu thông báo in-app khi workflow gọi trực tiếp (lưu DB là nguồn sự thật, đẩy SSE là best-effort —
DEC-069), email giới hạn qua hàng đợi (DEC-065, DEC-068), gộp upvote 5 phút (DEC-066), tắt thông báo theo bài / theo
cuộc trò chuyện / toàn bộ chat (DEC-070). Không giới hạn lưu trữ (DEC-071).
**Nguồn BA:** M07 (trừ Follow). Workflow gọi `NotificationService`, `UpvoteBatchService`, `MuteService` hoặc `EmailQueueService` theo §5.19.

**Bảng sở hữu:** `notifications` (Notification), `notification_emails` (NotificationEmail),
`notification_settings` (NotificationSetting), `muted_posts` (MutedPost), `muted_conversations`
(MutedConversation), `counted_upvoters` (CountedUpvoter).
**Kiểu liệt kê (nội bộ):** `NotificationEventType` (32 loại), `EmailEventType` (6 loại), `EmailStatus`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
com.ishare.notification/
├── controller/    NotificationController, MuteController và DTO HTTP
├── service/
│   ├── interfaces/
│   │   ├── NotificationService.java [interface]
│   │   ├── NotificationQueryService.java [interface]
│   │   ├── UpvoteBatchService.java [interface]
│   │   ├── MuteService.java [interface]
│   │   └── EmailQueueService.java [interface]
│   ├── impl/
│   │   ├── NotificationServiceImpl.java [class]
│   │   ├── NotificationQueryServiceImpl.java [class]
│   │   ├── UpvoteBatchServiceImpl.java [class]
│   │   ├── MuteServiceImpl.java [class]
│   │   └── EmailQueueServiceImpl.java [class]
│   ├── EmailTemplates
│   └── EmailQueueJob
├── repository/
│   ├── interfaces/
│   │   ├── NotificationRepository.java [interface]
│   │   ├── NotificationEmailRepository.java [interface]
│   │   ├── NotificationSettingRepository.java [interface]
│   │   ├── MutedPostRepository.java [interface]
│   │   ├── MutedConversationRepository.java [interface]
│   │   └── CountedUpvoterRepository.java [interface]
│   └── impl/
│       ├── NotificationRepositoryImpl.java [class]
│       ├── NotificationEmailRepositoryImpl.java [class]
│       ├── NotificationSettingRepositoryImpl.java [class]
│       ├── MutedPostRepositoryImpl.java [class]
│       ├── MutedConversationRepositoryImpl.java [class]
│       └── CountedUpvoterRepositoryImpl.java [class]
└── entity/        Notification, NotificationEmail, NotificationSetting, MutedPost, MutedConversation, CountedUpvoter, NotificationEventType, EmailEventType, EmailStatus
```

**Các lớp phối hợp theo luồng.** `NotificationService` lưu và đọc trạng thái thông báo, `NotificationQueryService` dựng danh sách hiển thị. `UpvoteBatchService` xử lý cửa sổ 5 phút. `MuteService` kiểm trải nghiệm thông báo. `EmailQueueService` và job quản lý retry. Workflow truyền dữ kiện nghiệp vụ đã kiểm quyền. Chỉ đẩy SSE sau commit.

**Thông báo theo kết quả nghiệp vụ**

| Kết quả nghiệp vụ | Loại thông báo | Email |
|---|---|---|
| Đã đổi/đặt lại mật khẩu hoặc liên kết Google | PASSWORD_CHANGED, GOOGLE_LINKED | Có |
| Đến mốc cảnh báo trước khi tự xóa tài khoản | — (không đăng nhập được) | DELETION_WARNING |
| Theo dõi người dùng lần đầu đủ điều kiện | NEW_FOLLOWER tối đa một lần cho mỗi cặp theo dõi người dùng (DEC-215). | — |
| Bài vừa đăng | POST_PUBLISHED (tác giả); FOLLOWED_USER_NEW_POST chỉ khi đủ điều kiện DEC-215 và người nhận có quyền xem. | — |
| Bài bị từ chối hoặc poll kết thúc | POST_REJECTED, POLL_ENDED. Bài bị AI từ chối kèm cảnh cáo AI chỉ có một thông báo gộp (DEC-198). | — |
| Bình luận hoặc trả lời mới | NEW_COMMENT, REPLY — bỏ qua nếu người nhận tắt thông báo bài | — |
| Bình luận vừa bị AI ẩn | COMMENT_HIDDEN nếu bình luận vừa bị AI ẩn (DEC-180). | — |
| Người dùng mới được nhắc | MENTION — luôn gửi | — |
| Thêm/rút lượt upvote | POST_UPVOTED, COMMENT_UPVOTED — gộp trong 5 phút, chỉ lượt thêm đủ điều kiện (DEC-216). | — |
| Gỡ nội dung, áp cảnh cáo hoặc kết luận vụ | POST_HIDDEN, COMMENT_HIDDEN, WARNING_ISSUED, REPORT_RESULT | — |
| Ban hoặc gỡ ban | BANNED, UNBANNED. Dùng kết quả của `SanctionService` hoặc service xử lý lệnh tương ứng. | Có |
| Kết luận khiếu nại | BAN_/POST_/WARNING_APPEAL_CONCLUDED | Chỉ khiếu nại ban |
| Đề xuất vai trò | MOD_PROPOSAL, ADMIN_PROPOSAL | — |
| Mời, yêu cầu tham gia, chấp nhận, bổ nhiệm, kick, chuyển Owner, gỡ nội dung nhóm | GROUP_INVITED … GROUP_CONTENT_REMOVED | — |
| Vừa đạt huy hiệu hoặc được trao Ngôi sao tuần | BADGE_EARNED, WEEKLY_STAR_EARNED. | — |
| Tin nhắn chat vừa được lưu | Không tạo dòng `notifications`; đẩy SSE `notification.chat` (popup + số chưa đọc ở biểu tượng Tin nhắn) nếu không tắt | — |

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Chuông và trang Thông báo (SCR-M07-01/02) | `GET /?cursor=`, `GET /unread-count`, `POST /{id}/read`, `POST /read-all` |
| Tắt thông báo | `PUT\|DELETE /api/v1/posts/{id}/mute`, `PUT\|DELETE /api/v1/conversations/{id}/mute`, `PUT /api/v1/me/notification-settings` (tắt toàn bộ chat) |
| Tạo và đẩy qua `NotificationService` | `void notify(long recipientId, NotificationEventType type, NotificationRefs refs)` — lưu, sau commit đẩy `"notification.created"` và `"notification.unread-count"` qua `SseService`<br>`void markRead(userId, id)`, `void markAllRead(userId)` |
| Danh sách để hiển thị: ghép tên người, tiêu đề bài, tên nhóm (gọi API theo lô) | `CursorPage<NotificationView> list(userId, cursor)`, `long unreadCount(userId)` |
| Gộp upvote (DEC-066): trong 5 phút từ thông báo gần nhất của cùng nội dung thì cập nhật dòng cũ ("A và N người khác"), ghi người upvote vào `counted_upvoters`; một người thì hiện tên | `void onUpvote(UpvoteToggled e)` |
| DEC-070 | `void mutePost/unmutePost(userId, postId)`, `void muteConversation/unmute(...)`, `void setAllChatMuted(userId, boolean)`, `boolean isPostMuted(userId, postId)`, `boolean isChatMuted(userId, conversationId)` |
| Xếp email vào hàng đợi (không gửi trực tiếp) | `void enqueue(long recipientId, EmailEventType type, String appealLink)` |
| Mỗi phút (DEC-068) | `sendPending()` — gửi qua `SmtpMailGateway`, tăng `retry_count` khi lỗi, quá số lần thì STOPPED |
| Nội dung tiếng Việt từng loại email; email ban kèm link thẳng tới `/appeal` (DEC-085) | `MailContent render(EmailEventType type, UserSummary user, String appealLink)` |

### 5.19 Điều phối các luồng liên module bằng lời gọi trực tiếp

```text
com.ishare.workflow/
├── controller/  AccountWorkflowController, TopicWorkflowController, ContentWorkflowController,
│                 GroupWorkflowController, InteractionWorkflowController, ChatWorkflowController,
│                 ModerationWorkflowController
└── service/
    ├── interfaces/
    │   ├── AccountWorkflowService.java [interface]
    │   ├── TopicWorkflowService.java [interface]
    │   ├── ContentWorkflowService.java [interface]
    │   ├── GroupWorkflowService.java [interface]
    │   ├── InteractionWorkflowService.java [interface]
    │   ├── ChatWorkflowService.java [interface]
    │   ├── ModerationWorkflowService.java [interface]
    │   └── RewardWorkflowService.java [interface]
    └── impl/
        ├── AccountWorkflowServiceImpl.java [class]
        ├── TopicWorkflowServiceImpl.java [class]
        ├── ContentWorkflowServiceImpl.java [class]
        ├── GroupWorkflowServiceImpl.java [class]
        ├── InteractionWorkflowServiceImpl.java [class]
        ├── ChatWorkflowServiceImpl.java [class]
        ├── ModerationWorkflowServiceImpl.java [class]
        └── RewardWorkflowServiceImpl.java [class]
```

Controller trong `workflow` đăng ký các lệnh bên dưới qua cùng URL tại §6. Endpoint đọc và lệnh nội bộ vẫn ở controller nghiệp vụ. Một method/path chỉ có một handler. Job dùng cùng service điều phối. Workflow inject trực tiếp các interface service ở bảng này. Spring sử dụng bean triển khai tương ứng. Chỉ thêm record kết quả khi bước tiếp theo cần nhiều giá trị đi cùng nhau. Có thể gom các lớp điều phối cùng trách nhiệm khi triển khai.

| Luồng | Điểm vào | Thứ tự gọi các service theo thao tác |
|---|---|---|
| Account | Google, đổi/đặt lại mật khẩu, tự vô hiệu hóa, job cảnh báo/xóa | Gọi `AuthService`, `PasswordService` hoặc `AccountService` theo lệnh. Gọi `OwnerSuccessionService` khi tài khoản mất điều kiện Owner. Gọi `NotificationService` và `EmailQueueService` khi có kết quả cần báo. |
| Topic | Gộp hoặc xóa Chủ đề | `TopicCatalogService` → `FollowService` chuyển hoặc xóa lượt theo dõi, cùng giao dịch. |
| Content | Gửi, duyệt và quét bài, bình luận/mention, upvote/rút, xóa nội dung, poll hết hạn | Gọi `PostService`, `PostScanService`, `CommentService`, `CommentScanService`, `UpvoteService` hoặc `PollService` theo lệnh. Nếu kết quả AI yêu cầu, gọi `AiFindingsService`. Nếu có thay đổi điểm, gọi `PointsService` và `BadgeService` khi cần. Gọi `NotificationService` hoặc `UpvoteBatchService` theo kết quả. Tạo embedding qua `PostEmbeddingService` sau commit. |
| Group | Mời, xin tham gia, duyệt, bổ nhiệm, kick, chuyển Owner, gỡ nội dung | Gọi `JoinService`, `MembershipService` hoặc `GroupQueueService`. `GroupQueueService` gọi `PostModerationService` để xử lý bài. Gọi `NotificationService` khi kết quả cần báo theo FR-M11/M07. Với bài vừa xuất bản, xử lý thông báo/embedding theo luồng Content. |
| Interaction | Theo dõi người dùng | `FollowService` → `NotificationService` gửi một lần cho mỗi cặp theo DEC-215. |
| Chat | Gửi tin nhắn | `MessageService` kiểm thành viên và lưu tin. Sau commit, `ChatRealtime` đẩy vào cuộc trò chuyện. `MuteService` kiểm thiết lập, rồi `NotificationService` đẩy popup/số chưa đọc nếu đủ điều kiện. |
| Moderation | Duyệt, kết luận vụ, cảnh cáo/ban/gỡ ban, khiếu nại và đề xuất vai trò | Gọi `SystemReviewService`, `CaseResolutionService`, `SanctionService`, `AppealDecisionService` hoặc `RoleService` theo lệnh. Từ kết quả, gọi `OwnerSuccessionService`, `PointsService`, `NotificationService` và `EmailQueueService` khi cần. Đây là luồng gửi thông báo ban/gỡ ban. |
| Reward | Chốt bảng xếp hạng và trao Ngôi sao tuần | `LeaderboardService` chốt kỳ và trả danh sách vừa được trao danh hiệu → `NotificationService` lưu thông báo. Hai module vẫn ở tầng 7. |

### 5.20 Job định kỳ

Một instance nên không cần khóa phân tán. Mốc giờ trong cron tính theo giờ VN (`zone = "Asia/Ho_Chi_Minh"`).

| Job | Vị trí | Lịch | Việc |
|---|---|---|---|
| `SseService.heartbeat` | common | 25 giây | Giữ kết nối SSE |
| `AccountLifecycleJob` | workflow | hằng ngày 02:00 | DEACTIVATED quá 14 ngày → DELETED; cảnh báo sắp xóa |
| `PostPurgeJob` | workflow | hằng ngày 02:30 | Xóa hẳn bài xóa mềm quá 7 ngày |
| `PollCloseJob` | workflow | 1 phút | Đóng bình chọn hết hạn |
| `PendingScanJob` | workflow | Theo nhịp xử lý nội bộ | Gọi `PostScanService` với bài PENDING chưa vào hàng duyệt để khôi phục luồng quét bị gián đoạn. |
| `EmbeddingRetryJob` | post | 10 phút | Tính lại embedding còn thiếu |
| `SanctionExpiryJob` | workflow | 1 giờ | Hết thử thách cảnh cáo; hết ban tạm |
| `TrendingJob` | discovery | 15 phút | Tính lại Trending Bài/Chủ đề/Tag |
| `LeaderboardJob` | workflow | 60 phút | Bảng xếp hạng; chốt tuần/tháng; Ngôi sao tuần |
| `EmailQueueJob` | notification | 1 phút | Gửi email trong hàng đợi |

### 5.21 Migration cơ sở dữ liệu

| Tệp | Nội dung |
|---|---|
| `V1__init_schema.sql` | Extension `vector`, `pg_trgm`, `unaccent`; 65 bảng sinh nguyên văn từ DB-SYS mục 6.1 (cột, kiểu, NOT NULL, UNIQUE, khóa chính); 137 khóa ngoại thêm ở cuối bằng `ALTER TABLE` (không phụ thuộc thứ tự tạo bảng). Có thể sinh lại bằng script đọc bảng 6.1 |
| `V2__seed_reference_data.sql` (dự kiến) | 9 dòng `config_switches` (đề xuất mặc định: AI và 3 cờ tính năng bật; bảo trì và tạm dừng đăng ký tắt); 5 huy hiệu (`badges`: 25/100/300/600/1000 — DEC-114 bảng tên ở M12); 11 Chủ đề ban đầu (DEC-048); phiên bản chính sách đầu tiên |
| Migration chỉ mục | Chỉ mục phục vụ truy vấn (DB-SYS chưa có): HNSW trên `posts.embedding` (DEC-095); trigram trên `users.display_name`, `users.username`, `tags.name`, `topics.name`, `groups.name`; full-text tiếng Việt không dấu trên tiêu đề + nội dung bài (DEC-057, cần hàm `immutable_unaccent`); chỉ mục cho hàng chờ, bảng tin, thông báo. **Danh sách chi tiết chốt khi viết truy vấn** |

### 5.22 Cấu hình (`application.yml`)

| Khóa | Giá trị mặc định / nguồn | Ghi chú |
|---|---|---|
| `spring.threads.virtual.enabled` | `true` | Java 21 virtual threads |
| `spring.datasource.*` | biến `ISHARE_DB_URL/USER/PASSWORD` | |
| `spring.jpa.open-in-view` | `false` | |
| `spring.jpa.hibernate.ddl-auto` | `validate` | Lược đồ do Flyway quản |
| `spring.jpa.properties.hibernate.jdbc.time_zone` | `UTC` | DEC-127 |
| `spring.servlet.multipart.max-file-size` | `20MB` | Tệp lớn nhất (tài liệu — DEC-035), upload từng tệp |
| `spring.mail.*` | biến `ISHARE_SMTP_*` | Dev: Mailpit cổng 1025 |
| `spring.mvc.problemdetails.enabled` | `true` | RFC 9457 |
| `ishare.business-zone` | `Asia/Ho_Chi_Minh` | |
| `ishare.security.jwt-secret` | biến `ISHARE_JWT_SECRET` (≥ 32 byte) | Không commit secret thật |
| `ishare.security.access-token-ttl` / `refresh-token-ttl` | `1h` / `30d` | DEC-017 |
| `ishare.security.google-client-id` | biến `ISHARE_GOOGLE_CLIENT_ID` | Kiểm `aud` của ID token |
| `ishare.cors.allowed-origins` | `http://localhost:5173` | Chỉ dùng khi không qua proxy |
| `ishare.openai.*` | `OPENAI_API_KEY`; timeout 5s/10s; thử lại sau 2s | DEC-099 |
| `ishare.cloudinary.url` | biến `CLOUDINARY_URL` | |
| `ishare.root-admin.*` | biến `ISHARE_ROOT_ADMIN_EMAIL/PASSWORD` | Tạo root lần đầu (DEC-007) |

Phát triển cục bộ: `compose.yaml` gồm `pgvector/pgvector:pg17` (cổng 5432) và Mailpit (SMTP 1025, giao diện 8025).
Chạy: `docker compose up -d` → `mvn spring-boot:run -Dspring-boot.run.profiles=dev`. Swagger UI:
`http://localhost:8080/swagger-ui.html`.

### 5.23 Kiểm thử kiến trúc và module

| Kiểm tra | Tiêu chí đạt |
|---|---|
| Kiến trúc module | Kiểm import liên module chỉ vào service được phép và kiểu dữ liệu dùng chung. Kiểm không có vòng phụ thuộc, không truy cập repository/entity của module khác. |
| Bốn layer | Chỉ bốn package layer trực tiếp dưới mỗi module. Controller không truy cập repository hoặc entity. Repository và entity không phụ thuộc controller hoặc service. Hợp đồng HTTP và liên module không trả entity. |
| Smoke test PostgreSQL | DB trống chạy Flyway, Hibernate validate, ứng dụng start, `GET /api/v1/config/public` đọc được seed qua bốn layer. |
| Đường đi liên module | Submit bài gọi `UserQueryService` và `ClassificationService`; lỗi đồng bộ rollback; kiểm quyền nhóm có cờ bật và tắt. Kiểm trạng thái tài khoản, phiên hết hạn/đã thu hồi và lối vào khiếu nại. |
| Đọc và giao dịch | Test phân trang và quyền riêng tư. Gây lỗi khi ghi điểm hoặc thông báo để xác nhận rollback toàn bộ lệnh. Kiểm lần chạy lại của job không ghi trùng và SSE chỉ gửi dữ liệu đã commit. |
| Luật nghiệp vụ | Test các mốc chính trong FR, gồm AI tắt so với lỗi, thành viên so với Owner/Admin, lượt upvote/rút, thời hạn xóa và chu kỳ bảng xếp hạng. |

---

## 6. Hợp đồng HTTP giữa frontend và backend

Mục này là "luật chung" để hai bên code song song. Đặc tả từng endpoint (tham số, ví dụ) sẽ nằm trong OpenAPI do
backend sinh ra (6.11) và tài liệu API Contract.

### 6.1 Nguyên tắc đường dẫn

| Quy tắc | Ví dụ |
|---|---|
| Mọi API dưới `/api/v1`; đổi không tương thích thì mở `/api/v2` | `/api/v1/posts` |
| Danh từ số nhiều, chữ thường, nối bằng gạch ngang | `/api/v1/join-requests`, `/api/v1/mention-suggestions` |
| Tài nguyên con lồng một cấp | `/api/v1/posts/{id}/comments` |
| Hành động không phải CRUD → `POST` vào động từ con | `/api/v1/posts/{id}/submit`, `/api/v1/mod/reports/{id}/claim` |
| Thao tác của chính mình → `/me` | `/api/v1/me/bookmarks`, `/api/v1/me/password` |
| Khu Mod → `/api/v1/mod/**` (MODERATOR+); khu Admin → `/api/v1/admin/**` (ADMIN) | `/api/v1/mod/appeals`, `/api/v1/admin/settings` |
| Bộ lọc, sắp xếp, phân trang qua query | `?sort=top&cursor=…`, `?page=0&size=20` |
| Đường dẫn trang của frontend (routes.md) **không** trùng đường dẫn API | trang `/p/{id}` ↔ API `/api/v1/posts/{id}` |

**Tiền tố theo module** (giúp biết endpoint thuộc ai):

| Module | Tiền tố chính |
|---|---|
| common | `/config/public`, `/stream` |
| user | `/auth/**`, `/me` (hồ sơ, mật khẩu, phiên, cảnh cáo của tôi), `/users/{username}`, `/policies` |
| topic | `/topics`, `/tags`, `/admin/topics`, `/mod/tags` |
| post | `/posts/**`, `/comments/**`, `/polls/**`, `/users/{username}/posts`, `/me/posts`, `/mod/posts` |
| interaction | `/users/{username}/follow\|followers\|following`, `/topics/{id}/follow`, `/posts/{id}/bookmark`, `/me/bookmarks` |
| group | `/groups/**`, `/group-invites/**` |
| chat | `/conversations/**`, `/messages/**`, `/chat-invites/**` |
| administration | `/reports`, `/appeals/**`, `/banners/**`, `/me/proposals`, `/me/resign`, `/mod/reports\|review\|appeals\|logs`, `/admin/users\|settings\|banner\|logs` |
| discovery | `/search/**`, `/feed/**`, `/trending/**`, `/mention-suggestions` |
| statistics | `/leaderboards`, `/users/{username}/rewards`, `/admin/stats/**` |
| notification | `/notifications/**`, `/posts/{id}/mute`, `/conversations/{id}/mute`, `/me/notification-settings` |

### 6.2 Phương thức và mã trạng thái

| Phương thức | Dùng | Thành công |
|---|---|---|
| `GET` | Đọc, không thay đổi dữ liệu | `200` |
| `POST` | Tạo mới / hành động | `201` + body (tạo mới) hoặc `200`/`204` (hành động) |
| `PUT` | Thay toàn bộ một giá trị (avatar, cài đặt, khóa bình luận) | `200`/`204` |
| `PATCH` | Sửa một phần | `200` |
| `DELETE` | Xóa / bỏ (bookmark, theo dõi) — lặp lại vẫn `204` | `204` |

| Mã lỗi HTTP | Khi nào |
|---|---|
| `400` | Dữ liệu không hợp lệ (`VALIDATION_FAILED` + `errors[]`) |
| `401` | Chưa đăng nhập (`UNAUTHENTICATED`) hoặc access token hết hạn (`TOKEN_EXPIRED`) |
| `403` | Không đủ quyền; tài khoản bị khóa; chưa xong đăng ký; chưa đồng ý chính sách; tính năng tắt |
| `404` | Không có, **hoặc** có nhưng người xem không được thấy (không lộ sự tồn tại — ví dụ bài nhóm riêng tư) |
| `409` | Xung đột trạng thái (vụ đã có người nhận, bài đã đăng, tên trùng) |
| `413` | Tệp quá dung lượng |
| `429` | Vượt giới hạn tần suất, kèm header `Retry-After` |
| `501` | Chức năng chưa cài đặt (giai đoạn skeleton) |
| `503` | Bảo trì (`MAINTENANCE`) |

### 6.3 Định dạng dữ liệu JSON

- Khóa `camelCase`; UTF-8; tiếng Việt giữ nguyên.
- **Thời điểm**: chuỗi ISO-8601 UTC có `Z` (`"2026-12-01T08:30:00Z"`). Frontend hiển thị theo Asia/Ho_Chi_Minh.
  Ngày không có giờ (ví dụ tuần của bảng xếp hạng): `"2026-11-30"`.
- **Id**: số nguyên (`bigint`, nằm trong giới hạn an toàn của JavaScript).
- **Kiểu liệt kê**: chuỗi đúng giá trị CD-SYS (`"PUBLISHED"`, `"GRADE_10"`); frontend dịch sang chữ hiển thị qua i18n.
- **Nội dung soạn thảo** (bài, bình luận): JSON của Tiptap/ProseMirror, truyền dạng chuỗi trong trường `content`.
  Backend lưu nguyên văn, tự tách chữ thuần cho AI/tìm kiếm (`ContentDocument.plainText`).
- Trường không có giá trị trả `null` (không bỏ trường) để kiểu TypeScript sinh ra ổn định.
- Không bao giờ trả entity; mỗi endpoint có `…Response` riêng.

### 6.4 Phân trang

**Cuộn vô hạn — cursor** (bảng tin, tìm kiếm, bình luận, thông báo, tin nhắn, danh sách theo dõi):

```http
GET /api/v1/feed?tab=newest&cursor=MTczMzA0NjQwMDAwMDo0Mg
```
```json
{ "items": [ { "id": 42, "title": "…" } ], "nextCursor": "MTczMzA0NjQwMDAwMDozOQ" }
```
`nextCursor = null` là hết. Cursor là chuỗi mờ đục — frontend chỉ chuyển lại, không tự tạo.

**Bảng quản trị — page** (`/mod/**`, `/admin/**` dùng component Pagination):

```http
GET /api/v1/admin/users?page=0&size=20&role=MODERATOR
```
```json
{ "items": [ … ], "page": 0, "size": 20, "totalItems": 134, "totalPages": 7 }
```

### 6.5 Định dạng lỗi (RFC 9457 — `application/problem+json`)

```json
{
  "type": "about:blank",
  "title": "Dữ liệu gửi lên không hợp lệ",
  "status": 400,
  "detail": "Dữ liệu gửi lên không hợp lệ",
  "instance": "/api/v1/posts",
  "code": "VALIDATION_FAILED",
  "errors": [ { "field": "title", "message": "Tiêu đề tối đa 150 ký tự" } ]
}
```

- `code` là **khóa chính** frontend dựa vào; chữ hiển thị lấy từ i18n `errors.<code>`, `detail` chỉ để dự phòng.
- Thuộc tính thêm tùy mã: `retryAfterSeconds` (429), `maxBytes` (413), `step` (ONBOARDING_REQUIRED:
  `"VERIFY_EMAIL"`/`"SETUP"`), `allowedTypes`.

| Mã chung | HTTP | Frontend xử lý tập trung |
|---|---|---|
| `TOKEN_EXPIRED` | 401 | Gọi `/auth/refresh` một lần rồi gửi lại request |
| `UNAUTHENTICATED` | 401 | Xóa phiên, chuyển `/login?next=…` |
| `ACCOUNT_BANNED` | 403 | Chuyển `/banned` (SCR-SHARED-05) |
| `ONBOARDING_REQUIRED` | 403 | Chuyển `/register/verify` hoặc `/register/setup` theo `step` |
| `POLICY_CONSENT_REQUIRED` | 403 | Hiện màn đồng ý lại (SCR-M01-10) |
| `FEATURE_DISABLED` | 403 | Ẩn tính năng, báo "đang tạm tắt" |
| `MAINTENANCE` | 503 | Hiện trang bảo trì (SCR-SHARED-03) |
| `RATE_LIMITED` | 429 | Toast "thao tác quá nhanh", khóa nút theo `retryAfterSeconds` |
| `NOT_FOUND` | 404 | Trang lỗi chung (SCR-SHARED-04) khi là tài nguyên chính của trang |
| `VALIDATION_FAILED` | 400 | Hiện lỗi dưới từng ô theo `errors[].field` |
| Mã riêng module (`POST_LOCKED`…) | 4xx | Do feature tự xử lý |

### 6.6 Xác thực và phiên đăng nhập

| Thành phần | Nơi lưu | Thời hạn | Gửi thế nào |
|---|---|---|---|
| Access token (JWT HS256) | **Bộ nhớ** của tab (biến trong `tokenStore`), không lưu localStorage | 1 giờ | Header `Authorization: Bearer …` |
| Refresh token (chuỗi ngẫu nhiên) | Cookie `ISHARE_RT`: HttpOnly, Secure, SameSite=Strict, `Path=/api/v1/auth`; DB lưu bản băm | 30 ngày, xoay vòng | Trình duyệt tự gửi tới `/api/v1/auth/*` |

Luồng chính:

1. **Đăng nhập** `POST /auth/login {email, password, device}` → `200 { accessToken, expiresAt, user, nextStep }` +
   `Set-Cookie: ISHARE_RT=…`. `nextStep` ≠ null khi chưa xong đăng ký (DEC-014).
2. **Google**: frontend lấy ID token bằng Google Identity Services → `POST /auth/google {idToken, device}` → như trên
   (backend kiểm chữ ký, `aud`, email đã xác minh; tự liên kết nếu email trùng — DEC-010).
3. **Mở lại trang / access token hết hạn**: `POST /auth/refresh` (chỉ cookie) → token mới + cookie mới; cookie cũ hết
   hiệu lực. Dùng lại cookie cũ → thu hồi cả phiên (phát hiện token bị đánh cắp).
4. **Nhiều tab**: tab nào refresh thì phát `BroadcastChannel("ishare-auth")` để tab khác nhận token mới, tránh hai tab
   cùng xoay vòng một cookie.
5. **Đăng xuất** `POST /auth/logout` → thu hồi phiên, xóa cookie.
6. **Quên mật khẩu**: `POST /auth/password/forgot` → email magic link 15 phút → trang `/reset-password?token=` →
   `POST /auth/password/reset {token, newPassword}` → thu hồi phiên khác, tự đăng nhập (DEC-016).

Chống CSRF: API dùng header Bearer (trình duyệt không tự gửi); endpoint duy nhất dùng cookie là `/auth/refresh` —
được bảo vệ bởi SameSite=Strict + kiểm header `Origin`.

### 6.7 Phân quyền

- Vai trò hệ thống (Spring Security): `USER < MODERATOR < ADMIN`. `/mod/**` cần MODERATOR, `/admin/**` cần ADMIN.
- Guest: chỉ `GET` nội dung công khai (bài, bình luận, hồ sơ, Chủ đề/Tag, nhóm công khai, tìm kiếm, bảng tin Newest/
  Trending, bảng xếp hạng). Mọi thao tác ghi cần đăng nhập (QA-011, DEC-126).
- Quyền theo dữ liệu (tác giả, thành viên/Owner nhóm, Admin nhóm chat, quyền xem nhóm riêng tư) kiểm **trong service**
  của module sở hữu, không ở URL.
- Chặn theo trạng thái tài khoản (BANNED, chưa xong đăng ký, chính sách mới) và bảo trì: `RequestGateFilter` (5.7.3).

### 6.8 Upload tệp

- `multipart/form-data`, **một tệp mỗi request** (`POST /posts/{id}/attachments`, `PUT /me/avatar`), trả
  `{ id, url, fileName, fileSize, kind }`. Báo cáo/khiếu nại gửi kèm tối đa 3 ảnh trong cùng request tạo.
- Giới hạn do backend kiểm (frontend kiểm trước cho nhanh): ảnh JPEG/PNG/WebP ≤ 5MB; tài liệu PDF/DOCX/XLSX/PPTX
  ≤ 20MB; số lượng theo FR (10 ảnh, 3 tài liệu mỗi bài).

### 6.9 Realtime (SSE)

- `GET /api/v1/stream` — **một luồng cho mỗi tab** sau khi đăng nhập; gửi header Authorization nên frontend dùng
  `fetch` + đọc luồng (không dùng `EventSource` gốc vì không đặt được header). Không dùng một luồng cho mỗi cuộc trò
  chuyện: trình duyệt giới hạn ~6 kết nối HTTP/1.1 mỗi máy chủ, nhiều luồng sẽ làm nghẽn request thường.
- Mỗi sự kiện: `event: <tên>` + `data: <JSON>`. Máy chủ gửi `: ping` mỗi 25 giây.
- Mất kết nối → frontend tự nối lại (lùi dần 1s, 2s, 4s… tối đa 30s) và **tải lại** dữ liệu đang xem (DB là nguồn sự
  thật — DEC-069), không cần `Last-Event-ID`.

| Tên sự kiện | Module phát | `data` | Frontend làm gì |
|---|---|---|---|
| `notification.created` | notification | `NotificationView` | Thêm vào ngăn chuông, làm mới danh sách |
| `notification.unread-count` | notification | `{ count }` | Cập nhật số trên chuông |
| `notification.chat` | notification | `{ conversationId, messageId, senderName, preview }` | Popup tin nhắn mới, số trên biểu tượng Tin nhắn (SCR-M07-03) |
| `chat.message` | chat | `MessageView` | Thêm tin vào cuộc trò chuyện đang mở, cập nhật hộp thư |
| `chat.recalled` | chat | `{ conversationId, messageId }` | Đổi tin thành "đã thu hồi" |
| `chat.read` | chat | `{ conversationId, userId, lastReadMessageId }` | Cập nhật đã đọc |
| `banner.changed` | administration | `BannerView \| null` | Hiện/ẩn banner toàn trang |
| `session.revoked` | user | `{ reason }` | Đăng xuất tab (bị ban, đổi mật khẩu ở nơi khác) |

### 6.10 Giới hạn tần suất

Trả `429` + `Retry-After` + `code: RATE_LIMITED`. Các giới hạn đã chốt: tìm kiếm (Guest theo IP 30 gợi ý/10 lần
tìm mỗi phút; User 45/20 — DEC-063), gợi ý Chủ đề 10 lần/60 giây (DEC-100, DEC-144), tạo nhóm 5/ngày (DEC-101),
gửi lại email xác minh 60 giây (DEC-016). Các giới hạn khác (gửi tin nhắn, báo cáo…) chốt ở NFR.

### 6.11 OpenAPI và kiểu TypeScript dùng chung

- Backend: springdoc sinh `/v3/api-docs` (OpenAPI 3.1) từ controller + record DTO; Swagger UI ở `/swagger-ui.html`.
  Mỗi controller gắn `@Tag(name = "<module>")` để nhóm theo module.
- Frontend: `npm run gen:api` chạy openapi-typescript đọc `http://localhost:8080/v3/api-docs` → ghi
  `src/shared/api/schema.d.ts`. Hàm gọi API của feature dùng kiểu từ tệp này, nên đổi DTO ở backend sẽ báo lỗi biên
  dịch ở frontend ngay.
- Quy trình: đổi DTO backend → chạy backend → `gen:api` → sửa lỗi kiểu ở frontend → commit cả hai trong cùng nhánh.

### 6.12 CORS và môi trường

| Môi trường | Frontend | Backend | Cách nối |
|---|---|---|---|
| Dev | `localhost:5173` (Vite) | `localhost:8080` | Vite proxy `/api` → 8080 (cùng origin; proxy truyền luồng SSE bình thường) |
| Demo/máy chủ (sau MS1) | file tĩnh `dist/` | cùng máy | Reverse proxy: `/` → SPA (mọi đường dẫn lạ trả `index.html`), `/api` → backend; tắt buffer cho `/api/v1/stream` |

CORS chỉ bật cho danh sách `ishare.cors.allowed-origins` khi buộc phải chạy khác origin.

---

## 7. Frontend

### 7.1 Nguyên tắc tổ chức

- **SPA** React + TypeScript, build bằng Vite; chỉ chạy ở trình duyệt; mọi dữ liệu qua HTTP (mục 6).
- **Chia theo feature, trùng tên module backend** (ADR-001): mỗi người nhận trọn FE + BE của module mình.
- **Ba lớp**, phụ thuộc một chiều `app → features → shared`:

| Lớp | Chứa | Được import | Không được |
|---|---|---|---|
| `app/` | Khởi động, provider, router, khung trang (layout), cổng trạng thái toàn cục, trang lỗi chung | `features/*` (qua `index.ts`), `shared/*` | — |
| `features/<tên>/` | Trang, thành phần nghiệp vụ, hàm gọi API, hook dữ liệu của **một** module | `shared/*`; feature khác **chỉ qua `index.ts`** của nó | Import sâu vào file nội bộ của feature khác; import `app/` |
| `shared/` | Hạ tầng không có nghiệp vụ: gọi API, phiên đăng nhập, SSE, i18n, giờ, theme, CSS, **UI Kit** (68 component trình bày của UI-KIT) | chỉ `shared/*` | Import `features/` hoặc `app/` |

- Trang ghép dữ liệu nhiều module (ví dụ hồ sơ: thông tin `user` + điểm/huy hiệu `statistics` + follower
  `interaction` + bài `post`) do **frontend** gọi nhiều API rồi ghép (ADR-001): trang nằm ở feature chính (`user`),
  các khối con lấy từ `index.ts` của feature khác.

### 7.2 Cây thư mục

```
source/frontend/
├── index.html                 <html lang="vi" data-theme="light">
├── vite.config.ts             alias "@" → src; proxy "/api" → http://localhost:8080
├── tsconfig.json, tsconfig.app.json, tsconfig.node.json
├── .oxlintrc.json             lint + luật chặn import chéo feature (7.11)
├── package.json               scripts: dev, build, preview, lint, typecheck, gen:api, sync:design
└── src/
    ├── main.tsx               nạp CSS gốc, khởi tạo i18n, render <App/>
    ├── app/
    │   ├── App.tsx            <AppProviders><RouterProvider/></AppProviders>
    │   ├── providers/AppProviders.tsx   QueryClientProvider, ThemeProvider, I18nextProvider, RealtimeProvider, ToastHost
    │   ├── router/router.tsx            gom routes của mọi feature + trang chung
    │   ├── router/guards.tsx            RequireGuest, RequireAuth, RequireRole, RequireOnboardingStep
    │   ├── gate/AppGate.tsx             trạng thái toàn cục: bảo trì, bị ban, chính sách mới, cờ tính năng
    │   ├── layouts/UserLayout.tsx       AppHeader + NavBar + PageLayout (SCR-SHARED-01)
    │   ├── layouts/ConsoleLayout.tsx    AdminShell cho /mod/* và /admin/* (SCR-SHARED-06)
    │   ├── layouts/CenterLayout.tsx     PageLayout --center (đăng nhập, đăng ký…)
    │   ├── components/SiteBanner.tsx    banner toàn trang (SCR-SHARED-02)
    │   └── pages/ ErrorPage.tsx, MaintenancePage.tsx, BannedPage.tsx
    ├── shared/
    │   ├── api/      client.ts, problem.ts, queryClient.ts, pagination.ts, upload.ts, schema.d.ts (sinh tự động)
    │   ├── auth/     tokenStore.ts, session.ts, authChannel.ts, useSession.ts
    │   ├── realtime/ sseClient.ts, RealtimeProvider.tsx, useRealtimeEvent.ts, eventNames.ts
    │   ├── config/   env.ts, usePublicConfig.ts
    │   ├── i18n/     index.ts, vi/common.json, vi/errors.json, vi/enums.json
    │   ├── lib/      datetime.ts, cx.ts, text.ts, storage.ts
    │   ├── hooks/    useDebounce.ts, useInfiniteCursor.ts, useDocumentTitle.ts
    │   ├── theme/    ThemeProvider.tsx, useTheme.ts
    │   ├── styles/   tokens.vars.css, components.css, fonts/ (chép từ docs/specs/design/handoff/css), app.css
    │   └── ui/       Avatar/, Button/, PostCard/, … (68 component — UI-KIT mục 4), index.ts
    └── features/
        ├── user/  topic/  post/  interaction/  group/  chat/  ai/
        ├── administration/  discovery/  statistics/  notification/
        └── <feature>/
            ├── index.ts        PUBLIC: export routes + component/hook cho feature khác dùng
            ├── routes.tsx      khai route của feature (lazy load trang)
            ├── api.ts          hàm gọi HTTP thuần (không React)
            ├── queries.ts      hook TanStack Query: useXxx (đọc), useXxxMutation (ghi) + query key
            ├── types.ts        kiểu riêng (bổ sung cho schema.d.ts)
            ├── pages/          trang (mỗi màn hình có đường dẫn = 1 file)
            ├── components/     hộp thoại, ngăn, khối dùng trong feature
            └── hooks/          hook nghiệp vụ khác (nếu cần)
```

### 7.3 Lớp `shared` — các tệp nền và hàm chính

| Tệp | Ý nghĩa | Hàm/thành phần chính |
|---|---|---|
| `shared/api/client.ts` | Một cửa gọi API duy nhất: tiền tố `/api/v1`, gắn Bearer, `credentials: "include"` cho `/auth/*`, đổi lỗi thành `ApiError`, tự refresh khi `TOKEN_EXPIRED` (một lần, dùng chung một lời refresh cho mọi request đang chờ), phát sự kiện toàn cục cho mã đặc biệt | `apiFetch<T>(path: string, opts?: { method?, query?, body?, signal? }): Promise<T>`<br>`apiGet/apiPost/apiPut/apiPatch/apiDelete<T>(…)` |
| `shared/api/problem.ts` | Kiểu lỗi chuẩn | `class ApiError extends Error { status; code; detail; errors?; props }`<br>`isApiError(e): e is ApiError`<br>`onGlobalProblem(handler)` — AppGate đăng ký nghe `ACCOUNT_BANNED`, `MAINTENANCE`, `POLICY_CONSENT_REQUIRED`, `ONBOARDING_REQUIRED`, `UNAUTHENTICATED` |
| `shared/api/queryClient.ts` | Cấu hình TanStack Query: không thử lại lỗi 4xx, thử lại 1 lần lỗi mạng, `staleTime` mặc định 30 giây | `queryClient` |
| `shared/api/pagination.ts` | Kiểu và tiện ích phân trang | `type CursorPage<T> = { items: T[]; nextCursor: string \| null }`, `type PageResponse<T>`, `flattenPages(data)` |
| `shared/api/upload.ts` | Upload một tệp, kiểm trước loại/dung lượng | `uploadFile<T>(path, file, { maxBytes, accept }): Promise<T>` |
| `shared/api/schema.d.ts` | **Sinh tự động** từ OpenAPI (`npm run gen:api`) — không sửa tay | kiểu `components["schemas"]["PostDetailResponse"]`… |
| `shared/auth/tokenStore.ts` | Giữ access token **trong bộ nhớ** | `getAccessToken()`, `setSession(token, expiresAt, user)`, `clearSession()`, `subscribe(listener)` |
| `shared/auth/session.ts` | Vòng đời phiên | `bootstrap()` — khi mở app gọi `/auth/refresh` để lấy lại phiên từ cookie<br>`login(email, password)`, `loginWithGoogle(idToken)`, `logout()`<br>`refreshOnce()` — single-flight, dùng bởi `client.ts` |
| `shared/auth/authChannel.ts` | Đồng bộ nhiều tab bằng `BroadcastChannel("ishare-auth")` | `broadcastSession(…)`, `onSessionChanged(cb)` |
| `shared/auth/useSession.ts` | Hook cho React | `useSession(): { user, status: "loading"\|"guest"\|"authenticated", role }` |
| `shared/realtime/sseClient.ts` | Đọc SSE bằng `fetch` + `ReadableStream` (gửi được Authorization), tự phân tích dòng `event:`/`data:`, bỏ qua `: ping`, nối lại lùi dần 1→30 giây, mở lại khi token đổi | `connectStream({ getToken, onEvent, onOpen, onError }): () => void` (hàm trả về để đóng) |
| `shared/realtime/RealtimeProvider.tsx` | Mở một luồng khi đã đăng nhập; phát sự kiện tới nơi đăng ký; khi nối lại thì làm mới các truy vấn đang mở | `<RealtimeProvider>` |
| `shared/realtime/useRealtimeEvent.ts` | Feature đăng ký nghe một tên sự kiện | `useRealtimeEvent<T>(name: RealtimeEventName, handler: (data: T) => void)` |
| `shared/realtime/eventNames.ts` | Danh sách tên sự kiện (khớp 6.9) | `type RealtimeEventName = "notification.created" \| "chat.message" \| …` |
| `shared/config/usePublicConfig.ts` | Nạp `/config/public` một lần | `usePublicConfig()`, `useFeatureEnabled("GROUP_ENABLED")` |
| `shared/i18n/index.ts` | i18next một locale `vi` (DEC-128); namespace `common`, `errors` (theo mã lỗi), `enums` (chữ hiển thị của kiểu liệt kê) | `t("errors.POST_LOCKED")`, `tEnum("PublishState", "PENDING")` |
| `shared/lib/datetime.ts` | Hiển thị giờ theo Asia/Ho_Chi_Minh bằng `Intl.DateTimeFormat` (DEC-127) | `formatDateTime(iso)`, `formatDate(iso)`, `formatRelative(iso)` ("3 phút trước"), `BUSINESS_TZ` |
| `shared/lib/cx.ts` | Ghép class `is-*` theo điều kiện | `cx(...parts)`, `variantClass("is-btn", variant)` |
| `shared/hooks/useInfiniteCursor.ts` | Bọc `useInfiniteQuery` cho `CursorPage` | `useInfiniteCursor(key, fetchPage)` |
| `shared/theme/ThemeProvider.tsx` | Đặt `data-theme` trên `<html>`; mặc định theo hệ điều hành, người dùng đổi được và nhớ trong localStorage (UI-KIT để phase Coding quyết — **đề xuất**) | `useTheme(): { theme, setTheme }` |
| `shared/ui/*` | 68 component trình bày theo UI-KIT: tên PascalCase không tiền tố, render đúng class `is-*` của `components.css`, props tiếng Anh camelCase, biến thể là chuỗi trùng hậu tố class (`variant="primary"` → `is-btn--primary`). **Không gọi API**, chỉ nhận props | `Button`, `IconButton`, `TextField`, `Dialog`, `PostCard`, `Comment`, `UpvoteButton`, `DataTable`, `PageLayout`, `AppHeader`… |

### 7.4 Feature — ánh xạ với module backend

| Feature | Module BE | Trang (pages/) | Thành phần xuất qua `index.ts` cho feature khác |
|---|---|---|---|
| `user` | user | Register, VerifyEmail, AccountSetup, Login, ForgotPassword, ResetPassword, Reactivate, Settings, Policy, Profile, EditProfile | `PolicyConsentGate`, `UserLink`, `useCurrentUser` |
| `topic` | topic | Topics, AdminTopics, ModTags | `TopicPicker` (kèm nút Gợi ý chủ đề), `TagInputField`, `ChangeClassificationDialog`, `MergeTopicDialog` |
| `post` | post | PostEditor, PostDetail, PostHistory, CommentReview | `PostCardItem` (PostCard có hành động), `CommentSection`, `UpvoteToggle`, `PollManager`, `UserPostsTab`, `DeletedPostsTab` |
| `interaction` | interaction | — | `FollowButton`, `FollowListDialog`, `BookmarkToggle`, `BookmarksTab`, `TopicFollowButton` |
| `group` | group | Groups, CreateGroup, Group, GroupMembers, GroupJoinRequests, GroupSettings, GroupQueue, GroupBlocks | `JoinRequestDialog`, `InviteDialog`, `LeaveGroupDialog`, `GroupBadge` |
| `chat` | chat | Messages, Conversation, ChatInvite | `CreateGroupChatDialog`, `GroupChatInfoDrawer`, `AddChatMemberDialog`, `StartChatButton` |
| `ai` | ai (qua post) | — | `PostSummaryDrawer` |
| `administration` | administration | ModReviewQueue, ModReports, ModReportCase, ModerationLog, NewAppeal, MyAppeals, ModAppeals, ModAppealDetail, AdminUsers, AdminSettings, AdminBanner, AdminLog | `ReportDialog`, `MyWarningSection`, `ResignRoleDialog`, `ProposalResponse`, `useCurrentBanner` |
| `discovery` | discovery | HomeFeed, Search | `SearchBox`, `MentionSuggestionSource` (nguồn gợi ý @ cho trình soạn Tiptap) |
| `statistics` | statistics | Leaderboard, UserStats, ContentStats, ModerationStats | `RewardSummary` (điểm + huy hiệu trên hồ sơ) |
| `notification` | notification | Notifications | `NotificationBell` (chuông + ngăn SCR-M07-01), `MessageIconBadge`, `NewMessagePopupHost`, `MutePostToggle`, `MuteConversationToggle` |

**Mẫu `api.ts` + `queries.ts` của một feature** (ví dụ `post`):

| Hàm `api.ts` | HTTP | Hook `queries.ts` | Query key |
|---|---|---|---|
| `getPost(id)` | `GET /posts/{id}` | `usePost(id)` | `["post", "detail", id]` |
| `createDraft(input)` | `POST /posts` | `useCreateDraft()` | làm mới `["post","mine"]` |
| `updatePost(id, input)` | `PUT /posts/{id}` | `useUpdatePost(id)` | làm mới `["post","detail",id]` |
| `submitPost(id)` | `POST /posts/{id}/submit` | `useSubmitPost()` | — |
| `listComments(postId, sort, cursor)` | `GET /posts/{id}/comments` | `useComments(postId, sort)` (infinite) | `["post", "comments", postId, sort]` |
| `toggleUpvote(kind, id)` | `POST /posts/{id}/upvote` hoặc `/comments/{id}/upvote` | `useToggleUpvote()` — cập nhật lạc quan (optimistic) rồi khớp với kết quả | sửa cache tại chỗ |
| `uploadAttachment(postId, file)` | `POST /posts/{id}/attachments` | `useUploadAttachment(postId)` | — |

Quy ước query key: `[feature, loại, ...tham số]`. Mutation xong thì `invalidateQueries` đúng key; sự kiện SSE cũng
chỉ làm mới key (không tự sửa dữ liệu phức tạp).

### 7.5 Định tuyến, guard và cổng trạng thái

- `app/router/router.tsx` gom `routes` từ `index.ts` của từng feature; mỗi trang **lazy load** (`lazy: () =>
  import("./pages/PostDetailPage")`) để tải nhanh lần đầu.
- Khung: trang người dùng nằm trong `UserLayout`; `/mod/*`, `/admin/*` trong `ConsoleLayout` (AdminShell —
  DD-UI-42); trang đăng nhập/đăng ký trong `CenterLayout` (PageLayout `--center`).
- Guard (thành phần bọc route trong `app/router/guards.tsx`):

| Guard | Ý nghĩa |
|---|---|
| `RequireGuest` | Đã đăng nhập thì chuyển về `/` (trang đăng nhập, đăng ký, quên mật khẩu) |
| `RequireAuth` | Chưa đăng nhập → `/login?next=<đường dẫn hiện tại>` |
| `RequireRole role="MODERATOR" \| "ADMIN"` | Thiếu vai trò → trang lỗi "không có quyền" (SCR-SHARED-04) |
| `RequireOnboardingStep step="VERIFY_EMAIL" \| "SETUP"` | Chỉ vào được đúng bước đăng ký đang dở |
| `RequireFeature flag="GROUP_ENABLED" …` | Cờ tính năng tắt → trang "tính năng đang tạm tắt" |

- `AppGate` (bọc toàn app) nghe mã lỗi toàn cục từ `client.ts`: `MAINTENANCE` → `MaintenancePage` (trừ ADMIN);
  `ACCOUNT_BANNED` → `/banned` (chỉ còn trang khiếu nại); `POLICY_CONSENT_REQUIRED` → `PolicyConsentGate`;
  `ONBOARDING_REQUIRED` → bước đăng ký còn thiếu.

**Bảng 75 màn hình → feature → thành phần → guard** (đường dẫn theo routes.md; màn hình không có đường dẫn riêng
là hộp thoại/ngăn/khối trong trang chứa):

| Màn hình | Đường dẫn | Feature | Thành phần | Guard |
|---|---|---|---|---|
| SCR-SHARED-01 Khung ứng dụng (thanh trên cùng, điều hướng trái, menu tài khoản) | — (khung của mọi trang phía người dùng) | `app` | `UserLayout` | — |
| SCR-SHARED-02 Banner thông báo toàn trang | — (dưới thanh trên cùng, mọi trang) | `app` | `SiteBanner` | theo trang chứa |
| SCR-SHARED-03 Trang bảo trì | — (thay mọi trang khi bật bảo trì (trừ tài khoản ADMIN)) | `app` | `MaintenancePage` | theo trang chứa |
| SCR-SHARED-04 Trang lỗi chung | — (mọi đường dẫn không tìm thấy, không có quyền hoặc lỗi tải) | `app` | `ErrorPage` | theo trang chứa |
| SCR-SHARED-05 Màn hình tài khoản bị khóa (ban) | `/banned` | `app` | `BannedPage` | Tài khoản BANNED |
| SCR-SHARED-06 Khung quản trị (Admin Panel, công cụ Mod) | — (khung của `/mod/*` và `/admin/*`) | `app` | `ConsoleLayout` | MODERATOR |
| SCR-M01-01 Đăng ký (bước 1: email, mật khẩu, đồng ý chính sách) | `/register` | `user` | `RegisterPage` | Chỉ khách |
| SCR-M01-02 Chờ xác minh email (bước 2) | `/register/verify`; magic link `/verify-email?token=…` | `user` | `VerifyEmailPage` | Đang đăng ký (bước 2) |
| SCR-M01-03 Thiết lập tài khoản (bước 3) | `/register/setup` | `user` | `AccountSetupPage` | Đã xác minh email |
| SCR-M01-04 Đăng nhập | `/login` | `user` | `LoginPage` | Chỉ khách |
| SCR-M01-05 Quên mật khẩu | `/forgot-password` | `user` | `ForgotPasswordPage` | Chỉ khách |
| SCR-M01-06 Đặt mật khẩu mới qua liên kết | `/reset-password?token=…` | `user` | `ResetPasswordPage` | Chỉ khách |
| SCR-M01-07 Cài đặt tài khoản | `/settings` | `user` | `SettingsPage` | Đăng nhập |
| SCR-M01-08 Kích hoạt lại tài khoản (trang riêng, nhập mã email) | `/reactivate` | `user` | `ReactivatePage` | Chỉ khách |
| SCR-M01-09 Trang Privacy Policy/ToS | `/policy` | `user` | `PolicyPage` | Công khai |
| SCR-M01-10 Đồng ý lại chính sách mới | — (chặn mọi trang tới khi đồng ý phiên bản mới) | `user` | `PolicyConsentGate` | theo trang chứa |
| SCR-M02-01 Hồ sơ người dùng (/u/{username}) | `/u/{username}`; tab chủ hồ sơ `?tab=bookmark\|deleted` | `user` | `ProfilePage` | Công khai |
| SCR-M02-02 Người theo dõi / đang theo dõi (hộp thoại) | — (hộp thoại trong `/u/{username}`) | `interaction` | `FollowListDialog` | theo trang chứa |
| SCR-M02-03 Sửa hồ sơ (trang sửa) | `/profile/edit` | `user` | `EditProfilePage` | Đăng nhập |
| SCR-M03-01 Viết bài / sửa bài (trình soạn) | `/write` (trong nhóm `?group={id}`); `/p/{id}/edit` | `post` | `PostEditorPage` | Đăng nhập |
| SCR-M03-02 Chi tiết bài viết | `/p/{id}` | `post` | `PostDetailPage` | Công khai |
| SCR-M03-03 Lịch sử sửa bài | `/p/{id}/history` | `post` | `PostHistoryPage` | Công khai (kiểm ở trang) |
| SCR-M03-04 Quản lý bình chọn (trong khối bình chọn, chỉ tác giả) | — (trong khối bình chọn của `/p/{id}`) | `post` | `PollManager` | theo trang chứa |
| SCR-M03-05 Hàng chờ duyệt bài (Mod/Admin) | `/mod/review` | `administration` | `ModReviewQueuePage` | MODERATOR |
| SCR-M04-01 Khu bình luận (trong chi tiết bài) | — (trong `/p/{id}`; bình luận `/p/{id}#c-{id}`) | `post` | `CommentSection` | theo trang chứa |
| SCR-M04-02 Xem lại bình luận đã bị xử lý (chỉ đọc) | `/c/{id}` | `post` | `CommentReviewPage` | Đăng nhập |
| SCR-M05-01 Danh sách Chủ đề và Tag | `/topics`; danh sách Tag `?tab=tag` | `topic` | `TopicsPage` | Công khai |
| SCR-M05-02 Quản lý Chủ đề (Admin) | `/admin/topics` | `topic` | `AdminTopicsPage` | ADMIN |
| SCR-M05-03 Gộp Chủ đề (hộp thoại) | — (hộp thoại trong `/admin/topics`) | `topic` | `MergeTopicDialog` | theo trang chứa |
| SCR-M05-04 Quản lý Tag (Mod/Admin) | `/mod/tags` | `topic` | `ModTagsPage` | MODERATOR |
| SCR-M05-05 Đổi Chủ đề, Tag của bài (hộp thoại Mod/Admin) | — (hộp thoại trong `/p/{id}`) | `topic` | `ChangeClassificationDialog` | theo trang chứa |
| SCR-M06-01 Gợi ý khi gõ và lịch sử tìm kiếm (ô tìm kiếm) | — (ô tìm kiếm trên thanh trên cùng) | `discovery` | `SearchBox` | theo trang chứa |
| SCR-M06-02 Kết quả tìm kiếm | `/search?q=&topic=&tag=&time=&following=&sort=`; trang Chủ đề/Tag: `?topic={id}` hoặc `?tag={name}` với `q` rỗng | `discovery` | `SearchPage` | Công khai |
| SCR-M07-01 Ngăn thông báo (bấm chuông) | — (ngăn mở từ chuông trên thanh trên cùng) | `notification` | `NotificationDrawer` | theo trang chứa |
| SCR-M07-02 Trang Thông báo | `/notifications` | `notification` | `NotificationsPage` | Đăng nhập |
| SCR-M07-03 Popup tin nhắn mới và biểu tượng Tin nhắn | — (popup góc dưới phải, mọi trang; số chưa đọc trên thanh trên cùng) | `notification` | `NewMessagePopupHost` | theo trang chứa |
| SCR-M08-01 Báo cáo vi phạm (hộp thoại) | — (hộp thoại trên bài, bình luận, hồ sơ, trang nhóm) | `administration` | `ReportDialog` | theo trang chứa |
| SCR-M08-02 Hàng chờ báo cáo (Mod/Admin) | `/mod/reports` | `administration` | `ModReportsPage` | MODERATOR |
| SCR-M08-03 Chi tiết vụ báo cáo | `/mod/reports/{id}` | `administration` | `ModReportCasePage` | MODERATOR |
| SCR-M08-04 Lý do cho biện pháp và kết luận vụ (hộp thoại) | — (hộp thoại trong `/mod/reports/{id}`) | `administration` | `CaseDecisionDialog` | theo trang chứa |
| SCR-M08-05 Mức cảnh cáo của tôi | — (một mục trong `/settings`) | `administration` | `MyWarningSection` | theo trang chứa |
| SCR-M08-06 Nhật ký kiểm duyệt | `/mod/logs`; `?actor={username}` | `administration` | `ModerationLogPage` | MODERATOR |
| SCR-M09-01 Gửi khiếu nại | `/appeals/new?ref={mã xử lý}` | `administration` | `NewAppealPage` | Đăng nhập |
| SCR-M09-02 Khiếu nại của tôi | `/appeals`; chi tiết `/appeals/{id}` | `administration` | `MyAppealsPage` | Đăng nhập |
| SCR-M09-03 Hàng chờ khiếu nại (Mod/Admin) | `/mod/appeals` | `administration` | `ModAppealsPage` | MODERATOR |
| SCR-M09-04 Chi tiết khiếu nại | `/mod/appeals/{id}` | `administration` | `ModAppealDetailPage` | MODERATOR |
| SCR-M10-01 Người dùng (Admin Panel) | `/admin/users` | `administration` | `AdminUsersPage` | ADMIN |
| SCR-M10-02 Vai trò của một người dùng (đề xuất, giáng, thu hồi) | — (ngăn phải trong `/admin/users`) | `administration` | `UserRoleDrawer` | theo trang chứa |
| SCR-M10-03 Tự từ chức vai trò (hộp thoại) | — (hộp thoại trong `/settings`) | `administration` | `ResignRoleDialog` | theo trang chứa |
| SCR-M10-04 Cấu hình hệ thống | `/admin/settings` | `administration` | `AdminSettingsPage` | ADMIN |
| SCR-M10-05 Banner toàn trang (đặt, sửa, gỡ) | `/admin/banner` | `administration` | `AdminBannerPage` | ADMIN |
| SCR-M10-06 Nhật ký thao tác Admin | `/admin/logs` | `administration` | `AdminLogPage` | ADMIN |
| SCR-M11-01 Danh sách nhóm | `/groups` | `group` | `GroupsPage` | Công khai |
| SCR-M11-02 Tạo nhóm | `/groups/new` | `group` | `CreateGroupPage` | Đăng nhập |
| SCR-M11-03 Trang nhóm | `/g/{id}`; link mời `?invite={mã}` | `group` | `GroupPage` | Công khai (kiểm ở trang) |
| SCR-M11-04 Gửi yêu cầu tham gia (hộp thoại câu hỏi tham gia) | — (hộp thoại trong `/g/{id}`) | `group` | `JoinRequestDialog` | theo trang chứa |
| SCR-M11-05 Thành viên nhóm | `/g/{id}/members` | `group` | `GroupMembersPage` | Công khai (kiểm ở trang) |
| SCR-M11-06 Yêu cầu tham gia chờ duyệt | `/g/{id}/requests` | `group` | `GroupJoinRequestsPage` | Đăng nhập |
| SCR-M11-07 Mời vào nhóm (hộp thoại) | — (hộp thoại trong `/g/{id}`) | `group` | `InviteDialog` | theo trang chứa |
| SCR-M11-08 Cài đặt nhóm | `/g/{id}/settings` | `group` | `GroupSettingsPage` | Đăng nhập |
| SCR-M11-09 Rời nhóm (hộp thoại) | — (hộp thoại trong `/g/{id}`) | `group` | `LeaveGroupDialog` | theo trang chứa |
| SCR-M11-10 Hàng chờ duyệt bài của nhóm | `/g/{id}/queue` | `group` | `GroupQueuePage` | Đăng nhập |
| SCR-M11-11 Danh sách chặn tham gia | `/g/{id}/blocked` | `group` | `GroupBlocksPage` | Đăng nhập |
| SCR-M12-01 Bảng xếp hạng | `/leaderboard`; `?period=week\|month\|all&grade=10\|11\|12` | `statistics` | `LeaderboardPage` | Công khai |
| SCR-M13-01 Tóm tắt bài viết (ngăn hiển thị) | — (ngăn phải trong `/p/{id}`) | `ai` | `PostSummaryDrawer` | theo trang chứa |
| SCR-M14-01 Trang chủ (bảng tin) | `/`; `?tab=following\|group\|newest`, `?sub=topic\|tag` | `discovery` | `HomeFeedPage` | Công khai |
| SCR-M15-01 Thống kê người dùng | `/admin/stats/users`; `?range=today\|7d\|30d\|all` | `statistics` | `UserStatsPage` | ADMIN |
| SCR-M15-02 Thống kê nội dung | `/admin/stats/content`; `?range=…` | `statistics` | `ContentStatsPage` | ADMIN |
| SCR-M15-03 Thống kê kiểm duyệt | `/admin/stats/moderation`; `?range=…` | `statistics` | `ModerationStatsPage` | ADMIN |
| SCR-M16-01 Hộp thư Chat | `/messages` | `chat` | `MessagesPage` | Đăng nhập |
| SCR-M16-02 Cuộc trò chuyện (1-1 hoặc nhóm chat) | `/messages/{id}` | `chat` | `ConversationPage` | Đăng nhập |
| SCR-M16-03 Tạo nhóm chat (hộp thoại) | — (hộp thoại trong `/messages`) | `chat` | `CreateGroupChatDialog` | theo trang chứa |
| SCR-M16-04 Thông tin nhóm chat | — (ngăn phải trong `/messages/{id}`) | `chat` | `GroupChatInfoDrawer` | theo trang chứa |
| SCR-M16-05 Xin gia nhập nhóm chat qua link mời | `/chat-invite/{mã}` | `chat` | `ChatInvitePage` | Đăng nhập |
| SCR-M16-06 Thêm thành viên vào nhóm chat (hộp thoại) | — (hộp thoại trong `/messages/{id}`) | `chat` | `AddChatMemberDialog` | theo trang chứa |

### 7.6 Giao diện: token, CSS, component, icon

- Thứ tự nạp CSS trong `main.tsx` (UI-KIT mục 1): `tokens.vars.css` → `components.css` → `app.css` (CSS riêng của
  app, **chỉ dùng `var(--…)`**, không viết mã màu/cỡ cứng). Không Tailwind (DD-UI-45).
- `tokens.vars.css`, `components.css`, `fonts/` **chép nguyên** từ `docs/specs/design/handoff/css/` bằng
  `npm run sync:design`; không sửa tay (tệp sinh từ `tokens.json`).
- Component của `shared/ui` render đúng class BEM `is-*` (`is-postcard`, `is-postcard__title`, `is-btn--primary`),
  props theo UI-KIT mục 4; `headingLevel` cho PostCard/GroupCard/EmptyState/TrendChart (QF-17).
- Thành phần cần a11y (Dialog, Drawer, Menu, Popover, Tooltip, Tabs, Select, Combobox, Switch, SegmentedControl) nên
  dựng trên thư viện headless (Base UI hoặc React Aria — **OPEN-007**), giữ nguyên class `is-*`, bỏ mọi màu/bo góc mặc
  định của thư viện.
- Icon: Material Symbols Sharp (`@material-symbols/svg-400@0.48.3`; Upvote chưa bấm dùng bản `svg-600` — DD-UI-11,
  DD-UI-28), chèn SVG trực tiếp, class `is-ic`, `is-ic--sm`, `is-ic--xs`. Gợi ý: component `Icon name="bookmark"
  filled` đọc từ một bản đồ SVG được import sẵn.
- Theme: `data-theme="light" | "dark"` trên `<html>`; mọi màn hình chạy được cả hai theme (DD-UI-15).
- Chỉ bản máy tính: bố cục rộng 1440, không vỡ ở 1280 (DD-UI-02).

### 7.7 Trình soạn thảo, công thức, @mention

- Trình soạn bài (`post/components/PostEditor`) dùng Tiptap với **đúng** các định dạng của DEC-029; trình soạn bình
  luận (`CommentComposer`) dùng tập rút gọn DEC-039. Không có ảnh chèn giữa bài.
- Công thức: KaTeX hiển thị LaTeX nhập thô.
- @mention: phần mở rộng Mention của Tiptap lấy gợi ý từ `discovery.MentionSuggestionSource` (gọi
  `/mention-suggestions`, debounce 300ms, tối đa 5 — DEC-020); nút mention lưu **user id**, hiển thị display name.
- Nội dung gửi lên là JSON Tiptap dạng chuỗi (6.3); hiển thị bằng `PostBody` (render JSON → HTML an toàn, không dùng
  `dangerouslySetInnerHTML` với dữ liệu thô).

### 7.8 Xử lý lỗi và trạng thái tải

| Tình huống | Cách làm |
|---|---|
| Lỗi ô nhập (`VALIDATION_FAILED`) | Map `errors[].field` → thông báo dưới ô (TextField `error`) |
| Lỗi nghiệp vụ của feature | `t("errors.<code>")` hiện bằng `InlineAlert` hoặc `Toast` |
| Lỗi toàn cục | `AppGate` (7.5) |
| Tài nguyên chính của trang không có (404) | `ErrorPage` (SCR-SHARED-04) |
| Lỗi render bất ngờ | Error boundary theo route → `ErrorState` có nút thử lại |
| Đang tải | `Skeleton` của UI Kit; nút đang xử lý đặt `aria-busy` |
| Danh sách rỗng | `EmptyState` |

### 7.9 i18n, giờ, văn bản

- Mọi chữ giao diện qua `t(...)` (DEC-128), tệp `vi/common.json`, `vi/errors.json` (khóa = mã lỗi backend),
  `vi/enums.json` (chữ hiển thị của 54 kiểu liệt kê, ví dụ `PublishState.PENDING` → "Chờ duyệt"). Thuật ngữ đúng FR và
  glossary (Chủ đề, Tag, Lớp/Khối, Upvote, Ẩn danh…).
- Giờ: backend trả UTC, frontend hiển thị theo Asia/Ho_Chi_Minh (`shared/lib/datetime.ts`); bộ lọc "Hôm nay/7 ngày"
  gửi mã (`range=today`) để backend tự tính mốc, frontend không tự tính.

### 7.10 Biến môi trường và script

| Mục | Giá trị |
|---|---|
| `VITE_GOOGLE_CLIENT_ID` | Client id Google cho nút đăng nhập Google |
| `VITE_API_BASE` | Mặc định `/api/v1` (qua proxy) |
| `npm run dev` | Vite dev server cổng 5173, proxy `/api` |
| `npm run build` | `tsc -b && vite build` → `dist/` |
| `npm run lint` | oxlint (gồm luật ranh giới 7.11) |
| `npm run gen:api` | Sinh `src/shared/api/schema.d.ts` từ `http://localhost:8080/v3/api-docs` |
| `npm run sync:design` | Chép CSS, font từ `docs/specs/design/handoff/css/` vào `src/shared/styles/` |

### 7.11 Quy ước code và luật ranh giới

- Component PascalCase không tiền tố (Q9-02), một component một thư mục trong `shared/ui` (`Button/Button.tsx`,
  `Button/index.ts`); trang tên `<Tên>Page`, hộp thoại `<Tên>Dialog`, ngăn `<Tên>Drawer`; hook `useXxx`.
- Alias `@/` trỏ `src/`. Feature chỉ import feature khác qua `@/features/<tên>` (tức `index.ts`). Luật oxlint
  `no-restricted-imports` chặn mẫu `@/features/*/*` (import sâu) và chặn `shared` import `features`/`app`.
- Không gọi `fetch` trực tiếp trong component: luôn qua `api.ts` của feature → `shared/api/client.ts`.
- Không lưu token vào localStorage; localStorage chỉ dùng cho theme và lịch sử tìm kiếm (tối đa 10 — DEC-059).

---

## 8. Luồng mẫu xuyên module

Các luồng dưới đây kiểm lại rằng skeleton đủ lớp/hàm và đúng chiều phụ thuộc. Ký hiệu: **[FE]** frontend,
**[BE:module]** backend. Mũi tên biểu thị lời gọi trực tiếp. SSE được ghi rõ khi thao tác diễn ra sau commit.

### 8.1 Đăng ký và đăng nhập

1. [FE `user/RegisterPage`] `api.register(email, password, policyVersionId)` → `POST /auth/register`.
2. [BE:user] `AuthService.register` kiểm REGISTRATION_PAUSED, email trùng, bắt đồng ý chính sách → lưu `users`
   (NONE) → `EmailVerificationService.sendVerification` → `TokenHasher` + `SmtpMailGateway` (magic link 1 giờ).
3. [FE] chuyển `/register/verify`. Người dùng bấm link → `/verify-email?token=` → `POST /auth/verify-email` →
   `EMAIL_VERIFIED`, mở phiên (`SessionService.open`) → trả access token + cookie refresh.
4. [FE] `RequireOnboardingStep("SETUP")` → `/register/setup` → `PUT /me/setup` → `SETUP_COMPLETED`.
5. Lần sau mở trang: `session.bootstrap()` → `POST /auth/refresh` → token mới (xoay vòng cookie).

### 8.2 Đăng bài viết

1. Frontend gọi `POST /posts`. `post.controller.PostController` gọi `post.service.interfaces.PostService` để tạo nháp, kiểm quyền qua `UserQueryService` và `GroupPostPolicy` nếu có nhóm.
2. Khi yêu cầu gợi ý, `POST /posts/{id}/topic-suggestions` gọi `TopicSuggestionService`. `topic.service` kiểm điều kiện, giới hạn tần suất và gọi `AiService` theo FR-M05/M13.
3. `POST /posts/{id}/submit` kiểm 1–3 Chủ đề. `ClassificationService` lưu phân loại cùng giao dịch với thao tác gửi. Nếu cần quét, lưu PENDING. Sau commit, `ContentWorkflowService` gọi thẳng `PostScanService`.
4. `PostScanService` gọi AI ngoài giao dịch ghi. Workflow mở giao dịch để gọi `PostScanService` áp kết quả theo ma trận bên dưới. `post` kiểm lần gửi hoặc bản nội dung hiện tại và chỉ sau đó mới ghi trạng thái bài/hàng chờ.
5. Trong giao dịch áp kết quả, `ContentWorkflowService` gọi `AiFindingsService` khi cần xử lý kết quả quét. Dùng kết quả áp biện pháp để gửi một thông báo gộp nếu bài vừa bị AI từ chối và có cảnh cáo (DEC-198). `group` điều phối hàng chờ qua `PostModerationService`. `post` đã lưu trạng thái hàng chờ trong bước xử lý kết quả quét. Khi bài đủ điều kiện, workflow gọi `NotificationService` và dùng kết quả xuất bản để áp quy tắc lần đầu.
6. `notification.service` chỉ gửi thông báo bài mới cho follower đủ điều kiện theo DEC-215. Loại bài ẩn danh và người nhận thiếu quyền xem nội dung Private. Gửi khi bài xuất bản lần đầu. Sau khi lưu thông báo, đẩy SSE. Riêng tính embedding đi qua lời gọi nội bộ từ luồng xuất bản tới `PostEmbeddingService` sau commit. Trending chạy theo lịch của `discovery`.

| Ngữ cảnh | Điểm dưới 0.5 | 0.5 đến dưới 0.9 hoặc lỗi sau retry | Từ 0.9 | AI tắt hoặc Admin được miễn quét |
|---|---|---|---|---|
| Ngoài nhóm | Đăng | Chờ Mod hệ thống | Từ chối | Đăng |
| Owner trong nhóm của mình | Đăng | Chờ Mod hệ thống | Từ chối | Đăng |
| Người gửi trong nhóm, khác Owner | Theo công tắc duyệt trước | Chờ nhóm duyệt | Từ chối | Theo công tắc duyệt trước |

Nguồn: FR-M03, FR-M08, FR-M11 (BR-M11-18/19/40), FR-M13. Kiểm quyền duyệt theo FR-M11.

### 8.3 Upvote → điểm → huy hiệu → thông báo

1. Controller của lệnh chuyển request cho `ContentWorkflowService`.
2. Workflow gọi `UpvoteService.toggle` kiểm quyền và lưu thêm/rút lượt. Khi bật gamification, `PointsService` cập nhật ±2 cho bài, ±1 cho bình luận nếu lượt thay đổi. `BadgeService` trả huy hiệu vừa cấp nếu có.
3. Workflow gọi `UpvoteBatchService` cho lượt đủ điều kiện, và `NotificationService` cho huy hiệu mới. `UpvoteBatchService` giữ cửa sổ 5 phút (DEC-216). Ghi dữ liệu bắt buộc trong cùng giao dịch và đẩy SSE sau commit.
4. Job chốt kỳ gọi trực tiếp flow Reward ở §5.19. All-time làm mới mỗi 60 phút. Tuần/tháng hiển thị kỳ đã đóng gần nhất (DEC-242/243).

### 8.4 Báo cáo → xử lý → khiếu nại

1. Gửi báo cáo qua `administration`. `ReportService` kiểm đối tượng qua service của module sở hữu và gom vào vụ OPEN.
2. Khi Mod kết luận vụ, `ModerationWorkflowService` gọi `CaseResolutionService`. `administration` gọi `PostModerationService` để cập nhật nội dung, `AccountService` để cập nhật hạn chế và ghi audit cùng giao dịch.
3. Từ kết quả trả về, workflow gọi `PointsService` để trừ điểm nếu vi phạm trực tiếp và gọi `NotificationService` để lưu thông báo đúng đối tượng. Mỗi nội dung chỉ trừ khi trạng thái cho phép (DEC-113/241).
4. Khi duyệt khiếu nại, workflow gọi `AppealDecisionService` đảo biện pháp nếu được chấp nhận. Gọi `PointsService` hoàn điểm khi đủ điều kiện và `NotificationService` báo kết quả. Quyền nhận và thời hạn theo FR-M09. Các thao tác ghi bắt buộc commit cùng nhau.

### 8.5 Gửi tin nhắn

1. Frontend giữ `POST /conversations/{id}/messages`. Controller của lệnh chuyển request cho `ChatWorkflowService`.
2. Workflow gọi `MessageService` kiểm thành viên và lưu tin. Sau commit, gọi trực tiếp `ChatRealtime` để đẩy `chat.message`.
3. Workflow gọi `MuteService` kiểm thiết lập, rồi gọi `NotificationService` để đẩy `notification.chat` nếu đủ điều kiện. Tin nhắn đã lưu được tải lại khi kết nối lại.
4. `POST /conversations/{id}/read` cập nhật trạng thái đọc qua service của `chat` và đẩy `chat.read` sau commit.

### 8.6 Bị ban giữa phiên

1. `ModerationWorkflowService` gọi `SanctionService`. `SanctionService` cập nhật BANNED qua `AccountService`; `AccountService` gọi `SessionService` để thu hồi phiên. Workflow gọi `OwnerSuccessionService` chuyển quyền nếu cần và `NotificationService` lưu thông báo/xếp email ban.
2. Sau commit, đẩy `session.revoked` và thông báo SSE phù hợp. Request tiếp theo đi qua `RequestGateFilter` và `AccountGate`.
3. Frontend hiển thị màn hình khóa. Tài khoản có thể đăng nhập vào màn hình này và gửi khiếu nại lệnh ban đang hiệu lực khi còn hạn (FR-M01/M09).

---

## 9. Quyết định kiến trúc và đề xuất còn mở

Mục 2 đã áp dụng. Các mục 3–5, 7–8 là đề xuất chờ chốt khi triển khai. Mục 1 và 6 đã được giải quyết bằng hướng gọi trực tiếp ở §5.19.

| # | Nội dung | So với | Lý do |
|---|---|---|---|
| 2 | 10 bảng và một projection đổi module sở hữu trong code (Phụ lục A cột "Đổi?"): `upvotes`, `mentions` → post; `follows`, `bookmarks` → interaction; `user_warning_statuses` → user; `config_switches`, `moderation_logs`, `admin_logs` → common; `topic_trending_stats`, `tag_trending_stats` → discovery; `TopicSuggestionStat` → statistics | DB-SYS cột "Sở hữu" | Đã áp dụng. Xem vị trí entity/projection ở Phụ lục A. |
| 3 | Ngoại lệ đọc SQL cho `discovery`, `statistics.reward` (job bảng xếp hạng), `statistics.dashboard` | ADR-001 quy tắc 3 | Mục 5.6 |
| 4 | Một luồng SSE cho mỗi tab `GET /api/v1/stream` cho mọi loại sự kiện | QA-046 (`/chat/:id/stream`) | Giới hạn ~6 kết nối HTTP/1.1 mỗi máy chủ của trình duyệt; DEC-135 đã gom chat + thông báo vào SSE |
| 5 | Đề xuất cho hàng chờ hệ thống: `administration` sở hữu nghiệp vụ duyệt và đọc hàng chờ, dữ liệu ở `posts`. Lệnh duyệt tích hợp đi qua `workflow`. | routes.md xếp màn hình vào M03 | Mod duyệt bài có thể kèm cảnh cáo — cả hai việc trong một giao dịch ở `administration`, `post` không phải gọi lên trên |
| 7 | Đăng nhập Google bằng **ID token** (frontend lấy từ Google, backend kiểm) thay vì luồng chuyển hướng OAuth phía máy chủ | — (chưa có quyết định) | Hợp với SPA + JWT stateless, không cần session phía máy chủ |
| 8 | Access token giữ trong bộ nhớ, refresh token trong cookie HttpOnly SameSite=Strict | DEC-017 chưa nói nơi lưu | An toàn trước XSS đánh cắp token dài hạn |

---

## 10. Các điểm rà soát và rủi ro

| Mã | Nội dung | Đề xuất |
|---|---|---|
| OPEN-007 | Thư viện headless cho Dialog/Menu/Combobox… | Chọn giữa Base UI và React Aria khi dựng `shared/ui` |
| A-01 | `posts.content` (DB-SYS) là một cột: lưu JSON Tiptap thì full-text cần chữ thuần | Hoặc chỉ mục biểu thức trên hàm tách chữ, hoặc thêm cột `content_text` bằng migration mới — cần chốt khi viết migration chỉ mục |
| A-02 | Chỉ mục (HNSW, trigram, full-text, hàng chờ) chưa có trong DB-SYS | Viết Migration chỉ mục cùng lúc viết truy vấn |
| A-03 | Giá trị mặc định 9 công tắc cấu hình khi khởi tạo | Đề xuất ở 5.21 — cần chốt |
| A-04 | Đã đối chiếu với DEC-203 và QA-243 | `TopicSuggestionStat` là tỷ lệ Topic gợi ý được giữ, hạch toán theo thời điểm ghi feedback, hiển thị trên Admin Content Stats. |
| A-05 | Đã đối chiếu với DEC-215, thay QA-043 | Theo dõi chỉ áp dụng cho người dùng và Topic. Chỉ theo dõi người dùng có thể sinh thông báo bài mới. |
| A-06 | Chỗ chọn theme sáng/tối (UI-KIT để phase Coding quyết) | Theo hệ điều hành + công tắc trong menu tài khoản |
| A-07 | Giới hạn tần suất gửi tin nhắn, gửi báo cáo, đăng bài | Chốt ở Phase 7 (NFR) |
| A-08 | Phiên bản: Spring Boot 4.1 (ổn định) hay 4.2 (mới ra 19/11/2026); TypeScript 7 của template Vite | Giữ 4.1 cho MS1; TS hạ về 6.x nếu công cụ nào chưa hỗ trợ |
| A-09 | SSE hub, rate limiter, cache công tắc đều trong bộ nhớ → chỉ đúng với **một** instance | Đã chấp nhận ở DEC-135; nhiều instance thì thay bằng Redis/Postgres LISTEN-NOTIFY, không đổi ranh giới module |
| OPEN-003/004/005/006/008 | Chặn/báo cáo chat; xuất CSV; theo dõi sự kiện; SSR; chính sách riêng tư chi tiết | Giữ nguyên trạng thái OPEN, skeleton không chặn việc thêm sau |
| R-01 | Tài liệu này là **thiết kế**, chưa có code chạy thử | Khi khởi tạo dự án, test `ModularityTests` là chốt kiểm đầu tiên |

---

## 11. Trình tự triển khai

Lát cắt đọc config dùng lời gọi trực tiếp qua bốn layer. Một lát cắt mở đầu dùng để kiểm tra cách chạy. Cây lớp ở §5.7–5.18 định hướng triển khai đầy đủ theo từng luồng.

1. Duyệt phiên bản này và chốt riêng những đề xuất ảnh hưởng đến slice sắp làm ở §9. Viết OpenAPI cho các luồng ưu tiên dựa trên FR và §6.
2. Dựng local Maven/Spring Boot tại `source/backend`. Kiểm bộ phiên bản tương thích khi tạo project. Dùng PostgreSQL/pgvector, Flyway và JPA validate. Tạo `common` theo nhu cầu của lát cắt đầu tiên. Chạy `GET /api/v1/config/public` từ controller đến dữ liệu seed. Thêm kiểm ranh giới và ghi lại kết quả `mvnw.cmd test` hoặc `./mvnw test`.
3. Làm tiếp một luồng xác thực và một luồng tạo nháp/gửi bài qua `user`, `topic` và `post`; bổ sung `ai` theo luồng thực tế và giả lập nhà cung cấp trong test local. Xác nhận rollback, quyền nhóm tùy chọn và ranh giới ID/JPA.
4. Triển khai `workflow` cùng lệnh đầu tiên có tác động qua nhiều module. Hoàn thiện chức năng Must của `interaction`, `administration`, tìm kiếm của `discovery` và thông báo của `notification`. Tiếp theo thực hiện nhóm, chat, bảng tin/trending và thống kê theo MoSCoW và phụ thuộc thực tế. Kiểm chứng rollback chung và việc chạy lại tác vụ nền trước khi nối các luồng điểm, kiểm duyệt và thông báo.
5. Dựng frontend theo §7 khi có hợp đồng API của lát cắt tương ứng; bàn giao theo chiều dọc FE/BE. Thực hiện Phase 7 (NFR) song song. Báo cáo kết quả chạy trên DB trống ở đợt triển khai mã nguồn.

---

## Phụ lục

### Phụ lục A — Bảng → lớp → module code (65 bảng + 9 lớp dẫn xuất)

| Bảng | Lớp | Sở hữu theo DB-SYS | Module code | Package | Đổi? |
|---|---|---|---|---|---|
| `admin_logs` | `AdminLog` | M10 | `common` | `com.ishare.common.entity` | **Có** |
| `moderation_logs` | `ModerationLog` | M08 | `common` | `com.ishare.common.entity` | **Có** |
| `config_switches` | `ConfigSwitch` | M10 | `common` | `com.ishare.common.entity` | **Có** |
| `ai_decision_logs` | `AiDecisionLog` | M13 | `ai` | `com.ishare.ai.entity` |  |
| `login_sessions` | `LoginSession` | M01 | `user` | `com.ishare.user.entity` |  |
| `magic_links` | `MagicLink` | M01 | `user` | `com.ishare.user.entity` |  |
| `policy_consents` | `PolicyConsent` | M01 | `user` | `com.ishare.user.entity` |  |
| `policy_versions` | `PolicyVersion` | M01 | `user` | `com.ishare.user.entity` |  |
| `post_summaries` | `PostSummary` | M13 | `ai` | `com.ishare.ai.entity` |  |
| `profiles` | `Profile` | M02 | `user` | `com.ishare.user.entity` |  |
| `reactivation_codes` | `ReactivationCode` | M01 | `user` | `com.ishare.user.entity` |  |
| `user_warning_statuses` | `UserWarningStatus` | M08 | `user` | `com.ishare.user.entity` | **Có** |
| `users` | `User` | M01 | `user` | `com.ishare.user.entity` |  |
| `chosen_topics` | `ChosenTopic` | M05 | `topic` | `com.ishare.topic.entity` |  |
| `post_tags` | `PostTag` | M05 | `topic` | `com.ishare.topic.entity` |  |
| `post_topics` | `PostTopic` | M05 | `topic` | `com.ishare.topic.entity` |  |
| `suggested_topics` | `SuggestedTopic` | M05 | `topic` | `com.ishare.topic.entity` |  |
| `tags` | `Tag` | M05 | `topic` | `com.ishare.topic.entity` |  |
| `topic_suggestion_feedbacks` | `TopicSuggestionFeedback` | M05 | `topic` | `com.ishare.topic.entity` |  |
| `topic_suggestions` | `TopicSuggestion` | M05 | `topic` | `com.ishare.topic.entity` |  |
| `topics` | `Topic` | M05 | `topic` | `com.ishare.topic.entity` |  |
| `comments` | `Comment` | M04 | `post` | `com.ishare.post.entity` |  |
| `mentions` | `Mention` | M01 | `post` | `com.ishare.post.entity` | **Có** |
| `poll_options` | `PollOption` | M03 | `post` | `com.ishare.post.entity` |  |
| `poll_selections` | `PollSelection` | M03 | `post` | `com.ishare.post.entity` |  |
| `polls` | `Poll` | M03 | `post` | `com.ishare.post.entity` |  |
| `post_attachments` | `PostAttachment` | M03 | `post` | `com.ishare.post.entity` |  |
| `post_revisions` | `PostRevision` | M03 | `post` | `com.ishare.post.entity` |  |
| `posts` | `Post` | M03 | `post` | `com.ishare.post.entity` |  |
| `upvotes` | `Upvote` | M12 | `post` | `com.ishare.post.entity` | **Có** |
| `bookmarks` | `Bookmark` | M02 | `interaction` | `com.ishare.interaction.entity` | **Có** |
| `chat_join_requests` | `ChatJoinRequest` | M16 | `chat` | `com.ishare.chat.entity` |  |
| `chat_member_proposals` | `ChatMemberProposal` | M16 | `chat` | `com.ishare.chat.entity` |  |
| `conversation_members` | `ConversationMember` | M16 | `chat` | `com.ishare.chat.entity` |  |
| `conversations` | `Conversation` | M16 | `chat` | `com.ishare.chat.entity` |  |
| `follows` | `Follow` | M07 | `interaction` | `com.ishare.interaction.entity` | **Có** |
| `group_join_blocks` | `GroupJoinBlock` | M11 | `group` | `com.ishare.group.entity` |  |
| `group_join_requests` | `GroupJoinRequest` | M11 | `group` | `com.ishare.group.entity` |  |
| `group_members` | `GroupMember` | M11 | `group` | `com.ishare.group.entity` |  |
| `groups` | `Group` | M11 | `group` | `com.ishare.group.entity` |  |
| `messages` | `Message` | M16 | `chat` | `com.ishare.chat.entity` |  |
| `appeal_evidences` | `AppealEvidence` | M09 | `administration.appeal` | `com.ishare.administration.entity.appeal` |  |
| `appeals` | `Appeal` | M09 | `administration.appeal` | `com.ishare.administration.entity.appeal` |  |
| `report_cases` | `ReportCase` | M08 | `administration.report` | `com.ishare.administration.entity.report` |  |
| `report_evidences` | `ReportEvidence` | M08 | `administration.report` | `com.ishare.administration.entity.report` |  |
| `reports` | `Report` | M08 | `administration.report` | `com.ishare.administration.entity.report` |  |
| `bans` | `Ban` | M08 | `administration.sanction` | `com.ishare.administration.entity.sanction` |  |
| `warnings` | `Warning` | M08 | `administration.sanction` | `com.ishare.administration.entity.sanction` |  |
| `banner_dismissals` | `BannerDismissal` | M10 | `administration.system` | `com.ishare.administration.entity.system` |  |
| `banners` | `Banner` | M10 | `administration.system` | `com.ishare.administration.entity.system` |  |
| `proposals` | `Proposal` | M10 | `administration.system` | `com.ishare.administration.entity.system` |  |
| — (post_search_stats) | `PostSearchStat` | M06 | `discovery` | `com.ishare.discovery.repository` |  |
| `post_trending_stats` | `PostTrendingStat` | M14 | `discovery` | `com.ishare.discovery.entity` |  |
| `tag_trending_stats` | `TagTrendingStat` | M05 | `discovery` | `com.ishare.discovery.entity` | **Có** |
| `topic_trending_stats` | `TopicTrendingStat` | M05 | `discovery` | `com.ishare.discovery.entity` | **Có** |
| — (appeal_stats) | `AppealStat` | M15 | `statistics.dashboard` | `com.ishare.statistics.repository.dashboard` |  |
| — (ban_stats) | `BanStat` | M15 | `statistics.dashboard` | `com.ishare.statistics.repository.dashboard` |  |
| — (comment_stats) | `CommentStat` | M15 | `statistics.dashboard` | `com.ishare.statistics.repository.dashboard` |  |
| — (post_stats) | `PostStat` | M15 | `statistics.dashboard` | `com.ishare.statistics.repository.dashboard` |  |
| — (report_stats) | `ReportStat` | M15 | `statistics.dashboard` | `com.ishare.statistics.repository.dashboard` |  |
| — (topic_suggestion_stats) | `TopicSuggestionStat` | M13 | `statistics.dashboard` | `com.ishare.statistics.repository.dashboard` | **Có** |
| — (user_stats) | `UserStat` | M15 | `statistics.dashboard` | `com.ishare.statistics.repository.dashboard` |  |
| — (warning_stats) | `WarningStat` | M15 | `statistics.dashboard` | `com.ishare.statistics.repository.dashboard` |  |
| `badges` | `Badge` | M12 | `statistics.reward` | `com.ishare.statistics.entity.reward` |  |
| `earned_badges` | `EarnedBadge` | M12 | `statistics.reward` | `com.ishare.statistics.entity.reward` |  |
| `earned_titles` | `EarnedTitle` | M12 | `statistics.reward` | `com.ishare.statistics.entity.reward` |  |
| `leaderboard_entries` | `LeaderboardEntry` | M12 | `statistics.reward` | `com.ishare.statistics.entity.reward` |  |
| `leaderboards` | `Leaderboard` | M12 | `statistics.reward` | `com.ishare.statistics.entity.reward` |  |
| `counted_upvoters` | `CountedUpvoter` | M07 | `notification` | `com.ishare.notification.entity` |  |
| `muted_conversations` | `MutedConversation` | M07 | `notification` | `com.ishare.notification.entity` |  |
| `muted_posts` | `MutedPost` | M07 | `notification` | `com.ishare.notification.entity` |  |
| `notification_emails` | `NotificationEmail` | M07 | `notification` | `com.ishare.notification.entity` |  |
| `notification_settings` | `NotificationSetting` | M07 | `notification` | `com.ishare.notification.entity` |  |
| `notifications` | `Notification` | M07 | `notification` | `com.ishare.notification.entity` |  |

### Phụ lục B — 54 kiểu liệt kê → package

| Package | Kiểu liệt kê | Phạm vi |
|---|---|---|
| `com.ishare.common` | `ModerationActionType`, `AdminActionType` | common |
| `com.ishare.common` | `ConfigSwitchName`, `SwitchStatus` | common |
| `com.ishare.common` | `StatPeriod` | common |
| `com.ishare.ai` | `ViolationCategory`, `ScoreBand` | công khai (mặt tiền module) |
| `com.ishare.ai.entity` | `AiCallType` | nội bộ |
| `com.ishare.user` | `UserRole`, `AccountStatus`, `GradeLevel`, `WarningLevel` | công khai (mặt tiền module) |
| `com.ishare.user.entity` | `VerificationLevel`, `MagicLinkPurpose` | nội bộ |
| `com.ishare.topic.entity` | `TagStatus`, `TopicSuggestionStatus` | nội bộ |
| `com.ishare.post` | `PublishState`, `ModState` | công khai (mặt tiền module) |
| `com.ishare.post.entity` | `LockLevel`, `LockedBy`, `AttachmentKind`, `FileFormat`, `CommentModState` | nội bộ |
| `com.ishare.chat.entity` | `ConversationType`, `ChatRole`, `ConversationMemberStatus`, `ChatRequestStatus` | nội bộ |
| `com.ishare.group` | `GroupPrivacy`, `GroupModState` | công khai (mặt tiền module) |
| `com.ishare.group.entity` | `GroupRole`, `GroupJoinRequestStatus` | nội bộ |
| `com.ishare.administration` | `ReportConclusion`, `BanKind`, `AppealType`, `ProposalType` | công khai (mặt tiền module) |
| `com.ishare.administration.entity.appeal` | `AppealStatus`, `AppealConclusion` | nội bộ |
| `com.ishare.administration.entity.report` | `ReportReason`, `ReportTargetType`, `ReportStatus` | nội bộ |
| `com.ishare.administration.entity.sanction` | `WarningStatus`, `BanStatus` | nội bộ |
| `com.ishare.administration.entity.system` | `ProposalStatus`, `BannerStatus` | nội bộ |
| `com.ishare.statistics.entity.dashboard` | `UserStatGroup`, `GradeLevelGroup`, `WarningLevelGroup`, `PostStateGroup`, `ReportStatGroup`, `AppealResultGroup` | nội bộ |
| `com.ishare.statistics.entity.reward` | `LeaderboardPeriod` | nội bộ |
| `com.ishare.notification.entity` | `NotificationEventType`, `EmailEventType`, `EmailStatus` | nội bộ |

### Phụ lục C — Nguồn tham khảo kỹ thuật (tra cứu 2026-12-01)

- Spring Modulith — Fundamentals (module, named interface, `allowedDependencies`, module OPEN):
  https://docs.spring.io/spring-modulith/reference/2.1/fundamentals.html
- Spring Modulith 2.1 GA: https://spring.io/blog/2026/06/11/spring-modulith-2-1-ga-2-0-7-and-1-4-12-released/
- Spring Boot 4.0 Migration Guide (đổi tên starter, Jackson 3, `@MockitoBean`):
  https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide
- Spring Boot 4.1 (InfoQ): https://infoq.com/news/2026/06/spring-boot-4-1
- Spring Boot 4.1.1: https://spring.io/blog/2026/08/20/spring-boot-4-1-1-available-now/
- Spring Boot 4.2 — trạng thái phiên bản: https://endoflife.ai/spring-boot/4.2
- springdoc-openapi: https://github.com/springdoc/springdoc-openapi
- React 19.3: https://react.dev/blog/2026/09/09/react-19-3
- Vite 8: https://vite.dev/blog/announcing-vite8
- SSE qua fetch để gửi header Authorization:
  https://dev.to/ohugonnot/sse-with-fetch-readablestream-authenticated-streaming-without-eventsource-604
- Phiên bản gói npm (react, vite, react-router, @tanstack/react-query, i18next, openapi-typescript, @base-ui/react,
  react-aria-components): tra trực tiếp npm registry ngày 2026-12-01.
- Tài liệu dự án: ADR-001, `module-registry.md`, `decisions.md`, DB-SYS v1.0, CD-SYS v1.0,
  `docs/specs/design/handoff/routes.md` v1.0, `UI-KIT.md` v1.1.
