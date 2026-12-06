# iShare — Frontend

SPA React + TypeScript build bằng Vite. Thiết kế kiến trúc: ARCH-001 §6–7
(`.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md`); giao diện:
`docs/specs/design/handoff/` (UI-KIT.md, routes.md, css/).

## Chạy

Cần Node 20.19+ hoặc 22.12+ (Vite 8).

```sh
cd source/frontend
npm install
cp .env.example .env.local   # điền VITE_GOOGLE_CLIENT_ID khi làm đăng nhập Google
npm run dev                  # http://localhost:5173, proxy /api → http://localhost:8080
```

| Script | Việc |
|---|---|
| `npm run dev` | Dev server cổng 5173; `/api/**` chuyển sang backend 8080 (cùng origin, chạy được SSE và cookie refresh) |
| `npm run build` | `tsc -b && vite build` → `dist/` |
| `npm run lint` | oxlint |
| `npm test` | Vitest (jsdom): hàm nền `shared/` + dựng thử app và UI Kit |
| `npm run preview` | Xem bản build |
| `npm run sync:design` | Chép `tokens.vars.css`, `components.css`, `fonts/` từ `docs/specs/design/handoff/css/` vào `src/shared/styles/` |

## Cấu trúc

```text
src/
├── main.tsx          nạp CSS (token → component → app), i18n; render <App/>
├── app/              khung ứng dụng: router, layout (user / console / center), RequireAuth, AppGate, trang lỗi
├── features/         mỗi module backend một thư mục (xem features/README.md)
└── shared/
    ├── api.ts             apiFetch, ApiError, apiUpload — nơi duy nhất (cùng các features/*/api.ts) gọi API
    ├── auth.ts            phiên: access token trong bộ nhớ, refresh cookie, navigator.locks
    ├── sse.ts             luồng /api/v1/stream đọc bằng fetch, useSseEvent
    ├── i18n.ts, vi.json   chữ giao diện theo khóa (DEC-128)
    ├── format.ts          ngày giờ theo Asia/Ho_Chi_Minh (DEC-127), cx(), dung lượng tệp
    ├── theme.ts           theme sáng/tối, lưu localStorage
    ├── editor/            bộ extension Tiptap cho bài (DEC-029) và bình luận (DEC-039)
    ├── ui/                69 component của UI-KIT.md (+ icons.ts sinh tự động)
    └── styles/            tokens.vars.css, components.css, fonts/ (không sửa tay), app.css
```

## Quy ước chính

- Không Tailwind, không thư viện UI có sẵn giao diện (DD-UI-45). Component render đúng class `is-*` của UI-KIT;
  CSS riêng chỉ dùng `var(--…)`.
- Mọi chữ hiển thị đi qua `t('…')`; không viết chữ tiếng Việt trực tiếp trong TSX.
- Ngày giờ hiển thị bằng hàm trong `shared/format.ts`, không tự gọi `toLocaleString`.
- Theme: `data-theme` trên `<html>`; script trong `index.html` đặt trước lần vẽ đầu; đổi bằng `useTheme()`.

## UI Kit

- Component trong `src/shared/ui/` (UI-KIT.md §4): chỉ nhận props, không gọi API, render đúng class `is-*` của
  `components.css`. Lớp nổi (Dialog, Drawer, Menu, Popover, Tooltip, Toast, Tabs) dùng Base UI — thư viện headless chỉ
  lo bàn phím, focus, ARIA; giao diện vẫn từ class `is-*`.
- Xem mọi component ở hai theme: chạy `npm run dev` rồi mở `http://localhost:5173/__kit` (chỉ có khi dev). So với
  `preview.html` trong `docs/resources/design/canvas/design-system/project/components/`.
- Icon: `<Icon name="…" />`, danh sách trong `src/shared/ui/icons.ts` (sinh bởi `npm run sync:design`).
- Nội dung bài/bình luận: JSON của Tiptap; hiển thị bằng `<RichText>` / `<PostBody>`, soạn bằng `useRichEditor`,
  `EditorToolbar`, `CommentComposer`.

## Trang

Mọi đường dẫn của `routes.md` đã có trang tạm (`PlaceholderPage`) trong `features/<feature>/pages/`, khai báo ở
`features/<feature>/routes.tsx` kèm guard (public, guest, auth, MODERATOR, ADMIN). Khi làm một màn hình, thay nội dung
tệp trang đó; đường dẫn và guard giữ nguyên.
