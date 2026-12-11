import { act, cleanup, render, screen } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { MemoryRouter, Route, Routes } from 'react-router'
import { RequireAuth } from '@/app/RequireAuth'
import { authCoordinator, AUTH_KEY } from '@/shared/authCoordinator'
import { bootstrapSession, getSession } from '@/shared/auth'

afterEach(() => { cleanup(); vi.restoreAllMocks(); localStorage.clear() })
describe('auth bootstrap guards', () => {
  it('never renders private content or redirects to login during bootstrap/unavailability', async () => {
    // The singleton starts in loading with no credentials. A denied storage read is unavailable.
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => { throw new Error('denied') })
    await bootstrapSession()
    render(<MemoryRouter initialEntries={['/settings']}><Routes>
      <Route path="/settings" element={<RequireAuth guard="auth"><div>private content</div></RequireAuth>} />
      <Route path="/login" element={<div>login screen</div>} />
    </Routes></MemoryRouter>)
    expect(getSession().status).toBe('unavailable')
    expect(screen.queryByText('private content')).toBeNull()
    expect(screen.queryByText('login screen')).toBeNull()
    expect(screen.getByRole('heading', { level: 1 })).toBeTruthy()
  })
  it('shows a guest after bootstrap without creating a refresh request', async () => {
    const fetch = vi.spyOn(globalThis, 'fetch')
    localStorage.removeItem(AUTH_KEY)
    await act(async () => { await authCoordinator.bootstrapSession() })
    expect(getSession().status).toBe('guest')
    expect(fetch).not.toHaveBeenCalled()
  })
})
