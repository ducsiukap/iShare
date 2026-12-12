import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { createRef } from 'react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import {
  MentionPopoverList,
  type MentionPopoverRef,
} from './MentionPopover'
import { createMentionSuggestion } from './mentionSuggestion'

const f = vi.hoisted(() => ({
  getMentionSuggestions: vi.fn(),
}))

vi.mock('../api', () => ({
  getMentionSuggestions: f.getMentionSuggestions,
}))

const SUGGESTIONS = [
  { userId: 11, username: 'minhanh', displayName: 'Nguyễn Minh Anh', avatarUrl: null },
  { userId: 12, username: 'ngoclan', displayName: 'Phạm Ngọc Lan', avatarUrl: null },
]

beforeEach(() => {
  vi.useFakeTimers()
  f.getMentionSuggestions.mockReset()
})

afterEach(() => {
  vi.useRealTimers()
  cleanup()
})

it('renders .is-pop options and handles keyboard ArrowDown + Enter', () => {
  const command = vi.fn()
  const ref = createRef<MentionPopoverRef>()

  render(<MentionPopoverList ref={ref} items={SUGGESTIONS} command={command} />)

  const listbox = screen.getByRole('listbox', { name: 'Gợi ý nhắc tên' })
  expect(listbox.className).toContain('is-pop')
  const options = screen.getAllByRole('option')
  expect(options).toHaveLength(2)
  expect(options[0].className).toContain('is-opt')
  expect(screen.getByText('@minhanh')).toBeTruthy()
  expect(screen.getByText('Phạm Ngọc Lan')).toBeTruthy()

  act(() => {
    ref.current?.onKeyDown(new KeyboardEvent('keydown', { key: 'ArrowDown' }))
  })
  expect(options[1].getAttribute('aria-selected')).toBe('true')

  act(() => {
    ref.current?.onKeyDown(new KeyboardEvent('keydown', { key: 'Enter' }))
  })
  expect(command).toHaveBeenCalledWith(SUGGESTIONS[1])
})

it('renders empty state and handles mouseDown selection', () => {
  const command = vi.fn()
  const { rerender } = render(<MentionPopoverList items={[]} command={command} />)
  expect(screen.getByText('Không tìm thấy người dùng phù hợp')).toBeTruthy()

  rerender(<MentionPopoverList items={SUGGESTIONS} command={command} />)
  fireEvent.mouseDown(screen.getByText('Nguyễn Minh Anh'))
  expect(command).toHaveBeenCalledWith(SUGGESTIONS[0])
})

it('debounces 300ms and skips IME composing queries', async () => {
  f.getMentionSuggestions.mockResolvedValue(SUGGESTIONS)
  const suggestion = createMentionSuggestion({ contextKind: 'POST', groupId: 7 })

  const signal = new AbortController().signal
  const composingItems = await suggestion.items?.({
    query: 'ng',
    editor: { view: { composing: true } } as never,
    signal,
  })
  expect(composingItems).toEqual([])
  expect(f.getMentionSuggestions).not.toHaveBeenCalled()

  const promise = suggestion.items?.({
    query: 'nguyen',
    editor: { view: { composing: false } } as never,
    signal,
  })
  expect(f.getMentionSuggestions).not.toHaveBeenCalled()

  await act(async () => {
    await vi.advanceTimersByTimeAsync(300)
  })
  const result = await promise
  expect(f.getMentionSuggestions).toHaveBeenCalledWith('nguyen', 'POST', {
    postId: undefined,
    groupId: 7,
    signal: expect.any(AbortSignal),
  })
  expect(result).toEqual(SUGGESTIONS)
})
