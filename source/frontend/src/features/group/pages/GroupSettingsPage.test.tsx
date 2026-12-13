import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import GroupSettingsPage from './GroupSettingsPage'

const f = vi.hoisted(() => ({
  getGroup: vi.fn(),
  getGroupSettings: vi.fn(),
  updateGroupSettings: vi.fn(),
  deleteGroup: vi.fn(),
  navigate: vi.fn(),
}))

vi.mock('../api', () => ({
  getGroup: f.getGroup,
  getGroupSettings: f.getGroupSettings,
  updateGroupSettings: f.updateGroupSettings,
  deleteGroup: f.deleteGroup,
}))

vi.mock('react-router', async (importOriginal) => {
  const actual = await importOriginal<typeof import('react-router')>()
  return {
    ...actual,
    useNavigate: () => f.navigate,
  }
})

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.getGroup.mockReset()
  f.getGroupSettings.mockReset()
  f.updateGroupSettings.mockReset()
  f.deleteGroup.mockReset()
  f.navigate.mockReset()
})

function renderSettings() {
  return render(
    <MemoryRouter initialEntries={['/g/5/settings']}>
      <Routes>
        <Route path="/g/:id/settings" element={<GroupSettingsPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

it('preserves dirty draft on 400/409 error and disables controls when LOCKED', async () => {
  f.getGroup.mockResolvedValue({
    id: 5,
    name: 'Ôn thi Toán',
    description: 'Trao đổi Toán lớp 11',
    privacy: 'PUBLIC',
    modState: 'NORMAL',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['EDIT_SETTINGS', 'DELETE_GROUP'],
  })
  f.getGroupSettings.mockResolvedValue({
    id: 5,
    name: 'Ôn thi Toán',
    description: 'Trao đổi Toán lớp 11',
    privacy: 'PUBLIC',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    joinQuestion: '',
    acceptedCount: 0,
  })
  f.updateGroupSettings.mockRejectedValueOnce(new ApiError(409, 'Nhóm đang bị khóa', null))

  const { unmount } = renderSettings()
  const nameInput = (await screen.findByLabelText('Tên nhóm')) as HTMLInputElement
  fireEvent.change(nameInput, { target: { value: 'Ôn thi Toán nâng cao' } })
  fireEvent.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))

  expect(await screen.findByText('Nhóm đang bị khóa')).toBeTruthy()
  expect(nameInput.value).toBe('Ôn thi Toán nâng cao')
  unmount()

  f.getGroup.mockResolvedValueOnce({
    id: 5,
    name: 'Ôn thi Toán',
    description: null,
    privacy: 'PUBLIC',
    modState: 'LOCKED',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['EDIT_SETTINGS'],
  })

  renderSettings()
  const lockedInput = (await screen.findByLabelText('Tên nhóm')) as HTMLInputElement
  expect(lockedInput.disabled).toBe(true)
  expect((screen.getByRole('button', { name: 'Lưu thay đổi' }) as HTMLButtonElement).disabled).toBe(true)
})

it('confirms group deletion and navigates to /groups', async () => {
  f.getGroup.mockResolvedValue({
    id: 5,
    name: 'Ôn thi Toán',
    description: null,
    privacy: 'PUBLIC',
    modState: 'NORMAL',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['EDIT_SETTINGS', 'DELETE_GROUP'],
  })
  f.getGroupSettings.mockResolvedValue({
    id: 5,
    name: 'Ôn thi Toán',
    description: null,
    privacy: 'PUBLIC',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    joinQuestion: '',
    acceptedCount: 0,
  })
  f.deleteGroup.mockResolvedValue({ id: 5, isDeleted: true })

  renderSettings()
  fireEvent.click(await screen.findByRole('button', { name: 'Xóa nhóm' }))
  fireEvent.click(screen.getByRole('button', { name: 'Xác nhận xóa nhóm' }))

  await waitFor(() => expect(f.deleteGroup).toHaveBeenCalledWith(5))
  expect(f.navigate).toHaveBeenCalledWith('/groups')
})
