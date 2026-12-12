<!-- [Vietnamese Doc] Sơ đồ kiến trúc hệ thống, sơ đồ gói (package) và sơ đồ triển khai của iShare, rút từ ARCH-001 v0.5 để đưa vào báo cáo. -->

# Sơ đồ kiến trúc, gói và triển khai — iShare

Nguồn: [ARCH-001 — Kiến trúc hệ thống và skeleton](ARCH-001-kien-truc-va-skeleton.md) (§3 kiến trúc tổng thể, §4 công nghệ, §5.1–5.3 module và phân tầng, §5.19–5.20 điều phối và job, §7.2 cây thư mục frontend), [ADR-001](../adr/ADR-001-chia-module-he-thong.md), [ADR-002](../adr/ADR-002-four-layer-backend-modules.md).

## 1. Sơ đồ kiến trúc hệ thống

iShare theo mô hình **Client–Server ba tầng**: tầng trình bày là ứng dụng một trang (SPA) chạy trong trình duyệt; tầng ứng dụng là một ứng dụng Spring Boot dạng **modular monolith** (11 module nghiệp vụ và `common`, một instance); tầng dữ liệu là PostgreSQL. Các dịch vụ bên ngoài chỉ được backend gọi.

```mermaid
flowchart LR
  subgraph Client["Tầng trình bày — Trình duyệt"]
    SPA["iShare Web<br/>React 19 SPA, TypeScript, Vite<br/>app/ · features/ · shared/"]
  end

  subgraph Server["Tầng ứng dụng — iShare Backend (Spring Boot 4, Java 25, 1 instance)"]
    direction TB
    SEC["Spring Security + RequestGateFilter<br/>JWT, phiên, vai trò, bảo trì, tài khoản bị khóa"]
    CTRL["Controller<br/>REST /api/v1/** · SSE /api/v1/stream"]
    WF["workflow<br/>điều phối luồng liên module"]
    SVC["Service<br/>11 module nghiệp vụ + common"]
    REPO["Repository<br/>Spring Data JPA / Hibernate"]
    JOB["Job định kỳ @Scheduled<br/>quét AI, hết hạn ban, trending, email…"]
    MEM["Bộ nhớ trong tiến trình<br/>SSE emitter · cache · giới hạn tần suất"]
    SEC --> CTRL
    CTRL --> WF
    CTRL --> SVC
    WF --> SVC
    JOB --> WF
    JOB --> SVC
    SVC --> REPO
    SVC --> MEM
  end

  subgraph Data["Tầng dữ liệu"]
    DB[("PostgreSQL 17<br/>pgvector · pg_trgm · unaccent")]
  end

  subgraph Ext["Dịch vụ bên ngoài"]
    OAI["OpenAI API<br/>kiểm duyệt · embedding · gợi ý · tóm tắt"]
    CDN["Cloudinary<br/>ảnh, tài liệu"]
    SMTP["Máy chủ SMTP<br/>email"]
    GG["Google Identity<br/>đăng nhập Google"]
  end

  SPA -- "HTTPS REST JSON" --> SEC
  MEM -- "SSE text/event-stream" --> SPA
  SPA -. "tải ảnh/tài liệu qua URL CDN" .-> CDN
  REPO -- "JDBC" --> DB
  SVC -- "HTTPS" --> OAI
  SVC -- "HTTPS upload" --> CDN
  SVC -- "SMTP" --> SMTP
  SVC -- "OAuth 2.0" --> GG
```

[![Sơ đồ kiến trúc hệ thống iShare](diagrams/bao-cao-kien-truc-he-thong.svg)](diagrams/bao-cao-kien-truc-he-thong.svg)

| Thành phần | Vai trò |
|---|---|
| iShare Web | Toàn bộ giao diện, chạy trong trình duyệt máy tính; gọi API qua HTTPS, nhận sự kiện thời gian thực qua SSE (một luồng mỗi tab). |
| Spring Security + `RequestGateFilter` | Xác thực JWT và kiểm phiên, vai trò hiện tại trong DB, bảo trì, tài khoản bị khóa, chưa xong đăng ký, chưa đồng ý chính sách trước khi vào controller. |
| Controller → Service → Repository | Bốn layer trong mỗi module (ADR-002): controller nhận HTTP và kiểm dữ liệu vào; service mở giao dịch và áp luật nghiệp vụ; repository truy cập bảng của chính module. |
| `workflow` | Điều phối các luồng cần nhiều module (gửi bài, kiểm duyệt, nhắn tin…) bằng lời gọi trực tiếp, không dùng event hay hàng đợi. |
| Job định kỳ | Việc chạy nền: quét AI, hết hạn ban và thử thách cảnh cáo, trending, bảng xếp hạng, gửi email từ hàng đợi. |
| Bộ nhớ trong tiến trình | SSE, cache và giới hạn tần suất giữ trong bộ nhớ vì chỉ chạy một instance; không Redis, không message broker. |
| PostgreSQL | Nguồn dữ liệu duy nhất; `pgvector` cho tìm kiếm ngữ nghĩa, `pg_trgm` cho gợi ý tên, `unaccent` cho tìm không dấu. |
| OpenAI, Cloudinary, SMTP, Google | Chỉ backend gọi; khóa API không bao giờ ra frontend. |

## 2. Sơ đồ gói backend (module và phân tầng phụ thuộc)

Mỗi module là một gói `vn.ishare.<module>`. Module tầng trên chỉ gọi service của module tầng dưới; không gọi ngược. `workflow` là gói điều phối kỹ thuật, gọi service của nhiều module; không module nào import `workflow`. Mọi module đều phụ thuộc `common` (không vẽ để sơ đồ gọn).

```mermaid
flowchart TB
  subgraph WFL["Điều phối"]
    workflow["vn.ishare.workflow"]
  end
  subgraph T7["Tầng 7"]
    discovery["discovery"]
    statistics["statistics"]
    notification["notification"]
  end
  subgraph T6["Tầng 6"]
    administration["administration"]
  end
  subgraph T5["Tầng 5"]
    group["group"]
    interaction["interaction"]
    chat["chat"]
  end
  subgraph T4["Tầng 4"]
    post["post"]
  end
  subgraph T3["Tầng 3"]
    topic["topic"]
  end
  subgraph T2["Tầng 2"]
    user["user"]
    ai["ai"]
  end
  subgraph T1["Tầng 1"]
    common["common"]
  end

  workflow -.-> notification
  workflow -.-> statistics
  workflow -.-> administration
  workflow -.-> group
  workflow -.-> interaction
  workflow -.-> chat
  workflow -.-> post
  workflow -.-> topic
  workflow -.-> user

  discovery --> group
  discovery --> interaction
  discovery --> post
  discovery --> topic
  discovery --> ai
  discovery --> user
  statistics --> administration
  statistics --> post
  statistics --> topic
  statistics --> user
  notification --> chat
  notification --> group
  notification --> interaction
  notification --> post
  notification --> user
  administration --> group
  administration --> post
  administration --> ai
  administration --> user
  group --> post
  group --> user
  interaction --> post
  interaction --> topic
  interaction --> user
  chat --> user
  post --> topic
  post --> ai
  post --> user
  topic --> ai
  topic --> user
  user --> common
  ai --> common
```

[![Sơ đồ gói backend iShare](diagrams/bao-cao-goi-backend.svg)](diagrams/bao-cao-goi-backend.svg)

| Gói | Trách nhiệm |
|---|---|
| `common` | Nền dùng chung: cổng bảo mật, cấu hình hệ thống và công tắc tính năng, nhật ký kiểm duyệt và quản trị, SSE, lỗi, phân trang. |
| `user` | Tài khoản, đăng nhập, phiên, hồ sơ, trạng thái cảnh cáo. |
| `ai` | Gọi OpenAI: chấm điểm kiểm duyệt, embedding, gợi ý chủ đề, tóm tắt. |
| `topic` | Chủ đề, Tag, phân loại bài viết. |
| `post` | Bài viết, bình luận, upvote, bình chọn, tệp đính kèm. |
| `group` | Nhóm, thành viên, duyệt bài nhóm, chuyển Owner. |
| `interaction` | Theo dõi, lưu bài, đề cập. |
| `chat` | Cuộc trò chuyện, tin nhắn, nhóm chat. |
| `administration` | Báo cáo vi phạm, cảnh cáo và ban, khiếu nại, duyệt bài hệ thống, quản trị vai trò. |
| `discovery` | Bảng tin, tìm kiếm, thịnh hành. |
| `statistics` | Điểm, huy hiệu, bảng xếp hạng, thống kê. |
| `notification` | Thông báo trong ứng dụng, hàng đợi email, thiết lập tắt thông báo. |
| `workflow` | Điểm vào của các luồng liên module và job định kỳ. |

## 3. Sơ đồ gói bên trong một module

Mỗi module nghiệp vụ dùng cùng một cấu trúc bốn layer (ADR-002). Ví dụ với `vn.ishare.post`; các gói hỗ trợ chỉ tạo khi module cần.

```mermaid
flowchart TB
  subgraph M["vn.ishare.&lt;module&gt; (ví dụ vn.ishare.post)"]
    direction TB
    controller["controller<br/>REST controller"]
    dto["dto.request / dto.response<br/>dữ liệu HTTP"]
    sif["service.interfaces<br/>interface công khai cho module khác"]
    simpl["service.impl<br/>cài đặt, @Transactional"]
    repo["repository<br/>interface Spring Data JPA"]
    entity["entity<br/>JPA entity, enum"]
    exc["exception<br/>mã lỗi của module"]
    support["config · security · job · integration<br/>(chỉ khi cần)"]
  end
  controller --> dto
  controller --> sif
  simpl -. "cài đặt" .-> sif
  simpl --> repo
  simpl --> exc
  repo --> entity
  other["Module tầng trên"] --> sif
```

[![Sơ đồ gói bên trong một module](diagrams/bao-cao-goi-ben-trong-module.svg)](diagrams/bao-cao-goi-ben-trong-module.svg)

Quy tắc: module khác chỉ được dùng `service.interfaces` và DTO, kiểu liệt kê công khai; không import `repository`, `config`, `security` của module khác; repository chỉ truy vấn bảng của module mình.

## 4. Sơ đồ gói frontend

```mermaid
flowchart TB
  subgraph SRC["source/frontend/src"]
    main["main.tsx"]
    subgraph APP["app/"]
      appcore["App · router · RequireAuth · AppGate"]
      layouts["layouts/<br/>UserLayout · ConsoleLayout · CenterLayout"]
      apppages["pages/<br/>ErrorPage · MaintenancePage · BannedPage"]
    end
    subgraph FEAT["features/ (mỗi feature: api.ts · types.ts · routes.tsx · pages/ · components/)"]
      f1["user"]
      f2["topic"]
      f3["post"]
      f4["interaction"]
      f5["group"]
      f6["chat"]
      f7["administration"]
      f8["discovery"]
      f9["statistics"]
      f10["notification"]
    end
    subgraph SHARED["shared/"]
      api["api.ts<br/>apiFetch, ApiError, refresh"]
      auth["auth.ts<br/>phiên đăng nhập"]
      sse["sse.ts<br/>SseProvider, useSseEvent"]
      i18n["i18n.ts · format.ts"]
      ui["ui/<br/>68 component UI-KIT"]
      styles["styles/<br/>tokens, components.css"]
    end
  end
  main --> APP
  APP --> FEAT
  APP --> SHARED
  FEAT --> SHARED
  api --> auth
```

[![Sơ đồ gói frontend iShare](diagrams/bao-cao-goi-frontend.svg)](diagrams/bao-cao-goi-frontend.svg)

| Gói | Trách nhiệm |
|---|---|
| `app/` | Khung ứng dụng: router gom route của 10 feature, chặn trang theo đăng nhập và vai trò, xử lý bảo trì, bị khóa, onboarding, bố cục trang. |
| `features/<feature>` | Mỗi feature ứng với một module backend: hàm gọi API, kiểu dữ liệu, route, trang và thành phần riêng. |
| `shared/` | Hàm nền dùng chung: gọi API, phiên đăng nhập, SSE, i18n, định dạng giờ VN, 68 component giao diện chỉ nhận props, không gọi API. |

## 5. Sơ đồ triển khai

ARCH-001 chốt: một instance backend, PostgreSQL riêng, dịch vụ bên ngoài qua HTTPS; tên miền, TLS và reverse proxy để quyết sau (§3.3). Sơ đồ dưới thể hiện cấu hình triển khai đề xuất theo các ràng buộc đó; máy chủ web phục vụ tệp tĩnh và reverse proxy là **đề xuất**.

```mermaid
flowchart LR
  subgraph UserPC["«device» Máy tính người dùng"]
    BR["«execution environment» Trình duyệt<br/>iShare Web (SPA)"]
  end

  subgraph WebNode["«device» Máy chủ web (đề xuất)"]
    NGX["«execution environment» Nginx<br/>tệp tĩnh dist/ của Vite · reverse proxy /api · TLS"]
  end

  subgraph AppNode["«device» Máy chủ ứng dụng"]
    JVM["«execution environment» JVM Java 25<br/>«artifact» ishare-backend.jar<br/>Spring Boot, cổng 8080, 1 instance"]
  end

  subgraph DbNode["«device» Máy chủ cơ sở dữ liệu"]
    PG[("«execution environment» PostgreSQL 17<br/>pgvector · pg_trgm · unaccent<br/>cổng 5432")]
  end

  subgraph Cloud["«device» Dịch vụ đám mây bên ngoài"]
    OAI["OpenAI API"]
    CDN["Cloudinary CDN"]
    SMTP["Máy chủ SMTP"]
    GG["Google Identity"]
  end

  BR -- "HTTPS 443<br/>tải SPA" --> NGX
  BR -- "HTTPS 443<br/>REST /api/v1/** · SSE /api/v1/stream" --> NGX
  NGX -- "HTTP 8080<br/>chuyển tiếp /api" --> JVM
  JVM -- "JDBC / TCP 5432" --> PG
  JVM -- "HTTPS 443" --> OAI
  JVM -- "HTTPS 443 upload" --> CDN
  BR -. "HTTPS 443 tải ảnh, tài liệu" .-> CDN
  JVM -- "SMTP 587" --> SMTP
  JVM -- "HTTPS OAuth 2.0" --> GG
```

[![Sơ đồ triển khai iShare](diagrams/bao-cao-trien-khai.svg)](diagrams/bao-cao-trien-khai.svg)

| Nút | Thành phần chạy | Ghi chú |
|---|---|---|
| Máy tính người dùng | Trình duyệt chạy iShare Web | Chỉ hỗ trợ bản máy tính; mỗi tab mở một luồng SSE. |
| Máy chủ web (đề xuất) | Nginx phục vụ tệp tĩnh và chuyển tiếp `/api` | Kết thúc TLS; khi phát triển thay bằng Vite dev server `localhost:5173`. |
| Máy chủ ứng dụng | `ishare-backend.jar` trên JVM Java 25 | Một instance duy nhất, vì SSE, cache, giới hạn tần suất và job giữ trong bộ nhớ. |
| Máy chủ cơ sở dữ liệu | PostgreSQL 17 với `pgvector`, `pg_trgm`, `unaccent` | Extension phải cài trước khi tạo schema. |
| Dịch vụ đám mây | OpenAI, Cloudinary, SMTP, Google Identity | Chỉ backend gọi (trừ tải ảnh qua URL CDN); khi phát triển dùng Mailpit thay SMTP. |
