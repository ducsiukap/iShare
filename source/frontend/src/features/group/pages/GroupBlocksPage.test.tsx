import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import GroupBlocksPage from './GroupBlocksPage'

const f = vi.hoisted(() => ({
  getGroup: vi.fn(),
  listGroupBlocks: vi.fn(),
  unblockJoinUser: vi.fn(),
}))

vi.mock('../api', () => ({
  getGroup: f.getGroup,
  listGroupBlocks: f.listGroupBlocks,
  unblockJoinUser: f.unblockJoinUser,
}))

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.getGroup.mockReset()
  f.listGroupBlocks.mockReset()
  f.unblockJoinUser.mockReset()
})

function renderBlocks() {
  return render(
    <MemoryRouter initialEntries={['/g/5/blocked']}>
      <Routes>
        <Route path="/g/:id/blocked" element={<GroupBlocksPage />} />
      </Routes>
    </MemoryRouter>,
  )
}

it('renders blocked list read-only when LOCKED and removes row on desired-state unblock', async () => {
  f.getGroup.mockResolvedValueOnce({
    id: 5,
    name: 'Lớp 12A',
    description: null,
    privacy: 'PRIVATE',
    modState: 'LOCKED',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['MANAGE_BLOCKS'],
  })
  f.listGroupBlocks.mockResolvedValueOnce({
    items: [
      {
        blockId: 1,
        user: { id: 30, displayName: 'Lê Văn Bình', username: 'binh_le10', avatarUrl: null, profileUrl: '/u/binh_le10' },
      },
    ],
    nextCursor: null,
  })

  const { unmount } = renderBlocks()
  expect(await screen.findByText('Lê Văn Bình')).toBeTruthy()
  expect(screen.getByText('Nhóm đang bị khóa')).toBeTruthy()
  expect((screen.getByRole('button', { name: 'Bỏ chặn' }) as HTMLButtonElement).disabled).toBe(true)
  unmount()

  f.getGroup.mockResolvedValueOnce({
    id: 5,
    name: 'Lớp 12A',
    description: null,
    privacy: 'PRIVATE',
    modState: 'NORMAL',
    isPreApprovalOn: false,
    isAnonymousOn: true,
    viewerRole: 'OWNER',
    posts: [],
    nextCursor: null,
    allowedActions: ['MANAGE_BLOCKS'],
  })
  f.listGroupBlocks.mockResolvedValueOnce({
    items: [
      {
        blockId: 1,
        user: { id: 30, displayName: 'Lê Văn Bình', username: 'binh_le10', avatarUrl: null, profileUrl: '/u/binh_le10' },
      },
    ],
    nextCursor: null,
  })
  f.unblockJoinUser.mockResolvedValueOnce({ groupId: 5, userId: 30, blocked: false })

  renderBlocks()
  fireEvent.click(await screen.findByRole('button', { name: 'Bỏ chặn' }))
  await waitFor(() => expect(f.unblockJoinUser).toHaveBeenCalledWith(5, 30))
  await waitFor(() => expect(screen.getByText('Chưa có ai bị chặn')).toBeTruthy())
})
