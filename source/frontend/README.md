# iShare — Frontend

SPA React + TypeScript build bằng Vite. Thiết kế kiến trúc: ARCH-001 §6–7
(`.agents/.claude/system_analysis/output/architecture/ARCH-001-kien-truc-va-skeleton.md`); giao diện:
`docs/specs/design/handoff/` (UI-KIT.md, routes.md, css/).

## Chạy

Cần Node 20.19+ hoặc 22.12+ (Vite 8).

```sh
cd source/frontend
npm install
cp .env.example .env.local   # VITE_API_ORIGIN defaults to http://localhost:8080
npm run dev                  # http://localhost:5173; direct backend origin, no proxy
```

| Script | Việc |
|---|---|
| `npm run dev` | Dev server cổng 5173; HTTP/SSE gọi trực tiếp `VITE_API_ORIGIN`, backend CORS allowlist |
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
    ├── auth.ts            React session facade; see authCoordinator.ts for the single token owner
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


## User transport (T04 / ADR-003)

- `VITE_API_ORIGIN` is an HTTP(S) origin, default `http://localhost:8080`; paths/query/credentials are rejected in this setting. Configure the backend CORS allowlist for the actual FE origin. Requests use `credentials:omit`, Bearer access proofs and body refresh proofs. There is no API dev proxy or refresh cookie.
- Responses use `{code:number,message:string,data:unknown}`; HTTP status and code must match. `ApiError` exposes `status`, `data` and validated `errors[]`. Its message is display fallback, never a business discriminator. `TransportError.kind` is local only. Auth commands bypass automatic refresh; a protected 401 allows at most one same-epoch refresh/retry. Network/5xx and uncertain mutations are never automatically replayed by this transport.
- `ishare.auth.v1` is the sole token record: `{epoch,auth,pending?}`. Both tokens are stored there under the accepted ADR; every record writer uses the same `ishare-refresh` Web Lock. Web Locks and persistent storage are required; no unsafe BroadcastChannel-only locking fallback exists. Never log proofs or cache password inputs.
- `applyNewAuthIfGeneration`, `mergeIfEpoch` and `clearIfEpoch` are **asynchronous lock-owning operations**. Await them. Capture generation before starting login/reset/reactivation, and epoch before starting an owner snapshot request. New issuance creates an epoch, rotation preserves it. Do not add another token store or wrap these methods in the same lock.
- A durable `pending:refresh` is written before sending proof. Unknown results keep it across reloads and require explicit login, preventing consumed-proof replay. Bootstrap verifies `/me`; unavailable is distinct from guest. Malformed persisted content can be replaced by a successful explicit login, while inaccessible storage fails closed.
- Streams, responses and banner caches are epoch-scoped. App cache cancellation/removal and stream abort are independent cleanup callbacks. Discovery has no implemented browser history store yet; its eventual owner must register cleanup. Never call `localStorage.clear()` in production code.
- T04 provides transport/guards, not the remaining login/registration screens or backend `/me` endpoint (T07), popup OAuth (T09), or the complete logout proof fallback/history/server-SSE journey (T08). The legacy Google ID-token helper has been removed; future OAuth uses the approved popup contract.


## Email onboarding (T06)

T06 implements register, email verification and text-only account setup. Optional avatar remains T15 by the user's explicit scope choice. It also supplies the minimal GETme bootstrap previously scheduled for T07; credential login itself is not implemented yet.

- Registration requires explicit current-policy consent; drafts/passwords are kept in component/temporary memory while reading policy, never browser storage or query cache. Completion or auth cleanup clears the draft. Pending navigation invalidates only that request's captured generation, and delayed responses cannot restore auth.
- The verification email uses `/verify-email#token=...`; the fragment is removed before POST. The verification coordinator consumes/applies a proof once across StrictMode subscribers and does not automatically retry unknown results. Verification always installs a newly issued sid and routes according to the installed AccessView.
- `/me/verification` reads the current restricted actor's email and server-issued resend deadline. A known SENT/UNCONFIRMED receipt is held only as epoch-scoped non-token metadata; a reload without that receipt conservatively reports UNCONFIRMED. A failed proof can still load the current actor's status and permit a deliberate resend.
- The displayed cooldown is based on the server's nextResendAt and the browser clock; the backend is authoritative and enforces60 seconds even if the client clock is wrong. No automatic SMTP or mutation retry exists.
- Text setup preserves the sid and merges the server SessionSnapshot through the shared lock-owning coordinator. Forms reset across epochs. No fake avatar input/success or UTF16 bio counter is provided; the backend validates the saved155-grapheme limit. Live whitespace-count UX remains G11/T14.
- Existing-account login-based continuation, full logout and avatar still depend on T07/T08/T15. G16-approved current policy content must exist; no placeholder legal seed is shipped.

### T07 login and limited ban view

LoginPage uses the shared generation-bound login writer; no second token store. It handles numeric status plus typed method/reactivation/maintenance data and preserves input for correction. Return paths are canonicalized once after URLSearchParams decoding; remaining percent escapes, controls, backslashes, external authorities and auth loops reject. Only APP honors next; the guest guard uses the same router. Google OAuth is now implemented by T09; real-provider/browser acceptance remains pending.

BannedPage reads Administration's current-self `/me/ban`, resets by epoch, shows server-derived deadlines in Vietnam time, and offers authority recheck/local logout. Actual appeal submission and confirmed remote logout remain owner integration gates; no MyAppeals shortcut or fabricated success. Real-browser/theme/keyboard verification remains unavailable in this environment.

### T08 logout completion

Menu, Banned OK and policy refusal share logoutWithFeedback. The coordinator suspends matching epoch readers/stream and serializes under the existing refresh lock. JWT401 may try the captured refresh once, never `/refresh`. Only200/data:null confirms remote revoke. Local auth/history/cache/stream cleanup is independent; storage failure still leaves guest memory and reports partial failure. Scoped terminating messages protect matching tabs even when the durable marker write fails. A new epoch is preserved.

Manual retry credentials live only in coordinator memory, expire automatically and are discarded on new login/dismiss/unmount/reload. Confirmed remote revoke plus failed local deletion retries only local cleanup. AppRoot's accessible feedback survives gate unmount. No Web Locks means fail-closed coordination plus local guest/failed feedback, not an unsafe durable cross-tab mutation.

Discovery owns `ishare.search-history.v1` and its tested 10-entry store/clear hook; future Search UI must reuse it. Logout does not touch theme/locale. The frontend checker adds a documented history-storage warning allowed by FR-M06; the existing2 import errors/2 auth-storage warnings remain. Physical-browser verification is unavailable; automated evidence is recorded in T08 handoff.

### T09 Google popup and explicit signup consent

Login and Register share GoogleAuthControl. Popup validation requires exact backend origin, source Window, requestId and full typed outcome. Attempt/continuation TTL5min, popup timeout120s, no auto command/provider retry. The opener keeps its proof only in memory, puts only a hash challenge in the start URL and sends signup proof as X-OAuth-Proof with credentials:omit. The transient backend cookie is OAuth correlation, not session auth. Current-policy signup consent starts unchecked and resets after409; cancel/late responses respect the same generation-bound auth writer.

Configure VITE_API_ORIGIN to the same backend origin as the exact Google callback. Read policy in the separate noopener tab; never persist a continuation/proof or send raw Google ID tokens from the frontend. Authoritative Gmail/Workspace signup/linking is the approved scope; other unlinked addresses use email auth. Manual live Google popup/cookie/theme/keyboard acceptance and T10 email delivery are not claimed by simulated tests. See T09-HANDOFF.md.

### T10 password settings

Settings reads the exact backend password-settings projection. Google-only accounts have no password form. The PUT preserves raw password input, disables automatic replay, retains drafts on failed/unknown results, and clears only on same-epoch/generation confirmed success. Passwords remain in component memory. No session replacement or revocation occurs. Physical-browser acceptance remains unverified in this turn.


## T20 integrated User acceptance (2026-12-11)

Current readiness, exact automated results and remaining owner/live-browser gates: [T20 handoff](../../.agents/.gpt/coding/output/plans/2026-12-07-user/T20-HANDOFF.md). T13 profile header is implemented; dependent Post/Group/Interaction/Chat actions and T17 readers remain partial. Component/jsdom tests do not certify physical popup, keyboard, light/dark or multi-tab behavior.

Use `VITE_API_ORIGIN` for the backend origin (no `/api/v1` suffix); `shared/apiOrigin.ts` adds the canonical API prefix. Google popup callback origin must match the configured backend origin. Never place backend provider secrets in Vite variables.
