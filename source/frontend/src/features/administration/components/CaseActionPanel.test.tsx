import { act, cleanup, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import '@/shared/i18n'
import { CaseActionPanel } from './CaseActionPanel'
import { remainingMinutes } from '../model'
import type { CaseView } from '../types'

const NOW = Date.parse('2026-12-13T03:00:00Z')

function view(expiresAt: string | null, heldByMe = true): CaseView {
  return {
    id: 7, targetType: 'USER', status: 'OPEN', priority: 12, openedAt: '2026-12-13T02:00:00Z', banRequested: false,
    hold: { holderId: 2, holderName: 'Hà', heldByMe, expiresAt, holder: null },
    target: { kind: 'USER', userId: 4, username: 'binh', displayName: 'Bình', status: 'ACTIVE', role: 'USER', avatarUrl: null },
    subject: { userId: 4, username: 'binh', displayName: 'Bình', role: 'USER', warningLevel: 'CLEAN', warningCount: 0, probationEndsAt: null, hasActiveBan: false },
    reports: [], history: [], actions: [],
    allowedActions: { canClaim: false, canHideContent: false, canReviewFlag: false, warnSubjects: [], canBan: false, groupActions: [], canConclude: true, canConcludeActionTaken: true, banPreview: null },
    conclusion: null,
  }
}
const show = (v: CaseView, onHoldExpired = vi.fn()) => {
  render(<MemoryRouter><CaseActionPanel view={v} disabled={false} claiming={false} onClaim={() => undefined} onOpen={() => undefined} onHoldExpired={onHoldExpired} /></MemoryRouter>)
  return onHoldExpired
}

beforeEach(() => { vi.useFakeTimers({ now: NOW }) })
afterEach(() => { cleanup(); vi.useRealTimers() })

describe('remainingMinutes', () => {
  it('rounds up to whole minutes, and is null once the time is over', () => {
    const at = (ms: number) => new Date(NOW + ms).toISOString()
    expect(remainingMinutes(at(30 * 60_000), NOW)).toBe(30)
    expect(remainingMinutes(at(28 * 60_000 + 1), NOW)).toBe(29)
    expect(remainingMinutes(at(60_000), NOW)).toBe(1)
    expect(remainingMinutes(at(20_000), NOW)).toBe(1)
    expect(remainingMinutes(at(0), NOW)).toBeNull()
    expect(remainingMinutes(at(-5000), NOW)).toBeNull()
  })
})

describe('CaseActionPanel — time left on the hold', () => {
  it('shows only the minutes left, on the right of the "Xử lý" row, and counts down', () => {
    show(view(new Date(NOW + 28 * 60_000).toISOString()))
    const timer = screen.getByRole('timer')
    expect(timer.textContent).toBe('28 phút')
    expect(timer.getAttribute('aria-label')).toBe('Còn 28 phút')
    expect(timer.parentElement?.querySelector('h2')?.textContent).toBe('Xử lý')
    expect(screen.queryByText(/Tự nhả/)).toBeNull()
    act(() => { vi.advanceTimersByTime(60_000) })
    expect(screen.getByRole('timer').textContent).toBe('27 phút')
  })

  it('stays on "1 phút" during the last minute instead of counting seconds', () => {
    show(view(new Date(NOW + 45_000).toISOString()))
    expect(screen.getByRole('timer').textContent).toBe('1 phút')
    act(() => { vi.advanceTimersByTime(30_000) })
    expect(screen.getByRole('timer').textContent).toBe('1 phút')
  })

  it('says "Hết giờ" and asks the screen to reload once, when the time runs out', () => {
    const expired = show(view(new Date(NOW + 3_000).toISOString()))
    act(() => { vi.advanceTimersByTime(5_000) })
    expect(screen.getByRole('timer').textContent).toBe('Hết giờ')
    act(() => { vi.advanceTimersByTime(5_000) })
    expect(expired).toHaveBeenCalledTimes(1)
  })

  it('shows no countdown to someone who is not the holder', () => {
    show(view(new Date(NOW + 28 * 60_000).toISOString(), false))
    expect(screen.queryByRole('timer')).toBeNull()
  })
})
