import type { ReactNode } from 'react'
import { cx } from '@/shared/format'
import { Icon, type IconName } from './Icon'

export type StatusTone = 'neutral' | 'success' | 'warning' | 'danger' | 'info'

export interface StatusLabelProps {
  tone?: StatusTone
  /** `--plain`: chỉ chữ và icon, không nền (dòng meta). */
  plain?: boolean
  icon?: IconName
  /** Chữ trạng thái đúng thuật ngữ FR. */
  children: ReactNode
}

/** StatusLabel (UI-KIT 4.1): trạng thái nghiệp vụ; không chỉ dựa vào màu (luôn có chữ). */
export function StatusLabel({ tone = 'neutral', plain = false, icon, children }: StatusLabelProps) {
  return (
    <span className={cx('is-status', tone !== 'neutral' && `is-status--${tone}`, plain && 'is-status--plain')}>
      {icon ? <Icon name={icon} size="xs" /> : null}
      {children}
    </span>
  )
}
