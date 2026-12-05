import { getToken, refreshOnce } from './auth'

/**
 * Một cửa gọi backend (ARCH-001 §6, §7.3): tiền tố `/api/v1`, gắn `Authorization: Bearer`, đổi lỗi
 * `application/problem+json` (RFC 9457) thành `ApiError`. Gặp `TOKEN_EXPIRED` thì refresh một lần rồi gửi lại.
 * Mã lỗi toàn cục (§6.5) được báo cho `AppGate` qua `onGlobalError`.
 * Chỉ tệp này và các `features/<feature>/api.ts` được gọi API.
 */
export const API_BASE = '/api/v1'

export interface FieldError {
  field: string
  message: string
}

export class ApiError extends Error {
  readonly status: number
  /** Khóa chính frontend dựa vào; chữ hiển thị lấy từ i18n `errors.<code>`. */
  readonly code: string
  readonly detail: string | null
  readonly errors: FieldError[]
  /** Thuộc tính thêm tùy mã: `retryAfterSeconds`, `maxBytes`, `step`, `allowedTypes`… */
  readonly extra: Record<string, unknown>

  constructor(status: number, code: string, detail: string | null, errors: FieldError[] = [], extra: Record<string, unknown> = {}) {
    super(detail ?? code)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.detail = detail
    this.errors = errors
    this.extra = extra
  }
}

/** Mã do `AppGate` xử lý tập trung (ARCH-001 §6.5). */
export const GLOBAL_ERROR_CODES = [
  'UNAUTHENTICATED',
  'ACCOUNT_BANNED',
  'ONBOARDING_REQUIRED',
  'POLICY_CONSENT_REQUIRED',
  'FEATURE_DISABLED',
  'MAINTENANCE',
  'RATE_LIMITED',
] as const
export type GlobalErrorCode = (typeof GLOBAL_ERROR_CODES)[number]

type GlobalErrorListener = (error: ApiError) => void
const globalListeners = new Set<GlobalErrorListener>()

/** Đăng ký nghe lỗi toàn cục; trả về hàm hủy. */
export function onGlobalError(listener: GlobalErrorListener): () => void {
  globalListeners.add(listener)
  return () => globalListeners.delete(listener)
}

function emitGlobal(error: ApiError) {
  if ((GLOBAL_ERROR_CODES as readonly string[]).includes(error.code)) {
    for (const listener of globalListeners) listener(error)
  }
}

export type QueryValue = string | number | boolean | null | undefined
export type Query = Record<string, QueryValue | QueryValue[]>

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  query?: Query
  /** Đối tượng → JSON; `FormData` → multipart. */
  body?: unknown
  signal?: AbortSignal
}

export function buildUrl(path: string, query?: Query): string {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query ?? {})) {
    const values = Array.isArray(value) ? value : [value]
    for (const v of values) if (v !== undefined && v !== null && v !== '') params.append(key, String(v))
  }
  const qs = params.toString()
  return `${API_BASE}${path}${qs ? `?${qs}` : ''}`
}

async function toApiError(res: Response): Promise<ApiError> {
  let data: Record<string, unknown> = {}
  try {
    data = (await res.json()) as Record<string, unknown>
  } catch {
    // Không phải JSON (proxy lỗi, máy chủ tắt…)
  }
  const { code, detail, errors, type: _t, title: _ti, status: _s, instance: _i, ...extra } = data
  return new ApiError(
    res.status,
    typeof code === 'string' ? code : `HTTP_${res.status}`,
    typeof detail === 'string' ? detail : null,
    Array.isArray(errors) ? (errors as FieldError[]) : [],
    extra,
  )
}

async function send(path: string, options: RequestOptions): Promise<Response> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  const token = getToken()
  if (token) headers.Authorization = `Bearer ${token}`
  let body: BodyInit | undefined
  if (options.body instanceof FormData) body = options.body
  else if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json'
    body = JSON.stringify(options.body)
  }
  try {
    return await fetch(buildUrl(path, options.query), {
      method: options.method ?? 'GET',
      headers,
      body,
      signal: options.signal,
      credentials: 'same-origin',
    })
  } catch (cause) {
    if (cause instanceof DOMException && cause.name === 'AbortError') throw cause
    throw new ApiError(0, 'NETWORK_ERROR', null)
  }
}

/** Gọi API, trả về body JSON (hoặc `undefined` khi 204). Ném `ApiError` khi lỗi. */
export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  let res = await send(path, options)
  if (res.status === 401) {
    const error = await toApiError(res)
    if (error.code !== 'TOKEN_EXPIRED') {
      emitGlobal(error)
      throw error
    }
    const refreshed = await refreshOnce()
    if (!refreshed) {
      const unauthenticated = new ApiError(401, 'UNAUTHENTICATED', null)
      emitGlobal(unauthenticated)
      throw unauthenticated
    }
    res = await send(path, options)
  }
  if (!res.ok) {
    const error = await toApiError(res)
    emitGlobal(error)
    throw error
  }
  if (res.status === 204) return undefined as T
  const text = await res.text()
  return (text ? JSON.parse(text) : undefined) as T
}

/** Loại tệp và dung lượng được phép (ARCH-001 §6.8). */
export const UPLOAD_LIMITS = {
  image: { types: ['image/jpeg', 'image/png', 'image/webp'], maxBytes: 5 * 1024 * 1024 },
  document: {
    types: [
      'application/pdf',
      'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
      'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
      'application/vnd.openxmlformats-officedocument.presentationml.presentation',
    ],
    maxBytes: 20 * 1024 * 1024,
  },
} as const

export type UploadKind = keyof typeof UPLOAD_LIMITS

/** Kiểm loại và dung lượng trước khi gửi (backend vẫn kiểm lại). Trả mã lỗi hoặc null. */
export function checkUpload(file: File, kinds: UploadKind[]): 'FILE_TYPE_NOT_ALLOWED' | 'FILE_TOO_LARGE' | null {
  const kind = kinds.find((k) => (UPLOAD_LIMITS[k].types as readonly string[]).includes(file.type))
  if (!kind) return 'FILE_TYPE_NOT_ALLOWED'
  if (file.size > UPLOAD_LIMITS[kind].maxBytes) return 'FILE_TOO_LARGE'
  return null
}

/** Tải một tệp (multipart, một tệp mỗi request — §6.8); kiểm trước loại và dung lượng. */
export async function apiUpload<T>(
  path: string,
  file: File,
  kinds: UploadKind[],
  options: { method?: 'POST' | 'PUT'; field?: string; signal?: AbortSignal } = {},
): Promise<T> {
  const problem = checkUpload(file, kinds)
  if (problem) throw new ApiError(400, problem, null)
  const form = new FormData()
  form.append(options.field ?? 'file', file)
  return apiFetch<T>(path, { method: options.method ?? 'POST', body: form, signal: options.signal })
}

/** Trang theo cursor (cuộn vô hạn — §6.4). */
export interface CursorPage<T> {
  items: T[]
  nextCursor: string | null
}

/** Trang theo số (bảng quản trị — §6.4). */
export interface PagedResult<T> {
  items: T[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}
