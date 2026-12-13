import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { GroupContentRemovalAction } from './GroupContentRemovalAction'

const f = vi.hoisted(() => ({
  removeGroupContent: vi.fn(),
}))

vi.mock('../api', () => ({
  removeGroupContent: f.removeGroupContent,
}))

afterEach(() => {
  cleanup()
})

beforeEach(() => {
  f.removeGroupContent.mockReset()
})

it('renders confirm dialog without reason input, sends zero requests on cancel, and calls POST /content-removals for POST and COMMENT', async () => {
  f.removeGroupContent.mockResolvedValue({
    groupId: 5,
    targetType: 'POST',
    targetId: 77,
    isRemovedFromGroup: true,
    changed: true,
  })
  const onClose = vi.fn()
  const onRemoved = vi.fn()

  const { unmount } = render(
    <GroupContentRemovalAction
      open
      groupId={5}
      targetType="POST"
      targetId={77}
      onClose={onClose}
      onRemoved={onRemoved}
    />,
  )

  expect(screen.queryByRole('textbox')).toBeNull()
  fireEvent.click(screen.getByRole('button', { name: 'Hủy' }))
  expect(f.removeGroupContent).not.toHaveBeenCalled()
  expect(onClose).toHaveBeenCalledTimes(1)

  fireEvent.click(screen.getByRole('button', { name: 'Gỡ khỏi nhóm' }))
  await waitFor(() =>
    expect(f.removeGroupContent).toHaveBeenCalledWith(5, { targetType: 'POST', targetId: 77 }),
  )
  expect(onRemoved).toHaveBeenCalledTimes(1)
  unmount()

  f.removeGroupContent.mockResolvedValueOnce({
    groupId: 5,
    targetType: 'COMMENT',
    targetId: 99,
    isRemovedFromGroup: true,
    changed: true,
  })

  render(
    <GroupContentRemovalAction
      open
      groupId={5}
      targetType="COMMENT"
      targetId={99}
      onClose={onClose}
      onRemoved={onRemoved}
    />,
  )

  fireEvent.click(screen.getByRole('button', { name: 'Gỡ khỏi nhóm' }))
  await waitFor(() =>
    expect(f.removeGroupContent).toHaveBeenCalledWith(5, { targetType: 'COMMENT', targetId: 99 }),
  )
})
