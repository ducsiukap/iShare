import { afterEach, describe, expect, it, vi } from 'vitest'
import { ApiError, apiFetch, buildUrl, checkUpload, onGlobalError } from './api'

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

afterEach(() => vi.restoreAllMocks())

describe('api', () => {
  it('ghép đường dẫn /api/v1 và query, bỏ giá trị rỗng', () => {
    expect(buildUrl('/feed', { tab: 'newest', cursor: null, q: '' })).toBe('/api/v1/feed?tab=newest')
    expect(buildUrl('/search', { tag: ['a', 'b'] })).toBe('/api/v1/search?tag=a&tag=b')
  })

  it('đổi problem+json thành ApiError (code, errors, thuộc tính thêm)', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(
      json(400, { status: 400, code: 'VALIDATION_FAILED', detail: 'x', errors: [{ field: 'title', message: 'Dài quá' }] }),
    )
    const error = await apiFetch('/posts', { method: 'POST', body: {} }).catch((e: unknown) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).code).toBe('VALIDATION_FAILED')
    expect((error as ApiError).errors[0].field).toBe('title')
  })

  it('báo mã toàn cục cho AppGate', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(json(429, { code: 'RATE_LIMITED', retryAfterSeconds: 30 }))
    const seen: ApiError[] = []
    const off = onGlobalError((e) => seen.push(e))
    await apiFetch('/search').catch(() => undefined)
    off()
    expect(seen.map((e) => e.code)).toEqual(['RATE_LIMITED'])
    expect(seen[0].extra.retryAfterSeconds).toBe(30)
  })

  it('TOKEN_EXPIRED: refresh một lần rồi gửi lại', async () => {
    const fetchMock = vi
      .spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(json(401, { code: 'TOKEN_EXPIRED' }))
      .mockResolvedValueOnce(json(200, { accessToken: 't2', expiresAt: '2026-12-01T00:00:00Z', user: { id: 1, role: 'USER' }, nextStep: null }))
      .mockResolvedValueOnce(json(200, { ok: true }))
    const data = await apiFetch<{ ok: boolean }>('/me')
    expect(data.ok).toBe(true)
    expect(fetchMock.mock.calls[1][0]).toBe('/api/v1/auth/refresh')
    const init = fetchMock.mock.calls[2][1] as RequestInit
    expect((init.headers as Record<string, string>).Authorization).toBe('Bearer t2')
  })

  it('kiểm loại và dung lượng tệp trước khi tải lên', () => {
    expect(checkUpload(new File(['x'], 'a.gif', { type: 'image/gif' }), ['image'])).toBe('FILE_TYPE_NOT_ALLOWED')
    expect(checkUpload(new File(['x'], 'a.png', { type: 'image/png' }), ['image'])).toBeNull()
  })
})
