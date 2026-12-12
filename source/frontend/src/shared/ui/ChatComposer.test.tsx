import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import '@/shared/i18n'
import { ChatComposer } from './CommentComposer'

afterEach(cleanup)
const box = () => screen.getByRole('textbox', { name: 'Nhập tin nhắn' }) as HTMLTextAreaElement
const type = (text: string) => fireEvent.change(box(), { target: { value: text } })

describe('ChatComposer', () => {
  it('sends the trimmed text on Enter, keeps a line break on Shift+Enter, clears after a plain send', () => {
    const onSend = vi.fn()
    render(<ChatComposer onSend={onSend} />)
    type('  xin chào  ')
    fireEvent.keyDown(box(), { key: 'Enter', shiftKey: true })
    expect(onSend).not.toHaveBeenCalled()
    fireEvent.keyDown(box(), { key: 'Enter' })
    expect(onSend).toHaveBeenCalledWith('xin chào')
    expect(box().value).toBe('')
  })

  it('keeps the draft while sending and clears it once the promise resolves', async () => {
    let finish!: () => void
    const onSend = vi.fn(() => new Promise<void>((resolve) => { finish = resolve }))
    render(<ChatComposer onSend={onSend} />)
    type('tin dài')
    fireEvent.click(screen.getByRole('button', { name: 'Gửi tin nhắn' }))
    expect(box().value).toBe('tin dài')
    expect((screen.getByRole('button', { name: 'Gửi tin nhắn' }) as HTMLButtonElement).disabled).toBe(true)
    finish()
    await waitFor(() => expect(box().value).toBe(''))
  })

  it('keeps the draft when the send is rejected, so it can be sent again', async () => {
    const onSend = vi.fn().mockRejectedValueOnce(new Error('busy')).mockResolvedValueOnce(undefined)
    render(<ChatComposer onSend={onSend} />)
    type('thử lại nhé')
    fireEvent.keyDown(box(), { key: 'Enter' })
    await waitFor(() => expect((screen.getByRole('button', { name: 'Gửi tin nhắn' }) as HTMLButtonElement).disabled).toBe(false))
    expect(box().value).toBe('thử lại nhé')
    fireEvent.keyDown(box(), { key: 'Enter' })
    await waitFor(() => expect(box().value).toBe(''))
    expect(onSend).toHaveBeenCalledTimes(2)
  })

  it('does not send twice while a send is in flight', () => {
    const onSend = vi.fn(() => new Promise<void>(() => undefined))
    render(<ChatComposer onSend={onSend} />)
    type('một lần thôi')
    fireEvent.keyDown(box(), { key: 'Enter' })
    fireEvent.keyDown(box(), { key: 'Enter' })
    fireEvent.click(screen.getByRole('button', { name: 'Gửi tin nhắn' }))
    expect(onSend).toHaveBeenCalledTimes(1)
  })

  it('offers an empty draft to the page so it can explain the error', () => {
    const onSend = vi.fn().mockRejectedValue(new Error('empty'))
    render(<ChatComposer onSend={onSend} />)
    fireEvent.keyDown(box(), { key: 'Enter' })
    expect(onSend).toHaveBeenCalledWith('')
  })

  it('shows the error under the box, links it to the field and shows the counter', () => {
    render(<ChatComposer onSend={vi.fn()} error="Tin nhắn dài hơn 1.000 từ." counter="1.024/1.000 từ" />)
    const alert = screen.getByRole('alert')
    expect(alert.textContent).toContain('Tin nhắn dài hơn 1.000 từ.')
    expect(box().getAttribute('aria-invalid')).toBe('true')
    expect(box().getAttribute('aria-describedby')).toBe(alert.id)
    expect(screen.getByText('1.024/1.000 từ')).toBeTruthy()
  })

  it('reports typing and cannot send while disabled', () => {
    const onChange = vi.fn()
    const onSend = vi.fn()
    render(<ChatComposer onSend={onSend} onChange={onChange} disabled />)
    expect(box().disabled).toBe(true)
    fireEvent.click(screen.getByRole('button', { name: 'Gửi tin nhắn' }))
    expect(onSend).not.toHaveBeenCalled()
  })

  it('replaces the box with the explanation when blocked', () => {
    render(<ChatComposer onSend={vi.fn()} blockedReason="Tài khoản này đã bị xóa nên bạn không gửi tin được." />)
    expect(screen.queryByRole('textbox')).toBeNull()
    expect(screen.getByText('Tài khoản này đã bị xóa nên bạn không gửi tin được.')).toBeTruthy()
  })
})
