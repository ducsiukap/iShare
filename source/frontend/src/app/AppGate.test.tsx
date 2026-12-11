import { act, cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router'
import { apiFetch } from '@/shared/api'
import { bootstrapSession } from '@/shared/auth'
import { AppGate } from './AppGate'

afterEach(() => { cleanup(); vi.restoreAllMocks(); localStorage.clear() })
it('handles typed maintenance and recovers after a successful authority recheck', async () => {
  localStorage.clear()
  await bootstrapSession()
  render(<MemoryRouter><AppGate><div>app content</div></AppGate></MemoryRouter>)
  vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify({ code: 503, message: 'busy', data: { maintenance: true } }), { status: 503 }))
  await act(async () => { await apiFetch('/probe').catch(() => undefined) })
  expect(screen.queryByText('app content')).toBeNull()
  await act(async () => { await bootstrapSession() })
  expect(screen.queryByText('app content')).not.toBeNull()
})
