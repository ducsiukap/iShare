import { useSyncExternalStore } from 'react'

/**
 * Phiên đăng nhập (ARCH-001 §6.6, §7.3): access token chỉ nằm trong biến bộ nhớ của tab; refresh token là cookie
 * HttpOnly `ISHARE_RT` do backend đặt (`Path=/api/v1/auth`), trình duyệt tự gửi. Không lưu token vào localStorage.
 */

export type SystemRole = 'USER' | 'MODERATOR' | 'ADMIN'

/** Bước đăng ký còn thiếu (DEC-014): backend trả trong `nextStep`. */
export type OnboardingStep = 'VERIFY_EMAIL' | 'SETUP'

/** Người dùng của phiên — trường cụ thể chốt theo hợp đồng API của `POST /auth/login`. */
export interface SessionUser {
  id: number
  username: string | null
  displayName: string | null
  avatarUrl: string | null
  role: SystemRole
}

export interface AuthResponse {
  accessToken: string
  expiresAt: string
  user: SessionUser
  nextStep: OnboardingStep | null
}

export type SessionStatus = 'loading' | 'guest' | 'authenticated'

interface SessionState {
  status: SessionStatus
  user: SessionUser | null
  nextStep: OnboardingStep | null
}

const AUTH_BASE = '/api/v1/auth'
const REFRESH_LOCK = 'ishare-refresh'
const channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel('ishare-auth')

let accessToken: string | null = null
let state: SessionState = { status: 'loading', user: null, nextStep: null }
const listeners = new Set<() => void>()

function setState(next: SessionState) {
  state = next
  for (const listener of listeners) listener()
}

function applyAuth(res: AuthResponse) {
  accessToken = res.accessToken
  setState({ status: 'authenticated', user: res.user, nextStep: res.nextStep })
}

/** Xóa phiên ở tab này (không gọi backend). */
export function clearSession() {
  accessToken = null
  setState({ status: 'guest', user: null, nextStep: null })
}

/** Cập nhật thông tin người dùng sau khi sửa hồ sơ, thiết lập tài khoản… */
export function updateSessionUser(patch: Partial<SessionUser>, nextStep?: OnboardingStep | null) {
  if (!state.user) return
  setState({ ...state, user: { ...state.user, ...patch }, nextStep: nextStep === undefined ? state.nextStep : nextStep })
}

export function getToken(): string | null {
  return accessToken
}

async function postAuth(path: string, body?: unknown): Promise<Response> {
  return fetch(`${AUTH_BASE}${path}`, {
    method: 'POST',
    credentials: 'same-origin',
    headers: body === undefined ? { Accept: 'application/json' } : { Accept: 'application/json', 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

async function doRefresh(): Promise<boolean> {
  try {
    const res = await postAuth('/refresh')
    if (!res.ok) {
      clearSession()
      return false
    }
    applyAuth((await res.json()) as AuthResponse)
    return true
  } catch {
    return false
  }
}

let inflight: Promise<boolean> | null = null

/**
 * Refresh một lần cho cả tab (các request gặp TOKEN_EXPIRED cùng chờ một promise). Bọc trong
 * `navigator.locks` để hai tab không refresh cùng lúc bằng một cookie — backend sẽ hiểu là dùng lại token
 * và thu hồi cả phiên (§6.6 bước 4).
 */
export function refreshOnce(): Promise<boolean> {
  if (!inflight) {
    const run = () => doRefresh()
    inflight = (navigator.locks ? navigator.locks.request(REFRESH_LOCK, run) : run()).finally(() => {
      inflight = null
    })
  }
  return inflight
}

/** Mở app: lấy access token từ cookie refresh (nếu còn phiên). */
export async function bootstrapSession(): Promise<void> {
  const ok = await refreshOnce()
  if (!ok) clearSession()
}

/** Thông tin thiết bị gửi kèm khi đăng nhập (danh sách phiên trong Cài đặt). */
function deviceName(): string {
  return navigator.userAgent
}

export class AuthError extends Error {
  readonly status: number
  readonly code: string
  constructor(status: number, code: string) {
    super(code)
    this.status = status
    this.code = code
  }
}

async function authenticate(path: string, body: unknown): Promise<AuthResponse> {
  const res = await postAuth(path, body)
  if (!res.ok) {
    let code = `HTTP_${res.status}`
    try {
      const data = (await res.json()) as { code?: string }
      if (data.code) code = data.code
    } catch {
      // bỏ qua
    }
    throw new AuthError(res.status, code)
  }
  const data = (await res.json()) as AuthResponse
  applyAuth(data)
  return data
}

export function login(email: string, password: string): Promise<AuthResponse> {
  return authenticate('/login', { email, password, device: deviceName() })
}

/** Google Identity Services trả ID token; backend kiểm rồi phát token của iShare (DEC-010, §6.6). */
export function loginWithGoogle(idToken: string): Promise<AuthResponse> {
  return authenticate('/google', { idToken, device: deviceName() })
}

/** Dùng sau các luồng tự đăng nhập (đặt lại mật khẩu — DEC-016) khi backend đã trả `AuthResponse`. */
export function acceptAuthResponse(res: AuthResponse) {
  applyAuth(res)
}

export async function logout(): Promise<void> {
  try {
    await postAuth('/logout')
  } finally {
    clearSession()
    channel?.postMessage('logout')
  }
}

channel?.addEventListener('message', (event) => {
  if (event.data === 'logout') clearSession()
})

function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

export function getSession(): SessionState {
  return state
}

const ROLE_RANK: Record<SystemRole, number> = { USER: 0, MODERATOR: 1, ADMIN: 2 }

/** Vai trò `role` có đủ quyền `required` không (USER < MODERATOR < ADMIN — §6.7). */
export function hasRole(role: SystemRole | undefined, required: SystemRole): boolean {
  return role !== undefined && ROLE_RANK[role] >= ROLE_RANK[required]
}

export function useSession(): SessionState & { role: SystemRole | undefined } {
  const snapshot = useSyncExternalStore(subscribe, getSession)
  return { ...snapshot, role: snapshot.user?.role }
}
