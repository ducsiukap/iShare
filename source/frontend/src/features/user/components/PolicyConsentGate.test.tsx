import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { MemoryRouter, createMemoryRouter, RouterProvider } from 'react-router'
import { ApiError } from '@/shared/api'
import { authCoordinator } from '@/shared/authCoordinator'
import { PolicyConsentGate } from './PolicyConsentGate'

const f = vi.hoisted(() => ({ read: vi.fn(), accept: vi.fn(), merge: vi.fn(), logout: vi.fn() }))
vi.mock('@/features/user/logoutFeedback', () => ({ logoutWithFeedback: f.logout }))
vi.mock('../api', () => ({ getCurrentPolicy: f.read, acceptCurrentPolicy: f.accept }))
vi.mock('@/shared/auth', () => ({ useSession: () => ({ epoch: 'epoch-one', user: { id: 1 }, access: { destination: 'POLICY', policyVersionId: 1 } }), logout: f.logout }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { getSession: () => ({ epoch: 'epoch-one', user: { id: 1 } }), mergeIfEpoch: f.merge } }))
const policy = { id: 1, version: 'one', content: '# Test policy\nPublic text', releasedAt: '2026-12-01T00:00:00Z' }
beforeEach(() => { f.read.mockResolvedValue(policy); f.merge.mockResolvedValue(true); f.accept.mockResolvedValue({ destination: 'APP', policyVersionId: null }) })
afterEach(() => { cleanup(); vi.restoreAllMocks(); vi.resetAllMocks() })
it('consents only on an explicit click, using the displayed id, and awaits local merge', async () => {
  const done = vi.fn()
  render(<MemoryRouter><PolicyConsentGate onAccepted={done} /></MemoryRouter>)
  await screen.findByText('one')
  fireEvent.scroll(window)
  expect(f.accept).not.toHaveBeenCalled()
  fireEvent.click(screen.getByRole('button', { name: 'Đồng ý và tiếp tục' }))
  await waitFor(() => expect(done).toHaveBeenCalledTimes(1))
  expect(f.accept).toHaveBeenCalledWith(1)
  expect(f.merge).toHaveBeenCalledWith(expect.objectContaining({ access: { destination: 'APP', policyVersionId: null } }), 'epoch-one')
})
it('renders the new 409 version without automatically accepting it', async () => {
  f.accept.mockRejectedValue(new ApiError(409, 'changed', { currentPolicy: { ...policy, id: 2, version: 'two' } }))
  render(<MemoryRouter><PolicyConsentGate onAccepted={vi.fn()} /></MemoryRouter>)
  await screen.findByText('one')
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Đồng ý và tiếp tục' })) })
  expect(await screen.findByText('two')).toBeTruthy()
  expect(f.accept).toHaveBeenCalledTimes(1)
  expect(f.merge).not.toHaveBeenCalled()
})
it('keeps the gate if server outcome is unknown and never optimistically opens APP', async () => {
  f.accept.mockRejectedValue(new TypeError('offline'))
  const done = vi.fn()
  render(<MemoryRouter><PolicyConsentGate onAccepted={done} /></MemoryRouter>)
  await screen.findByText('one')
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Đồng ý và tiếp tục' })) })
  expect(done).not.toHaveBeenCalled()
  expect(f.merge).not.toHaveBeenCalled()
  expect(screen.getByRole('alert')).toBeTruthy()
})
it('does not run a stale completion callback when the epoch changes while merge is awaited', async () => {
  const done = vi.fn()
  f.merge.mockImplementation(async () => {
    const before = authCoordinator.getSession()
    vi.spyOn(authCoordinator, 'getSession').mockReturnValue({ ...before, epoch: 'new-epoch' })
    return true
  })
  render(<MemoryRouter><PolicyConsentGate onAccepted={done} /></MemoryRouter>)
  await screen.findByText('one')
  await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Đồng ý và tiếp tục' })) })
  expect(done).not.toHaveBeenCalled()
})

it('finishes the logout route after the policy gate unmounts during suspension',async()=>{
 let finish!:(value:unknown)=>void;f.logout.mockReturnValue(new Promise(resolve=>{finish=resolve}))
 const router=createMemoryRouter([{path:'/gate',element:<PolicyConsentGate/>},{path:'/waiting',element:<div>waiting</div>},{path:'/',element:<div>guest home</div>}],{initialEntries:['/gate']})
 render(<RouterProvider router={router}/>);await screen.findByText('one')
 fireEvent.click(screen.getByRole('button',{name:'Đăng xuất'}));await act(async()=>{await router.navigate('/waiting')})
 await act(async()=>{finish({remote:'unconfirmed',local:'cleared'})})
 expect(await screen.findByText('guest home')).toBeTruthy()
})
