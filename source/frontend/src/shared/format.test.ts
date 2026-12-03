import { describe, expect, it } from 'vitest'
import { cx, dayKey, formatDate, formatDateTime, formatFileSize, formatRelative, formatTime } from './format'

describe('format (giờ Asia/Ho_Chi_Minh — DEC-127)', () => {
  it('hiển thị theo giờ VN, dạng artboard', () => {
    expect(formatDateTime('2026-11-08T01:30:00Z')).toBe('08/11/2026, 08:30')
    expect(formatDate('2026-11-07T18:00:00Z')).toBe('08/11/2026') // 01:00 sáng 08/11 giờ VN
    expect(formatTime('2026-11-08T13:05:00Z')).toBe('20:05')
    expect(dayKey('2026-11-07T17:59:00Z')).toBe('2026-11-08')
  })

  it('thời gian tương đối', () => {
    const now = new Date('2026-11-08T05:00:00Z') // 12:00 giờ VN
    expect(formatRelative('2026-11-08T04:55:00Z', now)).toBe('5 phút trước')
    expect(formatRelative('2026-11-08T04:59:50Z', now)).toBe('1 phút trước')
    expect(formatRelative('2026-11-08T02:00:00Z', now)).toBe('3 giờ trước')
    expect(formatRelative('2026-11-07T10:00:00Z', now)).toBe('Hôm qua')
    expect(formatRelative('2026-11-01T10:00:00Z', now)).toBe('01/11/2026')
  })

  it('dung lượng và ghép class', () => {
    expect(formatFileSize(1_258_291)).toBe('1,2 MB')
    expect(formatFileSize(340 * 1024)).toBe('340 KB')
    expect(cx('is-btn', false, null, 'is-btn--primary')).toBe('is-btn is-btn--primary')
  })
})
