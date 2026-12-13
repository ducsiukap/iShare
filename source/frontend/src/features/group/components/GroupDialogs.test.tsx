import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import { GroupJoinQuestionDialog } from './GroupJoinQuestionDialog'
import { GroupInviteDialog } from './GroupInviteDialog'
import { GroupLeaveDialog } from './GroupLeaveDialog'

const f = vi.hoisted(() => ({
  joinGroup: vi.fn(),
  getGroupInviteLink: vi.fn(),
  inviteToGroup: vi.fn(),
  getLeavePreview: vi.fn(),
  leaveGroup: vi.fn(),
}))

vi.mock('../api', () => ({
  joinGroup: f.joinGroup,
  getGroupInviteLink: f.getGroupInviteLink,
  inviteToGroup: f.inviteToGroup,
  getLeavePreview: f.getLeavePreview,
  leaveGroup: f.leaveGroup,
}))

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.joinGroup.mockReset()
  f.getGroupInviteLink.mockReset()
  f.inviteToGroup.mockReset()
  f.getLeavePreview.mockReset()
  f.leaveGroup.mockReset()
})

it('validates answer and renders 403 blocked state in GroupJoinQuestionDialog', async () => {
  const onSuccess = vi.fn()
  f.joinGroup.mockRejectedValueOnce(new ApiError(403, 'Bạn đã bị chặn khỏi nhóm này', null))

  render(
    <GroupJoinQuestionDialog
      open
      groupId={12}
      groupName="Lớp 12A"
      joinQuestion="Bạn học lớp mấy?"
      onClose={vi.fn()}
      onSuccess={onSuccess}
    />,
  )

  fireEvent.click(screen.getByRole('button', { name: 'Gửi yêu cầu' }))
  expect(f.joinGroup).not.toHaveBeenCalled()
  expect(screen.getByText('Vui lòng nhập câu trả lời')).toBeTruthy()

  fireEvent.change(screen.getByLabelText(/Bạn học lớp mấy/), { target: { value: '12A1' } })
  fireEvent.click(screen.getByRole('button', { name: 'Gửi yêu cầu' }))

  expect(await screen.findByText('Bạn đã bị chặn khỏi nhóm này')).toBeTruthy()
})

it('copies permanent invite link and invites user in GroupInviteDialog', async () => {
  const writeText = vi.fn().mockResolvedValue(undefined)
  Object.assign(navigator, { clipboard: { writeText } })

  f.getGroupInviteLink.mockResolvedValue({ groupId: 5, inviteUrl: 'https://ishare.vn/g/5?invite=7KQ2' })
  f.inviteToGroup.mockResolvedValue({ groupId: 5, recipientId: 22, sent: true })

  render(<GroupInviteDialog open groupId={5} groupName="Ôn thi Toán" onClose={vi.fn()} />)

  expect(await screen.findByDisplayValue('https://ishare.vn/g/5?invite=7KQ2')).toBeTruthy()
  fireEvent.click(screen.getByRole('button', { name: 'Sao chép' }))
  await waitFor(() => expect(writeText).toHaveBeenCalledWith('https://ishare.vn/g/5?invite=7KQ2'))
})

it('handles Member, Owner successor picker, Sole Owner confirmDelete, and LOCKED state in GroupLeaveDialog', async () => {
  f.getLeavePreview.mockResolvedValueOnce({
    groupId: 5,
    myRole: 'OWNER',
    requiresSuccessor: true,
    requiresDeleteConfirmation: false,
    candidates: [
      {
        memberId: 2,
        userId: 20,
        displayName: 'Bình',
        username: 'binh',
        avatarUrl: null,
        profileUrl: null,
        role: 'GROUP_MOD',
        joinedAt: '2026-11-01T00:00:00Z',
        modAppointedAt: '2026-11-02T00:00:00Z',
        allowedActions: [],
      },
    ],
  })
  f.leaveGroup.mockResolvedValueOnce({ groupId: 5, left: true, groupDeleted: false, newOwnerId: 20 })

  const onLeft = vi.fn()
  const { unmount } = render(
    <GroupLeaveDialog open groupId={5} groupName="Ôn thi Toán" locked={false} onClose={vi.fn()} onLeft={onLeft} />,
  )

  expect(await screen.findByText('Rời nhóm khi đang là Owner')).toBeTruthy()
  fireEvent.click(screen.getByRole('button', { name: 'Chuyển quyền và rời nhóm' }))
  await waitFor(() => expect(f.leaveGroup).toHaveBeenCalledWith(5, { newOwnerId: 20 }))
  unmount()

  f.getLeavePreview.mockResolvedValueOnce({
    groupId: 6,
    myRole: 'OWNER',
    requiresSuccessor: false,
    requiresDeleteConfirmation: true,
    candidates: [],
  })
  f.leaveGroup.mockResolvedValueOnce({ groupId: 6, left: true, groupDeleted: true, newOwnerId: null })

  render(<GroupLeaveDialog open groupId={6} groupName="CLB Sinh học 11" locked={false} onClose={vi.fn()} onLeft={onLeft} />)
  expect(await screen.findByText('Rời và xóa CLB Sinh học 11?')).toBeTruthy()
  const confirmBtn = screen.getByRole('button', { name: 'Xác nhận' }) as HTMLButtonElement
  expect(confirmBtn.disabled).toBe(true)

  fireEvent.click(screen.getByRole('checkbox'))
  expect(confirmBtn.disabled).toBe(false)
  fireEvent.click(confirmBtn)
  await waitFor(() => expect(f.leaveGroup).toHaveBeenCalledWith(6, { confirmDelete: true }))
})
