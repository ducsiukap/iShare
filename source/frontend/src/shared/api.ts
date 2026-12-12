import { authCoordinator } from './authCoordinator'
import { API_BASE } from './apiOrigin'
export { API_BASE } from './apiOrigin'

export interface FieldError { field: string; message: string }
const object = (value: unknown): value is Record<string, unknown> => value !== null && typeof value === 'object' && !Array.isArray(value)
export class ApiError extends Error {
  readonly status: number
  readonly data: unknown
  readonly errors: FieldError[]
  constructor(status: number, message: string, data: unknown) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.data = data
    this.errors = object(data) && Array.isArray(data.errors) ? data.errors.filter((v): v is FieldError =>
      object(v) && typeof v.field === 'string' && typeof v.message === 'string') : []
  }
}
export class TransportError extends Error {
  readonly kind: string
  constructor(kind: string) { super(kind); this.name = 'TransportError'; this.kind = kind }
}
export const invalidEnvelope = () => new TransportError('INVALID_ENVELOPE')
export type QueryValue = string | number | boolean | null | undefined
export type Query = Record<string, QueryValue | QueryValue[]>
export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  query?: Query
  body?: unknown
  signal?: AbortSignal
  auth?: 'session' | 'none'
  refresh?: 'never'
  /** Màn hình tự hiện lỗi này: trả true để app-wide handler (toast chung) bỏ qua. Xử lý 401 và phiên không đổi. */
  handles?: (error: ApiError) => boolean
}
export interface RawOptions extends RequestOptions { token?: string; expectedStatus?: number; oauthProof?: string }
const globalListeners = new Set<(error: ApiError) => void>()
export function onGlobalError(listener: (error: ApiError) => void) {
  globalListeners.add(listener)
  return () => { globalListeners.delete(listener) }
}
function emitGlobal(error: ApiError) {
  if ([401, 403, 409, 429, 503].includes(error.status)) for (const fn of globalListeners) fn(error)
}
export function buildUrl(path: string, query?: Query): string {
  // Reject authority/path escapes before attaching any proof.
  if (!/^\/(?!\/)[^?#\\]*$/.test(path) || path.split('/').some((segment) => {
    try { const v = decodeURIComponent(segment); return v === '.' || v === '..' || /[\\/]/.test(v) } catch { return true }
  })) throw new TransportError('INVALID_API_PATH')
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(query ?? {})) {
    for (const v of Array.isArray(value) ? value : [value]) if (v !== undefined && v !== null && v !== '') params.append(key, String(v))
  }
  return `${API_BASE}${path}${params.size ? `?${params}` : ''}`
}
/** Low-level transport: no ambient auth, refresh, global navigation or mutation retries. */
export async function rawRequest<T>(path: string, options: RawOptions = {}): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (options.token) headers.Authorization = `Bearer ${options.token}`
  if (options.oauthProof) headers['X-OAuth-Proof'] = options.oauthProof
  let body: BodyInit | undefined
  if (options.body instanceof FormData) body = options.body
  else if (options.body !== undefined) { headers['Content-Type'] = 'application/json'; body = JSON.stringify(options.body) }
  const url = buildUrl(path, options.query)
  let response: Response
  try {
    response = await fetch(url, { method: options.method ?? 'GET', headers, body, signal: options.signal, credentials: 'omit', cache: 'no-store', redirect: 'error' })
  } catch (cause) {
    if (options.signal?.aborted || (cause instanceof DOMException && cause.name === 'AbortError')) throw cause
    throw new TransportError('NETWORK_ERROR')
  }
  if (response.ok && options.expectedStatus !== undefined && response.status !== options.expectedStatus) throw invalidEnvelope()
  if (response.status === 204 && response.ok) return undefined as T
  let envelope: unknown
  try { envelope = await response.json() } catch { throw invalidEnvelope() }
  if (!object(envelope) || envelope.code !== response.status || typeof envelope.message !== 'string' || !Object.hasOwn(envelope, 'data')) throw invalidEnvelope()
  if (!response.ok) throw new ApiError(response.status, envelope.message, envelope.data)
  return envelope.data as T
}
/** Only explicit pre-controller 401 is eligible for one same-epoch authenticated retry. */
export async function apiFetch<T>(path: string, options: RequestOptions = {}): Promise<T> {
  authCoordinator.receiveStorage()
  const epoch = authCoordinator.getSession().epoch
  const token = options.auth === 'none' ? null : authCoordinator.getToken()
  const command = path === '/auth' || path.startsWith('/auth/')
  const currentResult = (value: T) => {
    authCoordinator.receiveStorage()
    if (token && (authCoordinator.getSession().epoch !== epoch || authCoordinator.getSession().status !== 'ready')) throw new TransportError('SESSION_SUPERSEDED')
    return value
  }
  try {
    try { return currentResult(await rawRequest<T>(path, { ...options, token: token ?? undefined })) }
    catch (error) {
      if (!(error instanceof ApiError) || error.status !== 401 || !token || !epoch || command || options.refresh === 'never') throw error
      if (authCoordinator.getSession().epoch !== epoch) throw new TransportError('SESSION_SUPERSEDED')
      // A late 401 may arrive after another request already refreshed this token.
      const changed = authCoordinator.getToken() !== token && authCoordinator.getToken() !== null
      if (!changed && !(await authCoordinator.refreshOnce())) {
        if (authCoordinator.getSession().status === 'unavailable') throw new TransportError('AUTH_UNAVAILABLE')
        throw error
      }
      if (options.signal?.aborted) throw options.signal.reason
      if (authCoordinator.getSession().epoch !== epoch) throw new TransportError('SESSION_SUPERSEDED')
      return currentResult(await rawRequest<T>(path, { ...options, token: authCoordinator.getToken() ?? undefined }))
    }
  } catch (error) {
    // Failed commands and stale account responses must not redirect a newer login.
    if (error instanceof ApiError && !command && options.auth !== 'none' && authCoordinator.getSession().epoch === epoch) {
      if (error.status === 401 && epoch) await authCoordinator.clearIfEpoch(epoch)
      if (!options.handles?.(error)) emitGlobal(error)
    }
    throw error
  }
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
  if (problem) throw new TransportError(problem)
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
