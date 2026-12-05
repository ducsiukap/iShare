# features/

Mỗi module backend một thư mục (ARCH-001 §7.1, ADR-001): `user`, `topic`, `post`, `interaction`, `group`, `chat`,
`administration`, `discovery`, `statistics`, `notification`. Trong một feature chỉ có 5 loại tệp:

| Tệp | Chứa gì |
|---|---|
| `pages/` | Một tệp = một màn hình có đường dẫn (`<Tên>Page.tsx`) |
| `components/` | Hộp thoại, ngăn, khối giao diện dùng trong trang |
| `api.ts` | Hàm gọi HTTP + hook React Query — nơi duy nhất gọi API của feature |
| `types.ts` | Kiểu dữ liệu nhận/gửi với backend |
| `routes.tsx` | Khai báo đường dẫn của feature |

Luật import: `shared/` không import `features/` hay `app/`; không gọi `fetch` ngoài `shared/api.ts` và các `api.ts`;
feature được dùng `components/` và hook của feature khác, không import `pages/` của feature khác.
