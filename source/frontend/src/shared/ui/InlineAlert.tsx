import type { ReactNode } from 'react'
import { Icon, type IconName } from './Icon'

export type AlertTone = 'info' | 'success' | 'warning' | 'danger'

const TONE_ICON: Record<AlertTone, IconName> = {
  info: 'info',
  success: 'check_circle',
  warning: 'warning',
  danger: 'error',
}

export interface InlineAlertProps {
  tone?: AlertTone
  title: ReactNode
  /** Mô tả. */
  children?: ReactNode
  /** Ví dụ "Khiếu nại cảnh cáo này" (DD-UI-44). */
  actions?: ReactNode
}

/** InlineAlert (UI-KIT 4.9): `role="alert"` cho lỗi, `role="status"` cho phần còn lại. */
export function InlineAlert({ tone = 'info', title, children, actions }: InlineAlertProps) {
  return (
    <div className={`is-alert is-alert--${tone}`} role={tone === 'danger' ? 'alert' : 'status'}>
      <span className={`is-alert__ic is-tone-${tone}`}>
        <Icon name={TONE_ICON[tone]} size="sm" />
      </span>
      <div className="is-alert__body">
        <p className="is-alert__title">{title}</p>
        {children ? <p className="is-alert__text">{children}</p> : null}
        {actions ? <div className="is-alert__acts">{actions}</div> : null}
      </div>
    </div>
  )
}
