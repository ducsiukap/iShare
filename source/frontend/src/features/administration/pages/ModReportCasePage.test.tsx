import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { createMemoryRouter, MemoryRouter, Route, RouterProvider, Routes } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import '@/shared/i18n'
import { ApiError } from '@/shared/api'
import ModReportCasePage from './ModReportCasePage'
import type { CaseView } from '../types'

const h = vi.hoisted(() => ({ apiFetch: vi.fn() }))
vi.mock('@/shared/auth', async (original) => ({ ...(await original<typeof import('@/shared/auth')>()), useSession: () => ({ user: { id: 1, role: 'ADMIN' }, role: 'ADMIN', status: 'ready' }) }))
vi.mock('@/shared/api', async (original) => ({ ...(await original<typeof import('@/shared/api')>()), apiFetch: h.apiFetch }))

const base = (): CaseView => ({
  id: 7, targetType: 'USER', status: 'OPEN', priority: 16, openedAt: '2026-12-10T01:00:00Z', banRequested: false,
  hold: { holderId: null, holderName: null, heldByMe: false, expiresAt: null, holder: null },
  target: { kind: 'USER', userId: 4, username: 'binh_11', displayName: 'Lê Quốc Bình', status: 'ACTIVE', role: 'USER', avatarUrl: 'https://cdn.example/binh.webp' },
  subject: { userId: 4, username: 'binh_11', displayName: 'Lê Quốc Bình', role: 'USER', warningLevel: 'LIGHT', warningCount: 2, probationEndsAt: null, hasActiveBan: false },
  reports: [
    { id: 1, reporter: { userId: 3, displayName: 'Phạm Ngọc Lan', username: 'lan_12', avatarUrl: 'https://cdn.example/lan.webp', status: 'ACTIVE', role: 'USER' }, isAiCreated: false, reason: 'SYSTEMATIC_HARASSMENT', description: 'Nhắn tin quấy rối nhiều lần', evidenceUrls: [], scanScore: null, concentrationIndex: 0.5, reportedAt: '2026-12-10T01:00:00Z' },
    { id: 2, reporter: null, isAiCreated: true, reason: 'HARASSMENT', description: null, evidenceUrls: [], scanScore: 0.7, concentrationIndex: null, reportedAt: '2026-12-10T02:00:00Z' },
    { id: 3, reporter: { userId: 5, displayName: 'Chi', username: null, avatarUrl: null, status: 'DELETED', role: 'USER' }, isAiCreated: false, reason: 'OTHER', description: 'khác', evidenceUrls: [], scanScore: null, concentrationIndex: null, reportedAt: '2026-12-10T03:00:00Z' },
  ],
  history: [{ caseId: 3, conclusion: 'DISMISSED', conclusionReason: 'Không đủ căn cứ', concludedAt: '2026-11-01T01:00:00Z', concludedByName: 'Hà', concludedBy: { userId: 2, username: 'ha_mod', displayName: 'Hà', avatarUrl: null, status: 'ACTIVE', role: 'USER' } }],
  actions: [],
  allowedActions: { canClaim: true, canHideContent: false, canReviewFlag: false, warnSubjects: [], canBan: false, groupActions: [], canConclude: false, canConcludeActionTaken: false, banPreview: null },
  conclusion: null,
})
const held = (over: Partial<CaseView> = {}, allowed: Partial<CaseView['allowedActions']> = {}): CaseView => ({
  ...base(),
  hold: { holderId: 2, holderName: 'Hà', heldByMe: true, expiresAt: '2026-12-10T03:30:00Z', holder: { userId: 2, username: 'ha_mod', displayName: 'Hà', avatarUrl: null, status: 'ACTIVE', role: 'USER' } },
  allowedActions: {
    canClaim: false, canHideContent: false, canReviewFlag: false, groupActions: [], canBan: true, canConclude: true, canConcludeActionTaken: true,
    banPreview: { previousBans: 0, escalatingDays: 30 },
    warnSubjects: [
      { userId: 4, displayName: 'Lê Quốc Bình', role: 'SUBJECT', accountRole: 'USER', warningLevel: 'LIGHT', warningCount: 2, atCeiling: false, nextLevel: 'MEDIUM', priorWarnings: [], person: { userId: 4, username: 'binh_11', displayName: 'Lê Quốc Bình', avatarUrl: null, status: 'ACTIVE', role: 'USER' } },
      { userId: 3, displayName: 'Phạm Ngọc Lan', role: 'REPORTER', accountRole: 'USER', warningLevel: 'CLEAN', warningCount: 0, atCeiling: false, nextLevel: 'LIGHT', priorWarnings: [], person: { userId: 3, username: 'lan_12', displayName: 'Phạm Ngọc Lan', avatarUrl: null, status: 'ACTIVE', role: 'USER' } },
    ],
    ...allowed,
  },
  ...over,
})

let current: CaseView | ApiError
let posts: Array<{ path: string; body: unknown }>
let postReply: (path: string) => unknown
function serve() {
  h.apiFetch.mockImplementation(async (path: string, options?: { method?: string; body?: unknown }) => {
    if (!options?.method) { if (current instanceof ApiError) throw current; return current }
    posts.push({ path, body: options.body })
    const r = postReply(path)
    if (r instanceof Error) throw r
    return r
  })
}
function show() {
  const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  render(
    <QueryClientProvider client={client}>
      <MemoryRouter initialEntries={['/mod/reports/7']}>
        <Routes><Route path="/mod/reports/:id" element={<ModReportCasePage />} /></Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}
const conflict = (error: string, extra: Record<string, unknown> = {}) => new ApiError(409, 'x', { error, ...extra })

beforeEach(() => { h.apiFetch.mockReset(); posts = []; postReply = () => ({}); current = base(); serve() })
afterEach(cleanup)

describe('ModReportCasePage — reading a case', () => {
  it('links a flagged post to its case-authorized review and shows the reported text', async () => {
    const fixture = base()
    current = {
      ...fixture,
      targetType: 'POST',
      target: { ...fixture.target, kind: 'POST', contentId: 42, contentTitle: 'Bài đang xét', contentText: 'Nội dung bị gắn cờ' },
    }

    show()

    const review = await screen.findByRole('link', { name: 'Bài đang xét' })
    expect(review.getAttribute('href')).toBe('/p/42/review?contextType=REPORT_CASE&contextId=7')
    expect(screen.getByText('Nội dung bị gắn cờ')).toBeTruthy()
  })

  it('shows the reported person, every report with its concentration, the history and the log', async () => {
    show()
    await screen.findByRole('heading', { level: 1, name: 'Vụ báo cáo #7' })
    expect(screen.getByText('@binh_11')).toBeTruthy()
    expect(screen.getByText('LIGHT (2 lần)')).toBeTruthy()
    const reports = screen.getByRole('table', { name: 'Danh sách báo cáo' })
    expect(within(reports).getByText('Phạm Ngọc Lan')).toBeTruthy()
    expect(within(reports).getByText('0,50')).toBeTruthy()
    expect(within(reports).getByText('Hệ thống (AI)')).toBeTruthy()
    expect(within(reports).getByText('Chưa có dữ liệu')).toBeTruthy()
    expect(within(screen.getByRole('table', { name: 'Các vụ trước đó của người này' })).getByText('Bác bỏ')).toBeTruthy()
    expect(screen.getByText('Chưa có thao tác nào')).toBeTruthy()
  })

  it('offers only "Nhận xử lý" while nobody holds the case', async () => {
    show()
    expect(await screen.findByRole('button', { name: 'Nhận xử lý' })).toBeTruthy()
    expect(screen.queryByRole('button', { name: 'Cảnh cáo' })).toBeNull()
    expect(screen.queryByRole('button', { name: 'Kết luận' })).toBeNull()
    expect(screen.getByText('Chưa ai giữ')).toBeTruthy()
  })

  it('is read-only while someone else holds it', async () => {
    current = { ...base(), hold: { holderId: 9, holderName: 'Minh Đức', heldByMe: false, expiresAt: '2026-12-10T03:30:00Z', holder: { userId: 9, username: 'duc', displayName: 'Minh Đức', avatarUrl: null, status: 'ACTIVE', role: 'USER' } }, allowedActions: { ...base().allowedActions, canClaim: false } }
    show()
    expect(await screen.findByText('Đang giữ:')).toBeTruthy()
    expect(screen.getByRole('link', { name: 'Minh Đức' }).getAttribute('href')).toBe('/mod/users/9')
    expect((screen.getByRole('button', { name: 'Nhận xử lý' }) as HTMLButtonElement).disabled).toBe(true)
  })

  it('is read-only once concluded and shows the conclusion', async () => {
    current = { ...base(), status: 'RESOLVED', conclusion: { conclusion: 'ACTION_TAKEN', reason: 'Đã ban', concludedAt: '2026-12-10T05:00:00Z' }, allowedActions: { ...base().allowedActions, canClaim: false } }
    show()
    expect(await screen.findByText('Đã kết luận: Có xử lý')).toBeTruthy()
    expect(screen.getByText('Đã ban')).toBeTruthy()
    expect(screen.queryByRole('button', { name: 'Nhận xử lý' })).toBeNull()
  })

  it('shows not-found for a case the viewer may not see', async () => {
    current = new ApiError(404, 'x', null)
    show()
    expect(await screen.findByText('Nội dung không tồn tại')).toBeTruthy()
  })
})

describe('ModReportCasePage — acting on a case', () => {
  it('claims the case and then offers the actions', async () => {
    postReply = () => { current = held(); return { caseId: 7, holderId: 2, expiresAt: '2026-12-10T03:30:00Z' } }
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Nhận xử lý' }))
    await waitFor(() => expect(posts).toEqual([{ path: '/mod/reports/7/claim', body: undefined }]))
    expect(await screen.findByRole('button', { name: 'Cảnh cáo' })).toBeTruthy()
    expect(screen.getByText('Bạn đã nhận vụ này.')).toBeTruthy()
  })

  it('does not send a warning without a reason, then sends it to the reported person by default', async () => {
    current = held()
    postReply = () => ({ warningId: 1, userId: 4, level: 'MEDIUM', warningCount: 3, probationEndsAt: null, expiresAt: '2026-12-10T03:30:00Z' })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Cảnh cáo' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByText('Lê Quốc Bình')).toBeTruthy()
    expect(within(dialog).queryByRole('radio')).toBeNull()
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    expect(await within(dialog).findByText('Nhập lý do.')).toBeTruthy()
    expect(posts).toEqual([])
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: '  Quấy rối  ' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    await waitFor(() => expect(posts).toEqual([{ path: '/mod/reports/7/warnings', body: { userId: 4, reason: 'Quấy rối' } }]))
    expect(await screen.findByText('Đã cảnh cáo Lê Quốc Bình: mức MEDIUM, 3 lần.')).toBeTruthy()
    expect(screen.queryByRole('dialog')).toBeNull()
  })

  it('warns a reporter only from the menu on that reporter\'s own row', async () => {
    current = held()
    postReply = () => ({ warningId: 1, userId: 3, level: 'LIGHT', warningCount: 1, probationEndsAt: null, expiresAt: 'x' })
    show()
    await screen.findByRole('button', { name: 'Cảnh cáo' })
    fireEvent.click(screen.getByRole('button', { name: 'Thao tác với báo cáo của Phạm Ngọc Lan' }))
    fireEvent.click(await screen.findByRole('menuitem', { name: 'Cảnh cáo người báo cáo' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByRole('heading', { name: 'Cảnh cáo Phạm Ngọc Lan' })).toBeTruthy()
    expect(within(dialog).queryByRole('radio')).toBeNull()
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Báo cáo sai' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    await waitFor(() => expect(posts[0].body).toEqual({ userId: 3, reason: 'Báo cáo sai' }))
  })

  it('while the case is not held the row menu only leads to the profile, and AI or deleted reporters have none', async () => {
    show()
    await screen.findByRole('button', { name: 'Nhận xử lý' })
    // Lan is linkable; Chi's account was deleted; the AI item has no person.
    expect(screen.getAllByRole('button', { name: /Thao tác với báo cáo/ })).toHaveLength(1)
    fireEvent.click(screen.getByRole('button', { name: 'Thao tác với báo cáo của Phạm Ngọc Lan' }))
    expect((await screen.findByRole('menuitem', { name: 'Xem hồ sơ xử phạt' })).getAttribute('href')).toBe('/mod/users/3')
    expect(screen.queryByRole('menuitem', { name: 'Cảnh cáo người báo cáo' })).toBeNull()
  })

  it('while the case is held the row menu offers both the profile and the warning', async () => {
    current = held()
    show()
    await screen.findByRole('button', { name: 'Cảnh cáo' })
    fireEvent.click(screen.getByRole('button', { name: 'Thao tác với báo cáo của Phạm Ngọc Lan' }))
    expect(await screen.findByRole('menuitem', { name: 'Xem hồ sơ xử phạt' })).toBeTruthy()
    expect(screen.getByRole('menuitem', { name: 'Cảnh cáo người báo cáo' })).toBeTruthy()
  })

  it('the panel button warns the reported person, never a reporter', async () => {
    current = held()
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Cảnh cáo' }))
    expect(await screen.findByRole('heading', { name: 'Cảnh cáo Lê Quốc Bình' })).toBeTruthy()
  })

  it('tells the moderator to ban when the person is already at the ceiling, and reloads the case', async () => {
    current = held()
    postReply = () => conflict('BAN_REQUIRED', { banRequestMarked: true })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Cảnh cáo' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Tái phạm' } })
    current = held({ banRequested: true }, { canConcludeActionTaken: false })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    expect(await screen.findByText(/cần ban\. Vụ đã được đánh dấu yêu cầu ban\./)).toBeTruthy()
    expect(screen.queryByRole('dialog')).toBeNull()
    expect((await screen.findAllByText('Yêu cầu ban')).length).toBeGreaterThan(0)
  })

  it('offers the ban by its real length, without explaining the rule, and as permanent when chosen', async () => {
    current = held()
    postReply = () => ({ banId: 1, userId: 4, kind: 'PERMANENT', endsAt: null, expiresAt: 'x' })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Ban' }))
    const dialog = await screen.findByRole('dialog')
    const radios = within(dialog).getAllByRole('radio')
    expect(radios).toHaveLength(2)
    expect((radios[0] as HTMLInputElement).checked).toBe(true)
    expect(within(dialog).getByRole('radio', { name: /Ban 30 ngày/ })).toBeTruthy()
    expect(within(dialog).getByText('Chưa từng bị ban')).toBeTruthy()
    expect(within(dialog).queryByText(/vĩnh viễn nếu đã bị ban từ 2 lần/)).toBeNull()
    fireEvent.click(within(dialog).getByRole('radio', { name: /Ban vĩnh viễn/ }))
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Nghiêm trọng' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    await waitFor(() => expect(posts).toEqual([{ path: '/mod/reports/7/bans', body: { kind: 'PERMANENT', reason: 'Nghiêm trọng' } }]))
    expect(await screen.findByText('Đã ban vĩnh viễn.')).toBeTruthy()
  })

  it('shows 90 days for someone banned once before', async () => {
    current = held({}, { banPreview: { previousBans: 1, escalatingDays: 90 } })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Ban' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByRole('radio', { name: /Ban 90 ngày/ })).toBeTruthy()
    expect(within(dialog).getByText('Đã bị ban 1 lần trước đó')).toBeTruthy()
  })

  it('offers a single "Ban vĩnh viễn" when the ordinary ban would be permanent anyway', async () => {
    current = held({}, { banPreview: { previousBans: 2, escalatingDays: null } })
    postReply = () => ({ banId: 1, userId: 4, kind: 'PERMANENT', endsAt: null, expiresAt: 'x' })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Ban' }))
    const dialog = await screen.findByRole('dialog')
    const radios = within(dialog).getAllByRole('radio')
    expect(radios).toHaveLength(1)
    expect((radios[0] as HTMLInputElement).checked).toBe(true)
    expect(within(dialog).getByText('Đã bị ban 2 lần trước đó')).toBeTruthy()
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Tái phạm' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    await waitFor(() => expect(posts[0].body).toEqual({ kind: 'PERMANENT', reason: 'Tái phạm' }))
  })

  it('hides the ban while the person already has an active ban', async () => {
    current = held({}, { canBan: false })
    show()
    await screen.findByRole('button', { name: 'Cảnh cáo' })
    expect(screen.queryByRole('button', { name: 'Ban' })).toBeNull()
  })

  it('blocks "Có xử lý" while a ban request is pending, but allows "Bác bỏ"', async () => {
    current = held({ banRequested: true }, { canConcludeActionTaken: false })
    postReply = () => ({ caseId: 7, conclusion: 'DISMISSED', concludedAt: '2026-12-10T05:00:00Z' })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Kết luận' }))
    const dialog = await screen.findByRole('dialog')
    expect((within(dialog).getByRole('radio', { name: /Có xử lý/ }) as HTMLInputElement).disabled).toBe(true)
    expect((within(dialog).getByRole('radio', { name: /Bác bỏ/ }) as HTMLInputElement).checked).toBe(true)
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Không đủ căn cứ' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    await waitFor(() => expect(posts).toEqual([{ path: '/mod/reports/7/conclude', body: { conclusion: 'DISMISSED', reason: 'Không đủ căn cứ' } }]))
  })

  it('keeps the dialog and the typed reason when the server refuses the conclusion as pending ban', async () => {
    current = held()
    postReply = () => conflict('BAN_REQUEST_PENDING')
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Kết luận' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Vi phạm' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    expect(await within(dialog).findByText(/Ban trước\./)).toBeTruthy()
    expect((within(dialog).getByRole('textbox', { name: 'Lý do' }) as HTMLTextAreaElement).value).toBe('Vi phạm')
  })

  it('closes the dialog and reloads when the hold was lost meanwhile', async () => {
    current = held()
    postReply = () => conflict('CASE_HELD_BY_OTHER')
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Cảnh cáo' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'x' } })
    current = { ...base(), hold: { holderId: 9, holderName: 'Minh Đức', heldByMe: false, expiresAt: '2026-12-10T03:30:00Z', holder: { userId: 9, username: 'duc', displayName: 'Minh Đức', avatarUrl: null, status: 'ACTIVE', role: 'USER' } } }
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    expect(await screen.findByText('Người khác đang giữ vụ này.')).toBeTruthy()
    expect(screen.queryByRole('dialog')).toBeNull()
    expect(await screen.findByText('Đang giữ:')).toBeTruthy()
  })
})

describe('ModReportCasePage — evidence and warning again', () => {
  it('shows evidence thumbnails and opens the large image', async () => {
    const v = base()
    v.reports[0].evidenceUrls = ['https://cdn.example/a.png', 'https://cdn.example/b.png']
    current = v
    show()
    const open = await screen.findByRole('button', { name: 'Xem ảnh bằng chứng 1/2' })
    fireEvent.click(open)
    const dialog = await screen.findByRole('dialog')
    expect((within(dialog).getByRole('img') as HTMLImageElement).src).toBe('https://cdn.example/a.png')
    fireEvent.click(within(dialog).getByRole('button', { name: 'Ảnh sau' }))
    expect((within(dialog).getByRole('img') as HTMLImageElement).src).toBe('https://cdn.example/b.png')
    expect((within(dialog).getByRole('button', { name: 'Ảnh sau' }) as HTMLButtonElement).disabled).toBe(true)
  })

  it('shows a dash when a report has no evidence', async () => {
    show()
    await screen.findByRole('table', { name: 'Danh sách báo cáo' })
    expect(screen.queryByRole('button', { name: /Xem ảnh bằng chứng/ })).toBeNull()
  })

  it('warns straight away when the person was not warned in this case', async () => {
    current = held()
    postReply = () => ({ warningId: 1, userId: 4, level: 'MEDIUM', warningCount: 3, probationEndsAt: null, expiresAt: 'x' })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Cảnh cáo' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Quấy rối' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    await waitFor(() => expect(posts).toHaveLength(1))
  })

  it('asks again, showing what was already issued, before warning the same person twice in one case', async () => {
    const v = held()
    v.allowedActions.warnSubjects[0] = {
      ...v.allowedActions.warnSubjects[0], warningCount: 2, warningLevel: 'LIGHT', nextLevel: 'MEDIUM',
      priorWarnings: [{ issuedByName: 'Hà', reason: 'Nhắn tin quấy rối', issuedAt: '2026-12-10T01:00:00Z', levelAfter: 'LIGHT' }],
    }
    current = v
    postReply = () => ({ warningId: 2, userId: 4, level: 'MEDIUM', warningCount: 3, probationEndsAt: null, expiresAt: 'x' })
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Cảnh cáo' }))
    const dialog = await screen.findByRole('dialog')
    expect(within(dialog).getByText(/đã cảnh cáo 1 lần trong vụ này/)).toBeTruthy()
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Tái phạm' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))

    expect(await within(dialog).findByText('Đã cảnh cáo Lê Quốc Bình 1 lần trong vụ này')).toBeTruthy()
    expect(within(dialog).getByText(/Cảnh cáo nữa sẽ lên mức MEDIUM \(3 lần\)/)).toBeTruthy()
    expect(within(dialog).getByText('Nhắn tin quấy rối')).toBeTruthy()
    expect(posts).toEqual([])
    // While asking again, the form is not shown underneath.
    expect(within(dialog).queryByRole('textbox', { name: 'Lý do' })).toBeNull()

    fireEvent.click(within(dialog).getByRole('button', { name: 'Quay lại' }))
    expect(within(dialog).getByRole('textbox', { name: 'Lý do' })).toBeTruthy()
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    fireEvent.click(await within(dialog).findByRole('button', { name: 'Vẫn cảnh cáo' }))
    await waitFor(() => expect(posts).toEqual([{ path: '/mod/reports/7/warnings', body: { userId: 4, reason: 'Tái phạm' } }]))
  })

  it('explains that a ban request follows when the person is already at the ceiling', async () => {
    const v = held()
    v.allowedActions.warnSubjects[0] = {
      ...v.allowedActions.warnSubjects[0], warningCount: 5, warningLevel: 'HEAVY', atCeiling: true, nextLevel: null,
      priorWarnings: [{ issuedByName: 'Hà', reason: 'x', issuedAt: '2026-12-10T01:00:00Z', levelAfter: 'HEAVY' }],
    }
    current = v
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Cảnh cáo' }))
    const dialog = await screen.findByRole('dialog')
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Thêm' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Xác nhận' }))
    expect(await within(dialog).findByText(/vụ sẽ chuyển sang yêu cầu ban/)).toBeTruthy()
  })
})

describe('ModReportCasePage — leaving with something typed', () => {
  const openWarn = async () => {
    current = held()
    show()
    fireEvent.click(await screen.findByRole('button', { name: 'Cảnh cáo' }))
    return await screen.findByRole('dialog')
  }

  it('closes straight away when nothing was typed', async () => {
    const dialog = await openWarn()
    fireEvent.click(within(dialog).getByRole('button', { name: 'Hủy' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
  })

  it('asks before throwing away a typed reason, and keeps it when the moderator stays', async () => {
    const dialog = await openWarn()
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Đang viết dở' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Hủy' }))
    const ask = await screen.findByRole('dialog', { name: 'Bỏ nội dung đang nhập?' })
    fireEvent.click(within(ask).getByRole('button', { name: 'Tiếp tục nhập' }))
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'Bỏ nội dung đang nhập?' })).toBeNull())
    expect((screen.getByRole('textbox', { name: 'Lý do' }) as HTMLTextAreaElement).value).toBe('Đang viết dở')
  })

  it('discards the typed reason when the moderator confirms', async () => {
    const dialog = await openWarn()
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'Bỏ đi' } })
    fireEvent.click(within(dialog).getByRole('button', { name: 'Hủy' }))
    const ask = await screen.findByRole('dialog', { name: 'Bỏ nội dung đang nhập?' })
    fireEvent.click(within(ask).getByRole('button', { name: 'Bỏ' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(posts).toEqual([])
  })

  it('also asks when the dialog is closed with Escape', async () => {
    const dialog = await openWarn()
    fireEvent.change(within(dialog).getByRole('textbox', { name: 'Lý do' }), { target: { value: 'x' } })
    fireEvent.keyDown(dialog, { key: 'Escape' })
    expect(await screen.findByRole('dialog', { name: 'Bỏ nội dung đang nhập?' })).toBeTruthy()
  })

  it('warns before a tab close or reload only while the case is held', async () => {
    show()
    await screen.findByRole('button', { name: 'Nhận xử lý' })
    const free = new Event('beforeunload', { cancelable: true })
    window.dispatchEvent(free)
    expect(free.defaultPrevented).toBe(false)
    cleanup()
    current = held()
    show()
    await screen.findByRole('button', { name: 'Cảnh cáo' })
    const holding = new Event('beforeunload', { cancelable: true })
    window.dispatchEvent(holding)
    expect(holding.defaultPrevented).toBe(true)
  })
})

describe('ModReportCasePage — people are shown with avatar and a profile link', () => {
  it('shows the avatar and a profile link for the reported person and the reporters, and none for a deleted account', async () => {
    show()
    await screen.findByRole('heading', { level: 1, name: 'Vụ báo cáo #7' })
    expect(screen.getByRole('link', { name: 'Lê Quốc Bình' }).getAttribute('href')).toBe('/mod/users/4')
    expect(screen.getByRole('link', { name: 'Phạm Ngọc Lan' }).getAttribute('href')).toBe('/mod/users/3')
    expect(document.querySelector('img[src="https://cdn.example/binh.webp"]')).toBeTruthy()
    expect(document.querySelector('img[src="https://cdn.example/lan.webp"]')).toBeTruthy()
    expect(screen.queryByRole('link', { name: 'Chi' })).toBeNull()
    expect(screen.getAllByText(/Người dùng đã xóa/).length).toBeGreaterThan(0)
  })
})

describe('ModReportCasePage — leaving the screen while holding the case', () => {
  function showInRouter(path = '/mod/reports/7') {
    const client = new QueryClient({ defaultOptions: { queries: { retry: false } } })
    const router = createMemoryRouter([
      { path: '/mod/reports/:id', element: <ModReportCasePage /> },
      { path: '/mod/users/:id', element: <p>trang cá nhân</p> },
    ], { initialEntries: [path] })
    render(<QueryClientProvider client={client}><RouterProvider router={router} /></QueryClientProvider>)
    return router
  }

  it('asks before following a link away, stays on request, and leaves when confirmed', async () => {
    current = held()
    const router = showInRouter()
    await screen.findByRole('button', { name: 'Cảnh cáo' })
    fireEvent.click(screen.getByRole('link', { name: 'Phạm Ngọc Lan' }))
    const ask = await screen.findByRole('dialog', { name: 'Rời khỏi vụ?' })
    fireEvent.click(within(ask).getByRole('button', { name: 'Ở lại' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
    expect(router.state.location.pathname).toBe('/mod/reports/7')

    fireEvent.click(screen.getByRole('link', { name: 'Phạm Ngọc Lan' }))
    fireEvent.click(within(await screen.findByRole('dialog', { name: 'Rời khỏi vụ?' })).getByRole('button', { name: 'Rời đi' }))
    await waitFor(() => expect(router.state.location.pathname).toBe('/mod/users/3'))
  })

  it('does not ask when the case is not held', async () => {
    const router = showInRouter()
    await screen.findByRole('button', { name: 'Nhận xử lý' })
    fireEvent.click(screen.getByRole('link', { name: 'Phạm Ngọc Lan' }))
    await waitFor(() => expect(router.state.location.pathname).toBe('/mod/users/3'))
  })
})
