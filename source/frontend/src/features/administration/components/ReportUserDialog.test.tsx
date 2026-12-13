import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import '@/shared/i18n'
import { ReportUserDialog } from './ReportUserDialog'

const h = vi.hoisted(() => ({ apiFetch: vi.fn() }))
vi.mock('@/shared/api', async (original) => ({ ...(await original<typeof import('@/shared/api')>()), apiFetch: h.apiFetch }))

function show(onClose = vi.fn()) {
  render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter><ReportUserDialog userId={4} onClose={onClose} /></MemoryRouter>
    </QueryClientProvider>,
  )
  return onClose
}
afterEach(cleanup)

describe('ReportUserDialog', () => {
  it('closes at once when nothing was entered', async () => {
    const onClose = show()
    fireEvent.click(await screen.findByRole('button', { name: 'Hủy' }))
    expect(onClose).toHaveBeenCalled()
  })

  it('asks before closing once a description is typed', async () => {
    const onClose = show()
    fireEvent.change(await screen.findByRole('textbox', { name: 'Mô tả' }), { target: { value: 'đang viết' } })
    fireEvent.click(screen.getByRole('button', { name: 'Hủy' }))
    const ask = await screen.findByRole('dialog', { name: 'Bỏ nội dung đang nhập?' })
    expect(onClose).not.toHaveBeenCalled()
    fireEvent.click(within(ask).getByRole('button', { name: 'Bỏ' }))
    await waitFor(() => expect(onClose).toHaveBeenCalled())
  })

  it('asks too when only a different reason was chosen', async () => {
    const onClose = show()
    fireEvent.click(await screen.findByRole('radio', { name: 'Khác' }))
    fireEvent.click(screen.getByRole('button', { name: 'Hủy' }))
    expect(await screen.findByRole('dialog', { name: 'Bỏ nội dung đang nhập?' })).toBeTruthy()
    expect(onClose).not.toHaveBeenCalled()
  })

  it('refuses a picture that is not JPEG, PNG or WebP, naming it', async () => {
    show()
    const input = document.querySelector('input[type="file"]') as HTMLInputElement
    fireEvent.change(input, { target: { files: [new File(['x'], 'anh-chup.gif', { type: 'image/gif' })] } })
    expect(await screen.findByText('anh-chup.gif: chỉ nhận JPEG, PNG hoặc WebP')).toBeTruthy()
  })
})
