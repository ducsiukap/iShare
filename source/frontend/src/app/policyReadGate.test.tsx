import { act, cleanup, render, screen } from '@testing-library/react'
import { afterEach, expect, it, vi } from 'vitest'
import { MemoryRouter } from 'react-router'
import { AppGate } from './AppGate'
import { AUTH_KEY, authCoordinator } from '@/shared/authCoordinator'

afterEach(() => { cleanup(); vi.restoreAllMocks(); localStorage.clear(); authCoordinator.receiveStorage() })
it('allows public policy reading while policy consent is required', async () => {
  localStorage.setItem(AUTH_KEY, JSON.stringify({ epoch: 'policy-read', auth: {
    accessToken: 'test-access', refreshToken: 'test-refresh', accessExpiresAt: '2099-01-01T00:00:00Z', refreshExpiresAt: '2099-02-01T00:00:00Z',
    user: { id: 1, username: 'test', displayName: null, avatarUrl: null, role: 'USER' }, access: { destination: 'POLICY', policyVersionId: 1 },
  } }))
  authCoordinator.receiveStorage()
  vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify({ code: 200, message: 'ok', data: { id: 1, version: 'test', content: 'Policy', releasedAt: '2026-12-01T00:00:00Z' } }), { status: 200 }))
  await act(async () => { render(<MemoryRouter initialEntries={['/policy']}><AppGate><div>public policy document</div></AppGate></MemoryRouter>) })
  expect(screen.queryByText('public policy document')).not.toBeNull()
})

it('allows reset proof entry while the existing session is banned', async () => {
  localStorage.setItem(AUTH_KEY, JSON.stringify({ epoch: 'reset-entry', auth: {
    accessToken: 'test-access', refreshToken: 'test-refresh', accessExpiresAt: '2099-01-01T00:00:00Z', refreshExpiresAt: '2099-02-01T00:00:00Z',
    user: { id: 1, username: 'test', displayName: null, avatarUrl: null, role: 'USER' }, access: { destination: 'BANNED', policyVersionId: null },
  } }))
  authCoordinator.receiveStorage()
  vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response(JSON.stringify({ code: 200, message: 'ok', data: { id: 1, version: 'test', content: 'Policy', releasedAt: '2026-12-01T00:00:00Z' } }), { status: 200 }))
  await act(async () => { render(<MemoryRouter initialEntries={['/reset-password']}><AppGate><div>public reset form</div></AppGate></MemoryRouter>) })
  expect(screen.queryByText('public reset form')).not.toBeNull()
})
