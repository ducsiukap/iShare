import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { createMemoryRouter, MemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import '@/shared/i18n'
import { ApiError } from '@/shared/api'
import ModReportsPage from './ModReportsPage'
import type { CaseRow } from '../types'

const h = vi.hoisted(() => ({ apiFetch: vi.fn() }))
vi.mock('@/shared/auth', async (original) => ({ ...(await original<typeof import('@/shared/auth')>()), useSession: () => ({ user: { id: 1, role: 'ADMIN' }, role: 'ADMIN', status: 'ready' }) }))
vi.mock('@/shared/api', async (original) => ({ ...(await original<typeof import('@/shared/api')>()), apiFetch: h.apiFetch }))

const row = (id: number, over: Partial<CaseRow> = {}): CaseRow => ({
  id, targetType: 'USER', targetLabel: `Tên ${id} (@u${id})`, priority: 12, reportCount: 1, openedAt: '2026-12-10T01:00:00Z',
  banRequested: false, hasMeasures: false, heldByOther: false, holdState: 'NONE', holderName: null,
  person: { userId: id, username: `u${id}`, displayName: `Tên ${id}`, avatarUrl: null, status: 'ACTIVE', role: 'USER' }, holder: null, ...over,
})
const paged = (items: CaseRow[], totalPages = 1) => ({ items, page: 0, size: 20, totalItems: items.length, totalPages })

function show() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(<QueryClientProvider client={client}><MemoryRouter><ModReportsPage /></MemoryRouter></QueryClientProvider>)
}

beforeEach(() => { h.apiFetch.mockReset() })
afterEach(cleanup)

describe('ModReportsPage', () => {
  it('lists cases in the order the server gives, linking each to its detail', async () => {
    h.apiFetch.mockResolvedValue(paged([row(2, { priority: 16 }), row(1)]))
    show()
    const link = await screen.findByRole('link', { name: 'Vụ #2' })
    expect(link.getAttribute('href')).toBe('/mod/reports/2')
    // The person is a separate link to the profile, like on Facebook.
    expect(screen.getByRole('link', { name: 'Tên 2' }).getAttribute('href')).toBe('/mod/users/2')
    const rows = screen.getAllByRole('row').slice(1)
    expect(rows).toHaveLength(2)
    expect(within(rows[0]).getByText('16')).toBeTruthy()
    expect(screen.getByText('2 vụ đang mở')).toBeTruthy()
  })

  it('marks a ban request, a case held by someone else and a case waiting for its conclusion', async () => {
    h.apiFetch.mockResolvedValue(paged([
      row(1, { banRequested: true, hasMeasures: true }),
      row(2, { holdState: 'OTHER', heldByOther: true, holderName: 'Hà', holder: { userId: 9, username: 'ha_mod', displayName: 'Hà', avatarUrl: null, status: 'ACTIVE', role: 'USER' } }),
      row(3, { holdState: 'ME' }),
    ]))
    show()
    await screen.findByText('Yêu cầu ban')
    expect(screen.getByText('Chờ kết luận')).toBeTruthy()
    expect(screen.getByText('Người khác đang giữ:')).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Hà' }).getAttribute('href')).toBe('/mod/users/9')
    expect(screen.getByText('Bạn đang giữ')).toBeTruthy()
  })

  it('says so when no case is open', async () => {
    h.apiFetch.mockResolvedValue(paged([]))
    show()
    expect(await screen.findByText('Không có vụ nào đang mở')).toBeTruthy()
  })

  it('goes back to the first page when the filter changes', async () => {
    h.apiFetch.mockResolvedValue(paged([row(1)], 3))
    show()
    await screen.findByRole('link', { name: 'Vụ #1' })
    fireEvent.click(screen.getByRole('button', { name: 'Trang sau' }))
    await screen.findByRole('link', { name: 'Vụ #1' })
    expect(h.apiFetch.mock.calls.at(-1)?.[1]).toMatchObject({ query: { page: 1 } })
    fireEvent.change(screen.getByLabelText('Loại đối tượng'), { target: { value: 'USER' } })
    await vi.waitFor(() => expect(h.apiFetch.mock.calls.at(-1)?.[1]).toMatchObject({ query: { targetType: 'USER', page: 0 } }))
  })

  it('offers a retry when the queue cannot be loaded', async () => {
    h.apiFetch.mockImplementation(async () => { throw new ApiError(500, 'down', null) })
    show()
    expect(await screen.findByRole('button', { name: 'Thử lại' })).toBeTruthy()
  })
})

describe('ModReportsPage — opening a case from its row', () => {
  function showInRouter() {
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
    const router = createMemoryRouter([
      { path: '/mod/reports', element: <ModReportsPage /> },
      { path: '/mod/reports/:id', element: <p>chi tiết vụ</p> },
      { path: '/mod/users/:id', element: <p>trang cá nhân</p> },
    ], { initialEntries: ['/mod/reports'] })
    render(<QueryClientProvider client={client}><RouterProvider router={router} /></QueryClientProvider>)
    return router
  }

  it('shows only "#id" and opens the case when the row is clicked', async () => {
    h.apiFetch.mockResolvedValue(paged([row(5)]))
    const router = showInRouter()
    const link = await screen.findByRole('link', { name: 'Vụ #5' })
    expect(link.textContent).toBe('#5')
    fireEvent.click(screen.getByText('Tên 5', { selector: 'a' }).closest('tr')!.querySelectorAll('td')[3])
    await vi.waitFor(() => expect(router.state.location.pathname).toBe('/mod/reports/5'))
  })

  it('goes to the profile, not the case, when the person in the row is clicked', async () => {
    h.apiFetch.mockResolvedValue(paged([row(5)]))
    const router = showInRouter()
    fireEvent.click(await screen.findByRole('link', { name: 'Tên 5' }))
    await vi.waitFor(() => expect(router.state.location.pathname).toBe('/mod/users/5'))
    await new Promise((r) => setTimeout(r, 50))
    expect(router.state.location.pathname).toBe('/mod/users/5')
  })
})
