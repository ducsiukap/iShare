import { cx } from '@/shared/format'
import { ICON_PATHS, type IconName } from './icons'

export type { IconName }
export type IconSize = 'md' | 'sm' | 'xs'

export interface IconProps {
  name: IconName
  /** md 24px (`is-ic`), sm 20px, xs 16px. */
  size?: IconSize
  /** Có nhãn thì icon được đọc (`role="img"`); không có thì `aria-hidden`. */
  label?: string
  spin?: boolean
  className?: string
}

/** Icon Material Symbols Sharp chèn SVG trực tiếp, tô bằng `currentColor` (UI-KIT §1). */
export function Icon({ name, size = 'md', label, spin = false, className }: IconProps) {
  return (
    <svg
      className={cx('is-ic', size !== 'md' && `is-ic--${size}`, spin && 'is-spin', className)}
      viewBox="0 -960 960 960"
      role={label ? 'img' : undefined}
      aria-label={label}
      aria-hidden={label ? undefined : true}
      focusable="false"
    >
      <path d={ICON_PATHS[name]} />
    </svg>
  )
}
