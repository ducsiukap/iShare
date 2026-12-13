import { act, cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api'
import { AllChatMuteToggle } from './AllChatMuteToggle'
import { MuteConversationToggle } from './MuteConversationToggle'
import { MutePostToggle } from './MutePostToggle'

const f = vi.hoisted(() => ({
  getPostMute: vi.fn(),
  mutePost: vi.fn(),
  unmutePost: vi.fn(),
  muteConversation: vi.fn(),
  unmuteConversation: vi.fn(),
  getGlobalChatMute: vi.fn(),
  setGlobalChatMute: vi.fn(),
  generation: 1,
  session: {
    epoch: 'epoch-1',
    status: 'ready' as 'ready' | 'guest',
    user: { id: 10, username: 'lan', displayName: 'Lan', role: 'USER' as const },
    access: { destination: 'APP' as const },
  },
}))

vi.mock('../api', () => ({
  getPostMute: f.getPostMute,
  mutePost: f.mutePost,
  unmutePost: f.unmutePost,
  muteConversation: f.muteConversation,
  unmuteConversation: f.unmuteConversation,
  getGlobalChatMute: f.getGlobalChatMute,
  setGlobalChatMute: f.setGlobalChatMute,
}))

vi.mock('@/shared/auth', () => ({
  useSession: () => f.session,
}))

vi.mock('@/shared/authCoordinator', () => ({
  authCoordinator: {
    getSession: () => f.session,
    captureGeneration: () => f.generation,
  },
}))

beforeEach(() => {
  f.generation = 1
  f.session.epoch = 'epoch-1'
  f.session.status = 'ready'
  f.getPostMute.mockReset()
  f.mutePost.mockReset()
  f.unmutePost.mockReset()
  f.muteConversation.mockReset()
  f.unmuteConversation.mockReset()
  f.getGlobalChatMute.mockReset()
  f.setGlobalChatMute.mockReset()
})

afterEach(() => {
  cleanup()
})

describe('MutePostToggle', () => {
  it('loads initial state and toggles mute/unmute with rollback on error', async () => {
    f.getPostMute.mockResolvedValueOnce({ targetId: 701, muted: false })
    f.mutePost.mockResolvedValueOnce({ targetId: 701, muted: true })
    f.unmutePost.mockRejectedValueOnce(new ApiError(503, 'Dịch vụ tạm thời không khả dụng', null))

    render(<MutePostToggle postId={701} />)

    const toggle = await screen.findByRole('switch')
    await waitFor(() => expect(toggle.getAttribute('aria-checked')).toBe('false'))
    expect(f.getPostMute).toHaveBeenCalledWith(701)

    await act(async () => {
      fireEvent.click(toggle)
    })
    expect(f.mutePost).toHaveBeenCalledWith(701)
    expect(toggle.getAttribute('aria-checked')).toBe('true')

    // Failing unmute keeps committed state = true and shows error
    await act(async () => {
      fireEvent.click(toggle)
    })
    expect(f.unmutePost).toHaveBeenCalledWith(701)
    expect(toggle.getAttribute('aria-checked')).toBe('true')
    expect(screen.getByText('Dịch vụ tạm thời không khả dụng')).toBeTruthy()
  })

  it('does not call API or render for guest', () => {
    f.session.status = 'guest'
    const { container } = render(<MutePostToggle postId={701} />)
    expect(container.firstChild).toBeNull()
    expect(f.getPostMute).not.toHaveBeenCalled()
  })
})

describe('MuteConversationToggle', () => {
  it('uses initialMuted prop without extra GET and updates on PUT/DELETE', async () => {
    f.muteConversation.mockResolvedValueOnce({ targetId: 71, muted: true })
    f.unmuteConversation.mockResolvedValueOnce({ targetId: 71, muted: false })

    render(<MuteConversationToggle conversationId={71} initialMuted={false} />)

    const toggle = screen.getByRole('switch')
    expect(toggle.getAttribute('aria-checked')).toBe('false')

    await act(async () => {
      fireEvent.click(toggle)
    })
    expect(f.muteConversation).toHaveBeenCalledWith(71)
    expect(toggle.getAttribute('aria-checked')).toBe('true')

    await act(async () => {
      fireEvent.click(toggle)
    })
    expect(f.unmuteConversation).toHaveBeenCalledWith(71)
    expect(toggle.getAttribute('aria-checked')).toBe('false')
  })
})

describe('AllChatMuteToggle', () => {
  it('loads global setting and ignores stale epoch response', async () => {
    let resolveToggle!: (value: { targetId: null; muted: boolean; allChatMuted: boolean }) => void
    f.getGlobalChatMute.mockResolvedValue({ targetId: null, muted: false, allChatMuted: false })
    f.setGlobalChatMute.mockImplementationOnce(() => new Promise((r) => { resolveToggle = r }))

    render(<AllChatMuteToggle />)

    const toggle = await screen.findByRole('switch')
    await waitFor(() => expect(toggle.getAttribute('aria-checked')).toBe('false'))

    act(() => {
      fireEvent.click(toggle)
    })
    expect(f.setGlobalChatMute).toHaveBeenCalledWith(true)

    // Session epoch changes before response returns -> stale response ignored
    f.session.epoch = 'epoch-2'
    await act(async () => {
      resolveToggle({ targetId: null, muted: true, allChatMuted: true })
    })
    expect(toggle.getAttribute('aria-checked')).toBe('false')
  })
})
