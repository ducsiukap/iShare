import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import '@/shared/i18n'
import { ApiError } from '@/shared/api'
import ModTagsPage from './ModTagsPage'
import type { ModTagItem } from '../types'

const h = vi.hoisted(() => ({ apiFetch: vi.fn(), toast: vi.fn(), refresh: vi.fn() }))
vi.mock('@/shared/api', async (original) => ({ ...(await original<typeof import('@/shared/api')>()), apiFetch: h.apiFetch }))
vi.mock('@/shared/authCoordinator', () => ({ authCoordinator: { refreshOnce: h.refresh } }))
vi.mock('@/shared/ui', async (original) => ({ ...(await original<typeof import('@/shared/ui')>()), showToast: h.toast }))

const tag = (id: number, name: string, status: ModTagItem['status'] = 'ACTIVE', postCount = 0): ModTagItem => ({ id, name, status, postCount })
const paged = (items: ModTagItem[], page = 0, totalPages = 1) => ({ items, page, size: 20, totalItems: items.length, totalPages })

let rows: ModTagItem[]
let calls: Array<{ path: string; options?: { method?: string; body?: unknown; query?: Record<string, unknown> } }>
let command: (path: string) => unknown

function serve() {
  h.apiFetch.mockImplementation(async (path: string, options?: { method?: string; body?: unknown; query?: Record<string, unknown> }) => {
    calls.push({ path, options })
    if (options?.method === 'POST') {
      const r = command(path)
      if (r instanceof Error) throw r
      return r
    }
    const q = String(options?.query?.query ?? '')
    const page = Number(options?.query?.page ?? 0)
    if (page > 0) return paged([tag(99, 'trang2')], page, 2)
    return paged(rows.filter((r) => r.name.includes(q.toLowerCase())), 0, 2)
  })
}
function show() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter><ModTagsPage /></MemoryRouter>
    </QueryClientProvider>,
  )
}
const listCalls = () => calls.filter((c) => c.options?.method !== 'POST')
const commands = () => calls.filter((c) => c.options?.method === 'POST')

beforeEach(() => {
  rows = [tag(1, 'xyz', 'DISABLED', 2), tag(2, 'bayes', 'ACTIVE', 3), tag(3, 'daiso', 'ACTIVE', 18)]
  calls = []
  command = () => ({})
  h.apiFetch.mockReset(); h.toast.mockReset(); h.refresh.mockReset()
  serve()
})
afterEach(cleanup)

describe('ModTagsPage — the list', () => {
  it('shows every tag with its post count, status and the one command that fits', async () => {
    show()
    await screen.findByRole('heading', { level: 1, name: 'Quản lý Tag' })
    expect(await screen.findByText('#bayes')).toBeTruthy()
    const table = screen.getByRole('table', { name: 'Danh sách Tag' })
    const abc = within(table).getByText('#xyz').closest('tr')!
    expect(within(abc).getByText('2')).toBeTruthy()
    expect(within(abc).getByText('Vô hiệu hóa')).toBeTruthy()
    expect(within(abc).getByRole('button', { name: 'Kích hoạt lại #xyz' })).toBeTruthy()
    expect(within(abc).queryByRole('button', { name: /^Vô hiệu hóa #/ })).toBeNull()
    const bayes = within(table).getByText('#bayes').closest('tr')!
    expect(within(bayes).getByText('Hoạt động')).toBeTruthy()
    expect(within(bayes).getByRole('button', { name: 'Vô hiệu hóa #bayes' })).toBeTruthy()
    // No explanatory lines under the title or the table.
    expect(screen.queryByText(/Tên Tag không sửa được/)).toBeNull()
    expect(screen.queryByText(/Số bài là/)).toBeNull()
  })

  it('colors only the text of the command: red "Vô hiệu hóa" on an active tag, green "Kích hoạt lại" on a disabled one, no filled button', async () => {
    show()
    const disable = await screen.findByRole('button', { name: 'Vô hiệu hóa #bayes' })
    const enable = screen.getByRole('button', { name: 'Kích hoạt lại #xyz' })
    expect(disable.className).toContain('app-tag-disable')
    expect(enable.className).toContain('app-tag-enable')
    for (const b of [disable, enable]) {
      expect(b.className).toContain('is-btn--ghost')
      expect(b.className).not.toMatch(/is-btn--(primary|danger)/)
    }
  })

  it('asks the server for the first page of 20, names ascending being the server\'s job', async () => {
    show()
    await screen.findByText('#bayes')
    expect(listCalls()[0].path).toBe('/mod/tags')
    expect(listCalls()[0].options?.query).toMatchObject({ page: 0, size: 20 })
  })

  it('labels the search box "Tìm Tag" for screen readers', async () => {
    show()
    expect(await screen.findByRole('searchbox', { name: 'Tìm Tag' })).toBeTruthy()
  })

  it('searches after typing stops, without the leading #, and goes back to the first page', async () => {
    show()
    await screen.findByText('#bayes')
    fireEvent.click(screen.getByRole('button', { name: 'Trang sau' }))
    await waitFor(() => expect(listCalls().at(-1)?.options?.query).toMatchObject({ page: 1 }))
    fireEvent.change(screen.getByRole('searchbox', { name: 'Tìm Tag' }), { target: { value: ' #Bay ' } })
    await waitFor(() => expect(listCalls().at(-1)?.options?.query).toMatchObject({ query: 'Bay', page: 0 }))
    expect(await screen.findByText('#bayes')).toBeTruthy()
    expect(screen.queryByText('#daiso')).toBeNull()
  })

  it('says nothing matched and repeats what was searched', async () => {
    show()
    await screen.findByText('#bayes')
    fireEvent.change(screen.getByRole('searchbox', { name: 'Tìm Tag' }), { target: { value: '#hoahocc' } })
    expect(await screen.findByText('Không có Tag nào khớp “#hoahocc”')).toBeTruthy()
    expect(screen.getByText('Thử từ khóa ngắn hơn.')).toBeTruthy()
  })

  it('says there are no tags at all when the list is empty without a search', async () => {
    rows = []
    show()
    expect(await screen.findByText('Chưa có Tag nào')).toBeTruthy()
  })

  it('offers a retry when the list cannot be loaded', async () => {
    h.apiFetch.mockImplementationOnce(async () => { throw new ApiError(500, 'x', null) })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Thử lại' }))
    expect(await screen.findByText('#bayes')).toBeTruthy()
  })
})

describe('ModTagsPage — disabling and enabling', () => {
  it('asks to confirm with the name and post count, then disables with an empty reason', async () => {
    command = () => ({ id: 2, name: 'bayes', status: 'DISABLED' })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Vô hiệu hóa #bayes' }))
    const dialog = await screen.findByRole('dialog', { name: 'Vô hiệu hóa Tag' })
    expect(within(dialog).getByText('#bayes')).toBeTruthy()
    expect(dialog.textContent).toContain('(3 bài)')
    // The consequence is a guidance line, so it is set in italics.
    expect(within(dialog).getByText(/Tag sẽ ẩn khỏi bài/).tagName).toBe('EM')
    fireEvent.click(within(dialog).getByRole('button', { name: 'Vô hiệu hóa' }))
    await waitFor(() => expect(commands()).toHaveLength(1))
    expect(commands()[0]).toMatchObject({ path: '/mod/tags/2/disable', options: { body: { reason: null } } })
  })

  it('turns the row to disabled in place, keeps its post count, closes the dialog and says so', async () => {
    command = () => ({ id: 2, name: 'bayes', status: 'DISABLED' })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Vô hiệu hóa #bayes' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: '  Gây nhiễu  ' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Vô hiệu hóa' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(commands()[0].options?.body).toEqual({ reason: 'Gây nhiễu' })
    const row = within(screen.getByRole('table', { name: 'Danh sách Tag' })).getByText('#bayes').closest('tr')!
    expect(within(row).getByText('Vô hiệu hóa')).toBeTruthy()
    expect(within(row).getByText('3')).toBeTruthy()
    expect(within(row).getByRole('button', { name: 'Kích hoạt lại #bayes' })).toBeTruthy()
    expect(h.toast).toHaveBeenCalledWith(expect.objectContaining({ message: 'Đã vô hiệu hóa #bayes', tone: 'success' }))
    expect(listCalls()).toHaveLength(1) // no reload: the row was updated from the answer
  })

  it('enables a disabled tag', async () => {
    command = () => ({ id: 1, name: 'xyz', status: 'ACTIVE' })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Kích hoạt lại #xyz' }))
    const dialog = await screen.findByRole('dialog', { name: 'Kích hoạt lại Tag' })
    expect(dialog.textContent).toContain('(2 bài)')
    expect(within(dialog).getByText(/Tag sẽ hiện lại trên bài/).tagName).toBe('EM')
    fireEvent.click(within(dialog).getByRole('button', { name: 'Kích hoạt lại' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(commands()[0].path).toBe('/mod/tags/1/enable')
    expect(within(within(screen.getByRole('table', { name: 'Danh sách Tag' })).getByText('#xyz').closest('tr')!).getByText('Hoạt động')).toBeTruthy()
    expect(h.toast).toHaveBeenCalledWith(expect.objectContaining({ message: 'Đã kích hoạt lại #xyz' }))
  })

  it('does nothing when the dialog is cancelled', async () => {
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Vô hiệu hóa #bayes' }))
    fireEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Hủy' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(commands()).toHaveLength(0)
  })

  it('locks the dialog while the command is running and does not send twice', async () => {
    let finish: (v: unknown) => void = () => undefined
    h.apiFetch.mockImplementation(async (path: string, options?: { method?: string }) => {
      calls.push({ path, options })
      if (options?.method === 'POST') return new Promise((r) => { finish = r })
      return paged(rows)
    })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Vô hiệu hóa #bayes' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'x' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Vô hiệu hóa' }))
    expect(await within(dialog).findByText('Đang vô hiệu hóa…')).toBeTruthy()
    expect((within(dialog).getByRole('button', { name: 'Hủy' }) as HTMLButtonElement).disabled).toBe(true)
    expect((within(dialog).getByRole('textbox', { name: 'Lý do' }) as HTMLTextAreaElement).disabled).toBe(true)
    fireEvent.keyDown(dialog, { key: 'Escape' })
    expect(screen.queryByRole('dialog')).toBeTruthy()
    expect(commands()).toHaveLength(1)
    finish({ id: 2, name: 'bayes', status: 'DISABLED' })
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
  })
})

describe('ModTagsPage — when the command fails', () => {
  it('keeps the dialog open with the reason and says it failed, on a server or network error', async () => {
    command = () => new ApiError(500, 'x', null)
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Vô hiệu hóa #bayes' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Giữ lại chữ này' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Vô hiệu hóa' }))
    expect(await within(dialog).findByText('Chưa vô hiệu hóa được Tag')).toBeTruthy()
    expect(within(dialog).getByText('Kiểm tra kết nối rồi thử lại.')).toBeTruthy()
    expect((within(dialog).getByRole('textbox', { name: 'Lý do' }) as HTMLTextAreaElement).value).toBe('Giữ lại chữ này')
    expect((within(dialog).getByRole('button', { name: 'Vô hiệu hóa' }) as HTMLButtonElement).disabled).toBe(false)
    const table = screen.getByRole('table', { name: 'Danh sách Tag', hidden: true }) // behind the open dialog
    expect(within(within(table).getByText('#bayes').closest('tr')!).getByText('Hoạt động')).toBeTruthy()
  })

  it('says the enable failed with the enable wording', async () => {
    command = () => new ApiError(500, 'x', null)
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Kích hoạt lại #xyz' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.click(within(dialog).getByRole('button', { name: 'Kích hoạt lại' }))
    expect(await within(dialog).findByText('Chưa kích hoạt lại được Tag')).toBeTruthy()
  })

  it('closes, says the tag is gone and reloads the list on a 404', async () => {
    command = () => new ApiError(404, 'x', null)
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Vô hiệu hóa #bayes' }))
    fireEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Vô hiệu hóa' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(h.toast).toHaveBeenCalledWith(expect.objectContaining({ message: 'Tag không còn tồn tại', tone: 'warning' }))
    await waitFor(() => expect(listCalls().length).toBeGreaterThan(1))
  })

  it('refreshes the session and shows the no-permission page on a 403', async () => {
    command = () => new ApiError(403, 'x', null)
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Vô hiệu hóa #bayes' }))
    fireEvent.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Vô hiệu hóa' }))
    expect(await screen.findByText('Bạn không xem được trang này')).toBeTruthy()
    expect(h.refresh).toHaveBeenCalledTimes(1)
  })

  it('shows the no-permission page when the list itself is refused', async () => {
    h.apiFetch.mockImplementation(async () => { throw new ApiError(403, 'x', null) })
    show()
    expect(await screen.findByText('Bạn không xem được trang này')).toBeTruthy()
  })
})
