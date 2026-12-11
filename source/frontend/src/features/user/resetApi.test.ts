import { afterEach, expect, it, vi } from 'vitest'
import { resetPassword, requestPasswordReset } from './api'
afterEach(() => vi.restoreAllMocks())
it('uses the ResetView.auth contract and never attaches proof to URL, cookies or bearer', async () => {
  const auth = { access: { destination: 'BANNED' } }
  const fetch = vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify({ code: 200, message: 'ok', data: { auth } }), { status: 200 }))
  const token = 'A'.repeat(43)
  expect(await resetPassword(token, ' raw 😀 pass ', ' raw 😀 pass ')).toEqual(auth)
  const [url, options] = fetch.mock.calls[0]
  expect(String(url)).toMatch(/\/auth\/password\/reset$/); expect(String(url)).not.toContain(token)
  expect(options?.credentials).toBe('omit'); expect((options?.headers as Record<string, string> | undefined)?.Authorization).toBeUndefined()
  expect(JSON.parse(String(options?.body))).toMatchObject({ token, newPassword: ' raw 😀 pass ' })
})
it('does not retry a failed forgot request', async () => {
  const fetch = vi.spyOn(globalThis, 'fetch').mockRejectedValue(new TypeError('network'))
  await expect(requestPasswordReset('member@example.test')).rejects.toThrow()
  expect(fetch).toHaveBeenCalledTimes(1)
})
