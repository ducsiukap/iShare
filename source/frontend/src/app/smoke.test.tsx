import { act, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { describe, expect, it, vi } from 'vitest'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { ToastHost, TooltipProvider } from '@/shared/ui'
import KitPage from './pages/KitPage'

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
    vi.spyOn(globalThis, 'fetch').mockImplementation(async (input) =>
      String(input).includes('/auth/refresh') ? new Response('{}', { status: 401 }) : new Response('null', { status: 200 }),
    )
    const { App } = await import('./App')
    await act(async () => {
      render(<App />)
    })
    expect(await screen.findByRole('link', { name: 'Đăng nhập' })).toBeTruthy()
    expect(await screen.findByText('SCR-M14-01 — chưa làm')).toBeTruthy()
  })
})
