# Luật code frontend

[Vietnamese Doc] — Tóm tắt ARCH-001 §7, UI-KIT §3 và cách base đã dựng. Khi ARCH đổi, ARCH thắng; báo người dùng để
cập nhật tệp này.

## 1. Cấu trúc

```text
src/
├── app/        khung: router, layout, RequireAuth, AppGate, trang lỗi — feature không sửa trừ khi cần ghép
├── features/<feature>/
│   ├── pages/        một tệp = một màn hình có đường dẫn: <Tên>Page.tsx, export default
│   ├── components/   hộp thoại, ngăn, khối giao diện của feature: <Tên>Dialog, <Tên>Drawer, <Tên>…
│   ├── api.ts        hàm gọi HTTP + hook React Query — NƠI DUY NHẤT gọi API của feature
│   ├── types.ts      kiểu nhận/gửi với backend (bám record DTO)
│   └── routes.tsx    đường dẫn + guard (đã có sẵn — chỉ sửa khi routes.md đổi)
└── shared/     api, auth, sse, i18n, format, theme, editor, ui, styles — không có nghiệp vụ
```

**Luật import (3 luật, `check_frontend.py` kiểm):**
1. `shared/` không import `features/` hay `app/`.
2. Không gọi `fetch` ngoài `shared/api.ts`, `shared/auth.ts`, `shared/sse.ts` và các `features/*/api.ts`.
3. Feature được import `components/` và hook trong `api.ts` của feature khác khi cần ghép trang (ví dụ
   `interaction.FollowButton` trong hồ sơ); **không** import `pages/` của feature khác.

Trang phía người dùng bọc nội dung bằng `UserPage` (`@/app/layouts/UserPage`, variant `two` | `three` | `chat` đúng cột
"Khung" của `routes.md`). Trang khu kiểm duyệt dùng `PageLayout variant="admin" | "admin3"`. Trang giữa màn hình (đăng
nhập…) chỉ render khối `is-card` — `CenterLayout` đã bọc `PageLayout center`.

## 2. Gọi API (`api.ts`)

```ts
// types.ts
export interface PostSummary { id: number; title: string; /* … đúng record backend */ }

// api.ts
import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch, type CursorPage } from '@/shared/api'

export const postKeys = {
  all: ['post'] as const,
  detail: (id: number) => ['post', 'detail', id] as const,
}

export function getPost(id: number) {
  return apiFetch<PostDetail>(`/posts/${id}`)
}
export function usePost(id: number) {
  return useQuery({ queryKey: postKeys.detail(id), queryFn: () => getPost(id) })
}
export function useUpvotePostMutation(id: number) {
  const qc = useQueryClient()
  return useMutation({
    mutationFn: (on: boolean) => apiFetch<void>(`/posts/${id}/upvote`, { method: on ? 'PUT' : 'DELETE' }),
    onSuccess: () => qc.invalidateQueries({ queryKey: postKeys.detail(id) }),
  })
}
```

- Đường dẫn bỏ tiền tố `/api/v1` (apiFetch tự thêm). Tên hàm và đường dẫn theo bảng §7.5 của ARCH; lệch thì ghi lý do.
- Query key `['<feature>', '<loại>', ...tham số]`; mutation xong làm mới đúng key liên quan (hoặc `setQueryData`).
- Cuộn vô hạn: `useInfiniteQuery` với `CursorPage<T>` (`nextCursor`); bảng quản trị: `PagedResult<T>` + `Pagination`.
- Upload: `apiUpload(path, file, ['image'] | ['document'])` — một tệp mỗi request.
- Kiểu liệt kê là chuỗi đúng CD-SYS; chữ hiển thị qua `tEnum('<Kiểu>', value)` (khóa `enums.<Kiểu>.<GIÁ_TRỊ>`).
- Thời điểm là chuỗi ISO UTC; hiển thị bằng `formatDateTime` / `formatDate` / `formatRelative` của `shared/format`.
- Nội dung bài/bình luận: chuỗi JSON Tiptap trong trường `content` → `parseContent` / `serializeContent`.
- SSE: `useSseEvent('<tên>', handler)` trong trang/thành phần; handler cập nhật cache (`setQueryData`) hoặc làm mới.

## 3. Lỗi, tải, trống

| Tình huống | Cách làm |
|---|---|
| Lỗi toàn cục (UNAUTHENTICATED, ACCOUNT_BANNED, MAINTENANCE, RATE_LIMITED…) | Không xử lý trong trang — `AppGate` lo |
| Lỗi ô nhập (`VALIDATION_FAILED`) | `error.errors[]` → `error` của từng `TextField`/`TextArea` theo `field`; giữ dữ liệu đã nhập |
| Lỗi nghiệp vụ (mã riêng module) | `t('errors.<CODE>')` trong `InlineAlert` (trong trang) hoặc `showToast({ tone: 'danger' })` (sau thao tác) |
| Tài nguyên chính không có / không được xem (404) | `ErrorPage kind="not-found"` (`@/app/pages/ErrorPage`) |
| Đang tải | `Skeleton` / `SkeletonPostList`; nút đang gửi dùng `busy` |
| Danh sách rỗng | `EmptyState` với chữ đúng SC |
| Thành công sau thao tác | `showToast({ message })` khi SC có; không tự thêm toast SC không có |

Kiểm `error instanceof ApiError` rồi đọc `error.code`. Chữ hiển thị lấy từ i18n, `detail` của backend chỉ để dự phòng.

## 4. Giao diện

- Chỉ dùng component của `@/shared/ui` (xem `index.ts`) và đúng props trong UI-KIT. Biến thể là chuỗi trùng hậu tố
  class (`variant="primary"` → `is-btn--primary`).
- Bố cục riêng của một trang (lưới hai cột trong form…): ưu tiên class tiện ích có sẵn (`is-row`, `is-col`, `is-grid2`,
  `is-grid3`, `is-card`, `is-feed`…). Thiếu thì thêm class `app-<feature>-…` vào `src/shared/styles/app.css`, **chỉ dùng
  `var(--…)`** (khoảng cách `--space-*`, kích thước `--size` token…). Không viết mã màu, cỡ chữ, bóng, bo góc cứng;
  không dùng `style={{ … }}` cho màu/khoảng cách.
- Icon: `<Icon name="…" />` với tên có trong `icons.ts`; không dùng emoji làm icon.
- Mỗi trang đúng một `h1` (PageHeader `level="page"` hoặc `PostBody`); cấp tiêu đề con theo ngữ cảnh (QF-17).
- Theme: không viết CSS riêng cho từng theme — token đã đổi theo `data-theme`.

## 5. Chữ giao diện (i18n)

- Mọi chữ hiển thị đi qua `t('…')` (`useTranslation`). Khóa của feature đặt dưới `<feature>.*` trong `vi.json`, ví dụ
  `post.editor.title`, `user.login.submit`. Mã lỗi: `errors.<CODE>`. Kiểu liệt kê: `enums.<Kiểu>.<GIÁ_TRỊ>`.
- Câu chữ lấy **nguyên văn** từ artboard / SC / FR. Không tự viết câu mới; câu nào nguồn không có thì hỏi ở cổng.
- Sau khi làm xong một trang, gỡ khóa `screens.<SCR>` chỉ khi không còn dùng (trang tạm dùng nó).

## 6. Form

- State thường (`useState`), không thêm thư viện form. Kiểm trước những gì FR quy định (bắt buộc, độ dài, định dạng)
  để báo sớm; backend vẫn kiểm lại.
- Nhãn luôn hiện; lỗi dưới ô; nút gửi `busy` khi đang gửi; Enter trong form gửi bằng `<form onSubmit>` + nút `type="submit"`.

## 7. Phân quyền

- Guard theo trang đã khai báo trong `routes.tsx` (public / guest / auth / MODERATOR / ADMIN).
- Quyền theo dữ liệu (tác giả, Owner nhóm, Admin nhóm chat…) kiểm trong trang theo dữ liệu từ API (ẩn nút, hoặc
  `ErrorPage kind="forbidden"`); backend vẫn là nơi chặn thật.
- Đọc người dùng hiện tại bằng `useSession()` (`user`, `role`, `status`); `hasRole(role, 'MODERATOR')`.

## 8. Kiểm thử

- Mỗi đợt: `npm test` phải qua. Viết Vitest cho logic không hiển thị (hàm biến đổi dữ liệu, hook có nhánh, tính toán
  mốc thời gian) đặt cạnh tệp `*.test.ts`. Không đòi test cho component chỉ hiển thị (COMMON-RULES Rule 6 — ngoại lệ
  frontend).
- `src/app/smoke.test.tsx` dựng thử app và `/__kit`; nếu đợt đổi khung app thì giữ cho nó qua.

## 9. Git

- Làm trên nhánh frontend; commit cuối mỗi đợt sau khi người dùng nghiệm thu: `[coding] <Feature>: <việc>` (Rule 9),
  không có `Co-Authored-By` hay chữ ký agent (Rule 11).
