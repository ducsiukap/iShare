import { describe, expect, it, vi } from 'vitest'
import { createVerificationFlow, captureVerificationProof } from './verificationFlow'

describe('verification attempt', () => {
  it('consumes and installs once for StrictMode subscribers with the original generation', async () => {
    const request = vi.fn().mockResolvedValue({ accessToken: 'fixture' }), install = vi.fn().mockResolvedValue(true)
    let generation = 7
    const flow = createVerificationFlow({ request, install, capture: () => generation })
    const first = flow.consume('proof')
    generation = 8
    const second = flow.consume('proof')
    expect(await first).toBe(true)
    expect(await second).toBe(true)
    expect(request).toHaveBeenCalledTimes(1)
    expect(install).toHaveBeenCalledWith({ accessToken: 'fixture' }, 7)
  })
  it('never automatically replays a proof after an unknown result', async () => {
    const request = vi.fn().mockRejectedValue(new TypeError('offline')), install = vi.fn()
    const flow = createVerificationFlow({ request, install, capture: () => 1 })
    await expect(flow.consume('proof-two')).rejects.toThrow()
    await expect(flow.consume('proof-two')).rejects.toThrow()
    expect(request).toHaveBeenCalledTimes(1)
    expect(install).not.toHaveBeenCalled()
  })
  it('removes the secret URL before consumption and preserves the same entry across repeated reads', () => {
    const raw = 'a'.repeat(43), replace = vi.fn()
    expect(captureVerificationProof('entry-one', `http://localhost:5173/verify-email#token=${raw}`, replace)).toBe(raw)
    expect(replace).toHaveBeenCalledWith('/verify-email')
    expect(captureVerificationProof('entry-one', 'http://localhost:5173/verify-email', replace)).toBe(raw)
    expect(captureVerificationProof('entry-two', 'http://localhost:5173/verify-email', replace)).toBeNull()
  })
})
