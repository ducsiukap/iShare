import { cx } from '@/shared/format'
import type { ButtonVariant } from './Button'

/** Hàm phụ của UI Kit (tách khỏi tệp component để Fast Refresh hoạt động). */

/** Chữ cái đầu: chữ đầu của từ đầu (họ) và từ cuối (tên gọi), tối đa 2 chữ (UI-KIT Avatar). */
export function initials(name: string): string {
  const words = name.trim().split(/\s+/).filter(Boolean)
  if (words.length === 0) return ''
  const first = words[0][0] ?? ''
  const last = words.length > 1 ? (words[words.length - 1][0] ?? '') : ''
  return (first + last).toLocaleUpperCase('vi-VN')
}

/** Đường dẫn trong app (`/…`) đi qua router; còn lại là `<a>` thường. */
export function isInternalHref(href: string): boolean {
  return href.startsWith('/') && !href.startsWith('//')
}

export function buttonClass(variant: ButtonVariant = 'secondary', size: 'md' | 'sm' = 'md', fullWidth = false) {
  return cx('is-btn', variant !== 'secondary' && `is-btn--${variant}`, size === 'sm' && 'is-btn--sm', fullWidth && 'is-btn--block')
}

/** Id phụ cho gợi ý, lỗi, bộ đếm của một ô nhập — nối vào `aria-describedby`. */
export function fieldIds(id: string) {
  return { hint: `${id}-hint`, error: `${id}-error`, count: `${id}-count` }
}

export function describedBy(id: string, opts: { hint?: unknown; error?: unknown; count?: unknown }) {
  const ids = fieldIds(id)
  const parts = [opts.error ? ids.error : null, opts.hint ? ids.hint : null, opts.count ? ids.count : null]
  return parts.filter(Boolean).join(' ') || undefined
}

/** Các số trang cần hiện: đầu, cuối, quanh trang hiện tại; `null` là dấu "…". */
export function pageItems(page: number, totalPages: number): Array<number | null> {
  const keep = new Set([0, totalPages - 1, page - 1, page, page + 1])
  const items: Array<number | null> = []
  for (let i = 0; i < totalPages; i++) {
    if (keep.has(i)) items.push(i)
    else if (items[items.length - 1] !== null) items.push(null)
  }
  return items
}

const VN_OFFSET_MS = 7 * 60 * 60 * 1000

/** ISO UTC → chuỗi `yyyy-MM-ddTHH:mm` theo giờ VN cho `<input type="datetime-local">` (DEC-127). */
export function isoToVnLocal(iso: string): string {
  return new Date(new Date(iso).getTime() + VN_OFFSET_MS).toISOString().slice(0, 16)
}

/** Chuỗi `yyyy-MM-ddTHH:mm` (giờ VN) → ISO UTC. */
export function vnLocalToIso(local: string): string {
  return new Date(new Date(`${local}:00Z`).getTime() - VN_OFFSET_MS).toISOString()
}

/** Đếm từ (bình luận ≤1.000 từ — BR-M04). */
export function countWords(text: string): number {
  const trimmed = text.trim()
  return trimmed ? trimmed.split(/\s+/).length : 0
}
