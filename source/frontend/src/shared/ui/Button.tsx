import type { ButtonHTMLAttributes, ReactNode, Ref } from 'react'
import { cx } from '@/shared/format'
import { Icon, type IconName } from './Icon'
import { Anchor } from './Link'
import { buttonClass } from './utils'

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'text' | 'text-primary'

export interface ButtonProps extends Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'type'> {
  /** primary: việc chính (tối đa một nút chính mỗi vùng); text, text-primary: chỉ trong EmptyState, ErrorState (DD-UI-36). */
  variant?: ButtonVariant
  size?: 'md' | 'sm'
  icon?: IconName
  /** Đang xử lý: `aria-busy`, khóa bấm, icon xoay; nhãn nên ở dạng tiếp diễn ("Đang đăng…"). */
  busy?: boolean
  /** Có thì render liên kết thay cho nút. */
  href?: string
  fullWidth?: boolean
  type?: 'button' | 'submit' | 'reset'
  ref?: Ref<HTMLButtonElement>
  children: ReactNode
}

/** Button (UI-KIT 4.3). */
export function Button({
  variant = 'secondary',
  size = 'md',
  icon,
  busy = false,
  href,
  fullWidth = false,
  type = 'button',
  className,
  disabled,
  children,
  ...rest
}: ButtonProps) {
  const classes = cx(buttonClass(variant, size, fullWidth), className)
  const iconEl = busy ? <Icon name="progress_activity" size="sm" spin /> : icon ? <Icon name={icon} size="sm" /> : null
  if (href && !disabled && !busy) {
    return (
      <Anchor href={href} className={classes}>
        {iconEl}
        {children}
      </Anchor>
    )
  }
  return (
    <button type={type} className={classes} disabled={disabled || busy} aria-busy={busy || undefined} {...rest}>
      {iconEl}
      {children}
    </button>
  )
}
