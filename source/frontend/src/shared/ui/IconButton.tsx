import type { ButtonHTMLAttributes, Ref } from 'react'
import { cx } from '@/shared/format'
import { Icon, type IconName } from './Icon'

export interface IconButtonProps extends Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'type' | 'children'> {
  icon: IconName
  /** Bắt buộc: thành `aria-label`. Có `badge` thì nhãn phải nói cả số (ví dụ "Thông báo, 3 chưa đọc"). */
  label: string
  size?: 'md' | 'sm'
  /** `--outline`: có viền. */
  outline?: boolean
  /** Nút bật/tắt: `aria-pressed`. */
  pressed?: boolean
  /** Counter ở góc (chuông, tin nhắn). Bằng 0 thì ẩn. */
  badge?: number
  type?: 'button' | 'submit'
  ref?: Ref<HTMLButtonElement>
}

/** IconButton (UI-KIT 4.3): nút chỉ có icon, luôn có `aria-label`; vùng bấm ≥ 32×32 (QF-04). */
export function IconButton({
  icon,
  label,
  size = 'md',
  outline = false,
  pressed,
  badge,
  type = 'button',
  className,
  ...rest
}: IconButtonProps) {
  return (
    <button
      type={type}
      className={cx('is-iconbtn', size === 'sm' && 'is-iconbtn--sm', outline && 'is-iconbtn--outline', className)}
      aria-label={label}
      aria-pressed={pressed}
      {...rest}
    >
      <Icon name={icon} size={size === 'sm' ? 'sm' : 'md'} />
      {badge ? (
        <span className="is-counter" aria-hidden="true">
          {badge > 99 ? '99+' : badge}
        </span>
      ) : null}
    </button>
  )
}
