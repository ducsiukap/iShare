---
ma_tai_lieu: ARCH-001
phien_ban: 0.5
ngon_ngu: Tiếng Việt, tiếp nối ARCH-001 v0.1
trang_thai: Bản thiết kế v0.5 — chờ duyệt triển khai
ngay: 2026-12-05
tac_gia: Phạm Văn Đức
nguon: ADR-001 (chia module); ADR-002 (bốn layer backend); DEC-134..DEC-137 (tech stack); DB-SYS v1.0; CD-SYS v1.0; module-registry; routes.md v1.0; UI-KIT.md v1.1
---
# Kiến trúc hệ thống và skeleton — iShare

| Mã tài liệu | ARCH-001 |
|---|---|
| Dự án | iShare — Nền tảng chia sẻ tri thức dạng forum hỏi đáp, có AI hỗ trợ |
| Phạm vi | Toàn hệ thống: kiến trúc Client–Server qua HTTP, backend modular monolith (11 module nghiệp vụ + common), frontend SPA |
| Trạng thái | Bản thiết kế v0.5 — chờ duyệt triển khai |
| Phiên bản | 0.5 |
| Ngày | 2026-12-05 |
| Tác giả | Phạm Văn Đức |

> v0.5 (2026-12-05): Gradle, Spring Boot 4.2.0, package `vn.ishare`. Module khác được import entity để **đọc**, ghi vẫn qua service của module sở hữu; SQL chỉ đọc của `discovery`/`statistics` đã duyệt. Việc gọi AI chạy lâu chuyển sang job theo trạng thái trong DB (`PostScanJob`, `CommentScanJob`, `EmbeddingJob`); job hết hạn/vòng đời chạy theo phút. Cổng chặn kiểm phiên `sid` và vai trò hiện tại từ DB. Quy tắc mã lỗi, thứ tự xử lý lỗi ở frontend, giới hạn tần suất đếm từ DB, tải tệp tạm, cổng cờ có ngoại lệ ADMIN. Các mục module sửa theo lần rà soát với 16 FR. Truy vết: [kế hoạch v0.5](ARCH-001-v0.5-revision-plan.md) mục 3 (A–F, H).
>
> v0.4 (2026-12-02): repository chỉ là interface Spring Data JPA, không có lớp impl; giữ cặp interface/impl cho service; luồng liên module gọi trực tiếp, không dùng event; viết lại §7 Frontend theo hướng tối giản và chi tiết từng feature. v0.3 chốt gọi trực tiếp cho backend và áp dụng [ADR-001](../adr/ADR-001-chia-module-he-thong.md) và [ADR-002](../adr/ADR-002-four-layer-backend-modules.md). Xem [review và kế hoạch](ARCH-001-review-and-update-plan.md) để truy vết thay đổi.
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
| Upload | Client → Server | Avatar, tệp đính kèm (tải tạm trước, gắn khi lưu bài — §6.8), bằng chứng | `multipart/form-data`, **mỗi request một tệp** (trừ bằng chứng báo cáo/khiếu nại) |

**Phát triển cục bộ.** Frontend chạy ở `http://localhost:5173` (Vite dev server) và **proxy** mọi đường dẫn
`/api/**` sang backend `http://localhost:8080`. Nhờ proxy, trình duyệt thấy frontend và backend **cùng origin**:
không phải cấu hình CORS phức tạp, cookie refresh token (SameSite=Strict) hoạt động bình thường. Khi có máy chủ
thật, một reverse proxy (Nginx/Caddy) phục vụ file tĩnh của SPA và chuyển `/api/**` vào backend — vẫn cùng origin.

### 3.4 Đường đi của một request

1. Người dùng bấm nút trên một trang (feature `post`, ví dụ "Đăng bài").
2. Hàm của feature gọi `apiClient` (lớp `shared/api`) → gắn `Authorization: Bearer <access token>`.
3. Backend: Spring Security kiểm chữ ký và hạn của JWT → `RequestGateFilter` kiểm bảo trì, phiên còn hiệu lực, vai trò
   hiện tại, tài khoản bị khóa, chưa xong đăng ký, chưa đồng ý chính sách → vào `PostController` (layer `controller`
   của module `post`).
4. Controller kiểm dữ liệu vào (Bean Validation), gọi `PostService` (layer `service`) — nơi mở giao dịch DB,
   áp luật nghiệp vụ, gọi module tầng dưới (`topic`, `ai`, `user`) qua interface công khai của chúng.
5. Service gọi trực tiếp lớp trong cùng module hoặc interface service của module tầng dưới, rồi lưu qua `repository` theo giao dịch của use case.
6. Với luồng liên module, `workflow` gọi các service theo thứ tự cần thiết trong cùng giao dịch. Việc chạy lâu (gọi AI) không chạy trong request: request chỉ lưu trạng thái "cần làm", job đọc trạng thái đó và làm sau (§5.5). Sau commit, backend có thể đẩy SSE.
7. Frontend cập nhật cache (TanStack Query) và giao diện; khi có sự kiện SSE thì làm mới phần liên quan.

## 4. Công nghệ và phiên bản

Phiên bản tra cứu ngày 2026-12-01; v0.5 chốt theo `source/backend/build.gradle` (2026-12-05). Nguyên tắc chọn: dòng
**ổn định, đang được hỗ trợ**; khi code đã chọn phiên bản thì ARCH theo code.

### 4.1 Backend

| Thành phần | Phiên bản đề xuất | Lý do / ghi chú |
|---|---|---|
| Java | 21+ (LTS); `build.gradle` hiện đặt toolchain 25 | Virtual threads (nhiều kết nối SSE không tốn thread nền tảng). Chốt một phiên bản ở §10 A-10 |
| Spring Boot | **4.2.0** (theo `build.gradle`) | Đã chốt (Q1). Thư viện đi kèm kiểm khi dựng lát cắt đầu |
| Kiểm kiến trúc | ArchUnit (test scope) | Một lớp test kiểm 4 layer và ranh giới module (§5.23). Không dùng Spring Modulith/event |
| Spring Security | 7.x (theo Boot) | Resource server JWT; tự phát hành access token (HS256) |
| Hibernate ORM | 7.x (theo Boot) + `hibernate-vector` | Map cột `vector(1536)` |
| PostgreSQL | 17 + pgvector | Image `pgvector/pgvector:pg17` khi chạy bằng Docker |
| Flyway | theo Boot (`spring-boot-starter-flyway` + `flyway-database-postgresql`) | Lược đồ DB do migration quản lý; JPA chỉ `validate` |
| springdoc-openapi | 3.2.x (theo `build.gradle`) | Sinh OpenAPI 3.1 từ controller → frontend sinh kiểu TypeScript |
| Build | **Gradle** (Groovy DSL, wrapper `gradlew`) | Đã chốt (Q1); dự án đã khởi tạo bằng Gradle |
| Package gốc | **`vn.ishare`** | Đã chốt (Q1), khớp `group` của `build.gradle` |

Lưu ý khi khởi tạo với Spring Boot 4: tên starter đổi (`spring-boot-starter-webmvc` thay `-web`,
`spring-boot-starter-security-oauth2-resource-server` thay `-oauth2-resource-server`), Flyway cần starter riêng,
Jackson 3 đổi package sang `tools.jackson` (riêng annotation vẫn `com.fasterxml.jackson.annotation`), `@MockBean`
đổi thành `@MockitoBean`.

**Không dùng:** Lombok (DTO viết bằng `record` của Java; entity sinh getter/setter bằng IDE — tránh phép màu khi
debug), MapStruct (mapper viết tay, ít lớp), Redis/message broker (một instance, DEC-135; bỏ `starter-rabbitmq`),
OAuth2 client kiểu chuyển hướng (Google dùng ID token — §9 #7; bỏ `starter-security-oauth2-client`), thư viện JWT
riêng (Spring Security đã có Nimbus), `@Async` và event nội bộ (việc chạy lâu dùng job — §5.5). `build.gradle` hiện
còn Lombok, MapStruct, RabbitMQ, OAuth2 client và chưa có Flyway: xem §10 A-10.

### 4.2 Frontend

| Thành phần | Phiên bản | Lý do / ghi chú |
|---|---|---|
| React | 19.3 | Bản hiện hành |
| Vite | 8.4 | Template `react-ts` chính thức hiện dùng TypeScript 7 và oxlint |
| TypeScript | 7.0 (theo template) | Nếu công cụ nào chưa hỗ trợ TS 7 thì hạ về 6.x — không ảnh hưởng thiết kế |
| React Router | 8.x | Định tuyến phía client, lazy load từng trang |
| TanStack Query | 5.x | Cache dữ liệu từ server, phân trang vô hạn, làm mới khi có sự kiện SSE |
| i18next + react-i18next | 27.x / 18.x | DEC-128: một locale `vi`, mọi chữ giao diện theo khóa |
| openapi-typescript | 7.x | **Tùy chọn** (§6.11): sinh kiểu TypeScript từ `/v3/api-docs`; bắt đầu bằng `types.ts` viết tay |
| oxlint | theo template | Lint nhanh |
| Thư viện headless cho Dialog/Menu/Combobox... | **Chưa chốt (OPEN-007)**: Base UI 1.x hoặc React Aria Components 1.x | UI-KIT mục 2 đề xuất dạng headless, giữ nguyên class `is-*` |
| Tiptap, KaTeX | thêm khi làm feature `post` | Theo FR (DEC-029, DEC-039) |

**Không dùng:** Tailwind (DD-UI-45), thư viện UI có sẵn giao diện (MUI...) vì design system đã có `components.css`
riêng, `EventSource` gốc của trình duyệt (không gửi được header Authorization — xem 6.9), thư viện ngày giờ
(dùng `Intl.DateTimeFormat` có sẵn với múi giờ Asia/Ho_Chi_Minh).

---

## 5. Backend

### 5.1 Modular monolith và ranh giới module

Backend chạy một ứng dụng Spring Boot với PostgreSQL. Mỗi package nghiệp vụ có bốn layer theo [ADR-002](../adr/ADR-002-four-layer-backend-modules.md). `IshareApplication` nằm tại `vn.ishare`. `workflow` tập hợp các điểm vào cần điều phối nhiều module.

- Dùng constructor injection theo interface của service trực tiếp xử lý thao tác, ví dụ `topic.service.interfaces.ClassificationService`. `ClassificationServiceImpl` là class Spring triển khai ở `topic.service.impl`. Mỗi service có interface riêng trong layer. Luồng gọi thẳng service theo phương thức cần dùng, bỏ lớp bọc tổng cấp module.
- Chỉ cho phép phụ thuộc từ tầng trên xuống service cần dùng của tầng thấp. Mỗi bảng có một module sở hữu: repository của bảng, luật nghiệp vụ và **mọi thao tác ghi** đi qua service của module đó.
- **Đọc xuyên module (Q7, X1):** lớp entity được import xuyên module như dữ liệu dùng chung để **đọc**: JPQL join, projection, `@ManyToOne` chỉ đọc (§5.4 mục 4). Không gọi setter trên entity của module khác và không dùng repository của module khác. Ví dụ `discovery` viết JPQL join `Post` với `User`; nhưng đổi trạng thái `User` thì gọi `AccountService`. Truy vấn đọc nhiều bảng phức tạp dùng SQL chỉ đọc đã duyệt ở §5.6.
- Giữ interface nhỏ ở hai điểm đảo chiều đã có: `GroupPostPolicy` và `AccountGate`. Các interface này mô tả quyết định mà module tầng dưới cần, với implementation ở tầng trên. Kiểm đồ thị và phạm vi import bằng một lớp test ArchUnit (§5.23).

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
| 7 | `notification` | `common`, `user`, `post`, `interaction`, `group`, `chat`, `administration` (đọc `Proposal` — Q7) |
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

Mũi tên chỉ chiều phụ thuộc mã nguồn, với các cạnh chính được minh họa. Đọc entity xuyên module (Q7) cũng chỉ theo chiều xuống của bảng này: module tầng thấp cần dữ liệu tầng cao thì module tầng cao ghi bản sao cần thiết vào bảng của tầng thấp qua service (ví dụ mốc hết ban ở `user`). Module tầng thấp có thể khai policy interface để tầng cao cài đặt, ví dụ `GroupPostPolicy` do `post` sở hữu. `workflow` là package điều phối kỹ thuật, không sở hữu bảng hay feature frontend. Danh sách package nghiệp vụ của ADR-001 vẫn gồm 11 module và `common`.

### 5.3 Bốn layer trong mỗi module

```text
vn.ishare.common/
├── controller/  PublicConfigController.java
├── service/
│   ├── interfaces/
│   │   └── FeatureSwitchService.java [interface]
│   └── impl/
│       └── FeatureSwitchServiceImpl.java [class]
├── repository/
│   └── ConfigSwitchRepository.java [interface — Spring Data JPA]
└── entity/      ConfigSwitch.java
```

| Layer | Trách nhiệm | Phụ thuộc trực tiếp trong module |
|---|---|---|
| `controller` | Route HTTP, lấy principal, kiểm tra đầu vào, ánh xạ response. DTO HTTP nằm cạnh controller. | `service` |
| `service` | Use case, kiểm quyền theo dữ liệu, giao dịch, điều phối, mapping kết quả, lỗi nghiệp vụ, job và client tích hợp. | `repository`, `entity` |
| `repository` | Interface Spring Data JPA (CRUD có sẵn, truy vấn theo tên hàm hoặc `@Query`, kể cả JPQL đọc entity của module khác); class SQL chỉ đọc cho §5.6. | `entity` (của module mình; entity module khác chỉ để đọc) |
| `entity` | JPA entity, enum lưu trữ nội bộ và bất biến trạng thái đơn giản. | Các kiểu dữ liệu cần cho entity |

Dùng constructor injection theo interface của lớp được gọi. Service trả record hoặc giá trị đơn giản cho controller và module khác. Repository và entity độc lập với service và controller. Module khác gọi các service được chọn theo §5.1 để ghi, và được đọc entity theo §5.1.

**Service:** đặt interface ở `service/interfaces/` và lớp triển khai ở `service/impl/`, ví dụ `common.service.interfaces.FeatureSwitchService` và `common.service.impl.FeatureSwitchServiceImpl` (`@Service`). Java dành riêng từ `interface`, nên dùng tên package `interfaces`. Đặt `@Transactional` ở public method của lớp impl chịu trách nhiệm. Quy ước cặp lớp cũng áp dụng cho các workflow service.

**Repository:** chỉ là **interface Spring Data JPA**, đặt thẳng trong `repository/`, **không có lớp impl**:

```java
public interface PostRepository extends JpaRepository<Post, Long> {
    Optional<Post> findByIdAndPublishState(Long id, PublishState state);   // truy vấn suy ra từ tên hàm
    @Query("select p from Post p where p.authorId = :authorId and p.publishState = :state")
    List<Post> findByAuthor(Long authorId, PublishState state);            // truy vấn JPQL khi tên hàm quá dài
}
```

Spring sinh lớp triển khai lúc chạy. Không đặt lớp tên `XxxRepositoryImpl` cạnh `XxxRepository` (Spring Data sẽ hiểu nhầm là phần mở rộng). Ngoại lệ duy nhất: truy vấn SQL đọc nhiều bảng của §5.6 (`SearchReadRepository`, `FeedReadRepository`, `TrendingReadRepository`, `LeaderboardReadRepository`, `DashboardReadRepository`) là **một class** `@Repository` dùng `JdbcClient`, không cần interface.

Controller, job, client, record và hàm tiện ích là class trực tiếp.

Bốn layer quy định vị trí và chiều phụ thuộc. DTO HTTP, cookie, cấu hình bảo mật HTTP và filter thuộc `controller`. Job, policy nội bộ và client tích hợp thuộc `service`. Projection SQL thuộc `repository`. Kiểu thể hiện trạng thái lưu trữ thuộc `entity` nếu chỉ dùng nội bộ. Số lớp trong từng layer do các luồng nghiệp vụ quyết định. Tách controller khi nhóm endpoint có vai trò hoặc hợp đồng riêng. Tách service theo ranh giới giao dịch, luật và vòng đời, ví dụ xử lý bài, bình luận, upvote và bình chọn. Giữ quy tắc ngắn và ánh xạ nhỏ ngay tại nơi sử dụng. Dùng repository riêng khi có truy vấn, khóa hoặc vòng đời lưu trữ riêng. Dữ liệu con cùng vòng đời có thể được lưu qua repository của đối tượng chính.

Các cây ở §5.7–5.18 bao phủ phạm vi đã chốt và đánh dấu thành phần phụ thuộc quyết định còn mở. Chỉ tạo package hay lớp khi triển khai luồng dùng nó. Module nội bộ có thể thiếu controller. Chỉ tạo package con khi có nhóm lớp cùng trách nhiệm cần tách rõ, ví dụ `administration.service.interfaces.appeal` và `administration.service.impl.appeal`. Lớp hỗ trợ có thể ở layer hoặc package con theo nghiệp vụ. Đặt record kết quả hoặc enum dùng chung gần nơi định nghĩa. Chỉ dùng package gốc khi kiểu được dùng qua nhiều layer hoặc có điểm đảo chiều theo §5.1. Bước mở đầu ở §11 chỉ là lát cắt kiểm tra skeleton.

### 5.4 Quy ước dữ liệu và JPA

1. **Lược đồ do Flyway quản lý.** `V1__init_schema.sql` sinh nguyên văn từ DB-SYS mục 6.1 (65 bảng, khóa chính,
   khóa ngoại, NOT NULL, UNIQUE) + bật extension `vector`, `pg_trgm`, `unaccent`. Migration seed thêm dữ liệu tham chiếu (9 công tắc, 5 huy hiệu, 11 Chủ đề ban đầu, chính sách đầu tiên). Thay đổi về sau luôn là
   migration mới; Hibernate chạy `ddl-auto: validate` để báo lệch giữa entity và bảng.
2. **Một bảng nghiệp vụ thuộc đúng một module** (Phụ lục A). Đặt JPA entity ở `entity` và repository ở `repository` của module sở hữu. Module khác được import entity để đọc (JPQL, projection), không ghi (§5.1). Các lớp dẫn xuất dùng projection. SQL chỉ đọc nhiều bảng ở §5.6 (đã duyệt).
3. **Khóa chính** `bigint GENERATED BY DEFAULT AS IDENTITY` ↔ `@Id @GeneratedValue(strategy = IDENTITY) Long id`.
   Ba bảng thống kê "lớp con" (`post_trending_stats`, `topic_trending_stats`, `tag_trending_stats`) dùng khóa
   của bảng cha làm khóa chính (không tự tăng).
4. **Khóa ngoại trong cùng module** → `@ManyToOne(fetch = LAZY)` (ví dụ `Comment.post`, `Warning.reportCase`).
   **Khóa ngoại sang module khác** → trường ghi được là cột id kiểu `Long` (ví dụ `Post.authorId`, `Bookmark.postId`).
   Để đọc, ưu tiên JPQL join theo id (`join User u on u.id = p.authorId`) hoặc projection. Chỉ thêm `@ManyToOne(fetch =
   LAZY) @JoinColumn(insertable = false, updatable = false)` chỉ đọc khi thật cần điều hướng. Không cascade xuyên module,
   không gọi setter của entity module khác (Hibernate sẽ flush thay đổi đó). Ràng buộc FK vẫn có ở DB.
5. **Kiểu cột**: `timestamptz` ↔ `Instant` (luôn UTC, DEC-127); `varchar(30)` có kiểu liệt kê ↔
   `@Enumerated(EnumType.STRING)`; `boolean is_xxx` ↔ trường `xxx` + getter `isXxx()`; `vector(1536)` ↔
   `@JdbcTypeCode(SqlTypes.VECTOR) @Array(length = 1536) float[]`; `text` ↔ `String`.
6. **Kiểu liệt kê** (54 kiểu của CD-SYS, Phụ lục B): kiểu chỉ một module dùng đặt ở `<module>.entity`; kiểu xuất
   hiện trong hợp đồng service liên module đặt ở package gốc của module sở hữu hợp đồng (ví dụ `GradeLevel` dùng ở
   user, post, statistics → `vn.ishare.user.GradeLevel`).
7. **Không `open-in-view`**: service đọc đủ dữ liệu trong giao dịch và trả DTO; controller không chạm entity.
8. **Thời gian**: lấy giờ hiện tại qua `Clock` (bean chung) để test các mốc 7/14/30 ngày bằng `Clock.fixed`.
   Mốc ngày/tuần/tháng (tuần bắt đầu thứ Hai) tính theo Asia/Ho_Chi_Minh qua `BusinessTime` (5.7.6).
9. **Xóa mềm/xóa cứng** theo DEC-129: chỉ xóa cứng khi an toàn (dữ liệu người dùng tự xóa, PII khi tài khoản DELETED);
   log, chat, thông báo giữ vĩnh viễn.

### 5.5 Gọi service và giao dịch

**Một module hoặc chỉ cần gọi xuống.** Gọi trực tiếp interface service trong cùng module hoặc ở tầng thấp hơn. Ví dụ `PostService` gọi `ClassificationService` trong cùng giao dịch gửi bài. Nếu gán Topic thất bại, thao tác gửi bài rollback.

**Luồng gọi nhiều module.** Controller của lệnh hoặc điểm vào job gọi service trong `workflow`. Service đó gọi các interface service theo thứ tự rõ ràng và truyền ID hoặc kết quả cần cho bước tiếp theo. Repository, JPA entity và luật nghiệp vụ thuộc module sở hữu. Với hiệu ứng ghi bắt buộc trong PostgreSQL, dùng cùng giao dịch do workflow điều phối, gồm thay đổi chính, điểm, thông báo đã lưu và xếp email nếu use case yêu cầu. Nếu một ghi bắt buộc thất bại, rollback cả lệnh.

**Việc chạy lâu dùng job theo trạng thái trong DB (Q3).** Request không chờ AI. Request chỉ ghi trạng thái "cần làm" trong giao dịch của nó rồi trả về: bài PENDING chưa vào hàng chờ (quét bài mới), `posts.rescan_requested_at` (quét lại khi sửa), bình luận chưa quét trong luồng vượt ngưỡng, `needs_embedding`. Job (§5.20) chọn việc bằng truy vấn có chỉ mục, gọi AI **ngoài** giao dịch, rồi áp kết quả trong một giao dịch riêng có kiểm trạng thái (còn PENDING, `rescan_requested_at`/`updated_at` còn đúng giá trị lúc đọc, chưa bị xóa). Kết quả cũ hoặc chạy lặp không đổi trạng thái lần hai; job chết giữa chừng thì lượt sau làm lại. Hai việc giữ đồng bộ vì màn hình cần kết quả ngay và người dùng chủ động chờ: gợi ý Topic và tóm tắt (có thời gian chờ), embedding câu truy vấn khi tìm kiếm. Mọi job `fixedDelay`, một instance.

**Job theo lịch** (hết hạn ban/thử thách, xóa tài khoản, xóa hẳn bài, chốt bảng xếp hạng, hoàn/trừ điểm): chọn và khóa hoặc cập nhật có điều kiện theo trạng thái nghiệp vụ để thao tác cùng đối tượng chỉ có hiệu lực một lần. Khi FR tính mốc chính xác (N × 24 giờ), đọc và kiểm quyền so mốc với `now` lúc đọc; job chỉ đưa DB về đúng trạng thái trong vòng một chu kỳ.

**Chính sách truy cập.** `post.service.interfaces.GroupPostPolicy` do `post` sở hữu. `group.service.impl.GroupPostPolicyImpl` đọc dữ liệu nhóm và luôn có mặt (không có bean thay thế khi cờ tắt). `GroupQueueService` gọi `PostModerationService` khi xử lý hàng chờ, tách khỏi bean chính sách. `common.service.interfaces.AccountGate` và `user.service.impl.AccountGateImpl` cùng áp hướng này cho trạng thái tài khoản, phiên và vai trò hiện tại.

**Cờ tính năng (GROUP_ENABLED, CHAT_ENABLED, GAMIFICATION_ENABLED).** Gọi `FeatureSwitchService.requireOn` chỉ ở **điểm vào của người dùng**: controller của `group` và `chat`; các điểm người dùng chạm bài nhóm (`GET /posts/{id}`, bình luận, upvote, poll, bookmark khi bài có `group_id`); `POST /posts|comments/{id}/upvote` và `GET /leaderboards`. Bỏ qua cờ khi vai trò hiện tại là ADMIN. Không đặt cờ trong service được `administration`, `workflow` hay job gọi (ví dụ M08 ẩn/khóa nhóm, kế nhiệm Owner, điểm, huy hiệu, `LeaderboardJob`). Truy vấn danh sách (feed, tìm kiếm, Trending, hồ sơ, bookmark, thông báo) không xét cờ (FR-M11-17, FR-M12-08, FR-M16-15).

**Không dùng event hay `@Async`.** Hiệu ứng phụ đồng bộ (điểm, thông báo, xếp email, SSE) được gọi **trực tiếp** bằng tên service, theo thứ tự viết trong code. Việc chạy lâu (quét AI, embedding) do job đọc trạng thái trong DB. Không có `ApplicationEventPublisher`, listener, bảng event hay `@Async`. Đổi lại, người đọc code thấy ngay một lệnh làm những gì.

**"Sau commit" làm thế nào.** Phương thức điểm vào của workflow (hoặc service chủ) **không** đặt `@Transactional`. Nó gọi bước ghi qua một bean khác có `@Transactional` (hoặc `TransactionTemplate.execute(...)`), bước ghi trả về thì giao dịch đã commit, sau đó mới gọi phần chạy sau commit:

```java
// PostScanJob (workflow) — @Scheduled(fixedDelay = 5 giây), không @Transactional
public void runOnce() {
    for (ScanTask t : postScanService.pickTasks(BATCH)) {          // bài PENDING chưa vào hàng chờ + bài có rescan_requested_at
        ScanCall call = postScanService.callAi(t);                  // gọi AI ngoài giao dịch (5 giây + thử lại 1 lần sau 2 giây)
        tx.execute(s -> contentWorkflow.applyScan(t, call));        // một giao dịch: kiểm trạng thái → PostScanService, AiFindingsService,
                                                                    // PointsService, NotificationService
        contentWorkflow.pushScanCompleted(t);                       // sau commit: SSE post.scan-completed cho tác giả
    }
}
```

Không gọi một method `@Transactional` khác **trong cùng lớp** (Spring bỏ qua giao dịch khi tự gọi chính mình). Lệnh `submit` commit trạng thái PENDING rồi trả ngay; frontend hiện "Đang kiểm duyệt" tới khi nhận SSE `post.scan-completed` hoặc tải lại bài. Admin được miễn quét hoặc AI tắt lúc gửi thì bài đăng ngay trong request (§8.2).

**SSE và SMTP.** Gọi đường đẩy SSE sau commit từ workflow hoặc service sở hữu thao tác. SSE là best-effort và client tải lại dữ liệu khi kết nối lại. `EmailQueueJob` trong `notification` gửi SMTP từ `notification_emails` sau khi hàng đợi đã commit, dùng quy tắc thử lại của M07. DEC-135 tiếp tục quy định kênh SSE tới trình duyệt.

### 5.6 Truy vấn đọc xuyên module (đã duyệt)

Theo ADR-001, mỗi bảng có đúng một module sở hữu và module đó thực hiện mọi thao tác ghi. Đọc xuyên module theo §5.1: JPQL/projection trên entity của module khác là cách mặc định (Q7). Ba nhóm truy vấn dưới đây **đã duyệt** dùng SQL chỉ đọc xuyên bảng (`JdbcClient`) để lọc, xếp hạng và phân trang trong DB:

| Vị trí dự kiến | Mục đích |
|---|---|
| `discovery.repository` | Search, feed và trending: lọc, xếp hạng và phân trang keyset trên nguồn post, topic, group, interaction và user. |
| `statistics.repository.reward` | Tính bảng xếp hạng từ dữ liệu upvote theo chu kỳ của DEC-242/243. |
| `statistics.repository.dashboard` | Tổng hợp ba trang Admin Stats, gồm tỷ lệ Topic AI được giữ theo DEC-203. |

Ghi allowlist bảng/cột ở đầu mỗi class SQL. Điều kiện "bài hiển thị" và "phạm vi Following" dùng chung một chỗ (`VisiblePostSql`, `FollowingScopeSql` — §5.16), không viết lại ở từng repository. Repo riêng của module vẫn quản các ghi đích như `*_trending_stats`. Test SQL trên PostgreSQL kể cả Guest và thành viên/không thành viên nhóm Private, bài ẩn danh, thứ tự ổn định khi trùng điểm và con trỏ qua nhiều trang. Dùng `EXPLAIN` với dữ liệu đại diện khi chọn chỉ mục. Kiểm tra từng truy vấn trong review vì kiểm ranh giới import Java chỉ thấy phụ thuộc kiểu.

### 5.7 Module `common` — Nền dùng chung (tầng 1)

**Mục đích.** `common` cung cấp bảo mật, lỗi, phân trang, SSE, vận chuyển mail, lưu tệp, rate limit, công tắc cấu hình, audit log, thời gian và cơ chế claim. Các chính sách nghiệp vụ ở module sở hữu. Ví dụ `common.service.interfaces.AccountGate` khai hợp đồng, còn `user.service.impl.AccountGateImpl` dùng trạng thái tài khoản để trả kết quả. Các lớp gọi `common` dùng trực tiếp service kỹ thuật tương ứng.

**Bảng sở hữu:** `config_switches` (ConfigSwitch), `moderation_logs` (ModerationLog), `admin_logs` (AdminLog).

**Cấu trúc khi hoàn tất phạm vi module**

```text
vn.ishare.common/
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
│   ├── ConfigSwitchRepository.java [interface — Spring Data JPA]
│   ├── ModerationLogRepository.java [interface — Spring Data JPA]
│   └── AdminLogRepository.java [interface — Spring Data JPA]
└── entity/        ConfigSwitch, ModerationLog, AdminLog
```

**Các lớp phối hợp theo luồng.** Cấu hình: `PublicConfigController → FeatureSwitchService → ConfigSwitchRepository → ConfigSwitch`. Bảo mật và lỗi đi qua bộ lọc và handler HTTP. Các luồng SSE, SMTP, lưu tệp, rate limit và audit có service/adapter theo tài nguyên kỹ thuật mà chúng quản lý. `AuditService` thực hiện đọc và ghi log.

#### 5.7.1 Cấu hình và công tắc hệ thống

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Gom cấu hình riêng của iShare đọc từ `application.yml`/biến môi trường: múi giờ nghiệp vụ, JWT, CORS, mail, OpenAI, Cloudinary. **Hằng số nghiệp vụ không đặt ở đây** (DEC-090: viết cứng ở module sở hữu) | — (record: `security()`, `openai()`…) |
| Một công tắc: `name` (ConfigSwitchName), `status` (ON/OFF) | getter/setter |
| 9 công tắc: AI_ENABLED, AI_SEARCH, AI_MODERATION, AI_TOPIC_SUGGESTION, MAINTENANCE_MODE, REGISTRATION_PAUSED, GROUP_ENABLED, CHAT_ENABLED, GAMIFICATION_ENABLED (CD-M10) | — |
| Đọc công tắc cho mọi module, có cache trong bộ nhớ (một instance). Chỉ luồng quản trị hệ thống được gọi thao tác đổi công tắc | `boolean isOn(ConfigSwitchName name)`<br>`boolean isAiOn(ConfigSwitchName moduleSwitch)` — công tắc AI hai tầng: tổng AND riêng (DEC-093)<br>`Map<ConfigSwitchName, Boolean> snapshot()`<br>`void set(ConfigSwitchName name, SwitchStatus status)` — cập nhật DB, đồng bộ cache sau commit<br>`void requireOn(ConfigSwitchName name, CurrentUser user)` — ném `FEATURE_DISABLED` nếu đang tắt, **trừ khi** vai trò hiện tại là ADMIN (Group/Chat/Gamification — FR-M11-17, FR-M12-08, FR-M16-15). Chỉ gọi ở điểm vào người dùng (§5.5) |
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
| Mã hóa con trỏ keyset → chuỗi base64url mờ đục. Khóa con trỏ = khóa sắp xếp + id (ví dụ Top bình luận: số upvote, thời điểm, id) | `String encode(Instant time, long id)`, `String encode(long score, Instant time, long id)`, `Position decode(String cursor)` |

#### 5.7.3 Xác thực, phân quyền, cổng chặn

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Chuỗi filter: stateless, JWT resource server, quy tắc đường dẫn (Guest đọc công khai; `/mod/**` cần MODERATOR; `/admin/**` cần ADMIN; còn lại cần đăng nhập), CORS, gắn `RequestGateFilter` sau bước xác thực JWT và trước bước phân quyền. Quy tắc `/mod/**`, `/admin/**` xét **vai trò hiện tại từ gate**, không theo claim trong JWT (BR-M10-08) | `SecurityFilterChain apiSecurity(HttpSecurity …)`<br>`RoleHierarchy roleHierarchy()` — ADMIN ⊃ MODERATOR ⊃ USER<br>`JwtAuthenticationConverter jwtAuthenticationConverter()` — claim `roles` → `ROLE_*` (chỉ là giá trị ban đầu)<br>`CorsConfigurationSource corsConfigurationSource(...)` |
| Khóa ký HS256 từ `ISHARE_JWT_SECRET` (≥ 32 byte); bean `JwtEncoder`, `JwtDecoder`, `Clock` | `SecretKey jwtSecretKey(...)`, `JwtDecoder jwtDecoder(...)`, `JwtEncoder jwtEncoder(...)`, `Clock clock()` |
| `user.service.interfaces.AccessTokenService` phát access token 1 giờ (DEC-017). Claim: `sub` = userId, `roles` = [vai trò], `sid` = id phiên (`login_sessions.id`) | `IssuedToken issue(long userId, String role, long sessionId)` |
| `user.service.TokenHasher` băm refresh token/magic link token (SHA-256) trước khi lưu DB — DB không giữ token gốc | `String hash(String raw)`, `String newOpaqueToken()` (32 byte ngẫu nhiên, base64url) |
| `user.controller.RefreshCookies` quản lý cookie refresh token: HttpOnly, Secure, SameSite=Strict, `Path=/api/v1/auth`, 30 ngày | `ResponseCookie issue(String refreshToken)`, `ResponseCookie clear()`, `String name()` |
| `user.service.GoogleIdTokenVerifier` kiểm ID token Google (chữ ký theo JWKS của Google, `aud` = client id iShare, email đã xác minh) — DEC-010 | `GoogleIdentity verify(String idToken)` → `(googleSubject, email, emailVerified, name)` |
| Người dùng của request: `id`, `sessionId` (từ JWT) và `role` **lấy từ kết quả gate** (vai trò hiện tại trong DB). Controller lấy rồi truyền `userId` vào service | `static Optional<CurrentUser> find()`, `static CurrentUser require()`, `static Long viewerIdOrNull()`, `boolean isModerator()`, `boolean isAdmin()` |
| `common` hỏi `user`: phiên còn hiệu lực không, tài khoản còn được đi tiếp không, vai trò hiện tại là gì. Cache ngắn theo userId; xóa cache khi thu hồi phiên, đổi trạng thái, đổi vai trò | `GateResult check(long userId, long sessionId, String path)` → `decision` (`ALLOW, SESSION_REVOKED, BANNED, ONBOARDING_REQUIRED, POLICY_CONSENT_REQUIRED, INVALID_ACCOUNT`) + `role`. Ban tạm có `ends_at ≤ now` coi như hết hiệu lực, không chờ job (FR-M01-05.17) |
| Cổng chặn chung sau khi xác thực, theo thứ tự: (1) bảo trì — chặn mọi người trừ ADMIN (SCR-SHARED-03); (2) phiên `sid` đã thu hồi hoặc hết hạn → 401 `UNAUTHENTICATED` (FR-M01-09.03, 10.02); (3) thay authorities trong `SecurityContext` bằng vai trò hiện tại; lệch với JWT ở `/mod/**`, `/admin/**` → 403 `FORBIDDEN`, frontend gọi refresh để lấy token mới; (4) `GateDecision` theo bảng allowlist bên dưới. Request **chưa đăng nhập** tạo tài khoản (`/auth/register`, `/auth/google` với email mới) cũng bị chặn khi bảo trì (FR-M01-01.12); các đường chưa đăng nhập mở phiên cho tài khoản có sẵn (`login`, `google`, `refresh`, `password/reset`, `reactivate`) do service kiểm sau khi xác thực: bảo trì và vai trò ≠ ADMIN → `MAINTENANCE`, không mở phiên (FR-M01-05.19) | `doFilterInternal(...)` |
| 401 dạng ProblemDetail: token hết hạn → `TOKEN_EXPIRED`, thiếu/sai → `UNAUTHENTICATED` | `commence(...)` |
| Ghi ProblemDetail ra response cho lỗi xảy ra trong filter | `void write(HttpServletResponse, ErrorCode, String detail)` |

Giữ `JwtConfig` ở `common.controller` để gắn các bean bảo mật HTTP. `IssuedToken` và `GoogleIdentity` có thể là record lồng trong lớp ở `user.service` sử dụng chúng. `GateResult` và `GateDecision` nằm trong hợp đồng `AccountGate`.

**Đường được đi qua theo `GateDecision`** (ngoài `/config/public`, `/policies/current`, `/stream` và các đường đọc công khai):

| Quyết định | Mã trả về các đường khác | Đường được đi qua |
|---|---|---|
| `BANNED` | 403 `ACCOUNT_BANNED` | `GET /me`, `GET /me/ban`, khiếu nại lệnh ban hiện tại (`POST /appeals`, `GET /appeals/**`), `POST /auth/password/forgot\|reset`, `POST /auth/logout` (FR-M01-05.05–09, 05.18) |
| `ONBOARDING_REQUIRED` | 403 kèm `step` | `GET /me`, `PUT /me/setup`, `POST /auth/register/resend`, `POST /auth/verify-email`, `POST /auth/logout` (FR-M01-03.08/09) |
| `POLICY_CONSENT_REQUIRED` | 403 | `GET /me`, `POST /me/policy-consent`, `POST /me/deactivate`, `POST /auth/logout` (FR-M01-16.03, BR-M01-45) |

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
| Giới hạn tần suất có hai loại (Q6). (a) **Giới hạn nghiệp vụ FR đã chốt, đếm từ DB** khi bảng đã có cột thời điểm — module sở hữu tự đếm bằng truy vấn có chỉ mục, đúng cả sau khi khởi động lại: chat 30 tin/60 giây theo (người gửi, cuộc) trên `messages.sent_at` (FR-M16-05.05); gửi lại email xác minh 60 giây trên `magic_links.sent_at`; gửi lại mã kích hoạt 60 giây trên `reactivation_codes.sent_at` (FR-M01-11.09); tạo nhóm 5 trong 24 giờ trượt trên `groups.created_at` theo `creator_id`, tính cả nhóm đã xóa, áp cả Admin (BR-M11-03). (b) **Chống lạm dụng, trong bộ nhớ** (một instance) | (a) truy vấn đếm ở service sở hữu, ném `BusinessException(RATE_LIMITED).with("retryAfterSeconds", …)`<br>(b) `void check(String key, RateLimitRule rule)` → ném `RATE_LIMITED` kèm `retryAfterSeconds`; `boolean tryAcquire(String key, RateLimitRule rule)` |
| `limit`, `window` cho loại (b). Module khai hằng của mình: tìm kiếm Guest 30/10 mỗi phút, User 45/20 (DEC-063); gợi ý chủ đề 10/60 giây (DEC-100, DEC-144) | — |

#### 5.7.6 Mốc thời gian

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Mọi mốc ngày/tuần/tháng theo **Asia/Ho_Chi_Minh** (DEC-127), không DST. Dùng cho bảng xếp hạng tuần/tháng (M12), bộ lọc Hôm nay/7/30 ngày (M15), "tuần" của Ngôi sao tuần | `ZoneId zone()`<br>`LocalDate today()`<br>`Instant startOfDay(Instant t)`<br>`Instant startOfWeek(Instant t)` — thứ Hai 00:00 giờ VN<br>`Instant startOfMonth(Instant t)`<br>`Instant from(StatPeriod period)` — mốc bắt đầu của bộ lọc |
| TODAY, LAST_7_DAYS, LAST_30_DAYS, ALL_TIME (CD-M13). `from` = `startOfDay(hôm nay − (n − 1) ngày)` theo giờ VN (7 ngày gồm hôm nay), `to` = now; ALL_TIME không có `from`. Đơn vị cột xu hướng: giờ (TODAY), ngày (7/30 ngày), tháng (ALL_TIME, từ tháng của tài khoản đầu tiên) (FR-M15) | `Instant from(StatPeriod)`, `ChronoUnit bucket(StatPeriod)` |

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
không ai giữ). Nhận xử lý dùng cập nhật có điều kiện (`… WHERE holder_id IS NULL OR last_holder_action_at < :cutoff`).

**Luật "chỉ một" chặn bằng DB.** Các luật chỉ cho phép một bản ghi đang mở dùng chỉ mục duy nhất một phần, không dựa
vào kiểm trong code: một vụ OPEN cho mỗi đối tượng; một báo cáo của mỗi người trong một vụ; một khiếu nại cho mỗi biện
pháp (khiếu nại gộp chiếm cả khóa bài và khóa cảnh cáo AI); một yêu cầu PENDING cho mỗi (cuộc chat/nhóm, người); một ban
ACTIVE mỗi tài khoản. Lệnh đưa người vào nhóm chat khóa dòng `conversations` (`SELECT … FOR UPDATE`) rồi mới đếm 100
thành viên. Vi phạm → 409 `CONFLICT` (FR-M08-01, FR-M09-01, FR-M16-08).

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
vn.ishare.user/
├── UserSummary, PublicAuthor, UserRestriction, UserAdminView, UserSearchCriteria, ProfileUpdate, UserRole, AccountStatus, GradeLevel, WarningLevel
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
│   ├── UserRepository.java [interface — Spring Data JPA]
│   ├── ProfileRepository.java [interface — Spring Data JPA]
│   ├── LoginSessionRepository.java [interface — Spring Data JPA]
│   ├── MagicLinkRepository.java [interface — Spring Data JPA]
│   ├── ReactivationCodeRepository.java [interface — Spring Data JPA]
│   ├── PolicyVersionRepository.java [interface — Spring Data JPA]
│   ├── PolicyConsentRepository.java [interface — Spring Data JPA]
│   └── UserWarningStatusRepository.java [interface — Spring Data JPA]
└── entity/        User, Profile, LoginSession, MagicLink, ReactivationCode, PolicyVersion, PolicyConsent, UserWarningStatus, VerificationLevel, MagicLinkPurpose
```

**Các lớp phối hợp theo luồng.** `AuthService` xử lý đăng ký và đăng nhập, `SessionService` quản lý phiên và xoay refresh token. `EmailVerificationService` và `PasswordService` có vòng đời token khác nhau. `AccountService`, `ProfileService`, `PolicyService` xử lý trạng thái, hồ sơ, chính sách. `AccountLifecycleJob` (workflow) gọi service cho mốc cảnh báo và xóa; `AccountGateImpl` kiểm phiên, trạng thái và vai trò qua dữ liệu do user sở hữu.

**Phương thức service được module khác gọi**

| Service và hàm | Ai gọi | Ý nghĩa |
|---|---|---|
| `UserQueryService` · `Optional<UserSummary> findSummary(long userId)` | hầu hết module | Thông tin hiển thị tối thiểu: id, username, displayName, avatarUrl, status, role, gradeLevel |
| `UserQueryService` · `Map<Long, UserSummary> findSummaries(Collection<Long> userIds)` | post, notification, discovery... | Lấy theo lô, tránh N+1 khi dựng danh sách |
| `UserQueryService` · `PublicAuthor publicAuthor(UserSummary s, Viewer viewer)` | post, notification, chat, discovery | Tên/avatar được phép hiện: DEACTIVATED → "Tài khoản tạm thời vô hiệu hoá", DELETED → "[Người dùng đã xóa]", avatar mặc định, `profileLinkable = false`; Mod/Admin thấy tài khoản DEACTIVATED thật. Thay ở backend để API không lộ danh tính (BR-M01-41, FR-M01-13) |
| `UserQueryService` · `UserRestriction getRestriction(long userId)` | post, discovery, statistics | Mức cảnh cáo + thời hạn + bị ban. `probation_ends_at ≤ now` coi như đã giảm mức, không chờ job. Hàm tiện: `canCreatePost()` (cấm khi MEDIUM/HEAVY/BANNED), `canComment()` (cấm khi HEAVY/BANNED), `isSearchDownranked()` (HEAVY ×0.5), `isHiddenFromLeaderboard()` (HEAVY/BANNED/DEACTIVATED) — DEC-079, DEC-118, DEC-122, FR-M12-04.17 |
| `AccountService` · `void applyWarningStatus(long userId, int warningCount, Instant probationEndsAt)` | administration | Ghi lại `user_warning_statuses` sau khi cảnh cáo/bỏ cảnh cáo/hết thử thách |
| `AccountService` · `UserWarningStatusView getWarningStatusForUpdate(long userId)` | administration | Đọc mức hiện tại có khóa dòng trước khi ra cảnh cáo (tránh hai cảnh cáo đồng thời tính sai mức) |
| `AccountService` · `void changeStatus(long userId, AccountStatus to, String reason, Instant banEndsAt)` | administration | Ban/gỡ ban (DEC-080, DEC-089); lưu mốc hết ban tạm vào trạng thái hạn chế do `user` sở hữu (`user_warning_statuses.ban_ends_at`) để cổng chặn so mốc lúc đọc mà không đọc ngược lên `administration`; thu hồi mọi phiên khi ban; xóa cache gate; trả thay đổi trạng thái cho luồng gọi |
| `AccountService` · `void changeRole(long userId, UserRole to)` | administration | Chấp nhận đề xuất Mod/Admin, giáng/thu hồi (DEC-091) |
| `AccountService` · `int addPoints(long userId, int delta)` | statistics | `UPDATE … SET total_points = total_points + :delta RETURNING total_points`; trả tổng mới để xét huy hiệu (DEC-121, FR-M12-03) |
| `AccountService` · `void markDeleted(long userId)` | workflow | DELETED: xóa email, mật khẩu, liên kết Google, tên hiển thị, hồ sơ, đồng ý chính sách, phiên, magic link, mã kích hoạt; giữ username (FR-M01-12.02/08) |
| `UserQueryService` · `PageResponse<UserAdminView> search(UserSearchCriteria c, int page, int size)` | administration | Danh sách người dùng ở Admin Panel (SCR-M10-01); khớp tên không dấu, mọi vị trí, gần đúng (unaccent + trigram, như gợi ý người dùng của `discovery`); `UserAdminView.isRoot` (FR-M10-01) |
| `UserQueryService` · `Optional<Long> findIdByUsername(String username)` | discovery, post | Đổi `@username` → id |

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

**Năng lực cần hỗ trợ theo phạm vi module**

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Không cần đăng nhập. Cookie refresh chỉ gửi tới đường dẫn này | `POST /register`, `POST /register/resend`, `POST /verify-email`, `POST /login`, `POST /google`, `POST /refresh`, `POST /logout`, `POST /password/forgot`, `POST /password/reset`, `POST /reactivate/request`, `POST /reactivate` |
| Thao tác của chính người dùng | `GET /me`, `PUT /me/setup` (bước 3, multipart có avatar tùy chọn — SC-M01-001), `PATCH /me/profile`, `PUT /me/avatar`, `PUT /me/password`, `POST /me/deactivate`, `POST /me/policy-consent`, `GET /me/warning-status` (SCR-M08-05), `GET /me/sessions`, `DELETE /me/sessions/{id}` |
| Hồ sơ công khai | `GET /api/v1/users/{username}` |
| Chính sách hiện hành (SCR-M01-09) | `GET /api/v1/policies/current` |
| Bước 1 đăng ký, đăng nhập | `RegisterResult register(email, password, policyVersionId)` — bắt buộc đồng ý chính sách (DEC-138), chặn khi REGISTRATION_PAUSED hoặc bảo trì<br>`LoginResult login(email, password, device)` — cổng: DELETED bị từ chối; DEACTIVATED bị từ chối, giữ trạng thái, trả gợi ý tới `/reactivate` (FR-M01-05.04); BANNED có phiên giới hạn theo allowlist §5.7.3; ACTIVE chưa hoàn tất xác minh thì tiếp tục bước còn thiếu (BR-M01-18, DEC-085); bảo trì và vai trò ≠ ADMIN → `MAINTENANCE`<br>`LoginResult loginWithGoogle(idToken, acceptedPolicyVersionId?, device)` — kiểm ID token, tự liên kết email đã xác minh (DEC-010). Hai pha: email mới chưa kèm đồng ý → `SIGNUP_CONSENT_REQUIRED`, không ghi gì; gửi lại kèm `acceptedPolicyVersionId` thì tạo tài khoản ở EMAIL_VERIFIED (DEC-014, FR-M01-04.07/12/13) |
| Phiên đăng nhập + refresh token xoay vòng (DEC-017) | `IssuedSession open(userId, device)` — tạo `login_sessions`, lưu **băm** refresh token<br>`IssuedSession rotate(rawRefreshToken)` — đổi token mới, vô hiệu token cũ; token cũ dùng lại → thu hồi cả phiên (phát hiện đánh cắp)<br>`void revoke(sessionId)`, `void revokeAllExcept(userId, keepSessionId)` (quên mật khẩu — DEC-016), `void revokeAll(userId)` (ban) — sau commit đẩy SSE `session.revoked` tới các tab của người đó |
| Bước 2: magic link 1 giờ, gửi lại sau 60 giây đếm từ `magic_links.sent_at` (DEC-016) | `void sendVerification(userId)`, `void resend(email)` (chưa có phiên ở bước này), `void verify(rawToken)` |
| Quên/đặt lại/đổi mật khẩu | `ResetRequestOutcome requestReset(email)` → `SENT_OR_UNKNOWN` (câu chung, kể cả email không tồn tại), `GOOGLE_ACCOUNT`, `DEACTIVATED`; trả 200 kèm `outcome`, không dùng mã lỗi (FR-M01-09.13–15); magic link 15 phút<br>`LoginResult reset(rawToken, newPassword)` — thu hồi phiên khác, tự đăng nhập (bảo trì → `MAINTENANCE` trừ ADMIN)<br>`void change(userId, oldPassword, newPassword)` — không thu hồi phiên; tài khoản Google không có mật khẩu → lỗi hướng dẫn |
| Vòng đời tài khoản (DEC-019) | `void completeSetup(userId, SetupCommand)` — username 3–20 ký tự chữ/số/gạch dưới, duy nhất không phân biệt hoa thường (DEC-015); avatar tùy chọn<br>`void deactivate(userId)` — bắt đầu 14 ngày<br>`void requestReactivation(email)` (cách nhau 60 giây theo `reactivation_codes.sent_at`), `LoginResult reactivate(email, code)` — đếm số lần nhập sai; tự so `deactivation_ends_at` với `now`, quá hạn thì từ chối dù job chưa chạy (FR-M01-11.05)<br>`void consentToPolicy(userId, policyVersionId)` |
| Hồ sơ (M02) | `ProfileView getProfile(username, viewerId)` — hai ngữ cảnh chủ/khách (DEC-023); hồ sơ DEACTIVATED/DELETED → `NOT_FOUND`<br>`void updateProfile(userId, ProfileUpdate u)` — `username`, `displayName`, `bio` (≤ 155 ký tự, DEC-022), `gradeLevel`. PATCH: trường vắng = không đổi, `gradeLevel: null` = bỏ chọn; đổi username nhả tên cũ ngay, trùng → `USERNAME_TAKEN` (FR-M01-03.15, FR-M02-03)<br>`String changeAvatar(userId, MultipartFile)` — ảnh JPEG/PNG/WebP ≤ 5MB, xóa ảnh cũ (DEC-021) |
| Phiên bản chính sách | `PolicyVersion current()`, `boolean hasConsentedToCurrent(userId)` |
| Cài đặt SPI `AccountGate` cho `RequestGateFilter` (§5.7.3) | `GateResult check(userId, sessionId, path)` |
| Mốc vòng đời tài khoản, `AccountLifecycleJob` mỗi phút | `List<Long> dueForDeletion(Instant now)` — `deactivation_ends_at ≤ now`<br>`List<Long> dueForDeletionWarning(Instant now)` — `deactivation_ends_at − 24h ≤ now`, chưa cảnh báo; đánh dấu đã cảnh báo cùng giao dịch xếp email để chỉ gửi một lần (BR-M01-32) |
| Mã lỗi riêng (chỉ khi frontend xử lý khác — §6.5) | `EMAIL_TAKEN`, `USERNAME_TAKEN`, `INVALID_CREDENTIALS`, `MAGIC_LINK_EXPIRED`, `MAGIC_LINK_USED`, `GOOGLE_ACCOUNT_NO_PASSWORD`, `REACTIVATION_CODE_INVALID`, `REFRESH_TOKEN_INVALID`, `SIGNUP_CONSENT_REQUIRED`. Username sai định dạng dùng `VALIDATION_FAILED`; gửi lại quá sớm dùng `RATE_LIMITED` |

### 5.9 Module `ai` — AI (tầng 2)

**Mục đích.** Lớp hỗ trợ gọi OpenAI: chấm điểm kiểm duyệt, embedding, gợi ý chủ đề, tóm tắt; ghi nhật ký các lần gọi
theo FR-M13-08; tôn trọng công tắc AI và xử lý lỗi tạm thời. **Không quyết định nghiệp vụ**: `ai` chỉ trả điểm/kết quả, module gọi
tự quyết (DEC-005). Không có endpoint HTTP riêng (tóm tắt đi qua `post`).
**Nguồn BA:** M13. **Phụ thuộc:** `common`.

**Bảng sở hữu:** `ai_decision_logs` (AiDecisionLog — DEC-133), `post_summaries` (PostSummary).
**Kiểu liệt kê:** công khai `ViolationCategory`, `ScoreBand`; nội bộ `AiCallType`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
vn.ishare.ai/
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
│   ├── AiDecisionLogRepository.java [interface — Spring Data JPA]
│   └── PostSummaryRepository.java [interface — Spring Data JPA]
└── entity/        AiDecisionLog, PostSummary, AiCallType
```

**Các lớp phối hợp theo luồng.** `AiService` xử lý kiểm duyệt, embedding và gợi ý, điều phối cấu hình, retry/fallback và ghi quyết định. `OpenAiClient` chịu trách nhiệm gọi nhà cung cấp. `SummaryService` quản lý tóm tắt và cache lưu trữ. Module dùng các điểm vào nội bộ.

**Phương thức của `AiService` được module khác gọi**

| Hàm | Ai gọi | Ý nghĩa |
|---|---|---|
| `ModerationResult scan(ScanInput input, AiSubject subject)` | post (bài, bình luận) — gọi từ job, ngoài giao dịch | `ScanInput` = tiêu đề, chữ, poll và ảnh; không gửi tài liệu (FR-M13-02.01). Một lần gọi Moderation API → điểm cao nhất trong 4 nhóm (DEC-097) và **băng điểm**: ≥ 0.9 HIGH, 0.5–0.9 SUSPICIOUS, < 0.5 CLEAN (DEC-098). `outcome`: `SCORED` / `AI_OFF` (Admin tắt — module gọi dùng fallback) / `FAILED` (lỗi tạm thời sau 1 lần thử lại — DEC-099) |
| `Optional<float[]> embed(String text, AiSubject subject)` | post (`EmbeddingJob`) | Vector 1536 chiều (text-embedding-3-small — DEC-095); rỗng khi AI tắt/lỗi |
| `Optional<float[]> embedQuery(String q)` | discovery (đồng bộ khi tìm) | Như trên nhưng **không** ghi `ai_decision_logs`, không lưu câu truy vấn (FR-M13-08.01, RULE-M06-002); rỗng → full-text |
| `TopicSuggestionResult suggestTopics(String title, String content, List<String> catalog, AiSubject subject)` | topic | GPT-4o-mini chọn tối đa 3 tên trong danh mục hiện tại; bỏ tên ngoài danh mục, giữ tên đúng; không còn tên nào → `failed` (DEC-132, DEC-144) |
| `SummaryResult summarize(long postId, String title, String contentText)` | post (đồng bộ, người dùng bấm và chờ) | Tóm tắt bài dài (SCR-M13-01); dùng bản lưu nếu `created_at > now − 24h`, nếu không thì gọi AI; AI tắt/lỗi → `UNAVAILABLE` (FR-M13-06/07) |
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
| Tóm tắt và lưu | `SummaryResult summarize(postId, title, contentText)`, `void invalidate(postId)` (bài đổi tiêu đề/nội dung) |
| Ghi nhật ký (DEC-133, FR-M13-08): chỉ cho `MODERATION_SCAN`, `POST_EMBEDDING`, `TOPIC_SUGGESTION`; mỗi lời gọi logic **một** bản ghi (gộp lần thử lại; thành công nếu một trong hai lần có kết quả); không ghi khi `AI_OFF`; quét luồng bình luận ghi mỗi bình luận một bản ghi. `summarize`, `embedQuery` không ghi | `void log(AiCallType type, AiSubject s, boolean success, String rawOutput, ScoreBand band)` |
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
vn.ishare.topic/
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
│   ├── TopicRepository.java [interface — Spring Data JPA]
│   ├── TagRepository.java [interface — Spring Data JPA]
│   ├── PostTopicRepository.java [interface — Spring Data JPA]
│   ├── PostTagRepository.java [interface — Spring Data JPA]
│   ├── TopicSuggestionRepository.java [interface — Spring Data JPA]
│   └── TopicSuggestionFeedbackRepository.java [interface — Spring Data JPA]
└── entity/        Topic, Tag, PostTopic, PostTag, TopicSuggestion, SuggestedTopic, TopicSuggestionFeedback, ChosenTopic, TagStatus, TopicSuggestionStatus
```

**Các lớp phối hợp theo luồng.** `TopicCatalogService` quản lý danh mục, gộp/xóa và trả kết quả cho luồng gọi. `TagService` chuẩn hóa, kiểm trạng thái và ghi audit. `ClassificationService` cập nhật phân loại bài khi `PostService` gọi trực tiếp. `TopicSuggestionService` gọi AI và lưu kết quả, trạng thái stale và feedback.

**Phương thức service được module khác gọi** (chủ yếu `post`)

| Service và hàm | Ý nghĩa |
|---|---|
| `TopicCatalogService` · `List<TopicRef> listCatalog()` | Danh mục Chủ đề hiện tại (11 chủ đề ban đầu — DEC-048) |
| `ClassificationService` · `void assignToPost(long postId, Set<Long> topicIds, List<String> tagNames, boolean submitting)` | Ghi `post_topics`/`post_tags`. Khi `submitting`: bắt buộc 1–3 Chủ đề; nháp được 0 (DEC-142). Tag ≤ 5, ≤ 30 ký tự không tính "#", chỉ chữ/số/gạch dưới và có ít nhất một chữ, chuẩn hóa chữ thường, tự tạo nếu chưa có (DEC-051, DEC-143). Tên Tag đang vô hiệu hóa không gắn mà lưu vào `posts.inactive_tag_text` (giả định theo BR-M05-27: bài hiện "#abc" như chữ thường tới khi được sửa; lần lưu sau tính lại từ ô Tag) |
| `ClassificationService` · `PostClassification getClassification(long postId)` / `Map<Long, PostClassification> getClassifications(Collection<Long> postIds)` | Chủ đề + Tag (đang hoạt động) + phần chữ Tag bị vô hiệu hóa của bài, lấy theo lô cho danh sách |
| `TopicSuggestionService` · `TopicSuggestionView suggestForPost(long postId, Long authorId, String title, String contentText)` | Gợi ý tối đa 3 Chủ đề (DEC-050) từ **nội dung đang soạn** do frontend gửi lên (có thể chưa lưu); lưu `content_hash` (băm tiêu đề + chữ). Nội dung < 20 từ (DEC-144) → `CONTENT_TOO_SHORT`; giới hạn 10 lần/60 giây/người trong bộ nhớ (DEC-100, DEC-144); AI tắt → `FEATURE_DISABLED`; lỗi → thông báo không chặn (DEC-132). Đồng bộ, có thời gian chờ (FR-M05-02) |
| `TopicSuggestionService` · `void recordFeedback(long postId, Set<Long> finalTopicIds, String currentHash)` | Gọi khi `submit` và khi lưu bản sửa của bài đã gửi; chỉ ghi khi hash khớp và lượt gợi ý chưa kết thúc, rồi kết thúc lượt (DEC-050, FR-M05-02.12/13). Cảnh báo "gợi ý lỗi thời" do frontend tự hiện khi chữ đổi |
| `ClassificationService` · `void changeByModerator(long actorId, long postId, Set<Long> topicIds, List<String> tagNames, String reason)` | Mod/Admin đổi Chủ đề/Tag bài người khác: không báo tác giả, không vào lịch sử sửa công khai; lý do tùy chọn; Mod ghi moderation log, Admin ghi `AuditService.both` CHANGE_POST_TOPIC_TAG (DEC-142, DEC-146, FR-M05-11.07) |

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

**Năng lực cần hỗ trợ theo phạm vi module**

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Công khai: danh sách Chủ đề và Tag (SCR-M05-01) | `GET /api/v1/topics`, `GET /api/v1/tags?query=&cursor=` |
| Quản lý danh mục (SCR-M05-02/03) | `POST /` (thêm), `POST /{id}/merge` (gộp vào Chủ đề đích), `DELETE /{id}` |
| Quản lý Tag (SCR-M05-04) | `GET /`, `POST /{id}/disable`, `POST /{id}/enable` |
| Luật danh mục (DEC-141) | `TopicRef add(actorId, name)` — tên duy nhất, so sánh bỏ hoa/thường và khoảng trắng thừa, giữ dấu<br>`void merge(actorId, sourceId, targetId)` — chuyển bài sang đích (bài có cả hai giữ đích một lần), xóa nguồn<br>`void delete(actorId, topicId)` — chỉ khi không còn bài khác nháp; nháp mất Chủ đề đó<br>Mọi thao tác ghi admin log (ADD/MERGE/DELETE_TOPIC) |
| Vô hiệu hóa/kích hoạt lại Tag (Mod/Admin) | `TagView disable(actorId, tagId, reason)`, `TagView enable(actorId, tagId, reason)` — lý do tùy chọn; Mod ghi moderation log, Admin ghi `AuditService.both` (DISABLE_TAG/ENABLE_TAG — FR-M05-10.06, FR-M10-14); trả view của Tag để màn hình cập nhật dòng |
| Chuẩn hóa và kiểm tên Tag | `static String normalize(String raw)`, `static boolean isValid(String normalized)` |
| Mã lỗi nghiệp vụ (§6.5) | `TOPIC_NAME_DUPLICATE`, `TOPIC_IN_USE`, `CONTENT_TOO_SHORT`. Số Chủ đề/Tag sai, tên Tag sai dùng `VALIDATION_FAILED` kèm `errors[]` |

### 5.11 Module `post` — Bài viết & Bình luận (tầng 4)

**Mục đích.** Trái tim của forum: bài viết (nháp → chờ duyệt → đăng; tự ẩn; xóa mềm 7 ngày), trình soạn Tiptap,
tệp đính kèm, bình chọn, lịch sử sửa, khóa bình luận, kiểm duyệt trước khi đăng (pre-scan); bình luận 2 cấp,
quét theo tốc độ trả lời; **upvote** bài và bình luận (ADR-001 §2.3); **@mention** (lưu bảng `mentions`).
**Nguồn BA:** M03, M04; upvote từ M12; mention từ M01. **Phụ thuộc:** `common`, `user`, `ai`, `topic`.

**Bảng sở hữu:** `posts` (Post), `comments` (Comment), `polls` (Poll), `poll_options` (PollOption),
`poll_selections` (PollSelection), `post_attachments` (PostAttachment), `post_attachment_uploads`
(PostAttachmentUpload — tệp tạm, mới ở v0.5), `post_revisions` (PostRevision), `upvotes` (Upvote), `mentions` (Mention).
**Kiểu liệt kê:** công khai `PublishState`, `ModState`; nội bộ `LockLevel`, `LockedBy`, `AttachmentKind`,
`FileFormat`, `CommentModState`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
vn.ishare.post/
├── PostRef, CommentRef, ContentKind, PublishState, ModState, ReviewView
├── controller/    PostController, CommentController, PollController, AttachmentController, UserPostsController, ModPostController và DTO HTTP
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
│   │   └── MentionServiceImpl.java [class]
│   ├── ContentDocument
│   ├── PostErrorCode
│   ├── EmbeddingJob
│   └── AttachmentUploadCleanupJob
├── repository/
│   ├── PostRepository.java [interface — Spring Data JPA]
│   ├── CommentRepository.java [interface — Spring Data JPA]
│   ├── PollRepository.java [interface — Spring Data JPA]
│   ├── PollSelectionRepository.java [interface — Spring Data JPA]
│   ├── PostAttachmentRepository.java [interface — Spring Data JPA]
│   ├── PostAttachmentUploadRepository.java [interface — Spring Data JPA]
│   ├── PostRevisionRepository.java [interface — Spring Data JPA]
│   ├── UpvoteRepository.java [interface — Spring Data JPA]
│   └── MentionRepository.java [interface — Spring Data JPA]
└── entity/        Post, Comment, Poll, PollOption, PollSelection, PostAttachment, PostAttachmentUpload, PostRevision, Upvote, Mention, LockLevel, LockedBy, AttachmentKind, FileFormat, CommentModState
```

**Các lớp phối hợp theo luồng.** `PostService` quản lý nháp, nội dung và trạng thái bài. `PostQueryService` đọc dữ liệu hiển thị, `PostModerationService` xử lý lệnh kiểm duyệt liên module. `CommentService`, `UpvoteService`, `PollService` và `AttachmentService` có luật và dữ liệu riêng. `PostScanService` và `CommentScanService` chọn việc, gọi AI và áp kết quả khi `PostScanJob`/`CommentScanJob` của `workflow` gọi (§5.5). Luồng xuất bản hoặc đổi nội dung chữ chỉ đánh dấu `needs_embedding` trong giao dịch ghi; `EmbeddingJob` tạo embedding. Các job trong `workflow` gọi `PostService` dọn bài hết cửa sổ khôi phục hoặc `PollService` đóng bình chọn hết hạn rồi xử lý điểm/thông báo theo kết quả.

**Quy tắc hiển thị.** Bài hiển thị khi `publish_state = PUBLISHED`, `mod_state = NORMAL` (DEC-033), không
`is_removed_from_group`, tác giả không DEACTIVATED **hoặc** DELETED (DEC-019, FR-M01-13), cộng điều kiện nhóm. Trong Java
là `PostQueryService.canView` (dùng `GroupPostPolicy`); trong SQL danh sách là `VisiblePostSql` (§5.16) — hai nơi cùng một
định nghĩa và có test đối chiếu. Mod/Admin xem được bài của tác giả DEACTIVATED (FR-M01-13.07). Tên/avatar tác giả
qua `UserQueryService.publicAuthor`.

**Phương thức service được module khác gọi** (group, administration, interaction, discovery, notification)

| Service và hàm | Ai gọi | Ý nghĩa |
|---|---|---|
| `PostQueryService` · `Optional<PostRef> findPost(long postId)` / `Map<Long, PostRef> findPosts(Collection<Long> ids)` | nhiều module | id, authorId, groupId, title, publishState, modState, anonymous |
| `CommentService` · `Optional<CommentRef> findComment(long commentId)` | administration, notification | id, postId, authorId, modState |
| `PostQueryService` · `boolean canView(long postId, Long viewerId)` | interaction (bookmark), administration (báo cáo) | Theo quy tắc hiển thị + quyền nhóm |
| `PostQueryService` · `ReviewView getForModeration(ContentKind kind, long id)` | administration | Nội dung và tác giả thật bất kể trạng thái (đã xóa, đã xóa hẳn, Tự ẩn, nhóm Private/Bị ẩn, ẩn danh). Chỉ gọi **sau khi** `administration` đã kiểm ngữ cảnh: người giữ/xem lịch sử vụ của chính đối tượng, người xét khiếu nại, hoặc người khiếu nại xem nội dung của mình (không kèm dữ liệu báo cáo) (FR-M08-04, FR-M09-06, FR-M03-07) |
| `PostQueryService` · `CursorPage<PostRef> findAwaitingSystemReview(String cursor)` | administration | Hàng chờ duyệt bài của hệ thống (`is_in_review_queue`, SCR-M03-05) |
| `PostModerationService` · `void claimSystemReview(long postId, long reviewerId)` | administration | Nhận xử lý (cập nhật `last_holder_action_at` theo `ClaimRules`) |
| `PostModerationService` · `PublishOutcome concludeSystemReview(long postId, long reviewerId, boolean approve, String reason)` | administration | Duyệt bài đang PENDING: duyệt → PUBLISHED, từ chối → REJECTED + lý do (DEC-034) |
| `PostModerationService` · `void hideByModeration(long postId, long actorId, String reason)` | administration | `mod_state = HIDDEN` (DEC-032); tác giả không tự gỡ được, phải khiếu nại |
| `PostModerationService` · `void hideCommentByModeration(long commentId, long actorId, String reason)` | administration | Bình luận `mod_state = HIDDEN` |
| `PostModerationService` · `void resolveFlag(long postId, long actorId, boolean violation)` | administration | Bài FLAGGED (quét lại khi sửa cho ≥ 0.5) → NORMAL hoặc HIDDEN (BR-M03-26) |
| `PostModerationService` · `void restoreAiHiddenComment(long commentId, long actorId)` | administration | Mod kết luận bình luận AI ẩn (0.5–< 0.9) không vi phạm → hiện lại; giữ ẩn thì trả dữ kiện trừ điểm (FR-M08-08.05) |
| `PostModerationService` · `void restoreAfterAppeal(long postId)` | administration | Khiếu nại gỡ bài được chấp nhận → `mod_state` HIDDEN → NORMAL (DEC-115) |
| `PostModerationService` · `PublishOutcome publishAfterAppeal(long postId, Instant rejectedAt)` | administration | Khiếu nại bài bị AI tự từ chối được chấp nhận: chỉ áp khi bài còn REJECTED, `violation_category` khác null và `rejected_at` đúng lần đã khiếu nại (tác giả đã gửi lại thì không đổi). Áp `GroupPostPolicy.evaluate` như kết quả quét sạch, **không** quét lại: bài ngoài nhóm → PUBLISHED (đặt `published_at` nếu chưa có, `needs_embedding`); bài nhóm cần duyệt trước → PENDING chờ nhóm. Workflow chạy tiếp luồng xuất bản (BR-M03-46, FR-M09-08.12) |
| `PostModerationService` · `void setLockLevel(long actorId, long postId, LockLevel level)` | administration | Mod/Admin đặt NONE, COMMENT_LOCKED hoặc FULLY_LOCKED, ghi `locked_by = MOD` (NONE xóa `locked_by`); gồm hạ mức và mở khóa do tác giả đặt (DEC-033, FR-M03-14) |
| `PostQueryService` · `CursorPage<PostRef> findAwaitingGroupReview(long groupId, String cursor)` | group | Hàng chờ duyệt bài của nhóm (SCR-M11-10) |
| `PostModerationService` · `void concludeGroupReview(long postId, long reviewerId, boolean approve, String reason)` | group | Kết luận duyệt bài nhóm (DEC-104) |
| `PostModerationService` · `void removeFromGroup(long postId, long actorId)` / `removeCommentFromGroup(...)` | group | Group Mod/Owner gỡ nội dung trong nhóm (`is_removed_from_group`) — không khiếu nại được (DEC-109) |
| `UpvoteService` · `int upvoteCount(ContentKind kind, long contentId)` | statistics | Số upvote hiện có của nội dung — để tính số điểm cần trừ/hoàn |
| `PostModerationService` · `boolean markPointsDeducted(ContentKind kind, long contentId, int points)` | statistics | Đánh dấu đã trừ điểm bằng cập nhật có điều kiện; trả false nếu đã trừ (chống trừ hai lần; cột `is_points_deducted`, `deducted_points`) |
| `PostModerationService` · `void refundPoints(ContentKind kind, long contentId)` | statistics | Bỏ đánh dấu khi hoàn điểm (DEC-115) |

**SPI `GroupPostPolicy`** (module `group` cài đặt, luôn có mặt; cờ GROUP_ENABLED kiểm ở điểm vào theo §5.5, không ở SPI)

| Hàm | Ý nghĩa |
|---|---|
| `GroupPostContext evaluate(long userId, long groupId)` | Ngữ cảnh đăng bài: được đăng không (thành viên, nhóm không khóa/ẩn), ẩn danh được phép, cần duyệt trước, người gửi có phải Owner. Dùng khi gửi bài, khi áp kết quả quét và khi khiếu nại được chấp nhận (DEC-009, DEC-104, DEC-112) |
| `boolean canView(Long viewerId, long groupId)` | Nhóm công khai, hoặc người xem là thành viên. Nhóm đã xóa hoặc Bị ẩn → không ai xem, kể cả Owner (DEC-105, FR-M08-18.02) |
| `boolean canInteract(Long viewerId, long groupId, InteractAction action)` | Bài nhóm chuyển Private: người ngoài thấy bài đã hiện nhưng không tương tác (DEC-108). Nhóm Bị khóa: chặn COMMENT, UPVOTE, POLL_VOTE; cho BOOKMARK, REPORT (FR-M08-18.05/06) |
| `boolean canComment(Long viewerId, long groupId)` | Dùng cho `PostDetail.commentPermission` |
| `boolean canEditOwnContent(long userId, long groupId)` | Người đã rời nhóm Private không sửa/xóa bài cũ (FR-M11-16) |
| `boolean canSeeAnonymousAuthor(long viewerId, long groupId)` | Owner/Group Mod và Mod/Admin hệ thống thấy tác giả thật (DEC-112) |

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

**Năng lực cần hỗ trợ theo phạm vi module**

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Bài viết | `POST /` (tạo nháp), `PUT /{id}` (sửa, kèm `attachments {keep[], add[uploadId]}`), `POST /{id}/submit`, `GET /{id}`, `GET /{id}/review` (tác giả xem bài của mình ở mọi trạng thái, chỉ đọc), `DELETE /{id}` (xóa mềm), `POST /{id}/restore`, `POST /{id}/hide`, `POST /{id}/unhide`, `PUT /{id}/comment-lock`, `GET /{id}/revisions`, `POST /{id}/upvote` (bật/tắt), `GET /{id}/summary`, `POST /{id}/topic-suggestions {title, contentText}` |
| Tệp tạm | `POST /api/v1/attachments` (một tệp) → `{uploadId, url, fileName, fileSize, kind}` (§6.8) |
| Mod/Admin | `PUT /mod/posts/{id}/lock {level}`, `PUT /mod/posts/{id}/classification {topicIds, tags, reason?}` |
| Bình luận | `GET /api/v1/posts/{id}/comments?sort=top\|newest\|oldest&cursor=`, `POST /api/v1/posts/{id}/comments`, `PATCH /api/v1/comments/{id}`, `DELETE /api/v1/comments/{id}`, `POST /api/v1/comments/{id}/upvote`, `GET /api/v1/comments/{id}` (SCR-M04-02) |
| Bình chọn | `POST /{id}/votes`, `POST /{id}/options` (thêm lựa chọn), `POST /{id}/close` (qua workflow), `PATCH /{id}` (gia hạn) |
| Tab Bài viết và tab Đã xóa trên hồ sơ | `GET /api/v1/users/{username}/posts?cursor=`, `GET /api/v1/me/posts?state=deleted` |
| Vòng đời bài (DEC-031, DEC-034, DEC-038) | `long createDraft(authorId, PostDraft)` — kiểm `UserRestriction.canCreatePost()` (DEC-079), quyền nhóm qua SPI. `PostDraft.poll` (null = bỏ poll) chỉ nhận khi bài DRAFT; sau khi gửi mà có `poll` → `VALIDATION_FAILED`<br>`void update(authorId, postId, PostDraft)` — bài REJECTED, PUBLISHED, HIDDEN: ghi `post_revisions` chứa nội dung trước khi sửa (DEC-037, FR-M03-11); DRAFT không ghi; PENDING, DELETED, `mod_state = HIDDEN` → `POST_NOT_EDITABLE`. Bài PUBLISHED (tác giả khác Admin, `isAiOn(AI_MODERATION)`) đặt `rescan_requested_at` (DEC-013, BR-M03-26); bài HIDDEN chỉ đặt `is_edited_while_hidden`; đổi chữ thì `needs_embedding` và `SummaryService.invalidate`; ghi feedback gợi ý Topic (§5.10)<br>`SubmitResult submit(authorId, postId)` — kiểm `canCreatePost()` (cả gửi lại bài Bị từ chối — FR-M03-04.10), 1–3 Chủ đề. Admin được miễn quét hoặc AI tắt → đăng ngay (hoặc chờ nhóm duyệt) trong request; còn lại lưu PENDING chưa vào hàng chờ và trả `PENDING_SCAN` — `PostScanJob` quét sau<br>`void hide(authorId, postId)`; `void unhide(authorId, postId)` — nếu `is_edited_while_hidden` thì đặt `rescan_requested_at` như trên rồi xóa cờ<br>`void softDelete(authorId, postId)` — lưu `publish_state_before_delete`; bài PENDING bỏ `is_in_review_queue`/`is_awaiting_group_review` và người giữ<br>`void restore(authorId, postId)` — kiểm `now < deleted_at + 7×24h` (không dựa cờ xóa hẳn) và `mod_state ≠ HIDDEN`; PENDING → DRAFT, trạng thái khác về giá trị cũ (DEC-011, FR-M03-15/16)<br>`void setCommentLock(actorId, postId, boolean locked)` — tác giả; `locked_by = MOD` → `POST_LOCKED` |
| Quét bài qua `AiService`, áp ma trận §8.2 (DEC-098/099/104, FR-M11) | `List<ScanTask> pickTasks(int n)` — bài PENDING chưa vào hàng chờ và chưa xóa; bài PUBLISHED có `rescan_requested_at`<br>`ScanCall callAi(ScanTask t)` — ngoài giao dịch<br>`ScanApplied apply(ScanTask t, ScanCall c)` — trong giao dịch của workflow, chỉ ghi khi bài còn đúng trạng thái và `updated_at`/`rescan_requested_at` lúc đọc; nếu không thì bỏ kết quả (nhật ký AI vẫn giữ). Bài mới: theo §8.2; `AI_OFF` lúc job chạy coi như lỗi (vào hàng chờ, không tự đăng — BR-M03-21). Quét lại: < 0.5 giữ nguyên; ≥ 0.5 → `mod_state = FLAGGED` và trả finding cho `AiFindingsService` (không tự từ chối); lỗi/`AI_OFF` giữ nguyên, không quét bù; cả ba trường hợp xóa `rescan_requested_at` (FR-M03-05) |
| Đọc chi tiết bài, lịch sử sửa, bài của một người | `PostDetail getDetail(postId, viewerId)` — ghép Chủ đề/Tag, tác giả (`publicAuthor`, ẩn khi ẩn danh), đính kèm, bình chọn, số upvote, đã upvote chưa, `commentPermission`, `summarizable` (≥ 300 từ, kể cả khi AI tắt). Trả `NOT_FOUND` với bài đã xóa hẳn, và khi người xem không phải tác giả (kể cả Mod/Admin) mở bài DRAFT, REJECTED, HIDDEN, DELETED; Mod/Admin đọc các bài đó qua `getForModeration` (FR-M03-07, 17)<br>`ReviewView getOwnForReview(postId, authorId)` — tác giả xem chỉ đọc bài của mình ở mọi trạng thái, kể cả đã xóa hẳn, không kèm người báo cáo (FR-M03-17.03/04)<br>`List<RevisionView> revisions(postId, viewerId)`<br>`CursorPage<PostCardView> byAuthor(username, viewerId, cursor)` |
| Bình luận 2 cấp (DEC-040, DEC-043) | `CommentCreated create(authorId, postId, Long replyToCommentId, String content)` — trả lời bình luận con thì gắn vào bình luận gốc, ghi `replied_to`; kiểm khóa bình luận, `canComment()`, `GroupPostPolicy.canComment`; lưu và hiện ngay, **không quét lúc đăng** (FR-M08-08.02); trả kết quả cho workflow (thông báo, mention, đếm tốc độ)<br>`void edit(authorId, commentId, content)` — không giới hạn, cập nhật `edited_at`, bỏ `is_scanned_current`<br>`void delete(authorId, commentId)` — xóa mềm theo FR-M04-05; trả dữ kiện để xử lý điểm<br>`CursorPage<CommentView> list(postId, sort, viewerId, cursor)` — chỉ lấy gốc hiển thị hoặc còn trả lời hiển thị; gốc đã xóa/ẩn còn trả lời → `placeholder = true`, `content = null` ("[Bình luận đã bị xóa]"); `repliedTo {authorName, excerpt} \| {deleted: true}` dựng lúc đọc; trả lời tải kèm gốc theo thời gian; Top dùng cursor `(score, time, id)` (FR-M04-01) |
| Quét theo tốc độ (DEC-077, BR-M08-20): không làm gì trong request đăng bình luận | `List<ThreadScanTask> pickThreads(int n)` — `CommentScanJob` gọi; truy vấn tìm luồng có số trả lời trong cửa sổ trượt đạt ngưỡng và còn bình luận chưa quét với nội dung hiện tại (`scanned_at` null hoặc sớm hơn `edited_at`)<br>`CommentScanApplied apply(...)` — chỉ gửi bình luận chưa xóa, `mod_state = NORMAL`, tác giả không phải ADMIN (vai trò lúc quét — BR-M04-12, BR-M13-16); ≥ 0.9 → ẩn, trả dữ kiện trừ điểm và COMMENT_HIDDEN; 0.5–< 0.9 → ẩn và trả finding để `AiFindingsService` thêm mục AI vào vụ; < 0.5 giữ nguyên; đặt `scanned_at` (FR-M08-08) |
| Upvote bài/bình luận | `UpvoteState toggle(voterId, ContentKind kind, long id)` — kiểm `canView` của bài, bình luận còn hiển thị (không xem được → 404) và `GroupPostPolicy.canInteract(UPVOTE)`; cấm tự upvote (DEC-120); FULLY_LOCKED (của bài, hoặc bài cha với bình luận) chặn cả thêm và rút (DEC-033, FR-M12-01.10–12); rút được (DEC-119); trả loại và chiều thay đổi điểm |
| Bình chọn (DEC-036) | `void createFor(postId, PollDraft)` — 2–10 lựa chọn, bắt buộc hạn; chỉ khi bài DRAFT<br>`void addOption(authorId, pollId, String label)` — khi poll đang mở, tối đa 10 (FR-M03-09.06–08)<br>`void vote(voterId, pollId, Set<Long> optionIds)` — tập rỗng = bỏ phiếu; `expires_at ≤ now` hoặc đã đóng → `POLL_CLOSED`; FULLY_LOCKED → `POST_LOCKED`; kiểm `canView`, `canInteract(POLL_VOTE)`; kết quả chỉ trả cho người được xem (BR-M03-15)<br>`PollClosed close(authorId, pollId)` (không mở lại; workflow gửi POLL_ENDED), `void extend(authorId, pollId, Instant newExpiresAt)` |
| Đính kèm (DEC-035) | `UploadView uploadTemp(userId, MultipartFile)` — lưu Cloudinary và `post_attachment_uploads`, chưa gắn bài<br>Lưu bài nhận `attachments {keep[], add[uploadId]}`: kiểm upload thuộc người gửi, chưa dùng; ảnh ≤ 5MB tối đa 10, tài liệu ≤ 20MB tối đa 3 tính trên kết quả cuối; tệp bỏ khỏi bài thì xóa (SC-M03-001 E4/E7)<br>`AttachmentUploadCleanupJob` xóa upload chưa dùng quá 24 giờ |
| Tách nút mention trong nội dung Tiptap (lưu user id — DEC-020), lưu bảng `mentions`, trả ID người mới được nhắc | `void sync(ContentKind kind, long contentId, long actorId, String contentJson)` |
| Tiện ích đọc JSON Tiptap | `static String plainText(String contentJson)` (dùng cho AI, tìm kiếm, đếm từ), `static Set<Long> mentionedUserIds(String contentJson)` |
| Mỗi giờ: bài xóa mềm quá 7 × 24 giờ → xóa hẳn (`is_permanently_deleted`) và trả dữ kiện để trừ điểm và bỏ bookmark | `purgeExpiredSoftDeletes()` |
| Mỗi phút: bình chọn hết hạn → đóng và trả ID poll vừa đóng | `closeExpiredPolls()` |
| Tạo embedding cho phiên bản chữ hiện tại | Khi bài sang PUBLISHED hoặc đổi tiêu đề/nội dung chữ, đánh dấu `needs_embedding` trong cùng giao dịch. `EmbeddingJob` (mỗi phút) nhặt bài cần tạo, bỏ lượt khi `isAiOn(AI_SEARCH)` sai (giữ cờ để tạo bù khi bật lại — BR-M10-16), chỉ xóa cờ khi đã lưu kết quả cho phiên bản hiện hành (FR-M13-03) |
| Tóm tắt (SCR-M13-01) | `GET /posts/{id}/summary` đồng bộ: kiểm đăng nhập, `canView`, ≥ 300 từ rồi gọi `SummaryService.summarize`; AI tắt/lỗi → 503 `AI_UNAVAILABLE` (FR-M13-06/07) |
| Mã lỗi nghiệp vụ (§6.5) | `POST_NOT_EDITABLE`, `POST_LOCKED`, `POSTING_RESTRICTED`, `COMMENTING_RESTRICTED`, `RESTORE_WINDOW_EXPIRED`, `POLL_CLOSED`, `ATTACHMENT_LIMIT_EXCEEDED`, `AI_UNAVAILABLE`. Bài không có/không được xem dùng `NOT_FOUND`; tự upvote, không có quyền nhóm dùng `FORBIDDEN` |

### 5.12 Module `group` — Nhóm (tầng 5)

**Mục đích.** Nhóm công khai/riêng tư (thấy nhưng không vào được nội dung), vai trò Owner/Group Mod/Member, tham gia
theo ma trận công khai × câu hỏi tham gia, mời, chặn, duyệt bài trước, đăng ẩn danh, chuyển quyền Owner, xóa mềm.
Bài và bình luận trong nhóm **vẫn thuộc `post`** (DEC-003: dùng chung cơ chế forum, chỉ thêm `group_id`); `group`
trả lời các câu hỏi quyền qua `GroupPostPolicy`. `GroupQueueService` đọc hàng chờ qua `PostQueryService` và xử lý qua `PostModerationService`.
Cờ GROUP_ENABLED chỉ kiểm ở controller của `group` và các điểm người dùng chạm bài nhóm (§5.5), ngoại lệ ADMIN; `applyModeration`, `OwnerSuccessionService`, `GroupPostPolicyImpl` không xét cờ (FR-M11-17.05, 11.04).
**Nguồn BA:** M11. **Phụ thuộc:** `common`, `user` và `post` (các interface service được chọn).

**Bảng sở hữu:** `groups` (Group), `group_members` (GroupMember), `group_join_requests` (GroupJoinRequest),
`group_join_blocks` (GroupJoinBlock).
**Kiểu liệt kê:** công khai `GroupPrivacy`, `GroupModState`; nội bộ `GroupRole`, `GroupJoinRequestStatus`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
vn.ishare.group/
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
│   ├── GroupRepository.java [interface — Spring Data JPA]
│   ├── GroupMemberRepository.java [interface — Spring Data JPA]
│   ├── GroupJoinRequestRepository.java [interface — Spring Data JPA]
│   └── GroupJoinBlockRepository.java [interface — Spring Data JPA]
└── entity/        Group, GroupMember, GroupJoinRequest, GroupJoinBlock, GroupRole, GroupJoinRequestStatus
```

**Các lớp phối hợp theo luồng.** `GroupService` quản lý cài đặt và vòng đời nhóm. `MembershipService` và `JoinService` xử lý quyền thành viên và đơn tham gia. `GroupQueueService` gọi `PostModerationService` cho hàng chờ. `GroupPostPolicyImpl` đọc quyền nhóm độc lập với luồng hàng chờ. `OwnerSuccessionService` xử lý chuyển Owner khi workflow gọi với thay đổi trạng thái tài khoản.

**Phương thức service được module khác gọi**

| Service và hàm | Ai gọi | Ý nghĩa |
|---|---|---|
| `GroupQueryService` · `Optional<GroupRef> findGroup(long groupId)` / `Map<Long, GroupRef> findGroups(Collection<Long>)` | administration, discovery, notification | id, name, privacy, modState, deleted, ownerId |
| `GroupQueryService` · `boolean isMember(long userId, long groupId)` | discovery | Lọc nội dung nhóm riêng tư |
| `GroupQueryService` · `Set<Long> joinedGroupIds(long userId)` | discovery | Tab Nhóm ở bảng tin (DEC-125), ưu tiên @mention "cùng nhóm" (DEC-020) |
| `GroupService` · `void applyModeration(long groupId, GroupModState state, long actorId, String reason)` | administration | Mod/Admin hệ thống khóa/ẩn/mở nhóm (HIDE_GROUP, LOCK_GROUP, UNLOCK_GROUP); chạy cả khi GROUP_ENABLED tắt |

Các kết quả lệnh dùng trong điều phối trực tiếp xem §5.19.

**Năng lực cần hỗ trợ theo phạm vi module**

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Nhóm (SCR-M11-01/02/03/08) | `GET /` (danh sách — nhóm riêng tư không hiện trong tìm kiếm, DEC-110), `POST /`, `GET /{id}`, `PATCH /{id}/settings`, `DELETE /{id}` |
| Thành viên (SCR-M11-05/09) | `GET /{id}/members`, `POST /{id}/leave` (kèm người kế nhiệm), `DELETE /{id}/members/{userId}` (kick), `PUT /{id}/members/{userId}/role`, `POST /{id}/owner` (chuyển Owner) |
| Tham gia, mời, chặn (SCR-M11-04/06/07/11) | `POST /{id}/join`, `POST /{id}/join-requests`, `GET /{id}/join-requests`, `POST /{id}/join-requests/{rid}/approve`, `.../reject`, `DELETE /{id}/join-requests/mine`, `POST /{id}/invites`, `GET /api/v1/group-invites/{code}` (tên, mô tả — cả nhóm Private), `POST /api/v1/group-invites/{code}/accept`, `GET\|POST\|DELETE /{id}/blocks` |
| Hàng chờ duyệt bài của nhóm (SCR-M11-10) | `GET /{id}/queue`, `POST /{id}/queue/{postId}/claim`, `.../approve`, `.../reject`, `DELETE /{id}/posts/{postId}`, `DELETE /{id}/comments/{commentId}` |
| Tạo, cài đặt, xóa | `long create(creatorId, GroupDraft)` — 5 nhóm trong 24 giờ trượt, đếm `groups` theo `creator_id` kể cả nhóm đã xóa, áp cả Admin → `RATE_LIMITED` kèm `retryAfterSeconds` (DEC-101, BR-M11-03); người tạo là Owner<br>`List<Long> updateSettings(ownerId, groupId, GroupSettings)` — công khai/riêng tư, duyệt trước, ẩn danh, câu hỏi tham gia (chỉ Owner — DEC-102); chuyển sang "vào ngay" thì nhận mọi yêu cầu đang chờ và trả danh sách người vừa được nhận để workflow gửi thông báo chấp nhận (FR-M11-02.14, 06.04)<br>`void delete(ownerId, groupId)` — xóa mềm, nội dung ẩn với mọi người (DEC-105) |
| Vai trò theo thứ bậc nghiêm (không ai tác động lên người ngang/cao hơn — DEC-102) | `void leave(userId, groupId, Long successorId)` — Owner phải chỉ định người kế nhiệm; thành viên duy nhất rời → xóa nhóm (DEC-107)<br>`void kick(actorId, groupId, targetId)`<br>`void setRole(ownerId, groupId, targetId, GroupRole role)`<br>`void transferOwnership(ownerId, groupId, newOwnerId)` |
| Ma trận tham gia (DEC-103) | `JoinOutcome join(userId, groupId)` — công khai không câu hỏi → vào ngay; còn lại → tạo yêu cầu<br>`void request(userId, groupId, String answer)` — bị chặn thì từ chối; bị từ chối được gửi lại ngay<br>`void approve/reject(actorId, requestId)`, `void withdraw(userId, groupId)`<br>`void invite(inviterId, groupId, inviteeId)` — mọi thành viên được mời (DEC-110)<br>`void acceptInviteLink(userId, String code)`<br>`void block/unblock(actorId, groupId, userId)` — `block` chuyển yêu cầu PENDING của người đó sang REJECTED cùng giao dịch, không thông báo (FR-M11-06.09) |
| Duyệt bài nhóm (DEC-104), Owner/Group Mod; quyết định là cuối cùng (DEC-109) | `CursorPage<PostRef> pending(actorId, groupId, cursor)`, `void claim(...)`, `void approve(...)`, `void reject(actorId, groupId, postId, reason)`, `void removeContent(actorId, groupId, ContentKind kind, long id)` → trả đối tượng và người nhận |
| Cài đặt SPI của `post` | các hàm `GroupPostPolicy` (5.11) |
| Khi workflow báo thay đổi trạng thái: Owner bị ban/vô hiệu hóa/xóa → tự nâng Group Mod lâu năm nhất, không có thì thành viên lâu năm nhất, không còn ai thì xóa nhóm (DEC-107) | `OwnerSuccessionService.handleOwnerUnavailable(userId)` |
| Hàm kiểm quyền dùng chung trong module | `GroupRole roleOf(userId, groupId)`, `void requireAtLeast(userId, groupId, GroupRole role)` |
| Mã lỗi nghiệp vụ (§6.5) | `JOIN_BLOCKED`, `SUCCESSOR_REQUIRED`, `GROUP_LOCKED`. Không thấy nhóm dùng `NOT_FOUND`; không đủ vai trò dùng `FORBIDDEN`; giới hạn tạo nhóm dùng `RATE_LIMITED` |

### 5.13 Module `interaction` — Tương tác (tầng 5)

**Mục đích.** Theo dõi (người dùng, Chủ đề) và lưu bài (bookmark). Tách thành module riêng vì nhiều module đọc:
bảng tin Following, thông báo người theo dõi, trending (bookmark tính 1 điểm — DEC-145), hồ sơ (số follower, tab
Đã lưu). Upvote **không** ở đây (ADR-001 §2.3).
**Nguồn BA:** Follow (M07), Bookmark (M02). **Phụ thuộc:** `common`, `user`, `topic`, `post`.

**Bảng sở hữu:** `follows` (Follow — cột `followed_user_id` hoặc `topic_id`), `bookmarks` (Bookmark).

**Cấu trúc khi hoàn tất phạm vi module**

```text
vn.ishare.interaction/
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
│   ├── FollowRepository.java [interface — Spring Data JPA]
│   └── BookmarkRepository.java [interface — Spring Data JPA]
└── entity/        Follow, Bookmark
```

**Các lớp phối hợp theo luồng.** `FollowService` xử lý theo dõi người dùng/Topic, `BookmarkService` xử lý bài đã lưu. `InteractionQueryService` cung cấp số đếm và truy vấn theo lô cho các module cần đọc. `FollowService` thực hiện chuyển/xóa lượt theo dõi khi workflow gọi trực tiếp.

| Hợp đồng hoặc trách nhiệm | Hành vi |
|---|---|
| **`InteractionQueryService`** | `Set<Long> followerIds(long userId)` (notification: báo người theo dõi khi có bài mới); `Set<Long> followedUserIds(long userId)`, `Set<Long> followedTopicIds(long userId)` (ưu tiên @mention; tab Following dùng `FollowingScopeSql` — §5.16); `boolean isFollowing(long followerId, long userId)`; `FollowCounts counts(long userId)` (hồ sơ — công khai, DEC-025); `Set<Long> bookmarkedAmong(long userId, Collection<Long> postIds)` (đánh dấu "đã lưu" trong danh sách). `counts`, `followers`, `following` chỉ tính tài khoản ACTIVE (join `users.status`, đếm lúc đọc; người DEACTIVATED/BANNED hiện lại khi ACTIVE — BR-M02-27) |
| Endpoint theo dõi | `POST\|DELETE /api/v1/users/{username}/follow`, `GET /api/v1/users/{username}/followers?cursor=`, `GET /api/v1/users/{username}/following?cursor=` (hộp thoại SCR-M02-02), `POST\|DELETE /api/v1/topics/{id}/follow` |
| Endpoint lưu bài | `POST\|DELETE /api/v1/posts/{id}/bookmark`, `GET /api/v1/me/bookmarks?cursor=` (tab Đã lưu — chỉ chủ hồ sơ, DEC-024) |
| Quản lý lượt theo dõi | `void followUser(followerId, targetUserId)` (không tự theo dõi mình; trả kết quả theo dõi mới), `void unfollowUser(...)`, `void followTopic(userId, topicId)`, `void unfollowTopic(...)`, `CursorPage<UserSummary> followers(userId, cursor)`, `CursorPage<UserSummary> following(userId, cursor)` — hồ sơ DEACTIVATED/DELETED → `NOT_FOUND` |
| Quản lý bài đã lưu | `void save(userId, postId)` — bài phải xem được (`PostQueryService.canView`); `void remove(userId, postId)` (kể cả bài không còn xem được); `CursorPage<BookmarkItem> listMine(userId, cursor)` — `BookmarkItem{postId, savedAt, post: PostCard \| null}`, `post = null` khi `canView` sai (frontend hiện "Nội dung không tồn tại" đúng vị trí), mới lưu trước (FR-M02-07) |
| Đồng bộ lượt theo dõi khi đổi Chủ đề | `moveTopicFollows(sourceId, targetId)` — chuyển sang Chủ đề đích, ai đã theo dõi đích thì giữ nguyên; `removeTopicFollows(topicId)` (DEC-141) |
| Dọn khi tài khoản DELETED hoặc bài bị xóa hẳn (workflow gọi) | `FollowService.removeAllOf(userId)` — theo dõi đi và đến, kể cả Topic; `BookmarkService.removeAllOf(userId)`, `removeByPostAuthor(authorId)`, `removeByPost(postId)` (FR-M01-12.08, FR-M02-07.06) |
| Mã lỗi nghiệp vụ (§6.5) | Không có mã riêng: tự theo dõi dùng `VALIDATION_FAILED`, bài không lưu được dùng `NOT_FOUND` |

### 5.14 Module `chat` — Nhắn tin (tầng 5)

**Mục đích.** Nhắn tin 1-1 (ai cũng nhắn được ai) và nhóm chat (≥ 3 người, độc lập với Group — ISS-163), chỉ văn bản
(DEC-002), gửi bằng POST và nhận qua SSE (DEC-135), đã đọc, thu hồi tin, quản trị nhóm chat (Admin nhóm chat, duyệt
tham gia qua link, đề nghị thêm thành viên). Cờ CHAT_ENABLED kiểm ở controller (ngoại lệ ADMIN, câu "Hệ thống đang bận…"
— FR-M16-15); `ChatAdminRecoveryJob` và số chưa đọc cho biểu tượng Tin nhắn không chịu cờ. Chưa có chặn/báo cáo tin nhắn ở MS1 (OPEN-003).
**Nguồn BA:** M16. **Phụ thuộc:** `common`, `user`.

**Bảng sở hữu:** `conversations` (Conversation), `conversation_members` (ConversationMember), `messages` (Message),
`chat_join_requests` (ChatJoinRequest), `chat_member_proposals` (ChatMemberProposal).
**Kiểu liệt kê (nội bộ):** `ConversationType`, `ChatRole`, `ConversationMemberStatus`, `ChatRequestStatus`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
vn.ishare.chat/
├── controller/    ConversationController, MessageController, ChatInviteController và DTO HTTP
├── service/
│   ├── interfaces/
│   │   ├── ConversationService.java [interface]
│   │   ├── GroupChatAdminService.java [interface]
│   │   ├── MessageService.java [interface]
│   │   └── ChatQueryService.java [interface]
│   ├── impl/
│   │   ├── ConversationServiceImpl.java [class]
│   │   ├── GroupChatAdminServiceImpl.java [class]
│   │   ├── MessageServiceImpl.java [class]
│   │   └── ChatQueryServiceImpl.java [class]
│   ├── ChatRealtime
│   └── ChatErrorCode
├── repository/
│   ├── ConversationRepository.java [interface — Spring Data JPA]
│   ├── ConversationMemberRepository.java [interface — Spring Data JPA]
│   ├── MessageRepository.java [interface — Spring Data JPA]
│   ├── ChatJoinRequestRepository.java [interface — Spring Data JPA]
│   └── ChatMemberProposalRepository.java [interface — Spring Data JPA]
└── entity/        Conversation, ConversationMember, Message, ChatJoinRequest, ChatMemberProposal, ConversationType, ChatRole, ConversationMemberStatus, ChatRequestStatus
```

**Các lớp phối hợp theo luồng.** `ConversationService` xử lý luồng hội thoại, `GroupChatAdminService` quản lý thành viên/yêu cầu nhóm chat, `MessageService` kiểm thành viên và lưu tin, thu hồi hoặc đánh dấu đã đọc. `ChatWorkflowService` gọi thẳng `ChatRealtime` để đẩy SSE sau commit. `MessageService` chỉ lưu và trả kết quả của lệnh gửi.

| Hợp đồng hoặc trách nhiệm | Hành vi |
|---|---|
| Endpoint cuộc trò chuyện (`/api/v1/conversations`) | `GET /` (hộp thư, kèm số chưa đọc, `muted`), `POST /direct` (mở/tìm cuộc 1-1), `POST /group` (tạo nhóm chat — SCR-M16-03), `GET /{id}` (kèm `inviteCode` cho thành viên hiện tại, `readOnly` cho thành viên cũ), `PATCH /{id}` (đổi tên, bật/tắt duyệt tham gia), `POST /{id}/leave`, `POST /{id}/members` (thêm người), `DELETE /{id}/members/{userId}`, `POST /{id}/admin` (chuyển quyền Admin nhóm chat), `POST /{id}/member-proposals/{pid}/approve\|reject`, `GET /{id}/join-requests`, `POST /{id}/join-requests/{rid}/approve\|reject` |
| Endpoint tin nhắn | `GET /api/v1/conversations/{id}/messages?cursor=` (cũ hơn), `POST /api/v1/conversations/{id}/messages`, `POST /api/v1/messages/{id}/recall`, `POST /api/v1/conversations/{id}/read` |
| Endpoint link mời | `GET /api/v1/chat-invites/{code}` (xem nhóm chat qua link — SCR-M16-05), `POST /api/v1/chat-invites/{code}/requests` |
| Quản lý cuộc trò chuyện | `long openDirect(userId, otherUserId)`, `long createGroup(creatorId, name, Set<Long> memberIds)`, `CursorPage<ConversationView> inbox(userId, cursor)` — thành viên cũ vẫn thấy cuộc, xếp theo tin cuối mình còn thấy (`sent_at < left_at`), `void leave(userId, conversationId)` — Admin nhóm chat còn thành viên khác → 409 `CHAT_ADMIN_TRANSFER_REQUIRED` (frontend mở hộp chọn người nhận quyền) |
| Quản trị nhóm chat | `void rename(...)`, `void setApproval(adminId, convId, boolean on)` — tắt thì gọi `releaseApproval`<br>`AddMemberOutcome addMember(actorId, convId, userId)` → `ADDED` (duyệt tắt hoặc người thêm là Admin) \| `PENDING` (Member thêm khi duyệt bật — tạo đề nghị)<br>`void decideProposal(adminId, proposalId, boolean approve)`, `void removeMember(adminId, convId, userId)`<br>`void transferAdmin(adminId, convId, newAdminId)` (FR-M16-13)<br>`JoinOutcome requestJoinByLink(userId, code)` → `JOINED` \| `PENDING`; `void decideJoinRequest(adminId, requestId, boolean approve)`<br>`void releaseApproval(long conversationId)` — khóa dòng cuộc, nhận người chờ theo `created_at` tới đủ 100, còn lại REJECTED (BR-M16-33); dùng cho tắt tay và tự tắt<br>Mọi lệnh đưa người vào khóa dòng `conversations` rồi đếm 100 (§5.7.8) |
| Gửi, đọc và thu hồi tin | `MessageView send(senderId, conversationId, String content)` — người gửi là thành viên hiện tại; cuộc 1-1 chỉ chặn khi người kia DELETED (SC-M16-004); 30 tin/60 giây đếm từ `messages.sent_at` (§5.7.5); cập nhật mốc đã đọc của người gửi tới tin vừa gửi cùng giao dịch; trả dữ liệu cho workflow đẩy SSE sau commit<br>`void recall(senderId, messageId)` (`is_recalled`)<br>`CursorPage<MessageView> history(userId, conversationId, cursor)` — thành viên cũ chỉ đọc tin trước `left_at`<br>`void markRead(userId, conversationId, long lastMessageId)` — `last_read_message_id = greatest(...)`, không lùi (FR-M16-07) |
| Số chưa đọc (`ChatQueryService`) | `long unreadConversationCount(userId)` — theo mốc đã đọc, thành viên cũ chỉ tính tin trước `left_at`; `notification` gọi, không chịu cờ CHAT (FR-M16-07.10, 15.07) |
| Đẩy sự kiện chat | Đẩy SSE sau commit tới thành viên **hiện tại** (đọc lại danh sách sau commit): `chat.message`, `chat.recalled`, `chat.read` (QA-212) | `void pushMessage(...)`, `void pushRecalled(...)`, `void pushRead(...)` |
| Mã lỗi nghiệp vụ (§6.5) | `CHAT_ADMIN_TRANSFER_REQUIRED`, `MESSAGE_RECALL_FORBIDDEN`. Không phải thành viên dùng `NOT_FOUND`; không phải Admin nhóm chat dùng `FORBIDDEN`; nhóm chat dưới 3 người dùng `VALIDATION_FAILED` |

### 5.15 Module `administration` — Quản trị (tầng 6)

**Mục đích.** Toàn bộ việc quản trị và kiểm duyệt của hệ thống: báo cáo vi phạm và hàng chờ (M08), duyệt bài
chờ của hệ thống (SCR-M03-05), cảnh cáo và ban (M08), khiếu nại (M09), phân quyền, cấu hình hệ thống, banner, xem
nhật ký (M10). Bốn nhóm chức năng của ADR-001 nằm bên trong các layer cần dùng.
**Nguồn BA:** M08, M09, M10. **Phụ thuộc:** `common`, `user`, `ai`, `post`, `group`.

`workflow` gọi trực tiếp service duyệt, xử lý vụ, áp biện pháp, khiếu nại hoặc đề xuất vai trò. Các kiểu kết quả dùng: `ReportConclusion`, `BanKind`, `AppealType`, `ProposalType`.

**Cấu trúc khi hoàn tất phạm vi module**

```text
vn.ishare.administration/
├── ReportConclusion, BanKind, AppealType, ProposalType
├── controller/
│   ├── report/ ReportController, ModReportController, ModReviewController
│   ├── sanction/ ModSanctionController (`/mod/users/{id}`, gỡ ban, bỏ cảnh cáo AI, mở khóa nhóm)
│   ├── appeal/ AppealController, ModAppealController, MeBanController (`/me/ban`)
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
│   │   ├── AppealDeadlines
│   │   └── AppealAccess
│   ├── system/
│   │   └── RootAdminInitializer
│   └── AdministrationErrorCode
├── repository/
│   ├── report/
│   │   ├── ReportRepository.java [interface — Spring Data JPA]
│   │   └── ReportCaseRepository.java [interface — Spring Data JPA]
│   ├── sanction/
│   │   ├── WarningRepository.java [interface — Spring Data JPA]
│   │   └── BanRepository.java [interface — Spring Data JPA]
│   ├── appeal/
│   │   └── AppealRepository.java [interface — Spring Data JPA]
│   └── system/
│       ├── ProposalRepository.java [interface — Spring Data JPA]
│       ├── BannerRepository.java [interface — Spring Data JPA]
│       └── BannerDismissalRepository.java [interface — Spring Data JPA]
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
| Hàng chờ và chi tiết vụ (SCR-M08-02/03/04) | `GET /` (theo ưu tiên, `PageResponse`), `GET /{caseId}` (nhúng nội dung qua `getForModeration`, lịch sử vụ cũ của cùng đối tượng, chỉ số báo cáo sai; xem chi tiết làm mới mốc giữ của người giữ), `POST /{caseId}/claim`. Mỗi biện pháp là một lệnh riêng, commit khi vụ còn mở và người gọi đang giữ: `POST /{caseId}/content-hide`, `/flag-review`, `/warnings`, `/bans`, `/group-moderation`. `POST /{caseId}/conclude {conclusion, reason}` chỉ kết luận (SC-M08-004) |
| Hàng chờ duyệt bài của hệ thống (SCR-M03-05): bài PENDING điểm nghi ngờ hoặc AI lỗi | `GET /`, `POST /{postId}/claim`, `POST /{postId}/approve`, `POST /{postId}/reject` (kèm tùy chọn cảnh cáo) |
| Tạo báo cáo, gom vụ (DEC-073, DEC-076) | `long submit(reporterId, ReportTarget target, ReportReason reason, String description, List<MultipartFile> evidences)` — lý do OTHER bắt buộc mô tả; kiểm đối tượng tồn tại và xem được qua `PostQueryService`, `CommentService`, `UserQueryService` hoặc `GroupQueryService`; gom vào vụ OPEN cùng đối tượng, không có thì mở vụ mới |
| Hàng chờ (DEC-075) | `PageResponse<CaseRow> queue(modId, filter, page)` — ưu tiên = mức nặng cao nhất của các lý do + số báo cáo × 2; ẩn vụ nhắm vào nội dung/tài khoản/nhóm của chính người xem; vụ nhắm vào Mod chỉ Admin thấy (theo vai trò hiện tại của chủ đối tượng); `CaseRow.heldByOther`, `banRequested` (FR-M08-02/03)<br>`void claim(modId, caseId)` và chi tiết vụ dùng cùng luật ẩn (không được → 404) |
| Biện pháp trong vụ (mỗi lệnh một giao dịch, vụ vẫn OPEN) | `hideContent(...)` → `PostModerationService.hideByModeration`/`hideCommentByModeration`; `resolveFlag(...)` (bài FLAGGED → NORMAL/HIDDEN) và `restoreAiHiddenComment(...)` (bình luận AI ẩn 0.5–< 0.9); giữ ẩn vì vi phạm thì trả dữ kiện trừ điểm; `warn(...)`, `ban(...)` → `SanctionService`; `moderateGroup(...)` → `GroupService.applyModeration`. Ghi audit cùng giao dịch |
| Kết luận vụ | `CaseConcluded conclude(modId, caseId, ReportConclusion c, String reason)` — ACTION_TAKEN/DISMISSED; trả các biện pháp đã áp trong vụ để workflow gửi REPORT_RESULT cho người báo cáo và thông báo chi tiết cho người bị báo cáo **lúc kết luận**, không lúc ẩn (SC-M08-004) |
| Duyệt bài chờ | `CursorPage<PostRef> queue(cursor)`, `void claim(modId, postId)`, `void approve(modId, postId)`, `void reject(modId, postId, String reason, WarningDraft optionalWarning)` — gọi `PostModerationService.concludeSystemReview`; cảnh cáo nhánh B khi điểm 0.5–0.9 do Mod quyết (DEC-098) |
| Xử lý kết quả AI do job quét truyền vào, trong giao dịch áp kết quả | `FindingApplied apply(ScanFinding f)` — một bảng quyết định theo (điểm, loại nội dung, vai trò tác giả lúc quét, mức cảnh cáo): nhánh nội dung → `addAiItem(target, category)` (thêm vào vụ OPEN của đối tượng hoặc mở vụ mới, `reports.is_ai_created`, tính lại ưu tiên); nhánh cảnh cáo khi ≥ 0.9 → `warnByAi` (USER); tác giả đang HEAVY → không cảnh cáo, đánh dấu yêu cầu ban ở vụ; tác giả Mod → mục AI cho Admin, không cảnh cáo; tác giả Admin → không cảnh cáo; mỗi nội dung tối đa một cảnh cáo trong một lượt quét; bài FLAGGED sau quét lại → mục AI vào vụ của bài (DEC-077, DEC-078, DEC-098, FR-M08-07.09, 09, 14.11) |
| Chỉ số tham khảo về báo cáo sai (DEC-082), không tự phạt | `double targetConcentration(reporterId, ReportTarget target)` — theo cặp người báo cáo–đối tượng, trên các báo cáo đã xử lý 90 ngày gần nhất (BR-M08-19) |

#### 5.15.2 `sanction` — cảnh cáo và ban

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Hằng số và quy tắc tính mức, **viết cứng** (DEC-090) | `WarningLevel levelFor(int activeWarnings)` — 1–2 LIGHT, 3–4 MEDIUM, 5–6 HEAVY<br>`Duration probationFor(WarningLevel)` — 7/10/15 ngày (DEC-079)<br>`BanTerm nextBanTerm(int previousBans)` — 30 ngày → 90 ngày → vĩnh viễn (DEC-080) |
| Áp biện pháp, luôn ghi audit và cập nhật trạng thái hạn chế ở `user` | `long warn(actorId, userId, String reason, Long caseId, ContentKind kind, Long contentId)` — đọc mức qua `getWarningStatusForUpdate`; lưu `level_after` và vai trò người bị xử lý lúc đó; gọi `AccountService.applyWarningStatus`. Người bị xử lý đang HEAVY → commit cờ "yêu cầu ban" của vụ rồi trả 409 `BAN_REQUIRED`, không tự ban (FR-M08-10.10, 14.11)<br>`long warnByAi(userId, ContentKind kind, long contentId, ModerationResult score)`<br>`void removeAiWarning(modId, warningId)` — chỉ cảnh cáo do AI (FR-M08-11)<br>`long ban(actorId, userId, Long caseId, String reason)` — thời hạn tự leo thang<br>`long banPermanently(actorId, userId, Long caseId, String reason)`<br>`void unban(actorId, userId, String reason)` (FR-M08-15)<br>Khi ban: `AccountService.changeStatus(BANNED)`, thu hồi vai trò Mod nếu có (REVOKE_MOD_ON_BAN); trả dữ kiện ban<br>`boolean overturn(warningId \| banId)` — cập nhật có điều kiện (ban `ACTIVE/EXPIRED/LIFTED`, cảnh cáo `ACTIVE`), chỉ lật một lần; bỏ qua nếu biện pháp đó đã có khiếu nại riêng bị REJECTED (DEC-089, FR-M09-08) |
| Thao tác trực tiếp, không cần vụ (MODERATOR+) | `POST /mod/users/{id}/unban`, `POST /mod/warnings/{id}/remove`, `POST /mod/groups/{id}/unlock`, `GET /mod/users/{id}` (trạng thái ban, danh sách cảnh cáo; tìm theo username). Đi qua `ModerationWorkflowService` để gửi thông báo/email gỡ ban (FR-M08-15.02) |
| Mỗi phút (`SanctionExpiryJob`) | `expireProbations()` — hết thời hạn thử thách (đủ N × 24 giờ) → cập nhật trạng thái cảnh cáo, gọi `AccountService.applyWarningStatus`<br>`expireTemporaryBans()` — ban tạm hết hạn → EXPIRED, `AccountService.changeStatus(ACTIVE)`. Đọc vẫn so mốc lúc đọc (§5.7.3, `UserRestriction`) nên không phụ thuộc độ trễ job (FR-M01-05.17, FR-M08-12) |

#### 5.15.3 `appeal` — khiếu nại

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Người bị xử lý (kể cả tài khoản BANNED — DEC-085) | `POST /api/v1/appeals` (multipart: mã biện pháp, giải thích, tối đa 3 ảnh), `GET /api/v1/appeals`, `GET /api/v1/appeals/{id}` (nhúng nội dung của chính mình qua `getForModeration`, không kèm dữ liệu báo cáo) (SCR-M09-01/02)<br>`GET /api/v1/me/ban` → `{banId, reason, kind, endsAt, appealDeadline, canAppeal}` cho `BannedPage` (FR-M01-05.05–09) |
| SCR-M09-03/04 | `GET /?type=`, `GET /{id}` (kèm chi tiết biện pháp gốc, nội dung qua `getForModeration`, nhật ký AI liên quan), `POST /{id}/claim`, `POST /{id}/conclude` |
| Mục tiêu khiếu nại | `AppealTarget`: `WARNING`, `BAN`, `POST_REMOVAL`, `POST_AI_REJECTION(postId, rejectedAt)` — khiếu nại gộp bài bị AI tự từ chối và cảnh cáo AI cùng lần (cảnh cáo gắn qua `warnings.post_id`); chiếm cả khóa bài và khóa cảnh cáo (§5.7.8) (FR-M09-01.03, 01.19–21) |
| Hạn khiếu nại (DEC-086, DEC-115) | `Instant deadlineFor(...)` — cảnh cáo: `issued_at + probationFor(level_after)` (7/10/15 ngày theo mức mà **chính cảnh cáo đó** đưa tới, cố định); ban tạm: hết thời hạn ban; ban vĩnh viễn: 90 ngày; gỡ bài: 30 ngày; bài bị AI từ chối: hạn của cảnh cáo AI đi kèm, không có thì 3 ngày (FR-M09-01.13, BR-M09-04). Mọi API trả biện pháp cho người bị xử lý kèm `appealDeadline`, `appealable` |
| Nộp khiếu nại | `long submit(appellantId, AppealTarget target, String explanation, List<MultipartFile> evidences)` — mỗi biện pháp khiếu nại một lần (DEC-087, chỉ mục duy nhất); chỉ bài, không bình luận (DEC-115); lưu `role_at_action` từ vai trò đã ghi lúc ra biện pháp |
| Quyền xử lý (DEC-088, FR-M09-03) | `AppealAccess.canHandle(viewer, appeal)`: Admin luôn được; Mod được khi người ra biện pháp khác mình và `role_at_action` không phải MODERATOR (Mod bị xử lý chỉ Admin xét). Dùng chung ở `queue`, `claim`, `GET /mod/appeals/{id}` (không được → 404) và `conclude`. Không có bước "chuyển Admin" (FR-M09-05 đã bỏ) |
| Hàng chờ riêng | `CursorPage<AppealRow> queue(modId, AppealType type, cursor)` — thứ tự Ban > Cảnh cáo > Bài, cùng loại thì đến trước xét trước<br>`void claim(modId, appealId)` |
| Kết luận và đảo ngược (DEC-089, DEC-115) | `AppealConcluded conclude(modId, appealId, boolean accept, String reason)` — chấp nhận ban: `AccountService.changeStatus(ACTIVE)`, ban OVERTURNED; chấp nhận cảnh cáo: OVERTURNED, giảm số cảnh cáo; chấp nhận gỡ bài: `PostModerationService.restoreAfterAppeal` và `overturn` các cảnh cáo/ban **cùng lần gỡ** (cùng `case_id` với lệnh ẩn bài); chấp nhận bài bị AI từ chối: `publishAfterAppeal` và `overturn` cảnh cáo AI cùng `post_id` + `rejected_at`. Biện pháp đã bị lật trước đó: vẫn kết luận được, không đổi gì. Không hiện lại bình luận bị ẩn. Trả kết luận và dữ kiện hoàn điểm (FR-M09-08) |

#### 5.15.4 `system` — phân quyền, cấu hình, banner, nhật ký

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| SCR-M10-01/02 | `GET /?query=&role=&status=&page=`, `GET /{id}`, `POST /{id}/proposals` (đề xuất Mod/Admin), `POST /{id}/demote`, `POST /{id}/revoke-admin` |
| Người được đề xuất, tự từ chức (SCR-M10-03) | `POST /api/v1/me/proposals/{id}/accept`, `.../decline`, `POST /api/v1/me/resign` |
| SCR-M10-04 | `GET /`, `PUT /{switchName}` |
| Banner toàn trang (SCR-SHARED-02, SCR-M10-05) | `GET /api/v1/banners/current`, `POST /api/v1/banners/{id}/dismiss`; `PUT /api/v1/admin/banner`, `DELETE /api/v1/admin/banner` |
| Nhật ký (SCR-M08-06, SCR-M10-06) | `GET /api/v1/mod/logs?actor=&page=`, `GET /api/v1/admin/logs?actor=&action=&page=` |
| Đề xuất và giáng (DEC-091) | `long propose(adminId, nomineeId, ProposalType type)` — một giao dịch: người nhận ACTIVE và SETUP_COMPLETED, vai trò hợp lệ, loại ADMIN chỉ do `is_root`; chuyển đề xuất PENDING cùng loại sang EXPIRED; lưu mới; workflow gọi `NotificationService` và admin log<br>Hết hạn 7 ngày tính lúc đọc và lúc ghi (`sent_at + 7×24h ≤ now` coi là EXPIRED, cập nhật có điều kiện khi gặp), không cần job<br>`void accept(userId, proposalId)` — kiểm PENDING, chưa hết hạn, vai trò còn hợp lệ, ACTIVE → `AccountService.changeRole` (xóa cache gate); không hợp lệ → `PROPOSAL_NOT_PENDING`. `decline(...)` (FR-M10-02/03, BR-M10-07)<br>`void demote(adminId, userId)` — trực tiếp, không cần đồng ý, không khiếu nại<br>`void resign(userId)`; root admin (DEC-007) không bị giáng |
| Công tắc hệ thống | `void change(adminId, ConfigSwitchName name, SwitchStatus status)` → `FeatureSwitchService.set` + admin log CHANGE_SWITCH |
| Một banner đang hiện | `void set(adminId, String content)` (≤ 200 ký tự), `void edit(...)` — xóa `banner_dismissals` của banner đó cùng giao dịch để người đã đóng thấy lại (FR-M10-13.07/08), `void remove(...)`, `void dismiss(userId, bannerId)`; `GET /banners/current` trả `dismissed` cho người đăng nhập; Guest lưu id + phiên bản nội dung đã đóng ở `localStorage`; đổi banner → `SseService.broadcast("banner.changed")` |
| Quyền xem nhật ký (DEC-081, DEC-094) | `PageResponse<LogRow> moderationLogs(viewer, filter, page)` — Mod luôn lọc `actor = chính mình` (tham số `actor` chỉ có tác dụng với Admin); thao tác của Mod khác chỉ xem qua chi tiết khiếu nại đã kiểm quyền (FR-M08-17)<br>`PageResponse<LogRow> adminLogs(adminId, AdminLogFilter f, page)` — lọc theo người làm và loại thao tác, mới nhất trước (FR-M10-15) |
| Khi khởi động: chưa có tài khoản root thì tạo từ biến môi trường (DEC-007) | `run(ApplicationArguments)` |

Mã lỗi `AdministrationErrorCode` (§6.5): `CASE_HELD_BY_OTHER` (frontend tải lại vụ và khóa nút), `CASE_ALREADY_CONCLUDED`,
`APPEAL_WINDOW_EXPIRED`, `PROPOSAL_NOT_PENDING`, `BAN_REQUIRED` (frontend mở bước ban). Đối tượng báo cáo không hợp lệ dùng
`NOT_FOUND`/`VALIDATION_FAILED`; khiếu nại trùng dùng `CONFLICT`; khiếu nại biện pháp của chính mình, root admin dùng `FORBIDDEN`.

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
vn.ishare.discovery/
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
│   ├── SearchRanking
│   ├── PostCardAssembler
│   ├── DiscoveryLimits
│   └── TrendingJob
├── repository/
│   ├── PostTrendingStatRepository.java [interface — Spring Data JPA]
│   ├── TopicTrendingStatRepository.java [interface — Spring Data JPA]
│   ├── TagTrendingStatRepository.java [interface — Spring Data JPA]
│   ├── SearchReadRepository.java [class — SQL chỉ đọc, JdbcClient] (§5.6)
│   ├── FeedReadRepository.java [class — SQL chỉ đọc, JdbcClient] (§5.6)
│   ├── TrendingReadRepository.java [class — SQL chỉ đọc, JdbcClient] (§5.6)
│   ├── VisiblePostSql, FollowingScopeSql
│   └── PostSearchStat
└── entity/        PostTrendingStat, TopicTrendingStat, TagTrendingStat
```

**Các lớp phối hợp theo luồng.** `SearchService` xử lý tìm kiếm, xếp hạng và fallback; `EntitySuggestService` và `MentionSuggestService` xử lý hai luồng gợi ý có quy tắc khác nhau. `FeedService` và `TrendingService` triển khai tab đọc. `TrendingJob` gọi service để tính lại số liệu. Repository SQL chỉ đọc xuyên owner theo §5.6.

**Điều kiện dùng chung (FR-M14-04, FR-M06-02, BR-M14-04..08).**

- `VisiblePostSql` — đoạn SQL "bài hiển thị" cho Search/Feed/Trending: `publish_state = PUBLISHED AND mod_state = NORMAL`, tác giả không DEACTIVATED/DELETED, không `is_removed_from_group`, nhóm không xóa/Bị ẩn; điều kiện nhóm: không nhóm, nhóm Public, hoặc nhóm Private mà viewer là thành viên. Đọc thẳng bảng nhóm, **không** qua SPI, không phụ thuộc GROUP_ENABLED (FR-M14-02.08, 04.12, 05.08).
- `FollowingScopeSql` — dùng chung cho tab Following và bộ lọc `following=true` của tìm kiếm: `(tác giả ∈ người đang theo dõi AND không ẩn danh) OR EXISTS(Topic của bài ∈ Topic đang theo dõi)`, loại bài nhóm Private (kể cả khi là thành viên), mỗi bài một lần.
- Phạm vi tab: Newest = bài không nhóm; Group = nhóm viewer đang là thành viên (cả Private); Trending Post = không nhóm + nhóm Public; Following theo `FollowingScopeSql`.
- Snapshot (Trending theo `computedAt`, danh sách ứng viên tìm kiếm) chỉ ghim **id + thứ tự**; mỗi lần tải trang lọc lại bằng `VisiblePostSql`.

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| SCR-M06-01/02 | `GET /posts?q=&topic=&tag=&time=&following=&sort=&cursor=` (chỉ khi bấm tìm — DEC-054; lần đầu trả lô bài đầu và tên thực thể bổ sung, tính **một** lượt giới hạn; cuộn dùng cursor, không tính lượt), `GET /suggest?q=` (gõ tới đâu gợi ý tới đó, debounce 300ms ở frontend — DEC-058) |
| Trang chủ SCR-M14-01 | `GET /?tab=following\|group\|newest&cursor=` (20 bài/lần, cursor keyset `(published_at DESC, id DESC)`), `GET /new-count?tab=&after={cursor bài đầu}` → có bài mới không (polling ≤ 60 giây, chỉ ở Newest/Following/Group — QA-239), `GET /?tab=&after={cursor bài đầu}` → **mọi** bài mới hơn bài đầu (trần 200, quá trần gợi ý tải lại — FR-M14-08). Guest chỉ xem Newest và Trending (DEC-126) |
| Tab Trending 3 nhánh (`/trending`) | `GET /posts?cursor=`, `GET /topics?cursor=`, `GET /tags?cursor=` (Topic/Tag 20 mỗi trang); snapshot ghim theo `computedAt` cho một lượt xem; thứ hạng tính lúc đọc (FR-M14-02.10, DB-M14 DD-M14-02) |
| Ô gợi ý khi gõ "@" | `GET /api/v1/mention-suggestions?q=&groupId=&postId=` → tối đa 5 người (DEC-020) |
| Tìm bài (DEC-053..057, DEC-062..064) | `SearchPage searchPosts(String q, SearchFilter f, Long viewerId, String cursor)` — có chữ và AI_SEARCH bật (người dùng đăng nhập): `AiService.embedQuery(q)` (đồng bộ, không ghi nhật ký) → ứng viên theo cosine, tối đa 120; Guest, AI tắt hoặc lỗi: full-text `unaccent`. Lọc bằng `VisiblePostSql`; `following=true` dùng `FollowingScopeSql`. Lần đầu chốt danh sách id ứng viên vào cursor; 15 kết quả/lần. HEAVY × 0.5 chỉ khi sắp Liên quan (DEC-079). Giới hạn tần suất trong bộ nhớ (Guest 30/10, User 45/20 mỗi phút — DEC-063) |
| Xếp hạng (`SearchRanking`, lớp thuần để test — FR-M06-02/04) | Liên quan ngữ nghĩa = `(cos + 1) / 2`; full-text = số từ truy vấn (tách theo khoảng trắng, đã bỏ dấu) có trong bài ÷ số từ, khớp khi ≥ 1 từ, **không** dùng `ts_rank`; tương tác thô = `2·ln(1+upvote) + ln(1+bình luận)`, chuẩn hóa min–max trong tập ứng viên (bằng nhau hết → 0); điểm cuối = 0.8 × liên quan + 0.2 × tương tác. Hòa: Liên quan → liên quan cao hơn → `published_at` sau; Mới nhất/Nhiều upvote → `published_at` sau. Có chữ thì Mới nhất/Nhiều upvote sắp lại chính 120 ứng viên. `q` rỗng: phải có bộ lọc (không thì `VALIDATION_FAILED`), chỉ `newest\|top` (`relevance` đổi thành `newest`), không trần 120, không gọi AI, cursor keyset theo khóa sắp + id |
| Đoạn trích kết quả | `PostCardView.excerpt` do backend cắt 150 ký tự từ `plainText`, trước từ dở, thêm "…", `null` khi rỗng (BR-M06-18) |
| Gợi ý khi gõ bằng `pg_trgm` + `unaccent` | `SuggestResult suggest(String q, Long viewerId)` — khớp mọi vị trí, bỏ dấu, gần đúng: người dùng, Tag (đang hoạt động), Chủ đề, nhóm công khai và nhóm Private mà viewer là thành viên (BR-M06-09/25) |
| Bảng tin 4 tab (DEC-125) | `CursorPage<PostCardView> following(viewerId, cursor)`, `groups(viewerId, cursor)`, `newest(viewerId, cursor)` — phạm vi theo đoạn "Điều kiện dùng chung"<br>`boolean hasNewer(tab, viewerId, String after)`, `List<PostCardView> newer(tab, viewerId, String after)` — theo `(published_at, id)` tăng, frontend chèn đảo |
| Đọc bảng điểm đã tính | `CursorPage<PostCardView> posts(viewerId, cursor)`, `CursorPage<TrendingTopicView> topics(cursor)`, `CursorPage<TrendingTagView> tags(cursor)` — chỉ mục điểm > 0; hòa điểm xếp theo số bài mới rồi theo tên (DEC-145) |
| Công thức thuần (dễ test) | `double postScore(PostActivity a, Instant now)` — trọng số `0.5^(tuổi/7 ngày)`, bỏ bài quá 28 ngày (DEC-124)<br>`int topicOrTagScore(WindowActivity a)` — trong 7 ngày trượt: bài mới 1, upvote bài 2, bình luận (kể cả trả lời, chưa xóa) 1, bookmark hiện có 1; tương tác đã rút và upvote bình luận không tính (DEC-145, BR-M05-29) |
| 15 phút/lần — mọi tương tác vào điểm trong ≤ 30 phút (DEC-145) | `recompute()` — tập bài = `VisiblePostSql` ∩ (không nhóm ∪ nhóm Public). Trending Post: bài `published_at ≥ now − 28 ngày`. Topic/Tag: sự kiện trong `[now − 7 ngày, now]`; bỏ Tag không ACTIVE; ghi `score`, `new_post_count`, `computed_at`, chỉ dòng điểm > 0, thay toàn bộ trong một giao dịch (FR-M14-03, BR-M05-29) |
| Thứ tự ưu tiên (DEC-020) | `List<UserSummary> suggest(String q, long viewerId, MentionContext ctx)` — trong nhóm: đang theo dõi > cùng nhóm > toàn trang; ngoài nhóm: đang theo dõi > có nhóm chung > toàn trang; tìm trên display_name và username |
| Dựng thẻ bài cho mọi danh sách: ghép tác giả (UserQueryService — ẩn nếu ẩn danh), Chủ đề/Tag (ClassificationService), số upvote/bình luận, đã lưu chưa (InteractionQueryService) | `List<PostCardView> assemble(List<PostRow> rows, Long viewerId)` |
| Hằng số: 15/120 kết quả, 20 bài/lần, quy tắc giới hạn tần suất | — |

### 5.17 Module `statistics` — Thống kê (tầng 7)

**Mục đích.** Hai phần cho hai nhóm người dùng (ADR-001): `reward` — điểm, huy hiệu, Ngôi sao tuần, bảng xếp hạng
(mọi người xem; cờ GAMIFICATION_ENABLED chỉ chặn upvote và `GET /leaderboards`, ngoại lệ ADMIN — §5.5); `dashboard` — 3 trang
thống kê chỉ ADMIN xem.
**Nguồn BA:** M12, M15. **Phụ thuộc:** `common`, `user`, `post`. `workflow` gọi `PointsService`, `BadgeService` hoặc `LeaderboardService`.

**Bảng sở hữu:** `badges` (Badge), `earned_badges` (EarnedBadge), `earned_titles` (EarnedTitle), `leaderboards`
(Leaderboard), `leaderboard_entries` (LeaderboardEntry). Lớp dẫn xuất (không bảng): `UserStat`, `PostStat`,
`CommentStat`, `ReportStat`, `WarningStat`, `BanStat`, `AppealStat`, `TopicSuggestionStat`.
**Kiểu liệt kê:** `LeaderboardPeriod` (reward); `UserStatGroup`, `GradeLevelGroup`, `WarningLevelGroup`,
`PostStateGroup`, `ReportStatGroup`, `AppealResultGroup` (dashboard).

**Cấu trúc khi hoàn tất phạm vi module**

```text
vn.ishare.statistics/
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
│   ├── reward/
│   │   ├── BadgeRepository.java [interface — Spring Data JPA]
│   │   ├── EarnedBadgeRepository.java [interface — Spring Data JPA]
│   │   ├── EarnedTitleRepository.java [interface — Spring Data JPA]
│   │   ├── LeaderboardRepository.java [interface — Spring Data JPA]
│   │   └── LeaderboardReadRepository.java [class — SQL chỉ đọc, JdbcClient] (§5.6)
│   └── dashboard/
│       ├── DashboardReadRepository.java [class — SQL chỉ đọc, JdbcClient] (§5.6)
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
| Điểm theo DEC-113/115/116/241 (không chịu cờ GAMIFICATION — FR-M12-08) | `PointsService` dùng `AccountService.addPoints` cập nhật điểm. Workflow gọi khi thêm/rút upvote, bình luận tự xóa, bài hết hạn khôi phục, nội dung bị gỡ do vi phạm trực tiếp hoặc khiếu nại đủ điều kiện hoàn điểm. Bình luận do AI ẩn từ 0.9 trừ ngay trong giao dịch áp kết quả của `CommentScanJob`. Mức 0.5 đến dưới 0.9 chỉ trừ khi Mod kết luận giữ ẩn vì vi phạm. Mọi lệnh trừ đi qua `markPointsDeducted` (không trừ hai lần). **Mọi lệnh làm tăng `total_points`** (upvote, hoàn điểm) gọi `BadgeService.checkThresholds` với tổng mới do `addPoints` trả về và gửi BADGE_EARNED cho từng huy hiệu mới, cùng giao dịch (FR-M12-02, 03) |
| 5 mốc 25/100/300/600/1000 điểm, vĩnh viễn, không thu hồi (DEC-114) | `List<Badge> checkThresholds(long userId, int totalPoints)` — chèn `earned_badges` `ON CONFLICT (user_id, badge_id) DO NOTHING`, chỉ trả huy hiệu chèn được |
| Hồ sơ (DEC-028) | `RewardView rewards(username)` = `{totalPoints, badges[{name, achievedAt}], weeklyStar}`; `weeklyStar` = có `earned_titles` của tuần vừa chốt; không trả ngưỡng, tiến độ, lịch sử tuần; tài khoản DELETED → huy hiệu rỗng (FR-M12-03.06/07, 05.12/13) |
| Đọc bảng xếp hạng | `CursorPage<LeaderboardRowView> get(LeaderboardPeriod period, GradeLevel grade, String cursor)` — 20 dòng, cursor `(rank, username)`; đồng hạng cùng số, người sau nhảy số, cùng hạng xếp username A–Z (DEC-123). Có `grade`: lọc theo `leaderboard_entries.grade_level` chụp lúc chốt và tính lại `RANK()` trong nhóm lọc. Bỏ dòng có `isHiddenFromLeaderboard()` hiện tại nhưng **không** đánh lại hạng người còn lại. DELETED ở WEEK/MONTH: `deleted = true` (hiện mờ). Dòng: rank, avatar, displayName, username, periodPoints, `weeklyStar` (WEEK, rank ≤ 3), `banned` (FR-M12-06) |
| `LeaderboardJob` — cron `0 0 * * * *` giờ VN (chốt ≤ 60 phút sau mốc; lượt 00:00 chốt ngay) (DEC-121, DEC-242/243) | `run()`: ALL_TIME dùng `users.total_points`. **Điểm chu kỳ** = Σ(2 nếu upvote bài, 1 nếu upvote bình luận) trên `upvotes` có `upvoted_at ∈ [start, end)` (ranh giới qua `BusinessTime`), nội dung chưa bị trừ điểm, nhóm theo tác giả nội dung; giữ upvote của tài khoản đã xóa. **Loại khi tính** (không xếp hạng, không chiếm suất): tác giả hiện HEAVY, BANNED, DEACTIVATED, DELETED; chỉ ghi dòng điểm > 0; `RANK()`. **Chốt**: với WEEK/MONTH tính `expectedStart` = đầu kỳ vừa kết thúc; nếu `leaderboards.period_start` khác thì chốt kỳ đó (không bù kỳ cũ hơn). Thay `leaderboard_entries`, cập nhật `leaderboards`, ghi `earned_titles` (WEEK, hạng ≤ 3, duy nhất theo người + tuần) và thông báo WEEKLY_STAR_EARNED trong **một giao dịch**; MONTH không trao, không báo (FR-M12-04/05) |
| SCR-M12-01 | `GET /api/v1/leaderboards?period=week\|month\|all&grade=10\|11\|12&cursor=` (chịu cờ, ngoại lệ ADMIN) |
| Khối điểm/huy hiệu trên hồ sơ (DEC-028) | `GET /api/v1/users/{username}/rewards` (không chịu cờ — FR-M12-08.10) |
| 3 trang thống kê, tính khi mở trang (QA-241–QA-247), bộ lọc theo `StatPeriod` (§5.7.6). Backend sinh đủ mọi cột từ `from` tới hiện tại, cột không có dữ liệu = 0; mọi nhóm của enum luôn có mặt (FR-M15) | `UserStats userStats(StatPeriod p)` — tài khoản theo `users.created_at`; nhóm theo trạng thái hiện tại (6 nhóm BR-M15-20; vai trò/khối/cảnh cáo chỉ tài khoản xong bước 3, không DELETED; BANNED chỉ ở nhóm BANNED, ADMIN ở Sạch)<br>`ContentStats contentStats(StatPeriod p)` — bài (trừ Nháp) theo `posts.created_at`, xu hướng theo `published_at`, Topic qua `post_topics` hiện tại; bình luận theo thời điểm tạo, gồm bị ẩn/xóa<br>`ModerationStats moderationStats(StatPeriod p)` — báo cáo theo `reports.reported_at` (gồm mục AI), nhóm theo `status`/`conclusion`, lý do theo (loại đối tượng, `reason`); cảnh cáo theo `issued_at` × `level_after`, mọi trạng thái; ban theo `started_at` × `kind`; gỡ ban = `moderation_logs` `UNBAN` theo `created_at`; khiếu nại theo `submitted_at` × `type`, kết quả chờ/chấp nhận/từ chối |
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
vn.ishare.notification/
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
│   ├── NotificationRepository.java [interface — Spring Data JPA]
│   ├── NotificationEmailRepository.java [interface — Spring Data JPA]
│   ├── NotificationSettingRepository.java [interface — Spring Data JPA]
│   ├── MutedPostRepository.java [interface — Spring Data JPA]
│   ├── MutedConversationRepository.java [interface — Spring Data JPA]
│   └── CountedUpvoterRepository.java [interface — Spring Data JPA]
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
| Tin nhắn chat vừa được lưu | Không tạo dòng `notifications`; đẩy SSE `notification.chat` (popup + `unreadConversations` ở biểu tượng Tin nhắn) nếu không tắt | — |

Luật chung trong `notify` (FR-M07-02.25–27, 01.10): không báo cho chính người gây sự kiện; không báo người DELETED; vẫn báo
người BANNED/DEACTIVATED; NEW_FOLLOWER một lần cho mỗi cặp (kiểm đã có `notifications` NEW_FOLLOWER cùng người nhận và người gây).
Thông báo đề xuất vai trò mang `proposalState` (đọc `Proposal` theo Q7).

| Trách nhiệm | Hành vi và thao tác |
|---|---|
| Chuông và trang Thông báo (SCR-M07-01/02) | `GET /?cursor=` (sắp theo `last_updated_at`, cursor `(last_updated_at, id)`), `GET /unread-count`, `GET /chat-unread-count` (không chịu cờ CHAT — gọi `ChatQueryService`), `POST /{id}/read`, `POST /read-all` |
| Tắt thông báo | `GET\|PUT\|DELETE /api/v1/posts/{id}/mute`, `PUT\|DELETE /api/v1/conversations/{id}/mute` (trạng thái đọc qua `ConversationView.muted`), `GET\|PUT /api/v1/me/notification-settings` (tắt toàn bộ chat) |
| Tạo và đẩy qua `NotificationService` | `void notify(long recipientId, NotificationEventType type, NotificationRefs refs)` — lưu, sau commit đẩy `"notification.created"` và `"notification.unread-count"` qua `SseService`<br>`void markRead(userId, id)`, `void markAllRead(userId)` |
| Danh sách để hiển thị: ghép tên người, tiêu đề bài, tên nhóm (gọi API theo lô) | `CursorPage<NotificationView> list(userId, cursor)`, `long unreadCount(userId)` |
| Gộp upvote (DEC-066): cửa sổ = `notifications.occurred_at + 5 phút` tính từ upvote mở cửa sổ, **không** kéo dài theo lượt sau; gộp thì cập nhật `last_updated_at`, `other_upvoter_count`, `is_read = false`, ghi người upvote vào `counted_upvoters`; một người thì hiện tên (FR-M07-02.03/04) | `void onUpvote(UpvoteToggled e)` |
| DEC-070 | `void mutePost/unmutePost(userId, postId)`, `void muteConversation/unmuteConversation(userId, convId)` (rời/bị xóa khỏi nhóm chat → workflow gọi `unmuteConversation` cùng giao dịch — FR-M07-09.08), `void setAllChatMuted(userId, boolean)`, `boolean isPostMuted(userId, postId)`, `boolean isChatMuted(userId, conversationId)` |
| Xếp email vào hàng đợi (không gửi trực tiếp) | `void enqueue(long recipientId, EmailEventType type, String appealLink)` |
| Mỗi phút (DEC-068) | `sendPending()` — gửi qua `SmtpMailGateway`, tăng `retry_count` khi lỗi, quá số lần thì STOPPED |
| Nội dung tiếng Việt từng loại email; email ban kèm link thẳng tới `/appeal` (DEC-085) | `MailContent render(EmailEventType type, UserSummary user, String appealLink)` |

### 5.19 Điều phối các luồng liên module bằng lời gọi trực tiếp

```text
vn.ishare.workflow/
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
        ├── RewardWorkflowServiceImpl.java [class]
        └── PostScanJob, CommentScanJob, AccountLifecycleJob, SanctionExpiryJob, PostPurgeJob,
            PollCloseJob, ChatAdminRecoveryJob, LeaderboardJob   [class — điểm vào @Scheduled, §5.20]
```

Controller trong `workflow` đăng ký các lệnh bên dưới qua cùng URL tại §6. Endpoint đọc và lệnh nội bộ vẫn ở controller nghiệp vụ. Một method/path chỉ có một handler. Job dùng cùng service điều phối. Workflow inject trực tiếp các interface service ở bảng này. Spring sử dụng bean triển khai tương ứng. Chỉ thêm record kết quả khi bước tiếp theo cần nhiều giá trị đi cùng nhau. Có thể gom các lớp điều phối cùng trách nhiệm khi triển khai.

| Luồng | Điểm vào | Thứ tự gọi các service theo thao tác |
|---|---|---|
| Account | Google, đổi/đặt lại mật khẩu, tự vô hiệu hóa, `AccountLifecycleJob` | Gọi `AuthService`, `PasswordService` hoặc `AccountService` theo lệnh; gọi `NotificationService` và `EmailQueueService` khi có kết quả cần báo. Cảnh báo sắp xóa: `dueForDeletionWarning` → `EmailQueueService` DELETION_WARNING, đánh dấu đã cảnh báo cùng giao dịch. Xóa (`deleteExpired(userId)`, một giao dịch): `AccountService.markDeleted` → `FollowService.removeAllOf` → `BookmarkService.removeAllOf` và `removeByPostAuthor` → `OwnerSuccessionService.handleOwnerUnavailable`; sau commit xóa ảnh Cloudinary (FR-M01-12). Chat tự phát hiện Admin nhóm chat DELETED qua `ChatAdminRecoveryJob`. |
| Topic | Gộp hoặc xóa Chủ đề | `TopicCatalogService` → `FollowService.moveTopicFollows`/`removeTopicFollows`, cùng giao dịch. |
| Content | Gửi bài, `PostScanJob`, bình luận/mention, `CommentScanJob`, upvote/rút, xóa nội dung, đóng poll (tay hoặc `PollCloseJob`), `PostPurgeJob` | Request: `PostService.submit` chỉ lưu trạng thái (đăng ngay khi Admin miễn quét hoặc AI tắt, khi đó chạy luồng xuất bản). `PostScanJob`: `PostScanService.callAi` ngoài giao dịch, rồi một giao dịch gồm `PostScanService.apply` → `AiFindingsService.apply` khi có finding → `NotificationService` (gồm thông báo gộp DEC-198) → sau commit SSE `post.scan-completed`. Bình luận: `CommentService.create` → `MentionService` → `NotificationService`; `CommentScanJob` tự tìm luồng vượt ngưỡng, áp kết quả, gọi `AiFindingsService` (0.5–< 0.9), `PointsService.deductForContent` (ẩn ≥ 0.9) và COMMENT_HIDDEN cùng giao dịch. Upvote: `UpvoteService` → `PointsService` → `BadgeService.checkThresholds` → `UpvoteBatchService`/`NotificationService`. Đóng poll: `PollService.close` → POLL_ENDED cho mọi lần poll chuyển sang Đã đóng. Xóa hẳn: `PostService.purgeExpiredSoftDeletes` → `PointsService` → `BookmarkService.removeByPost`. Luồng xuất bản chỉ đặt `needs_embedding`. |
| Group | Mời, xin tham gia, duyệt, bổ nhiệm, kick, chuyển Owner, gỡ nội dung, đổi cài đặt | Gọi `JoinService`, `MembershipService`, `GroupService` hoặc `GroupQueueService`. `GroupQueueService` gọi `PostModerationService` để xử lý bài. `updateSettings` trả người vừa được nhận → GROUP_JOIN_APPROVED cho từng người. Gọi `NotificationService` khi kết quả cần báo theo FR-M11/M07. Với bài vừa xuất bản, xử lý thông báo theo luồng Content. |
| Interaction | Theo dõi người dùng | `FollowService` → `NotificationService` gửi một lần cho mỗi cặp theo DEC-215. |
| Chat | Gửi tin nhắn, rời/xóa thành viên, `ChatAdminRecoveryJob` | Gửi: `MessageService` kiểm và lưu tin; sau commit `ChatRealtime` đẩy tới thành viên hiện tại; `MuteService` kiểm thiết lập, rồi `NotificationService` đẩy `notification.chat` nếu đủ điều kiện. Rời/bị xóa khỏi nhóm chat: `ConversationService`/`GroupChatAdminService` → `MuteService.unmuteConversation` cùng giao dịch (FR-M07-09.08). `ChatAdminRecoveryJob`: SQL chỉ đọc tìm nhóm chat đang bật duyệt có Admin DELETED, có ban vĩnh viễn ACTIVE quá hạn khiếu nại mà không khiếu nại, hoặc khiếu nại ban đó bị Từ chối → `GroupChatAdminService.releaseApproval` và gỡ vai trò Admin nhóm chat; không tự chuyển quyền (FR-M16-17). |
| Moderation | Duyệt bài, biện pháp trong vụ, kết luận vụ, thao tác trực tiếp (gỡ ban, bỏ cảnh cáo AI, mở khóa nhóm), khiếu nại, đề xuất vai trò | Gọi `SystemReviewService`, `CaseResolutionService`, `SanctionService`, `AppealDecisionService` hoặc `RoleService` theo lệnh. Từ kết quả, gọi `OwnerSuccessionService`, `PointsService` (trừ khi vi phạm, hoàn khi khiếu nại được chấp nhận, kèm `BadgeService` khi điểm tăng), `NotificationService` và `EmailQueueService` khi cần. Thông báo chi tiết cho người bị báo cáo gửi lúc kết luận vụ. Khiếu nại bài bị AI từ chối được chấp nhận: `publishAfterAppeal` → luồng xuất bản như Content. Đây là luồng gửi thông báo ban/gỡ ban. |
| Reward | `LeaderboardJob` chốt kỳ và trao Ngôi sao tuần | `LeaderboardService` chốt kỳ và trả danh sách vừa được trao danh hiệu → `NotificationService` lưu WEEKLY_STAR_EARNED, cùng giao dịch. |

### 5.20 Job định kỳ

Một instance nên không cần khóa phân tán. Mọi job chu kỳ dùng `fixedDelay` (lượt sau bắt đầu khi lượt trước xong); job theo
mốc dùng cron giờ VN (`zone = "Asia/Ho_Chi_Minh"`). Mỗi job chọn việc bằng truy vấn có chỉ mục và áp kết quả có kiểm trạng
thái (§5.5), nên chạy lặp an toàn. FR không quy định chu kỳ cho job AI (FR-M13 chỉ quy định 5 giây mỗi lần gọi và một lần
thử lại sau 2 giây); chu kỳ dưới đây chọn theo mức người dùng đang chờ (X2). Job hết hạn và vòng đời chạy theo phút vì FR
tính mốc N × 24 giờ chính xác; đọc và kiểm quyền vẫn so mốc với `now`.

| Job | Vị trí | Lịch | Việc |
|---|---|---|---|
| `SseService.heartbeat` | common | 25 giây | Giữ kết nối SSE |
| `PostScanJob` | workflow | 5 giây | Bài PENDING chưa vào hàng chờ (gửi mới) và bài PUBLISHED có `rescan_requested_at` (sửa bài đã đăng, hiện lại bài Tự ẩn đã sửa — BR-M03-26). Gọi AI, áp kết quả, `AiFindingsService`, thông báo, SSE `post.scan-completed` cho tác giả |
| `CommentScanJob` | workflow | 30 giây | Luồng vượt ngưỡng tốc độ còn bình luận chưa quét (bình luận đã hiện, không quét lúc đăng — FR-M08-08.02, FR-M04-02.02) |
| `EmbeddingJob` | post | 1 phút | Bài `needs_embedding`; bỏ lượt khi AI_SEARCH tắt (BR-M10-16) |
| `AccountLifecycleJob` | workflow | 1 phút | Cảnh báo 24 giờ trước mốc xóa (một lần); `deactivation_ends_at ≤ now` → DELETED theo thứ tự §5.19 (FR-M01-12) |
| `SanctionExpiryJob` | workflow | 1 phút | Hết thử thách cảnh cáo; hết ban tạm → ACTIVE (FR-M01-05.17, FR-M08-12) |
| `PollCloseJob` | workflow | 1 phút | Đóng bình chọn hết hạn, gửi POLL_ENDED |
| `PostPurgeJob` | workflow | 1 giờ | Gắn cờ xóa hẳn cho bài xóa mềm quá 7 × 24 giờ; trừ điểm; bỏ bookmark (khôi phục và tab "Đã xóa" đã so mốc lúc đọc) |
| `ChatAdminRecoveryJob` | workflow | 1 giờ | Tự tắt duyệt tham gia khi Admin nhóm chat không thể khôi phục; chạy cả khi CHAT tắt (FR-M16-17, 15.08) |
| `AttachmentUploadCleanupJob` | post | 1 giờ | Xóa tệp tạm chưa gắn bài quá 24 giờ (DB + Cloudinary) |
| `TrendingJob` | discovery | 15 phút | Tính lại Trending Bài/Chủ đề/Tag |
| `LeaderboardJob` | workflow | cron `0 0 * * * *` | Bảng xếp hạng; chốt tuần/tháng vừa kết thúc; Ngôi sao tuần (§5.17) |
| `EmailQueueJob` | notification | 1 phút | Gửi email trong hàng đợi |

### 5.21 Migration cơ sở dữ liệu

| Tệp | Nội dung |
|---|---|
| `V1__init_schema.sql` | Extension `vector`, `pg_trgm`, `unaccent`; 65 bảng sinh nguyên văn từ DB-SYS mục 6.1 (cột, kiểu, NOT NULL, UNIQUE, khóa chính); 137 khóa ngoại thêm ở cuối bằng `ALTER TABLE` (không phụ thuộc thứ tự tạo bảng). Có thể sinh lại bằng script đọc bảng 6.1 |
| `V2__seed_reference_data.sql` (dự kiến) | 9 dòng `config_switches` (đề xuất mặc định: AI và 3 cờ tính năng bật; bảo trì và tạm dừng đăng ký tắt); 5 huy hiệu (`badges`: 25/100/300/600/1000 — DEC-114 bảng tên ở M12); 11 Chủ đề ban đầu (DEC-048); phiên bản chính sách đầu tiên |
| Migration chỉ mục | Chỉ mục phục vụ truy vấn (DB-SYS chưa có): HNSW trên `posts.embedding` (DEC-095); trigram trên `users.display_name`, `users.username`, `tags.name`, `topics.name`, `groups.name`; full-text tiếng Việt không dấu trên tiêu đề + nội dung bài (DEC-057, cần hàm `immutable_unaccent`); chỉ mục chọn việc của job (bài PENDING chưa vào hàng chờ, `rescan_requested_at`, `needs_embedding`, `deactivation_ends_at`, `probation_ends_at`, `bans.ends_at`); chỉ mục duy nhất một phần của §5.7.8; chỉ mục cho hàng chờ, bảng tin, thông báo. **Danh sách chi tiết chốt khi viết truy vấn** |
| Migration thay đổi lược đồ v0.5 | Cột, bảng, ràng buộc mới theo `review-v0.5/downstream-changes.md` (sau khi DB-Mxx được cập nhật) |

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
Chạy: `docker compose up -d` → `./gradlew bootRun --args='--spring.profiles.active=dev'` (Windows: `gradlew.bat`). Swagger UI:
`http://localhost:8080/swagger-ui.html`.

### 5.23 Kiểm thử kiến trúc và module

| Kiểm tra | Tiêu chí đạt |
|---|---|
| Kiến trúc module (ArchUnit, một lớp `ArchitectureTest`) | Import liên module chỉ vào `service.interfaces`, kiểu ở package gốc và `entity` (để đọc — Q7) của module tầng thấp hơn. Không vòng phụ thuộc giữa các package module; không truy cập `repository` của module khác; không gọi method `set*` trên entity của module khác; không module nào import `workflow`; không dùng `@Async`, `ApplicationEventPublisher`, `@EventListener`. |
| Bốn layer | Chỉ bốn package layer trực tiếp dưới mỗi module. Controller không truy cập repository hoặc entity. Repository và entity không phụ thuộc controller hoặc service. Hợp đồng HTTP và liên module không trả entity. |
| Smoke test PostgreSQL | DB trống chạy Flyway, Hibernate validate, ứng dụng start, `GET /api/v1/config/public` đọc được seed qua bốn layer. |
| Đường đi liên module | Submit bài gọi `UserQueryService` và `ClassificationService`; lỗi đồng bộ rollback; kiểm cờ GROUP bật/tắt và ngoại lệ ADMIN. Kiểm trạng thái tài khoản, phiên đã thu hồi (`sid`), vai trò đổi giữa phiên và allowlist của gate. |
| Đọc và giao dịch | Test phân trang và quyền riêng tư; `VisiblePostSql` cho cùng kết quả với `canView`. Gây lỗi khi ghi điểm hoặc thông báo để xác nhận rollback toàn bộ lệnh. Job: chạy lặp, kết quả cũ (bài đã sửa/xóa trong lúc quét), chết giữa chừng — không ghi trùng; SSE chỉ gửi dữ liệu đã commit. |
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
| post | `/posts/**`, `/comments/**`, `/polls/**`, `/attachments`, `/users/{username}/posts`, `/me/posts`, `/mod/posts` |
| interaction | `/users/{username}/follow\|followers\|following`, `/topics/{id}/follow`, `/posts/{id}/bookmark`, `/me/bookmarks` |
| group | `/groups/**`, `/group-invites/**` |
| chat | `/conversations/**`, `/messages/**`, `/chat-invites/**` |
| administration | `/reports`, `/appeals/**`, `/banners/**`, `/me/ban`, `/me/proposals`, `/me/resign`, `/mod/reports\|review\|appeals\|logs\|users\|warnings\|groups`, `/admin/users\|settings\|banner\|logs` |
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
| `503` | Bảo trì (`MAINTENANCE`); AI tắt hoặc lỗi ở thao tác người dùng chờ kết quả (`AI_UNAVAILABLE`) |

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
| `UNAUTHENTICATED` | 401 | Query đọc: xóa phiên, chuyển `/login?next=…`. Mutation: mở hộp đăng nhập, giữ bản nháp (Q5) |
| `ACCOUNT_BANNED` | 403 | Chuyển `/banned` (SCR-SHARED-05) |
| `ONBOARDING_REQUIRED` | 403 | Chuyển `/register/verify` hoặc `/register/setup` theo `step` |
| `POLICY_CONSENT_REQUIRED` | 403 | Hiện màn đồng ý lại (SCR-M01-10) |
| `FEATURE_DISABLED` | 403 | Ẩn tính năng, hiện `detail` theo ngữ cảnh (chat: "Hệ thống đang bận…"). ADMIN không nhận mã này (§5.5) |
| `MAINTENANCE` | 503 | Hiện trang bảo trì (SCR-SHARED-03) |
| `RATE_LIMITED` | 429 | Toast "thao tác quá nhanh", khóa nút theo `retryAfterSeconds` |
| `NOT_FOUND` | 404 | Trang lỗi chung (SCR-SHARED-04) khi là tài nguyên chính của trang |
| `VALIDATION_FAILED` | 400 | Hiện lỗi dưới từng ô theo `errors[].field` |
| `FORBIDDEN` | 403 | Màn hình gọi tự xử lý; không xử lý thì trang lỗi chung. Vai trò đổi giữa phiên: gọi refresh một lần |
| `CONFLICT` | 409 | Màn hình tải lại dữ liệu và báo "đã có thay đổi" |
| Mã riêng module (`POST_LOCKED`…) | 4xx/503 | Do màn hình gọi tự xử lý |

**Quy tắc chọn mã (Q4).** Dùng mã chung (`VALIDATION_FAILED`, `NOT_FOUND`, `FORBIDDEN`, `CONFLICT`, `RATE_LIMITED`) trừ
khi frontend phải làm khác đi (mở hộp thoại khác, chuyển trang, đổi nút). Mỗi mã riêng ghi lý do frontend cần ở bảng mã
lỗi của module (§5.8–5.18), ví dụ `SIGNUP_CONSENT_REQUIRED` (mở hộp thoại đồng ý), `CHAT_ADMIN_TRANSFER_REQUIRED` (mở hộp
chọn người nhận quyền), `BAN_REQUIRED` (mở bước ban), `AI_UNAVAILABLE` (ngăn tóm tắt hiện "Hệ thống đang bận", vẫn đọc bài
được). `detail` mang câu theo ngữ cảnh khi cùng một mã cần lời khác nhau (ví dụ `FEATURE_DISABLED` của chat: "Hệ thống đang
bận…"). Mã nào chưa có lý do thì gộp về mã chung khi viết OpenAPI.

**Thứ tự xử lý lỗi ở frontend (Q5).** (1) `apiFetch` gặp `TOKEN_EXPIRED` → refresh một lần rồi gửi lại. (2) Màn hình gọi
tự xử lý trước: query/mutation khai `meta.handledCodes`; `onError` của màn hình hiện lỗi tại chỗ. (3) Mã không được màn
hình xử lý mới rơi xuống handler toàn cục (`QueryCache`/`MutationCache` `onError`): mã toàn hệ thống (`MAINTENANCE`,
`ACCOUNT_BANNED`, `ONBOARDING_REQUIRED`, `POLICY_CONSENT_REQUIRED`) chuyển cho `AppGate`; `UNAUTHENTICATED` của query đọc
thì xóa phiên và về `/login?next=…`; `UNAUTHENTICATED` của **mutation** không tự chuyển trang — mở hộp đăng nhập để màn
hình giữ bản nháp; còn lại hiện `Toast` chung.

### 6.6 Xác thực và phiên đăng nhập

| Thành phần | Nơi lưu | Thời hạn | Gửi thế nào |
|---|---|---|---|
| Access token (JWT HS256) | **Bộ nhớ** của tab (biến trong `tokenStore`), không lưu localStorage | 1 giờ | Header `Authorization: Bearer …` |
| Refresh token (chuỗi ngẫu nhiên) | Cookie `ISHARE_RT`: HttpOnly, Secure, SameSite=Strict, `Path=/api/v1/auth`; DB lưu bản băm | 30 ngày, xoay vòng | Trình duyệt tự gửi tới `/api/v1/auth/*` |

Luồng chính:

1. **Đăng nhập** `POST /auth/login {email, password, device}` → `200 { accessToken, expiresAt, user, nextStep }` +
   `Set-Cookie: ISHARE_RT=…`. `nextStep` ≠ null khi chưa xong đăng ký (DEC-014).
2. **Google**: frontend lấy ID token bằng Google Identity Services → `POST /auth/google {idToken, device}` → như trên
   (backend kiểm chữ ký, `aud`, email đã xác minh; tự liên kết nếu email trùng — DEC-010). Email mới chưa đồng ý chính
   sách → `SIGNUP_CONSENT_REQUIRED`, không ghi gì; frontend mở `GoogleSignupConsentDialog` rồi gửi lại kèm
   `acceptedPolicyVersionId` (FR-M01-04.07/12/13).
3. **Mở lại trang / access token hết hạn**: `POST /auth/refresh` (chỉ cookie) → token mới + cookie mới; cookie cũ hết
   hiệu lực. Dùng lại cookie cũ → thu hồi cả phiên (phát hiện token bị đánh cắp).
4. **Nhiều tab**: cookie dùng chung giữa các tab, nên tab nào refresh sau sẽ tự gửi cookie mới nhất. Để hai tab không
   refresh **cùng lúc** bằng một cookie (backend sẽ hiểu là dùng lại token và thu hồi phiên), frontend bọc lời gọi
   refresh trong `navigator.locks.request("ishare-refresh", …)` — các tab xếp hàng gọi lần lượt, không cần backend đổi gì.
5. **Đăng xuất** `POST /auth/logout` → thu hồi phiên, xóa cookie. Frontend xóa lịch sử tìm kiếm trong `localStorage` (BR-M06-20).
6. **Quên mật khẩu**: `POST /auth/password/forgot` → email magic link 15 phút → trang `/reset-password?token=` →
   `POST /auth/password/reset {token, newPassword}` → thu hồi phiên khác, tự đăng nhập (DEC-016).
7. **Thu hồi có hiệu lực ngay**: mỗi request, cổng chặn kiểm `sid` của access token còn hiệu lực (§5.7.3). Đặt lại mật
   khẩu, đăng xuất phiên khác, vô hiệu hóa, ban → request kế tiếp của phiên đó nhận 401 `UNAUTHENTICATED`, không chờ
   access token hết hạn; SSE `session.revoked` chỉ giúp tab phản ứng sớm.

Chống CSRF: API dùng header Bearer (trình duyệt không tự gửi); endpoint duy nhất dùng cookie là `/auth/refresh` —
được bảo vệ bởi SameSite=Strict + kiểm header `Origin`.

### 6.7 Phân quyền

- Vai trò hệ thống (Spring Security): `USER < MODERATOR < ADMIN`. `/mod/**` cần MODERATOR, `/admin/**` cần ADMIN, xét theo
  **vai trò hiện tại trong DB** do cổng chặn trả (§5.7.3), không theo claim của JWT; giáng/thu hồi vai trò có hiệu lực ở
  request kế tiếp (BR-M10-08). Lệch thì 403, frontend gọi refresh để lấy token mới.
- Guest: chỉ `GET` nội dung công khai (bài, bình luận, hồ sơ, Chủ đề/Tag, nhóm công khai, tìm kiếm, bảng tin Newest/
  Trending, bảng xếp hạng). Mọi thao tác ghi cần đăng nhập (QA-011, DEC-126).
- Quyền theo dữ liệu (tác giả, thành viên/Owner nhóm, Admin nhóm chat, quyền xem nhóm riêng tư) kiểm **trong service**
  của module sở hữu, không ở URL.
- Chặn theo trạng thái tài khoản (BANNED, chưa xong đăng ký, chính sách mới) và bảo trì: `RequestGateFilter` (5.7.3).

### 6.8 Upload tệp

- `multipart/form-data`, **một tệp mỗi request**. Tệp đính kèm bài tải **tạm** trước: `POST /api/v1/attachments` →
  `{ uploadId, url, fileName, fileSize, kind }`; lưu bài (`POST /posts`, `PUT /posts/{id}`) mang
  `attachments: { keep: [attachmentId…], add: [uploadId…] }`; tệp tạm không gắn bài quá 24 giờ bị dọn (SC-M03-001 E4/E7).
  Avatar: `PUT /me/avatar`, hoặc phần tùy chọn của `PUT /me/setup` (multipart). Báo cáo/khiếu nại gửi kèm tối đa 3 ảnh
  trong cùng request tạo.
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
| `notification.chat` | notification | `{ conversationId, messageId, senderName, preview, unreadConversations }` | Popup tin nhắn mới (bỏ qua khi tab đang hiển thị `/messages/{conversationId}` — FR-M16-04.09), số trên biểu tượng Tin nhắn (SCR-M07-03) |
| `post.scan-completed` | workflow (luồng Content) | `{ postId, publishState, outcome }` | Tác giả: hết trạng thái "Đang kiểm duyệt", tải lại bài và hiện kết quả. Mất SSE thì trang tải lại bài khi kết nối lại |
| `chat.message` | chat | `MessageView` | Thêm tin vào cuộc trò chuyện đang mở, cập nhật hộp thư |
| `chat.recalled` | chat | `{ conversationId, messageId }` | Đổi tin thành "đã thu hồi" |
| `chat.read` | chat | `{ conversationId, userId, lastReadMessageId }` | Cập nhật đã đọc |
| `banner.changed` | administration | `BannerView \| null` | Hiện/ẩn banner toàn trang |
| `session.revoked` | user | `{ reason }` | Đăng xuất tab (bị ban, đổi mật khẩu ở nơi khác) |

### 6.10 Giới hạn tần suất

Trả `429` + `Retry-After` + `code: RATE_LIMITED` + `retryAfterSeconds`. Hai loại (Q6, §5.7.5):

| Loại | Giới hạn | Đếm ở đâu |
|---|---|---|
| Nghiệp vụ FR | Chat 30 tin/60 giây theo (người gửi, cuộc) (FR-M16-05.05); gửi lại email xác minh 60 giây (DEC-016); gửi lại mã kích hoạt 60 giây (FR-M01-11.09); tạo nhóm 5 trong 24 giờ trượt (DEC-101, BR-M11-03) | DB (`messages.sent_at`, `magic_links.sent_at`, `reactivation_codes.sent_at`, `groups.created_at`) |
| Chống lạm dụng | Tìm kiếm (Guest theo IP 30 gợi ý/10 lần tìm mỗi phút; User 45/20 — DEC-063); gợi ý Chủ đề 10 lần/60 giây (DEC-100, DEC-144) | Bộ nhớ, một instance |

FR không đặt giới hạn cho báo cáo và đăng bài; chỉ thêm nếu NFR yêu cầu (§10 A-07).

### 6.11 OpenAPI và kiểu TypeScript dùng chung

- Backend: springdoc sinh `/v3/api-docs` (OpenAPI 3.1) từ controller + record DTO; Swagger UI ở `/swagger-ui.html`.
  Mỗi controller gắn `@Tag(name = "<module>")` để nhóm theo module.
- Frontend: mặc định viết tay kiểu trong `features/<feature>/types.ts`, bám theo record DTO và Swagger UI. Khi số
  endpoint nhiều lên, **có thể** thêm `npm run gen:api` (openapi-typescript) ghi `src/shared/schema.d.ts` để đổi DTO
  backend báo lỗi biên dịch ngay ở frontend — không bắt buộc.
- Quy trình: đổi DTO backend → sửa `types.ts` tương ứng → commit cả hai trong cùng nhánh.

### 6.12 CORS và môi trường

| Môi trường | Frontend | Backend | Cách nối |
|---|---|---|---|
| Dev | `localhost:5173` (Vite) | `localhost:8080` | Vite proxy `/api` → 8080 (cùng origin; proxy truyền luồng SSE bình thường) |
| Demo/máy chủ (sau MS1) | file tĩnh `dist/` | cùng máy | Reverse proxy: `/` → SPA (mọi đường dẫn lạ trả `index.html`), `/api` → backend; tắt buffer cho `/api/v1/stream` |

CORS chỉ bật cho danh sách `ishare.cors.allowed-origins` khi buộc phải chạy khác origin.

---

## 7. Frontend

> v0.4 viết lại mục này theo hai yêu cầu: **tối giản** để dễ nắm, và **chi tiết theo feature** giống phần backend.
> Mỗi feature liệt kê đủ trang, thành phần, hàm gọi API và hook — bao phủ đủ 75 màn hình của routes.md.

### 7.1 Nguyên tắc

- SPA React + TypeScript build bằng Vite; mọi dữ liệu đi qua HTTP theo mục 6.
- **Ba thư mục chính, đọc từ trên xuống:** `app/` (khung ứng dụng) → `features/` (nghiệp vụ, mỗi module backend
  một thư mục) → `shared/` (công cụ dùng chung, không có nghiệp vụ).
- **Trong một feature chỉ có 5 loại tệp**, tương ứng với 4 layer backend:

| Frontend | Giống backend | Chứa gì |
|---|---|---|
| `pages/` | `controller` | Một tệp = một màn hình có đường dẫn. Lấy tham số URL, gọi hook, ghép thành phần |
| `components/` | — | Hộp thoại, ngăn, khối giao diện dùng trong trang. Nhận props, có thể gọi hook của feature mình |
| `api.ts` | `service` | Hàm gọi HTTP + hook React Query (`useXxx` để đọc, `useXxxMutation` để ghi). **Nơi duy nhất gọi API** |
| `types.ts` | DTO / record | Kiểu dữ liệu nhận/gửi với backend |
| `routes.tsx` | — | Khai báo đường dẫn của feature |

- **Luật import (chỉ 3 luật):** (1) `shared/` không import `features/` hay `app/`; (2) không gọi `fetch` ngoài
  `shared/api.ts` và các `api.ts`; (3) feature được import `components/` và hook trong `api.ts` của feature khác khi
  cần ghép trang (ví dụ trang hồ sơ của `user` dùng `FollowButton` của `interaction`), không import `pages/`.
- **10 feature**, trùng tên module backend: `user`, `topic`, `post`, `interaction`, `group`, `chat`,
  `administration`, `discovery`, `statistics`, `notification`. Module `ai` không có endpoint HTTP riêng (tóm tắt đi
  qua `post`) nên **không có feature riêng** — `PostSummaryDrawer` nằm trong `post`.

**Thư viện dùng — và lý do giữ:**

| Thư viện | Vì sao cần | Không dùng thì phải tự viết |
|---|---|---|
| React Router | Định tuyến 52 đường dẫn, lazy load trang | Tự xử lý URL |
| TanStack Query | Trạng thái tải/lỗi, cache, cuộn vô hạn theo cursor, làm mới sau khi ghi | `useState` + `useEffect` lặp lại ở mọi trang, tự viết cache |
| i18next | DEC-128 bắt buộc chữ giao diện theo khóa | — |
| Tiptap + KaTeX | Trình soạn bài/bình luận và công thức (DEC-029, DEC-039) | — |
| Thư viện headless (OPEN-007) | Dialog/Menu/Combobox đạt a11y | Tự xử lý focus, phím, ARIA |

**Không dùng:** Redux/Zustand (trạng thái server đã có React Query, phiên đăng nhập chỉ là một biến), thư viện form
(form ít trường, dùng state thường), thư viện ngày giờ (dùng `Intl`), Tailwind (DD-UI-45). Sinh kiểu TypeScript từ
OpenAPI là **tùy chọn** (§6.11); bắt đầu bằng `types.ts` viết tay.

### 7.2 Cây thư mục

```text
source/frontend/
├── index.html                <html lang="vi" data-theme="light">
├── vite.config.ts            alias "@" → src; proxy "/api" → http://localhost:8080
├── package.json              scripts: dev, build, lint, sync:design
└── src/
    ├── main.tsx              nạp CSS, i18n; render <App/>
    ├── app/
    │   ├── App.tsx           QueryClientProvider + RouterProvider + SseProvider + ToastHost
    │   ├── router.tsx        gom routes của 10 feature + trang chung
    │   ├── RequireAuth.tsx   chặn trang cần đăng nhập/vai trò
    │   ├── AppGate.tsx       bảo trì, bị ban, chưa xong đăng ký, chính sách mới
    │   ├── layouts/          UserLayout.tsx, ConsoleLayout.tsx, CenterLayout.tsx
    │   ├── SiteBanner.tsx
    │   └── pages/            ErrorPage.tsx, MaintenancePage.tsx, BannedPage.tsx
    ├── shared/
    │   ├── api.ts            apiFetch, ApiError, refresh tự động
    │   ├── auth.ts           phiên đăng nhập (token trong bộ nhớ)
    │   ├── sse.ts            luồng SSE + hook nghe sự kiện
    │   ├── i18n.ts, vi.json  chữ giao diện, mã lỗi, nhãn kiểu liệt kê
    │   ├── format.ts         ngày giờ VN, ghép class
    │   ├── ui/               68 component UI-KIT (Button, PostCard, Dialog, ...) + index.ts
    │   └── styles/           tokens.vars.css, components.css, fonts/, app.css
    └── features/
        └── <feature>/        api.ts, types.ts, routes.tsx, pages/, components/
```

### 7.3 `shared/` — hàm nền

| Tệp | Ý nghĩa | Hàm chính |
|---|---|---|
| `api.ts` | Một cửa gọi backend: tiền tố `/api/v1`, gắn `Authorization: Bearer`, đổi lỗi `problem+json` thành `ApiError`. Gặp `TOKEN_EXPIRED` thì gọi refresh **một lần** rồi gửi lại. Lỗi khác ném cho màn hình gọi; handler toàn cục của `QueryClient` chỉ nhận mã màn hình không khai trong `meta.handledCodes` (thứ tự §6.5) | `apiFetch<T>(path, { method?, query?, body?, timeoutMs? }): Promise<T>`<br>`apiUpload<T>(path, file): Promise<T>` (multipart, kiểm loại/dung lượng trước)<br>`class ApiError { status; code; detail; errors? }`<br>`onGlobalError(cb)` — `AppGate` đăng ký |
| `auth.ts` | Phiên đăng nhập: access token **trong biến bộ nhớ**, refresh token nằm trong cookie (backend đặt) | `bootstrapSession()` — mở app gọi `/auth/refresh`<br>`login(email, password)`, `loginWithGoogle(idToken)`, `logout()`<br>`refreshOnce()` — dùng bởi `api.ts`, bọc trong `navigator.locks` để các tab không refresh cùng lúc (§6)<br>`getToken()`<br>`useSession(): { user, role, status }` |
| `sse.ts` | Luồng `GET /api/v1/stream` đọc bằng `fetch` (gửi được header), tự nối lại 1→30 giây; nối lại xong thì làm mới dữ liệu đang xem | `SseProvider` (bọc app, mở luồng khi đã đăng nhập)<br>`useSseEvent<T>(name, handler)` |
| `i18n.ts` + `vi.json` | i18next một locale; khóa `common.*`, `errors.<MÃ_LỖI>`, `enums.<Kiểu>.<GIÁ_TRỊ>` | `t(key)`, `tEnum(type, value)` |
| `format.ts` | Hiển thị giờ theo Asia/Ho_Chi_Minh (DEC-127) | `formatDateTime(iso)`, `formatDate(iso)`, `formatRelative(iso)`, `cx(...classes)` |
| `ui/` | 68 component trình bày theo UI-KIT mục 4: tên PascalCase, render đúng class `is-*`, chỉ nhận props, **không gọi API** | `Button`, `IconButton`, `TextField`, `Dialog`, `Drawer`, `Tabs`, `PostCard`, `Comment`, `UpvoteButton`, `DataTable`, `Pagination`, `PageLayout`, `AppHeader`, `NavBar`, `AdminShell`, `Toast`, `EmptyState`, `Skeleton`… |
| `styles/` | Chép nguyên từ `docs/specs/design/handoff/css/` (`npm run sync:design`); `app.css` chỉ dùng `var(--…)` | — |

### 7.4 `app/` — khung ứng dụng

| Tệp | Màn hình | Ý nghĩa |
|---|---|---|
| `router.tsx` | — | Gom `routes` từ 10 feature; mỗi trang lazy load. Trang người dùng trong `UserLayout`, `/mod/*` và `/admin/*` trong `ConsoleLayout`, trang đăng nhập/đăng ký trong `CenterLayout` |
| `RequireAuth.tsx` | — | `<RequireAuth role?="MODERATOR"\|"ADMIN">`: chưa đăng nhập → `/login?next=…`; thiếu vai trò → `ErrorPage`. Trang chỉ dành cho khách (đăng nhập, đăng ký) tự chuyển về `/` nếu đã có phiên |
| `AppGate.tsx` | — | Chỉ nhận lỗi màn hình không xử lý (§6.5): `MAINTENANCE` → `MaintenancePage`; `ACCOUNT_BANNED` → `/banned`; `ONBOARDING_REQUIRED` → `/register/verify` hoặc `/register/setup`; `POLICY_CONSENT_REQUIRED` → `PolicyConsentGate`; `UNAUTHENTICATED` của query → xóa phiên, về `/login` (của mutation → hộp đăng nhập) |
| `layouts/UserLayout.tsx` | SCR-SHARED-01 | AppHeader (ô tìm kiếm, chuông, biểu tượng Tin nhắn, menu tài khoản) + NavBar + nội dung |
| `layouts/ConsoleLayout.tsx` | SCR-SHARED-06 | AdminShell cho khu Mod/Admin |
| `layouts/CenterLayout.tsx` | — | PageLayout `--center` |
| `SiteBanner.tsx` | SCR-SHARED-02 | Banner toàn trang; nghe SSE `banner.changed` |
| `pages/MaintenancePage.tsx` | SCR-SHARED-03 | Trang bảo trì |
| `pages/ErrorPage.tsx` | SCR-SHARED-04 | 404 / không có quyền / lỗi tải |
| `pages/BannedPage.tsx` | SCR-SHARED-05 | Màn hình tài khoản bị khóa: đọc `GET /me/ban` (lý do, thời gian còn lại, mã ban), nút gửi khiếu nại chỉ khi `canAppeal`; nút OK gọi `POST /auth/logout` (FR-M01-05.05–09) |

### 7.5 Chi tiết từng feature

Ký hiệu cột "Hook": `use…` đọc dữ liệu (React Query), `use…Mutation` ghi dữ liệu. Query key dạng
`["<feature>", "<loại>", ...tham số]`; mutation xong làm mới đúng key liên quan.

- **Đường dẫn trang và guard** lấy từ `docs/specs/design/handoff/routes.md`. Guard `MODERATOR` nghĩa là Mod **hoặc**
  Admin; `ADMIN` chỉ Admin.
- **Đường dẫn API** (cột HTTP, bỏ tiền tố `/api/v1`) là **đề xuất** theo bảng tiền tố của §6.1 — FR và routes.md chưa
  đặt đường dẫn cụ thể. Controller backend dùng đúng các đường dẫn này; đổi ở đâu thì sửa cả hai bên.

#### 7.5.1 `user` — Tài khoản & Hồ sơ

| Trang (`pages/`) | Đường dẫn | Màn hình | Guard |
|---|---|---|---|
| `RegisterPage` | `/register` | SCR-M01-01 | Chỉ khách |
| `VerifyEmailPage` | `/register/verify`, `/verify-email?token=` | SCR-M01-02 | Đang đăng ký |
| `AccountSetupPage` | `/register/setup` | SCR-M01-03 | Đã xác minh email |
| `LoginPage` | `/login` | SCR-M01-04 | Chỉ khách |
| `ForgotPasswordPage` | `/forgot-password` | SCR-M01-05 | Chỉ khách |
| `ResetPasswordPage` | `/reset-password?token=` | SCR-M01-06 | Chỉ khách |
| `SettingsPage` | `/settings` | SCR-M01-07 (gồm SCR-M08-05, SCR-M10-03 từ `administration`) | Đăng nhập |
| `ReactivatePage` | `/reactivate` | SCR-M01-08 | Chỉ khách |
| `PolicyPage` | `/policy` | SCR-M01-09 | Công khai |
| `ProfilePage` | `/u/:username` (`?tab=bookmark\|deleted`) | SCR-M02-01 | Công khai |
| `EditProfilePage` | `/profile/edit` | SCR-M02-03 | Đăng nhập |

| Thành phần (`components/`) | Dùng ở | Ý nghĩa |
|---|---|---|
| `PolicyConsentGate` | AppGate (SCR-M01-10) | Chặn mọi trang tới khi đồng ý chính sách mới |
| `GoogleLoginButton` | Login, Register | Lấy ID token từ Google rồi gọi `loginWithGoogle` |
| `GoogleSignupConsentDialog` | Login, Register (SCR-M01-01/04) | Nhận `SIGNUP_CONSENT_REQUIRED`: hiện chính sách, đồng ý thì gọi lại kèm `acceptedPolicyVersionId` |
| `ProfileHeader` | ProfilePage | Avatar, tên, bio, khối lớp, số theo dõi (từ `interaction`), điểm/huy hiệu (`statistics.RewardSummary`) |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `register(input)` | `POST /auth/register` | `useRegisterMutation` |
| `resendVerification(email)` | `POST /auth/register/resend` | `useResendVerificationMutation` |
| `verifyEmail(token)` | `POST /auth/verify-email` | `useVerifyEmailMutation` |
| `forgotPassword(email)` → `{outcome}` / `resetPassword(token, password)` | `POST /auth/password/forgot` / `.../reset` | `useForgotPasswordMutation` (hiện câu theo `outcome`), `useResetPasswordMutation` |
| `requestReactivation(email)` / `reactivate(email, code)` | `POST /auth/reactivate/request` / `POST /auth/reactivate` | `useReactivateMutation` |
| `getMe()` | `GET /me` | `useMe()` |
| `completeSetup(input, avatar?)` | `PUT /me/setup` (multipart) | `useCompleteSetupMutation` |
| `updateProfile(patch)` / `uploadAvatar(file)` | `PATCH /me/profile` (gồm `username`; vắng = không đổi, `gradeLevel: null` = bỏ chọn) / `PUT /me/avatar` | `useUpdateProfileMutation`, `useUploadAvatarMutation` |
| `changePassword(old, new)` | `PUT /me/password` | `useChangePasswordMutation` |
| `deactivate()` | `POST /me/deactivate` | `useDeactivateMutation` |
| `getCurrentPolicy()` / `consentPolicy(versionId)` | `GET /policies/current` / `POST /me/policy-consent` | `useCurrentPolicy()`, `useConsentPolicyMutation` |
| `getProfile(username)` | `GET /users/{username}` | `useProfile(username)` |

`login`, `loginWithGoogle`, `logout` nằm ở `shared/auth.ts` vì cả app cần; `logout` xóa lịch sử tìm kiếm trong `localStorage`.

#### 7.5.2 `topic` — Chủ đề & Tag

| Trang | Đường dẫn | Màn hình | Guard |
|---|---|---|---|
| `TopicsPage` | `/topics` (`?tab=tag`) | SCR-M05-01 | Công khai |
| `AdminTopicsPage` | `/admin/topics` | SCR-M05-02 | ADMIN |
| `ModTagsPage` | `/mod/tags` | SCR-M05-04 | MODERATOR |

| Thành phần | Dùng ở | Ý nghĩa |
|---|---|---|
| `TopicPicker` | PostEditor | Chọn 1–3 Chủ đề, nút "Gợi ý chủ đề" (ẩn khi AI tắt), tự hiện cảnh báo lỗi thời khi chữ đổi sau lần gợi ý |
| `TagField` | PostEditor | Nhập tối đa 5 Tag, gợi ý khi gõ; tên Tag bị vô hiệu hóa hiện như chữ thường |
| `MergeTopicDialog` | AdminTopicsPage | SCR-M05-03 |
| `ChangeClassificationDialog` | PostDetailPage (Mod/Admin) | SCR-M05-05 |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `getTopics()` | `GET /topics` | `useTopics()` |
| `getTags(query, cursor)` | `GET /tags` | `useTags(query)` (cuộn vô hạn) |
| `suggestTopics(postId, {title, contentText})` | `POST /posts/{id}/topic-suggestions` | `useSuggestTopicsMutation` |
| `addTopic(name)` / `mergeTopic(id, targetId)` / `deleteTopic(id)` | `POST /admin/topics` / `POST /admin/topics/{id}/merge` / `DELETE /admin/topics/{id}` | `use…Mutation` |
| `getModTags(filter, page)` / `disableTag(id, reason?)` / `enableTag(id, reason?)` | `GET /mod/tags` / `POST …/{id}/disable` / `POST …/{id}/enable` | `useModTags()`, `use…Mutation` (cập nhật dòng từ view trả về) |
| `changeClassification(postId, topicIds, tags, reason?)` | `PUT /mod/posts/{id}/classification` | `useChangeClassificationMutation` |

#### 7.5.3 `post` — Bài viết & Bình luận (kèm tóm tắt AI)

| Trang | Đường dẫn | Màn hình | Guard |
|---|---|---|---|
| `PostEditorPage` | `/write` (`?group={id}`), `/p/:id/edit` | SCR-M03-01 | Đăng nhập |
| `PostDetailPage` | `/p/:id` (`#c-{id}`) | SCR-M03-02 (gồm SCR-M03-04, SCR-M04-01, SCR-M13-01) | Công khai |
| `PostHistoryPage` | `/p/:id/history` | SCR-M03-03 | Công khai (kiểm ở trang) |
| `CommentReviewPage` | `/c/:id` | SCR-M04-02 | Đăng nhập |
| `PostReviewPage` | `/p/:id/review` | Tác giả xem chỉ đọc bài của mình (kể cả đã xóa hẳn) khi mở từ thông báo/khiếu nại (FR-M03-17) — **chưa có trong routes.md** | Đăng nhập |

| Thành phần | Dùng ở | Ý nghĩa |
|---|---|---|
| `PostEditor` | PostEditorPage | Tiptap đủ định dạng DEC-029, @mention lấy gợi ý từ `discovery`; dùng `TopicPicker`, `TagField` |
| `AttachmentUploader` | PostEditor | Ảnh ≤ 5MB ×10, tài liệu ≤ 20MB ×3 |
| `PollEditor` / `PollBlock` / `PollManager` | Editor / Detail | Tạo, bỏ phiếu, đóng/gia hạn (SCR-M03-04) |
| `PostView` | PostDetailPage | Tiêu đề, `PostBody` (render JSON Tiptap an toàn), đính kèm, bình chọn, trạng thái |
| `PostActions` | PostDetailPage | Upvote, Lưu (`interaction.BookmarkToggle`), Báo cáo (`administration.ReportDialog`), menu tác giả (sửa, ẩn, xóa, khôi phục, khóa bình luận), menu Mod (mức khóa, đổi Chủ đề/Tag), tắt thông báo (`notification.MutePostToggle`) |
| `CommentSection` | PostDetailPage | SCR-M04-01: sắp xếp Top/Mới/Cũ, 2 cấp, trả lời kèm trích dẫn, dấu "[Bình luận đã bị xóa]" khi `placeholder`; ô soạn theo `PostDetail.commentPermission` |
| `CommentComposer` | CommentSection | Tiptap rút gọn DEC-039 |
| `UpvoteToggle` | PostActions, CommentSection | Bật/tắt lạc quan; ẩn với nội dung của chính mình |
| `PostSummaryDrawer` | PostDetailPage | SCR-M13-01 — tóm tắt AI, nút chỉ hiện khi `summarizable`; chờ tới 25 giây; `AI_UNAVAILABLE` → "Hệ thống đang bận" |
| `UserPostsTab` / `DeletedPostsTab` | `user.ProfilePage` | Tab Bài viết / Đã xóa (chủ hồ sơ) |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `getPost(id)` | `GET /posts/{id}` | `usePost(id)` |
| `createDraft(input)` / `updatePost(id, input)` | `POST /posts` / `PUT /posts/{id}` | `useCreateDraftMutation`, `useUpdatePostMutation` |
| `getPostReview(id)` | `GET /posts/{id}/review` | `usePostReview(id)` |
| `submitPost(id)` | `POST /posts/{id}/submit` | `useSubmitPostMutation` (`PENDING_SCAN` → hiện "Đang kiểm duyệt" tới khi nhận SSE `post.scan-completed` hoặc tải lại bài) |
| `deletePost(id)` / `restorePost(id)` | `DELETE /posts/{id}` / `POST /posts/{id}/restore` | `use…Mutation` |
| `hidePost(id)` / `unhidePost(id)` | `POST /posts/{id}/hide` / `…/unhide` | `use…Mutation` |
| `setCommentLock(id, locked)` / `setLockLevel(id, level)` (Mod) | `PUT /posts/{id}/comment-lock` / `PUT /mod/posts/{id}/lock` | `useSetCommentLockMutation`, `useSetLockLevelMutation` |
| `getRevisions(id)` | `GET /posts/{id}/revisions` | `useRevisions(id)` |
| `uploadTemp(file)` | `POST /attachments` → `uploadId` (gắn khi lưu bài qua `attachments {keep, add}`) | `useUploadTempMutation` |
| `toggleUpvote(kind, id)` | `POST /posts/{id}/upvote` hoặc `POST /comments/{id}/upvote` | `useToggleUpvoteMutation` |
| `getComments(postId, sort, cursor)` | `GET /posts/{id}/comments` | `useComments(postId, sort)` (cuộn vô hạn) |
| `createComment(postId, input)` / `editComment(id, content)` / `deleteComment(id)` | `POST /posts/{id}/comments` / `PATCH /comments/{id}` / `DELETE /comments/{id}` | `use…Mutation` |
| `getComment(id)` | `GET /comments/{id}` | `useComment(id)` |
| `votePoll(pollId, optionIds)` / `addPollOption(id, label)` / `closePoll(id)` / `extendPoll(id, expiresAt)` | `POST /polls/{id}/votes` / `…/options` / `…/close` / `PATCH /polls/{id}` | `use…Mutation` |
| `getSummary(postId)` | `GET /posts/{id}/summary` (`timeoutMs` 25 000) | `usePostSummary(postId)` (chỉ gọi khi mở ngăn) |
| `getUserPosts(username, cursor)` / `getMyDeletedPosts(cursor)` | `GET /users/{username}/posts` / `GET /me/posts?state=deleted` | `useUserPosts(username)`, `useMyDeletedPosts()` |

#### 7.5.4 `interaction` — Tương tác (không có trang riêng)

| Thành phần | Dùng ở | Ý nghĩa |
|---|---|---|
| `FollowButton` | ProfilePage | Theo dõi / bỏ theo dõi người dùng |
| `FollowListDialog` | ProfilePage | SCR-M02-02: người theo dõi / đang theo dõi |
| `TopicFollowButton` | TopicsPage, SearchPage (trang Chủ đề) | Theo dõi Chủ đề |
| `BookmarkToggle` | PostActions, PostCard | Lưu / bỏ lưu bài |
| `BookmarksTab` | ProfilePage (`?tab=bookmark`) | Bài đã lưu, chỉ chủ hồ sơ |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `followUser(username)` / `unfollowUser(username)` | `POST` / `DELETE /users/{username}/follow` | `useFollowUserMutation` |
| `getFollowers(username, cursor)` / `getFollowing(username, cursor)` | `GET /users/{username}/followers` / `…/following` | `useFollowers(username)`, `useFollowing(username)` |
| `followTopic(id)` / `unfollowTopic(id)` | `POST` / `DELETE /topics/{id}/follow` | `useFollowTopicMutation` |
| `bookmark(postId)` / `unbookmark(postId)` | `POST` / `DELETE /posts/{id}/bookmark` | `useBookmarkMutation` |
| `getMyBookmarks(cursor)` | `GET /me/bookmarks` → `BookmarkItem` (`post = null` → dòng "Nội dung không tồn tại", vẫn bỏ lưu được) | `useMyBookmarks()` |

#### 7.5.5 `group` — Nhóm

| Trang | Đường dẫn | Màn hình | Guard |
|---|---|---|---|
| `GroupsPage` | `/groups` | SCR-M11-01 | Công khai |
| `CreateGroupPage` | `/groups/new` | SCR-M11-02 | Đăng nhập |
| `GroupPage` | `/g/:id` (`?invite={mã}`) | SCR-M11-03 | Công khai (kiểm ở trang) |
| `GroupMembersPage` | `/g/:id/members` | SCR-M11-05 | Công khai (kiểm ở trang) |
| `GroupJoinRequestsPage` | `/g/:id/requests` | SCR-M11-06 | Owner/Group Mod |
| `GroupSettingsPage` | `/g/:id/settings` | SCR-M11-08 | Owner |
| `GroupQueuePage` | `/g/:id/queue` | SCR-M11-10 | Owner/Group Mod |
| `GroupBlocksPage` | `/g/:id/blocked` | SCR-M11-11 | Owner/Group Mod |

| Thành phần | Dùng ở | Ý nghĩa |
|---|---|---|
| `GroupHeader` | các trang `/g/:id/*` | Tên, công khai/riêng tư, nút tham gia/rời, tab; nút mở khóa (`POST /mod/groups/{id}/unlock`) khi người xem là Mod/Admin và nhóm Bị khóa |
| `JoinRequestDialog` | GroupPage | SCR-M11-04: trả lời câu hỏi tham gia |
| `InviteDialog` | GroupPage | SCR-M11-07 |
| `LeaveGroupDialog` | GroupPage | SCR-M11-09: Owner chọn người kế nhiệm |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `getGroups(filter, cursor)` / `getGroup(id)` | `GET /groups` / `GET /groups/{id}` | `useGroups()`, `useGroup(id)` |
| `createGroup(input)` / `updateSettings(id, input)` / `deleteGroup(id)` | `POST /groups` / `PATCH /groups/{id}/settings` / `DELETE /groups/{id}` | `use…Mutation` |
| `getMembers(id, cursor)` / `kick(id, userId)` / `setRole(id, userId, role)` / `transferOwner(id, userId)` / `leave(id, successorId?)` | `GET /groups/{id}/members` / `DELETE …/members/{userId}` / `PUT …/members/{userId}/role` / `POST …/owner` / `POST …/leave` | `useMembers(id)`, `use…Mutation` |
| `join(id)` / `requestJoin(id, answer)` / `withdrawRequest(id)` | `POST /groups/{id}/join` / `POST …/join-requests` / `DELETE …/join-requests/mine` | `use…Mutation` |
| `getJoinRequests(id)` / `decideJoinRequest(id, reqId, approve)` | `GET /groups/{id}/join-requests` / `POST …/{reqId}/approve\|reject` | `useJoinRequests(id)`, `use…Mutation` |
| `invite(id, userId)` / `getInvite(code)` / `acceptInvite(code)` | `POST /groups/{id}/invites` / `GET /group-invites/{code}` / `POST /group-invites/{code}/accept` | `useGroupInvite(code)`, `use…Mutation` |
| `getBlocks(id)` / `block(id, userId)` / `unblock(id, userId)` | `GET\|POST\|DELETE /groups/{id}/blocks` | `useBlocks(id)`, `use…Mutation` |
| `getQueue(id, cursor)` / `claim(id, postId)` / `decideQueue(id, postId, approve, reason)` | `GET /groups/{id}/queue` / `POST …/{postId}/claim` / `POST …/{postId}/approve\|reject` | `useGroupQueue(id)`, `use…Mutation` |
| `removePost(id, postId)` / `removeComment(id, commentId)` | `DELETE /groups/{id}/posts/{postId}` / `DELETE …/comments/{commentId}` | `use…Mutation` |

#### 7.5.6 `chat` — Nhắn tin

| Trang | Đường dẫn | Màn hình | Guard |
|---|---|---|---|
| `MessagesPage` | `/messages` | SCR-M16-01 | Đăng nhập |
| `ConversationPage` | `/messages/:id` | SCR-M16-02 | Đăng nhập |
| `ChatInvitePage` | `/chat-invite/:code` | SCR-M16-05 | Đăng nhập |

| Thành phần | Dùng ở | Ý nghĩa |
|---|---|---|
| `ConversationList` | MessagesPage, ConversationPage | Hộp thư, số chưa đọc |
| `MessageList` / `MessageComposer` | ConversationPage | Tin nhắn (cuộn ngược), ô gửi, thu hồi, đã đọc |
| `CreateGroupChatDialog` | MessagesPage | SCR-M16-03 |
| `GroupChatInfoDrawer` | ConversationPage | SCR-M16-04: thành viên, duyệt tham gia, đề nghị thêm người, link mời (`inviteCode`), chuyển quyền Admin (cũng mở khi rời nhận `CHAT_ADMIN_TRANSFER_REQUIRED`) |
| `AddChatMemberDialog` | GroupChatInfoDrawer | SCR-M16-06 |
| `StartChatButton` | `user.ProfilePage` | Mở/tìm cuộc 1-1 |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `getInbox(cursor)` / `getConversation(id)` | `GET /conversations` / `GET /conversations/{id}` | `useInbox()`, `useConversation(id)` |
| `openDirect(userId)` / `createGroupChat(name, memberIds)` | `POST /conversations/direct` / `POST /conversations/group` | `use…Mutation` |
| `updateConversation(id, input)` / `leave(id)` / `removeMember(id, userId)` / `transferAdmin(id, userId)` | `PATCH /conversations/{id}` / `POST …/leave` / `DELETE …/members/{userId}` / `POST …/admin` | `use…Mutation` |
| `addMember(id, userId)` → `ADDED\|PENDING` / `decideProposal(id, pid, approve)` | `POST /conversations/{id}/members` / `…/member-proposals/{pid}/approve\|reject` | `use…Mutation` |
| `getJoinRequests(id)` / `decideJoinRequest(id, rid, approve)` | `GET /conversations/{id}/join-requests` / `…/{rid}/approve\|reject` | `useChatJoinRequests(id)`, `use…Mutation` |
| `getMessages(id, cursor)` / `sendMessage(id, content)` / `recall(messageId)` / `markRead(id, lastMessageId)` | `GET` / `POST /conversations/{id}/messages` / `POST /messages/{id}/recall` / `POST /conversations/{id}/read` | `useMessages(id)`, `use…Mutation` |
| `getChatInvite(code)` / `requestJoin(code)` → `JOINED\|PENDING` | `GET /chat-invites/{code}` / `POST /chat-invites/{code}/requests` | `useChatInvite(code)`, `use…Mutation` |

SSE: `chat.message`, `chat.recalled`, `chat.read` → làm mới `["chat","messages",id]` và `["chat","inbox"]`.

#### 7.5.7 `administration` — Quản trị

| Trang | Đường dẫn | Màn hình | Guard |
|---|---|---|---|
| `ModReviewQueuePage` | `/mod/review` | SCR-M03-05 | MODERATOR |
| `ModReportsPage` | `/mod/reports` | SCR-M08-02 | MODERATOR |
| `ModReportCasePage` | `/mod/reports/:id` | SCR-M08-03 | MODERATOR |
| `ModerationLogPage` | `/mod/logs` (`?actor=`) | SCR-M08-06 | MODERATOR (Mod chỉ xem của mình) |
| `NewAppealPage` | `/appeals/new?ref=` | SCR-M09-01 | Đăng nhập (kể cả BANNED) |
| `MyAppealsPage` | `/appeals`, `/appeals/:id` | SCR-M09-02 | Đăng nhập (kể cả BANNED) |
| `ModAppealsPage` | `/mod/appeals` | SCR-M09-03 | MODERATOR |
| `ModAppealDetailPage` | `/mod/appeals/:id` | SCR-M09-04 | MODERATOR |
| `AdminUsersPage` | `/admin/users` | SCR-M10-01 | ADMIN |
| `AdminSettingsPage` | `/admin/settings` | SCR-M10-04 | ADMIN |
| `AdminBannerPage` | `/admin/banner` | SCR-M10-05 | ADMIN |
| `AdminLogPage` | `/admin/logs` (`?actor=&action=`) | SCR-M10-06 | ADMIN |
| `ModUserSanctionsPage` | `/mod/users/:id` | Trạng thái ban, cảnh cáo, gỡ ban/bỏ cảnh cáo AI (FR-M08-15, 11) — **chưa có trong routes.md** | MODERATOR |

| Thành phần | Dùng ở | Ý nghĩa |
|---|---|---|
| `ReportDialog` | bài, bình luận, hồ sơ, nhóm | SCR-M08-01 |
| `CaseDecisionDialog` | ModReportCasePage | SCR-M08-04: mỗi biện pháp (ẩn nội dung, xét cờ, cảnh cáo, ban, khóa/ẩn nhóm) là một lệnh riêng; kết luận chỉ gửi kết luận và lý do. `BAN_REQUIRED` → mở bước ban |
| `MyWarningSection` | `user.SettingsPage` | SCR-M08-05 |
| `UserRoleDrawer` | AdminUsersPage | SCR-M10-02: đề xuất, giáng, thu hồi |
| `ResignRoleDialog` | `user.SettingsPage` | SCR-M10-03 |
| `ProposalNotice` | `notification` (thông báo đề xuất vai trò) | Nút chấp nhận/từ chối theo `proposalState` (ẩn khi đã chọn hoặc hết hạn) |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `createReport(input, evidences)` | `POST /reports` (multipart) | `useCreateReportMutation` |
| `getReviewQueue(cursor)` / `claimReview(postId)` / `approveReview(postId)` / `rejectReview(postId, reason, warning?)` | `GET /mod/review` / `POST …/{postId}/claim\|approve\|reject` | `useReviewQueue()`, `use…Mutation` |
| `getReportCases(filter, page)` / `getReportCase(id)` / `claimCase(id)` | `GET /mod/reports` / `GET …/{id}` / `POST …/{id}/claim` | `useReportCases()`, `useReportCase(id)`, `use…Mutation` |
| `applyMeasure(id, kind, input)` / `concludeCase(id, conclusion, reason)` | `POST /mod/reports/{id}/content-hide\|flag-review\|warnings\|bans\|group-moderation` / `POST …/{id}/conclude` | `use…Mutation` |
| `getModUser(id)` / `unban(id, reason)` / `removeAiWarning(warningId)` / `unlockGroup(groupId)` | `GET /mod/users/{id}` / `POST /mod/users/{id}/unban` / `POST /mod/warnings/{id}/remove` / `POST /mod/groups/{id}/unlock` | `useModUser(id)`, `use…Mutation` |
| `getMyBan()` | `GET /me/ban` | `useMyBan()` (dùng ở `app/pages/BannedPage`) |
| `getMyWarningStatus()` | `GET /me/warning-status` | `useMyWarningStatus()` |
| `submitAppeal(input, evidences)` / `getMyAppeals()` / `getAppeal(id)` | `POST /appeals` / `GET /appeals` / `GET /appeals/{id}` | `useMyAppeals()`, `useAppeal(id)`, `useSubmitAppealMutation` |
| `getModAppeals(type, cursor)` / `getModAppeal(id)` / `claimAppeal(id)` / `concludeAppeal(id, accept, reason)` | `GET /mod/appeals?type=` / `GET …/{id}` / `POST …/{id}/claim\|conclude` | `useModAppeals(type)`, `useModAppeal(id)`, `use…Mutation` |
| `getUsers(filter, page)` / `getUser(id)` / `proposeRole(id, type)` / `demote(id)` / `revokeAdmin(id)` | `GET /admin/users` / `GET …/{id}` / `POST …/{id}/proposals\|demote\|revoke-admin` | `useAdminUsers()`, `useAdminUser(id)`, `use…Mutation` |
| `respondProposal(id, accept)` / `resign()` | `POST /me/proposals/{id}/accept\|decline` / `POST /me/resign` | `use…Mutation` |
| `getSettings()` / `setSwitch(name, status)` | `GET /admin/settings` / `PUT /admin/settings/{name}` | `useAdminSettings()`, `useSetSwitchMutation` |
| `getCurrentBanner()` / `dismissBanner(id)` / `saveBanner(content)` / `removeBanner()` | `GET /banners/current` / `POST /banners/{id}/dismiss` / `PUT\|DELETE /admin/banner` | `useCurrentBanner()`, `use…Mutation` |
| `getModerationLogs(filter, page)` / `getAdminLogs(filter, page)` | `GET /mod/logs` / `GET /admin/logs?actor=&action=` | `useModerationLogs()`, `useAdminLogs(filter)` |

#### 7.5.8 `discovery` — Khám phá

| Trang | Đường dẫn | Màn hình | Guard |
|---|---|---|---|
| `HomeFeedPage` | `/` (`?tab=following\|group\|newest`, `?sub=topic\|tag`) | SCR-M14-01 | Công khai (Following, Group cần đăng nhập — DEC-126) |
| `SearchPage` | `/search?q=&topic=&tag=&time=&following=&sort=` (trang Chủ đề/Tag: `?topic={id}` hoặc `?tag={name}`, `q` rỗng) | SCR-M06-02 | Công khai |

| Thành phần | Dùng ở | Ý nghĩa |
|---|---|---|
| `SearchBox` | `app` UserLayout | SCR-M06-01: gợi ý khi gõ (debounce 300ms), lịch sử 10 mục trong localStorage (xóa khi đăng xuất) |
| `FeedList` | HomeFeedPage, SearchPage | Danh sách `PostCard` cuộn vô hạn |
| `NewPostsBanner` | HomeFeedPage | Hỏi `new-count?after=` mỗi ≤ 60 giây ở Newest/Following/Group; bấm thì tải mọi bài mới hơn bài đầu và chèn lên đầu |
| `TrendingTabs` | HomeFeedPage | Trending Bài / Chủ đề / Tag |
| `mentionSource` (hàm) | `post.PostEditor`, `post.CommentComposer` | Nguồn gợi ý @mention cho Tiptap |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `getFeed(tab, cursor)` / `hasNewPosts(tab, after)` / `getNewerPosts(tab, after)` | `GET /feed` / `GET /feed/new-count?after=` / `GET /feed?after=` | `useFeed(tab)`, `useNewCount(tab, after)`, `use…Mutation` |
| `getTrendingPosts(cursor)` / `getTrendingTopics(cursor)` / `getTrendingTags(cursor)` | `GET /trending/posts\|topics\|tags` | `useTrendingPosts()`, `useTrendingTopics()`, `useTrendingTags()` (cuộn vô hạn) |
| `searchPosts(params, cursor)` | `GET /search/posts` (lần đầu kèm tên thực thể bổ sung) | `useSearchPosts(params)` |
| `suggest(q)` | `GET /search/suggest` | `useSuggest(q)` |
| `getMentionSuggestions(q, groupId?, postId?)` | `GET /mention-suggestions` | dùng trực tiếp trong `mentionSource` |

#### 7.5.9 `statistics` — Thống kê

| Trang | Đường dẫn | Màn hình | Guard |
|---|---|---|---|
| `LeaderboardPage` | `/leaderboard` (`?period=week\|month\|all&grade=`) | SCR-M12-01 | Công khai |
| `UserStatsPage` | `/admin/stats/users?range=` | SCR-M15-01 | ADMIN |
| `ContentStatsPage` | `/admin/stats/content?range=` | SCR-M15-02 | ADMIN |
| `ModerationStatsPage` | `/admin/stats/moderation?range=` | SCR-M15-03 | ADMIN |

| Thành phần | Dùng ở | Ý nghĩa |
|---|---|---|
| `RewardSummary` | `user.ProfileHeader` | Điểm, huy hiệu (kèm ngày đạt), Ngôi sao tuần |
| `RangeFilter` | 3 trang thống kê | Hôm nay / 7 ngày / 30 ngày / Toàn thời gian |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `getLeaderboard(period, grade?, cursor)` | `GET /leaderboards` (20 dòng mỗi lần cuộn) | `useLeaderboard(period, grade)` (cuộn vô hạn) |
| `getUserRewards(username)` | `GET /users/{username}/rewards` | `useUserRewards(username)` |
| `getAdminStats(kind, range)` | `GET /admin/stats/{users\|content\|moderation}` | `useAdminStats(kind, range)` |

#### 7.5.10 `notification` — Thông báo

| Trang | Đường dẫn | Màn hình | Guard |
|---|---|---|---|
| `NotificationsPage` | `/notifications` | SCR-M07-02 | Đăng nhập |

| Thành phần | Dùng ở | Ý nghĩa |
|---|---|---|
| `NotificationBell` | `app` UserLayout | Chuông + số chưa đọc + ngăn 5–10 thông báo mới (SCR-M07-01) |
| `MessageIconBadge` | `app` UserLayout | Biểu tượng Tin nhắn + số chưa đọc |
| `NewMessagePopupHost` | `app` UserLayout | Popup tin nhắn mới góc dưới phải (SCR-M07-03) |
| `MutePostToggle` | `post.PostActions` | Tắt thông báo bài |
| `MuteConversationToggle` | `chat.GroupChatInfoDrawer`, `chat.ConversationPage` | Tắt thông báo cuộc trò chuyện |

| Hàm `api.ts` | HTTP | Hook |
|---|---|---|
| `getNotifications(cursor)` / `getUnreadCount()` / `getChatUnreadCount()` | `GET /notifications` / `GET /notifications/unread-count` / `GET /notifications/chat-unread-count` | `useNotifications()`, `useUnreadCount()`, `useChatUnreadCount()` (cho `MessageIconBadge`, kể cả khi chat tắt) |
| `markRead(id)` / `markAllRead()` | `POST /notifications/{id}/read` / `POST /notifications/read-all` | `use…Mutation` |
| `getPostMute(id)` / `mutePost(id)` / `unmutePost(id)` | `GET\|PUT\|DELETE /posts/{id}/mute` | `usePostMute(id)`, `useMutePostMutation` |
| `muteConversation(id)` / `unmuteConversation(id)` | `PUT\|DELETE /conversations/{id}/mute` | `useMuteConversationMutation` |
| `getNotificationSettings()` / `setAllChatMuted(muted)` | `GET\|PUT /me/notification-settings` | `useNotificationSettings()`, `useSetAllChatMutedMutation` |

SSE: `notification.created`, `notification.unread-count`, `notification.chat` → làm mới chuông, danh sách, hiện popup (trừ khi tab đang mở đúng cuộc đó).
`post.scan-completed` do feature `post` nghe → làm mới `["post", id]`.

### 7.6 Giao diện, trình soạn, lỗi

- **CSS:** nạp `tokens.vars.css` → `components.css` → `app.css`. Component render đúng class `is-*` của UI-KIT; biến
  thể là chuỗi trùng hậu tố class (`variant="primary"` → `is-btn--primary`). Hai theme qua `data-theme` trên `<html>`,
  mặc định theo hệ điều hành và đổi được trong menu tài khoản. Icon Material Symbols Sharp (DD-UI-11, DD-UI-28). Chỉ
  bản máy tính (DD-UI-02).
- **Trình soạn:** Tiptap — bài đủ định dạng DEC-029, bình luận rút gọn DEC-039; @mention lưu user id (DEC-020);
  công thức bằng KaTeX. Nội dung gửi là chuỗi JSON Tiptap (§6.3).
- **Lỗi và trạng thái tải:** lỗi ô nhập lấy từ `errors[].field`; lỗi nghiệp vụ hiện `t("errors.<code>")` bằng
  `InlineAlert` hoặc `Toast`; màn hình xử lý lỗi của mình trước, lỗi không xử lý mới tới `AppGate` (§6.5); đang tải dùng
  `Skeleton`; danh sách rỗng dùng `EmptyState`.
- **Quy ước tên:** component PascalCase không tiền tố; trang `<Tên>Page`, hộp thoại `<Tên>Dialog`, ngăn
  `<Tên>Drawer`; hook `useXxx`. Không lưu token vào localStorage; localStorage chỉ dùng cho theme và lịch sử tìm kiếm
  (tối đa 10 — DEC-059).

### 7.7 Biến môi trường và script

| Mục | Giá trị |
|---|---|
| `VITE_GOOGLE_CLIENT_ID` | Client id Google cho nút đăng nhập Google |
| `npm run dev` | Vite dev server cổng 5173, proxy `/api` sang 8080 |
| `npm run build` | `tsc -b && vite build` → `dist/` |
| `npm run lint` | oxlint |
| `npm run sync:design` | Chép CSS, font từ `docs/specs/design/handoff/css/` vào `src/shared/styles/` |

## 8. Luồng mẫu xuyên module

Các luồng dưới đây kiểm lại rằng skeleton đủ lớp/hàm và đúng chiều phụ thuộc. Ký hiệu: **[FE]** frontend,
**[BE:module]** backend. Mũi tên biểu thị lời gọi trực tiếp. SSE được ghi rõ khi thao tác diễn ra sau commit.

### 8.1 Đăng ký và đăng nhập

1. [FE `user/pages/RegisterPage`] `register(input)` trong `user/api.ts` → `POST /auth/register`.
2. [BE:user] `AuthService.register` kiểm REGISTRATION_PAUSED, email trùng, bắt đồng ý chính sách → lưu `users`
   (NONE) → `EmailVerificationService.sendVerification` → `TokenHasher` + `SmtpMailGateway` (magic link 1 giờ).
3. [FE] chuyển `/register/verify`. Người dùng bấm link → `/verify-email?token=` → `POST /auth/verify-email` →
   `EMAIL_VERIFIED`, mở phiên (`SessionService.open`) → trả access token + cookie refresh.
4. [FE] `AppGate` nhận `ONBOARDING_REQUIRED` → `/register/setup` → `completeSetup` → `PUT /me/setup` → `SETUP_COMPLETED`.
5. Lần sau mở trang: `bootstrapSession()` (`shared/auth.ts`) → `POST /auth/refresh` → token mới (xoay vòng cookie).

### 8.2 Đăng bài viết

1. Frontend gọi `POST /posts`. `post.controller.PostController` gọi `post.service.interfaces.PostService` để tạo nháp, kiểm quyền qua `UserQueryService` và `GroupPostPolicy` nếu có nhóm.
2. Khi yêu cầu gợi ý, `POST /posts/{id}/topic-suggestions` gọi `TopicSuggestionService`. `topic.service` kiểm điều kiện, giới hạn tần suất và gọi `AiService` theo FR-M05/M13.
3. `POST /posts/{id}/submit` kiểm `canCreatePost()` và 1–3 Chủ đề; `ClassificationService` lưu phân loại và `TopicSuggestionService.recordFeedback` ghi phản hồi, cùng giao dịch. Admin được miễn quét hoặc AI_MODERATION tắt → áp ma trận ngay (đăng hoặc chờ nhóm) và chạy luồng xuất bản ở bước 5. Còn lại lưu PENDING chưa vào hàng chờ, commit và trả `PENDING_SCAN`; frontend hiện "Đang kiểm duyệt".
4. `PostScanJob` (5 giây) chọn bài đó, gọi `AiService.scan` ngoài giao dịch (tiêu đề, chữ, poll, ảnh). Một giao dịch: `PostScanService.apply` kiểm bài còn PENDING, chưa xóa, `updated_at` đúng lúc đọc, rồi ghi trạng thái theo ma trận bên dưới (vào hàng chờ hệ thống/nhóm qua cờ của `posts`); `AI_OFF` lúc này coi như lỗi (BR-M03-21). Có finding thì `AiFindingsService.apply` (cảnh cáo AI, mục AI); thông báo gộp nếu bài bị AI từ chối kèm cảnh cáo (DEC-198).
5. Luồng xuất bản (cùng giao dịch với thay đổi trạng thái): đặt `published_at` lần đầu, `needs_embedding`; `NotificationService` gửi POST_PUBLISHED cho tác giả và FOLLOWED_USER_NEW_POST cho follower đủ điều kiện theo DEC-215 (loại bài ẩn danh, người nhận thiếu quyền xem nội dung Private), chỉ khi xuất bản lần đầu.
6. Sau commit: SSE `post.scan-completed` cho tác giả và SSE thông báo. `EmbeddingJob` tạo embedding sau; Trending chạy theo lịch của `discovery`.
7. Sửa bài đã đăng: `update` đặt `rescan_requested_at`; `PostScanJob` quét lại; ≥ 0.5 → FLAGGED và mục AI vào vụ của bài (không tự từ chối); kết quả cũ (tác giả sửa tiếp trong lúc quét) bị bỏ.

| Ngữ cảnh | Điểm dưới 0.5 | 0.5 đến dưới 0.9 hoặc lỗi sau retry | Từ 0.9 | AI tắt hoặc Admin được miễn quét |
|---|---|---|---|---|
| Ngoài nhóm | Đăng | Chờ Mod hệ thống | Từ chối | Đăng |
| Owner trong nhóm của mình | Đăng | Chờ Mod hệ thống | Từ chối | Đăng |
| Người gửi trong nhóm, khác Owner | Theo công tắc duyệt trước | Chờ nhóm duyệt | Từ chối | Theo công tắc duyệt trước |

Cột cuối xét **lúc gửi**. Bài đã PENDING mà tới lúc job chạy công tắc bị tắt thì đi theo cột "lỗi sau retry". Nguồn: FR-M03, FR-M08, FR-M11 (BR-M11-18/19/40), FR-M13. Kiểm quyền duyệt theo FR-M11.

### 8.3 Upvote → điểm → huy hiệu → thông báo

1. Controller của lệnh kiểm cờ GAMIFICATION_ENABLED (ngoại lệ ADMIN — §5.5) rồi chuyển request cho `ContentWorkflowService`.
2. Workflow gọi `UpvoteService.toggle` kiểm quyền xem, khóa và lưu thêm/rút lượt. `PointsService` luôn cập nhật ±2 cho bài, ±1 cho bình luận nếu lượt thay đổi (không phụ thuộc cờ — FR-M12-08). Khi điểm tăng, `BadgeService.checkThresholds` với tổng mới trả huy hiệu vừa cấp.
3. Workflow gọi `UpvoteBatchService` cho lượt đủ điều kiện, và `NotificationService` cho huy hiệu mới. `UpvoteBatchService` giữ cửa sổ 5 phút tính từ upvote mở cửa sổ (DEC-216). Ghi dữ liệu bắt buộc trong cùng giao dịch và đẩy SSE sau commit.
4. `LeaderboardJob` (đầu mỗi giờ) gọi flow Reward ở §5.19. All-time làm mới mỗi giờ. Tuần/tháng hiển thị kỳ đã đóng gần nhất (DEC-242/243).

### 8.4 Báo cáo → xử lý → khiếu nại

1. Gửi báo cáo qua `administration`. `ReportService` kiểm đối tượng qua service của module sở hữu và gom vào vụ OPEN.
2. Mod nhận vụ rồi áp từng biện pháp bằng lệnh riêng (ẩn nội dung, xét cờ, cảnh cáo, ban, khóa/ẩn nhóm); mỗi lệnh một giao dịch qua `ModerationWorkflowService` → `CaseResolutionService`/`SanctionService` → `PostModerationService`, `AccountService`, `GroupService`, ghi audit. Vụ vẫn OPEN. Cảnh cáo người đang HEAVY → `BAN_REQUIRED`, Mod chuyển sang bước ban.
3. Từ kết quả mỗi biện pháp, workflow gọi `PointsService` để trừ điểm nếu vi phạm trực tiếp (qua `markPointsDeducted`, DEC-113/241) và gửi thông báo cần ngay (ban, cảnh cáo). `conclude` chỉ nhận kết luận và lý do; lúc đó mới gửi REPORT_RESULT và thông báo chi tiết cho người bị báo cáo (SC-M08-004).
4. Khi duyệt khiếu nại, workflow gọi `AppealDecisionService` đảo biện pháp nếu được chấp nhận. Gọi `PointsService` hoàn điểm khi đủ điều kiện và `NotificationService` báo kết quả. Quyền nhận và thời hạn theo FR-M09. Các thao tác ghi bắt buộc commit cùng nhau.

### 8.5 Gửi tin nhắn

1. Frontend giữ `POST /conversations/{id}/messages`. Controller của lệnh chuyển request cho `ChatWorkflowService`.
2. Workflow gọi `MessageService` kiểm người gửi là thành viên hiện tại, đếm 30 tin/60 giây từ DB, lưu tin và đưa mốc đã đọc của người gửi tới tin này. Sau commit, gọi trực tiếp `ChatRealtime` để đẩy `chat.message` và `chat.read` tới thành viên hiện tại.
3. Workflow gọi `MuteService` kiểm thiết lập, rồi gọi `NotificationService` để đẩy `notification.chat` nếu đủ điều kiện. Tin nhắn đã lưu được tải lại khi kết nối lại.
4. `POST /conversations/{id}/read` cập nhật trạng thái đọc (không lùi mốc) qua service của `chat` và đẩy `chat.read` sau commit.

### 8.6 Bị ban giữa phiên

1. `ModerationWorkflowService` gọi `SanctionService`. `SanctionService` cập nhật BANNED qua `AccountService`; `AccountService` gọi `SessionService` để thu hồi phiên. Workflow gọi `OwnerSuccessionService` chuyển quyền nếu cần và `NotificationService` lưu thông báo/xếp email ban.
2. Thay đổi trạng thái xóa cache gate. Request tiếp theo của mọi phiên bị chặn ngay ở `RequestGateFilter` (phiên đã thu hồi → 401; khi người dùng đăng nhập lại thì BANNED theo allowlist §5.7.3). Sau commit, đẩy `session.revoked` và thông báo SSE phù hợp.
3. Frontend (`AppGate` nhận `ACCOUNT_BANNED`) chuyển `/banned` (`BannedPage` đọc `GET /me/ban`). Tài khoản có thể đăng nhập vào màn hình này và gửi khiếu nại lệnh ban đang hiệu lực khi còn hạn (FR-M01/M09). Ban tạm hết hạn có hiệu lực ngay ở cổng chặn, `SanctionExpiryJob` đưa DB về ACTIVE trong vòng một phút.

---

## 9. Quyết định kiến trúc và đề xuất còn mở

Mục 1 và 6 đã được giải quyết bằng hướng gọi trực tiếp ở §5.19. Mục 2, 3, 9–13 đã chốt (v0.5, người dùng duyệt 2026-12-05). Mục 4, 5, 7, 8 là đề xuất đang áp dụng, chốt khi triển khai lát cắt tương ứng.

| # | Nội dung | So với | Lý do |
|---|---|---|---|
| 2 | 10 bảng và một projection đổi module sở hữu trong code (Phụ lục A cột "Đổi?"): `upvotes`, `mentions` → post; `follows`, `bookmarks` → interaction; `user_warning_statuses` → user; `config_switches`, `moderation_logs`, `admin_logs` → common; `topic_trending_stats`, `tag_trending_stats` → discovery; `TopicSuggestionStat` → statistics | DB-SYS cột "Sở hữu" | Đã áp dụng. Xem vị trí entity/projection ở Phụ lục A. |
| 3 | **Đã chốt (Q7).** SQL chỉ đọc cho `discovery`, `statistics.reward` (job bảng xếp hạng), `statistics.dashboard` | ADR-001 quy tắc 3 (addendum) | Mục 5.6 |
| 4 | Một luồng SSE cho mỗi tab `GET /api/v1/stream` cho mọi loại sự kiện | QA-046 (`/chat/:id/stream`) | Giới hạn ~6 kết nối HTTP/1.1 mỗi máy chủ của trình duyệt; DEC-135 đã gom chat + thông báo vào SSE |
| 5 | Đề xuất cho hàng chờ hệ thống: `administration` sở hữu nghiệp vụ duyệt và đọc hàng chờ, dữ liệu ở `posts`. Lệnh duyệt tích hợp đi qua `workflow`. | routes.md xếp màn hình vào M03 | Mod duyệt bài có thể kèm cảnh cáo — cả hai việc trong một giao dịch ở `administration`, `post` không phải gọi lên trên |
| 7 | Đăng nhập Google bằng **ID token** (frontend lấy từ Google, backend kiểm) thay vì luồng chuyển hướng OAuth phía máy chủ | — (chưa có quyết định) | Hợp với SPA + JWT stateless, không cần session phía máy chủ |
| 8 | Access token giữ trong bộ nhớ, refresh token trong cookie HttpOnly SameSite=Strict | DEC-017 chưa nói nơi lưu | An toàn trước XSS đánh cắp token dài hạn |
| 9 | **Đã chốt (Q3, X2).** Việc gọi AI chạy lâu chuyển sang job theo trạng thái trong DB: `PostScanJob` 5 giây (gồm quét lại), `CommentScanJob` 30 giây, `EmbeddingJob` 1 phút. Request không chờ AI. Giữ đồng bộ: gợi ý Topic, tóm tắt, embedding câu truy vấn | DEC-034/099 chưa nói cơ chế chạy; v0.4 quét trong request | Request không bị giữ tới ~12 giây; chạy lặp an toàn nhờ kiểm trạng thái; vẫn không dùng event/`@Async` |
| 10 | **Đã chốt (Q7, X1).** Entity được import xuyên module để **đọc** (JPQL join, projection, `@ManyToOne` chỉ đọc); ghi chỉ qua service của module sở hữu | ADR-001 quy tắc 3, v0.4 §5.4 mục 4 | Bỏ lớp record trung gian cho mọi lần đọc; luật nghiệp vụ vẫn không bị lách vì ghi đi qua owner |
| 11 | **Đã chốt (X3, D1).** Cổng chặn đọc vai trò hiện tại và trạng thái phiên `sid` từ DB (cache ngắn, xóa khi đổi) | JWT 1 giờ mang vai trò | Giáng quyền, ban, đặt lại mật khẩu có hiệu lực ở request kế tiếp (BR-M10-08, FR-M01-09.03) |
| 12 | **Đã chốt (Q1, Q2).** Gradle, Spring Boot 4.2.0, package `vn.ishare`; bỏ RabbitMQ và OAuth2 client | v0.4: Maven, Boot 4.1, package gốc cũ | Theo code đã khởi tạo |
| 13 | **Đã chốt (Q4, Q5, Q6).** Mã lỗi riêng chỉ khi frontend xử lý khác; màn hình xử lý lỗi trước `AppGate`; giới hạn FR đếm từ DB | — | §6.5, §6.10 |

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
| A-07 | Giới hạn gửi tin nhắn đã chốt theo FR (§6.10, đếm từ DB). FR không đặt giới hạn cho gửi báo cáo và đăng bài | Chỉ thêm nếu Phase 7 (NFR) yêu cầu |
| A-08 | **Đóng.** Spring Boot 4.2.0 theo `build.gradle` (Q1). TypeScript 7 của template Vite: hạ về 6.x nếu công cụ nào chưa hỗ trợ | — |
| A-10 | `build.gradle` lệch ARCH: toolchain Java 25 (ARCH ghi 21), có Lombok và MapStruct (§4.1 ghi không dùng), có `starter-rabbitmq`, `starter-security-oauth2-client` (Q2: bỏ), chưa có Flyway, `flyway-database-postgresql` | Sửa ở nhánh code: bỏ RabbitMQ/OAuth2 client, thêm Flyway. Java 25 hay 21, giữ hay bỏ Lombok/MapStruct: nhóm chốt khi dựng lát cắt đầu (xem `review-v0.5/downstream-changes.md`) |
| A-11 | `PostScanJob` xử lý tuần tự: nhiều bài chờ cùng lúc thì bài cuối chờ lâu (mỗi lần gọi AI tới ~12 giây khi thử lại) | Lấy lô nhỏ mỗi lượt; nếu đo thấy chậm, gọi AI song song có giới hạn bằng executor virtual thread trong job (không phải `@Async`) |
| A-12 | Hai route mới chưa có trong `routes.md`: `/p/:id/review`, `/mod/users/:id` | Bổ sung khi sửa bàn giao UI (`downstream-changes.md`) |
| A-09 | SSE hub, rate limiter, cache công tắc đều trong bộ nhớ → chỉ đúng với **một** instance | Đã chấp nhận ở DEC-135; nhiều instance thì thay bằng Redis/Postgres LISTEN-NOTIFY, không đổi ranh giới module |
| OPEN-003/004/005/006/008 | Chặn/báo cáo chat; xuất CSV; theo dõi sự kiện; SSR; chính sách riêng tư chi tiết | Giữ nguyên trạng thái OPEN, skeleton không chặn việc thêm sau |
| R-01 | Tài liệu này là **thiết kế**, chưa có code chạy thử | Khi khởi tạo dự án, test kiến trúc ArchUnit (§5.23) và smoke test `GET /api/v1/config/public` là chốt kiểm đầu tiên |

---

## 11. Trình tự triển khai

Lát cắt đọc config dùng lời gọi trực tiếp qua bốn layer. Một lát cắt mở đầu dùng để kiểm tra cách chạy. Cây lớp ở §5.7–5.18 định hướng triển khai đầy đủ theo từng luồng.

1. Duyệt phiên bản này và chốt riêng những đề xuất ảnh hưởng đến slice sắp làm ở §9. Viết OpenAPI cho các luồng ưu tiên dựa trên FR và §6.
2. Dùng project Gradle đã có tại `source/backend` (`vn.ishare`). Sửa `build.gradle` theo §10 A-10. Dùng PostgreSQL/pgvector, Flyway và JPA validate. Tạo `common` theo nhu cầu của lát cắt đầu tiên. Chạy `GET /api/v1/config/public` từ controller đến dữ liệu seed. Thêm kiểm ranh giới và ghi lại kết quả `./gradlew test` (Windows: `gradlew.bat test`).
3. Làm tiếp một luồng xác thực (gồm cổng chặn kiểm `sid` và vai trò) và một luồng tạo nháp/gửi bài qua `user`, `topic` và `post`, với `PostScanJob`; bổ sung `ai` theo luồng thực tế và giả lập nhà cung cấp trong test local. Xác nhận rollback, chạy lặp job, quyền nhóm tùy chọn và luật đọc entity/ghi qua owner.
4. Triển khai `workflow` cùng lệnh đầu tiên có tác động qua nhiều module. Hoàn thiện chức năng Must của `interaction`, `administration`, tìm kiếm của `discovery` và thông báo của `notification`. Tiếp theo thực hiện nhóm, chat, bảng tin/trending và thống kê theo MoSCoW và phụ thuộc thực tế. Kiểm chứng rollback chung và việc chạy lại tác vụ nền trước khi nối các luồng điểm, kiểm duyệt và thông báo.
5. Dựng frontend theo §7 khi có hợp đồng API của lát cắt tương ứng; bàn giao theo chiều dọc FE/BE. Thực hiện Phase 7 (NFR) song song. Báo cáo kết quả chạy trên DB trống ở đợt triển khai mã nguồn.

---

## Phụ lục

### Phụ lục A — Bảng → lớp → module code (65 bảng + 9 lớp dẫn xuất)

| Bảng | Lớp | Sở hữu theo DB-SYS | Module code | Package | Đổi? |
|---|---|---|---|---|---|
| `admin_logs` | `AdminLog` | M10 | `common` | `vn.ishare.common.entity` | **Có** |
| `moderation_logs` | `ModerationLog` | M08 | `common` | `vn.ishare.common.entity` | **Có** |
| `config_switches` | `ConfigSwitch` | M10 | `common` | `vn.ishare.common.entity` | **Có** |
| `ai_decision_logs` | `AiDecisionLog` | M13 | `ai` | `vn.ishare.ai.entity` |  |
| `login_sessions` | `LoginSession` | M01 | `user` | `vn.ishare.user.entity` |  |
| `magic_links` | `MagicLink` | M01 | `user` | `vn.ishare.user.entity` |  |
| `policy_consents` | `PolicyConsent` | M01 | `user` | `vn.ishare.user.entity` |  |
| `policy_versions` | `PolicyVersion` | M01 | `user` | `vn.ishare.user.entity` |  |
| `post_summaries` | `PostSummary` | M13 | `ai` | `vn.ishare.ai.entity` |  |
| `profiles` | `Profile` | M02 | `user` | `vn.ishare.user.entity` |  |
| `reactivation_codes` | `ReactivationCode` | M01 | `user` | `vn.ishare.user.entity` |  |
| `user_warning_statuses` | `UserWarningStatus` | M08 | `user` | `vn.ishare.user.entity` | **Có** |
| `users` | `User` | M01 | `user` | `vn.ishare.user.entity` |  |
| `chosen_topics` | `ChosenTopic` | M05 | `topic` | `vn.ishare.topic.entity` |  |
| `post_tags` | `PostTag` | M05 | `topic` | `vn.ishare.topic.entity` |  |
| `post_topics` | `PostTopic` | M05 | `topic` | `vn.ishare.topic.entity` |  |
| `suggested_topics` | `SuggestedTopic` | M05 | `topic` | `vn.ishare.topic.entity` |  |
| `tags` | `Tag` | M05 | `topic` | `vn.ishare.topic.entity` |  |
| `topic_suggestion_feedbacks` | `TopicSuggestionFeedback` | M05 | `topic` | `vn.ishare.topic.entity` |  |
| `topic_suggestions` | `TopicSuggestion` | M05 | `topic` | `vn.ishare.topic.entity` |  |
| `topics` | `Topic` | M05 | `topic` | `vn.ishare.topic.entity` |  |
| `comments` | `Comment` | M04 | `post` | `vn.ishare.post.entity` |  |
| `mentions` | `Mention` | M01 | `post` | `vn.ishare.post.entity` | **Có** |
| `poll_options` | `PollOption` | M03 | `post` | `vn.ishare.post.entity` |  |
| `poll_selections` | `PollSelection` | M03 | `post` | `vn.ishare.post.entity` |  |
| `polls` | `Poll` | M03 | `post` | `vn.ishare.post.entity` |  |
| `post_attachments` | `PostAttachment` | M03 | `post` | `vn.ishare.post.entity` |  |
| `post_revisions` | `PostRevision` | M03 | `post` | `vn.ishare.post.entity` |  |
| `posts` | `Post` | M03 | `post` | `vn.ishare.post.entity` |  |
| `upvotes` | `Upvote` | M12 | `post` | `vn.ishare.post.entity` | **Có** |
| `bookmarks` | `Bookmark` | M02 | `interaction` | `vn.ishare.interaction.entity` | **Có** |
| `chat_join_requests` | `ChatJoinRequest` | M16 | `chat` | `vn.ishare.chat.entity` |  |
| `chat_member_proposals` | `ChatMemberProposal` | M16 | `chat` | `vn.ishare.chat.entity` |  |
| `conversation_members` | `ConversationMember` | M16 | `chat` | `vn.ishare.chat.entity` |  |
| `conversations` | `Conversation` | M16 | `chat` | `vn.ishare.chat.entity` |  |
| `follows` | `Follow` | M07 | `interaction` | `vn.ishare.interaction.entity` | **Có** |
| `group_join_blocks` | `GroupJoinBlock` | M11 | `group` | `vn.ishare.group.entity` |  |
| `group_join_requests` | `GroupJoinRequest` | M11 | `group` | `vn.ishare.group.entity` |  |
| `group_members` | `GroupMember` | M11 | `group` | `vn.ishare.group.entity` |  |
| `groups` | `Group` | M11 | `group` | `vn.ishare.group.entity` |  |
| `messages` | `Message` | M16 | `chat` | `vn.ishare.chat.entity` |  |
| `appeal_evidences` | `AppealEvidence` | M09 | `administration.appeal` | `vn.ishare.administration.entity.appeal` |  |
| `appeals` | `Appeal` | M09 | `administration.appeal` | `vn.ishare.administration.entity.appeal` |  |
| `report_cases` | `ReportCase` | M08 | `administration.report` | `vn.ishare.administration.entity.report` |  |
| `report_evidences` | `ReportEvidence` | M08 | `administration.report` | `vn.ishare.administration.entity.report` |  |
| `reports` | `Report` | M08 | `administration.report` | `vn.ishare.administration.entity.report` |  |
| `bans` | `Ban` | M08 | `administration.sanction` | `vn.ishare.administration.entity.sanction` |  |
| `warnings` | `Warning` | M08 | `administration.sanction` | `vn.ishare.administration.entity.sanction` |  |
| `banner_dismissals` | `BannerDismissal` | M10 | `administration.system` | `vn.ishare.administration.entity.system` |  |
| `banners` | `Banner` | M10 | `administration.system` | `vn.ishare.administration.entity.system` |  |
| `proposals` | `Proposal` | M10 | `administration.system` | `vn.ishare.administration.entity.system` |  |
| — (post_search_stats) | `PostSearchStat` | M06 | `discovery` | `vn.ishare.discovery.repository` |  |
| `post_trending_stats` | `PostTrendingStat` | M14 | `discovery` | `vn.ishare.discovery.entity` |  |
| `tag_trending_stats` | `TagTrendingStat` | M05 | `discovery` | `vn.ishare.discovery.entity` | **Có** |
| `topic_trending_stats` | `TopicTrendingStat` | M05 | `discovery` | `vn.ishare.discovery.entity` | **Có** |
| — (appeal_stats) | `AppealStat` | M15 | `statistics.dashboard` | `vn.ishare.statistics.repository.dashboard` |  |
| — (ban_stats) | `BanStat` | M15 | `statistics.dashboard` | `vn.ishare.statistics.repository.dashboard` |  |
| — (comment_stats) | `CommentStat` | M15 | `statistics.dashboard` | `vn.ishare.statistics.repository.dashboard` |  |
| — (post_stats) | `PostStat` | M15 | `statistics.dashboard` | `vn.ishare.statistics.repository.dashboard` |  |
| — (report_stats) | `ReportStat` | M15 | `statistics.dashboard` | `vn.ishare.statistics.repository.dashboard` |  |
| — (topic_suggestion_stats) | `TopicSuggestionStat` | M13 | `statistics.dashboard` | `vn.ishare.statistics.repository.dashboard` | **Có** |
| — (user_stats) | `UserStat` | M15 | `statistics.dashboard` | `vn.ishare.statistics.repository.dashboard` |  |
| — (warning_stats) | `WarningStat` | M15 | `statistics.dashboard` | `vn.ishare.statistics.repository.dashboard` |  |
| `badges` | `Badge` | M12 | `statistics.reward` | `vn.ishare.statistics.entity.reward` |  |
| `earned_badges` | `EarnedBadge` | M12 | `statistics.reward` | `vn.ishare.statistics.entity.reward` |  |
| `earned_titles` | `EarnedTitle` | M12 | `statistics.reward` | `vn.ishare.statistics.entity.reward` |  |
| `leaderboard_entries` | `LeaderboardEntry` | M12 | `statistics.reward` | `vn.ishare.statistics.entity.reward` |  |
| `leaderboards` | `Leaderboard` | M12 | `statistics.reward` | `vn.ishare.statistics.entity.reward` |  |
| `counted_upvoters` | `CountedUpvoter` | M07 | `notification` | `vn.ishare.notification.entity` |  |
| `muted_conversations` | `MutedConversation` | M07 | `notification` | `vn.ishare.notification.entity` |  |
| `muted_posts` | `MutedPost` | M07 | `notification` | `vn.ishare.notification.entity` |  |
| `notification_emails` | `NotificationEmail` | M07 | `notification` | `vn.ishare.notification.entity` |  |
| `notification_settings` | `NotificationSetting` | M07 | `notification` | `vn.ishare.notification.entity` |  |
| `notifications` | `Notification` | M07 | `notification` | `vn.ishare.notification.entity` |  |

### Phụ lục B — 54 kiểu liệt kê → package

| Package | Kiểu liệt kê | Phạm vi |
|---|---|---|
| `vn.ishare.common` | `ModerationActionType`, `AdminActionType` | common |
| `vn.ishare.common` | `ConfigSwitchName`, `SwitchStatus` | common |
| `vn.ishare.common` | `StatPeriod` | common |
| `vn.ishare.ai` | `ViolationCategory`, `ScoreBand` | công khai (mặt tiền module) |
| `vn.ishare.ai.entity` | `AiCallType` | nội bộ |
| `vn.ishare.user` | `UserRole`, `AccountStatus`, `GradeLevel`, `WarningLevel` | công khai (mặt tiền module) |
| `vn.ishare.user.entity` | `VerificationLevel`, `MagicLinkPurpose` | nội bộ |
| `vn.ishare.topic.entity` | `TagStatus`, `TopicSuggestionStatus` | nội bộ |
| `vn.ishare.post` | `PublishState`, `ModState` | công khai (mặt tiền module) |
| `vn.ishare.post.entity` | `LockLevel`, `LockedBy`, `AttachmentKind`, `FileFormat`, `CommentModState` | nội bộ |
| `vn.ishare.chat.entity` | `ConversationType`, `ChatRole`, `ConversationMemberStatus`, `ChatRequestStatus` | nội bộ |
| `vn.ishare.group` | `GroupPrivacy`, `GroupModState` | công khai (mặt tiền module) |
| `vn.ishare.group.entity` | `GroupRole`, `GroupJoinRequestStatus` | nội bộ |
| `vn.ishare.administration` | `ReportConclusion`, `BanKind`, `AppealType`, `ProposalType` | công khai (mặt tiền module) |
| `vn.ishare.administration.entity.appeal` | `AppealStatus`, `AppealConclusion` | nội bộ |
| `vn.ishare.administration.entity.report` | `ReportReason`, `ReportTargetType`, `ReportStatus` | nội bộ |
| `vn.ishare.administration.entity.sanction` | `WarningStatus`, `BanStatus` | nội bộ |
| `vn.ishare.administration.entity.system` | `ProposalStatus`, `BannerStatus` | nội bộ |
| `vn.ishare.statistics.entity.dashboard` | `UserStatGroup`, `GradeLevelGroup`, `WarningLevelGroup`, `PostStateGroup`, `ReportStatGroup`, `AppealResultGroup` | nội bộ |
| `vn.ishare.statistics.entity.reward` | `LeaderboardPeriod` | nội bộ |
| `vn.ishare.notification.entity` | `NotificationEventType`, `EmailEventType`, `EmailStatus` | nội bộ |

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
