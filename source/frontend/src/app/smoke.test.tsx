import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { ToastHost, TooltipProvider } from '@/shared/ui'
import KitPage from './pages/KitPage'
import { bootstrapSession } from '@/shared/auth'

afterEach(() => { cleanup(); vi.restoreAllMocks() })

describe('dựng thử', () => {
  it('trang UI Kit dựng được mọi component', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(new Response('null', { status: 200 }))
    await act(async () => {
      render(
        <QueryClientProvider client={new QueryClient()}>
          <ToastHost>
            <TooltipProvider>
              <MemoryRouter>
                <KitPage />
              </MemoryRouter>
            </TooltipProvider>
          </ToastHost>
        </QueryClientProvider>,
      )
    })
    expect(screen.getByRole('heading', { level: 1, name: 'UI Kit' })).toBeTruthy()
    expect(screen.getByRole('navigation', { name: 'Điều hướng chính' })).toBeTruthy()
    expect(screen.getAllByRole('article').length).toBeGreaterThan(2)
    expect(document.querySelector('.katex')).toBeTruthy()
  })

  it('app mở trang chủ (khách) với khung đầy đủ', async () => {
    window.history.pushState({}, '', '/')
    localStorage.clear()
    await bootstrapSession()
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) => new Response(JSON.stringify({ code: 200, message: 'ok', data: String(input).includes('/trending/') ? { items: [], nextCursor: null } : null }), { status: 200 }))
    const { App } = await import('./App')
    await act(async () => {
      render(<App />)
    })
    expect(await screen.findByRole('link', { name: 'Đăng nhập' })).toBeTruthy()
    expect(await screen.findByRole('heading', { level: 1, name: 'Bảng tin', hidden: true })).toBeTruthy()
    fireEvent.click(screen.getByRole('button', { name: 'Giao diện tối' }))
    expect(document.documentElement.dataset.theme).toBe('dark')
    fireEvent.click(screen.getByRole('button', { name: 'Giao diện sáng' }))
    expect(document.documentElement.dataset.theme).toBe('light')
  })

  it('opens the real search route and restores history when clearing the header search', async () => {
    localStorage.clear()
    await bootstrapSession()
    vi.spyOn(globalThis, 'fetch').mockImplementation(async () => new Response(JSON.stringify({
      code: 200, message: 'ok', data: { items: [], nextCursor: null, users: [], tags: [], topics: [], groups: [] },
    }), { status: 200 }))
    const { App } = await import('./App')
    render(<App />)
    const header = within(await screen.findByRole('banner'))
    const input = header.getByRole('combobox', { name: 'Tìm kiếm' })
    fireEvent.change(input, { target: { value: 'toan' } })
    fireEvent.submit(header.getByRole('search'))
    expect(window.location.pathname + window.location.search).toBe('/search?q=toan')
    expect(await screen.findByRole('heading', { name: 'Kết quả cho “toan”' })).toBeTruthy()
    fireEvent.click(await header.findByRole('button', { name: 'Xóa nội dung tìm' }))
    expect(document.activeElement).toBe(header.getByRole('combobox', { name: 'Tìm kiếm' }))
    expect(await screen.findByRole('button', { name: 'Xóa toàn bộ' })).toBeTruthy()
    expect(screen.getByRole('option', { name: 'toan' })).toBeTruthy()
    expect(screen.queryByText(/SCR-M06-02.*chưa làm/)).toBeNull()
  })
})
