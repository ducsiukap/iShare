import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'
import type { ReactNode } from 'react'
import { routes as administrationRoutes } from '@/features/administration/routes'
import { routes as postRoutes } from '@/features/post/routes'
import { ConversationItem } from '@/shared/ui/ConversationItem'
import { LeaderboardRow } from '@/shared/ui/LeaderboardRow'
import { MessageBubble } from '@/shared/ui/MessageBubble'
import { NotificationItem } from '@/shared/ui/NotificationItem'
import { TrendingRow } from '@/shared/ui/TrendingRow'

function wrap(node: ReactNode) {
  return render(<MemoryRouter>{node}</MemoryRouter>)
}

/** Các điểm đổi theo UI-KIT 1.2 và routes 1.1 (audit G1–G4, 2026-12-05). */
describe('UI-KIT 1.2', () => {
  it('LeaderboardRow không tô dòng của người đang xem (BR-M12-29)', () => {
    const { container } = wrap(
      <ol>
        <LeaderboardRow rank={2} user={{ displayName: 'Mai Anh', username: 'maianh_11' }} points={18} />
      </ol>,
    )
    expect(container.querySelector('.is-rank--me')).toBeNull()
  })

  it('TrendingRow: Tag hiện "#tên" và điểm', () => {
    wrap(
      <ol>
        <TrendingRow rank={1} kind="tag" name="onthi" href="/search?tag=onthi" points={9} />
      </ol>,
    )
    expect(screen.getByRole('link', { name: '#onthi' })).toBeTruthy()
    expect(screen.getByText('9 điểm')).toBeTruthy()
  })

  it('ConversationItem: chưa đọc là dấu chấm, không có số (FR-M16-03.06)', () => {
    const { container } = wrap(<ConversationItem href="/messages/1" name="Trần Minh Đức" lastRecalled unread muted />)
    expect(screen.getByRole('img', { name: 'Có tin chưa đọc' })).toBeTruthy()
    expect(screen.getByRole('img', { name: 'Đã tắt thông báo' })).toBeTruthy()
    expect(screen.getByText('Tin nhắn đã bị thu hồi')).toBeTruthy()
    expect(container.querySelector('.is-counter')).toBeNull()
  })

  it('NotificationItem: các trạng thái đề xuất vai trò', () => {
    const text = <>Admin đề xuất bạn làm Moderator.</>
    const { rerender } = wrap(<NotificationItem text={text} time="2026-11-09T02:00:00Z" proposal={{ state: 'invalid' }} />)
    expect((screen.getByRole('button', { name: 'Chấp nhận' }) as HTMLButtonElement).disabled).toBe(true)
    rerender(
      <MemoryRouter>
        <NotificationItem text={text} time="2026-11-09T02:00:00Z" proposal={{ state: 'answered', answer: 'accepted' }} />
      </MemoryRouter>,
    )
    expect(screen.getByText('Đã chấp nhận')).toBeTruthy()
    expect(screen.queryByRole('button')).toBeNull()
    rerender(
      <MemoryRouter>
        <NotificationItem text={text} time="2026-11-09T02:00:00Z" href="/notifications" proposal={{ state: 'superseded' }} />
      </MemoryRouter>,
    )
    expect(screen.queryByRole('button')).toBeNull()
    expect(screen.queryByText('Đã hết hạn')).toBeNull()
  })

  it('MessageBubble: "Đã gửi" hoặc người đã đọc; người gửi đã xóa tài khoản', () => {
    const { rerender } = wrap(<MessageBubble mine text="Ok" time="2026-11-09T12:00:00Z" receipt="sent" />)
    expect(screen.getByText(/Đã gửi/)).toBeTruthy()
    rerender(
      <MemoryRouter>
        <MessageBubble sender={{ name: 'Dũng' }} showSender senderState="deleted" text="Chào" time="2026-11-09T12:00:00Z" receipt={[{ name: 'Chi' }, { name: 'Lan' }]} />
      </MemoryRouter>,
    )
    expect(screen.getByText('[Người dùng đã xóa]')).toBeTruthy()
    expect(screen.getByRole('img', { name: 'Đã xem: Chi, Lan' })).toBeTruthy()
  })
})

describe('routes 1.1', () => {
  it('có /mod/users/:id (SCR-M08-07) và /p/:id/review', () => {
    expect(administrationRoutes.find((r) => r.paths.includes('/mod/users/:id'))?.guard).toBe('MODERATOR')
    expect(postRoutes.find((r) => r.paths.includes('/p/:id/review'))?.guard).toBe('auth')
  })
})
