import { cx } from '@/shared/format'

export interface CounterProps {
  /** Quá 99 hiện "99+"; bằng 0 thì ẩn. */
  value: number
  /** `--muted`: số lượng trong tab. */
  muted?: boolean
  /**
   * Nhãn đầy đủ cho trình đọc màn hình ("2 tin chưa đọc"). Không có thì Counter `aria-hidden` —
   * khi đó số phải nằm trong nhãn của nút chứa nó.
   */
  label?: string
}

/** Counter (UI-KIT 4.1). */
export function Counter({ value, muted = false, label }: CounterProps) {
  if (value <= 0) return null
  return (
    <span className={cx('is-counter', muted && 'is-counter--muted')} aria-label={label} aria-hidden={label ? undefined : true}>
      {value > 99 ? '99+' : value}
    </span>
  )
}

/** Chấm "chưa đọc" (thông báo). */
export function UnreadDot({ label }: { label: string }) {
  return <span className="is-dot" role="img" aria-label={label} />
}
