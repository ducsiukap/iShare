import type { ReactNode } from 'react'
import { cx } from '@/shared/format'

export interface SwitchProps {
  /** Nói điều được bật, không nói trạng thái. */
  label: ReactNode
  /** Hậu quả khi bật. */
  description?: ReactNode
  checked: boolean
  onCheckedChange: (checked: boolean) => void
  disabled?: boolean
  className?: string
}

/** Switch (UI-KIT 4.4): `<button role="switch" aria-checked>`; có hiệu lực ngay, không cần nút Lưu. */
export function Switch({ label, description, checked, onCheckedChange, disabled, className }: SwitchProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      disabled={disabled}
      className={cx('is-switch', className)}
      onClick={() => onCheckedChange(!checked)}
    >
      <span className="is-switch__track">
        <span className="is-switch__thumb" />
      </span>
      {description ? (
        <span className="is-switch__text">
          {label}
          <span className="is-switch__desc">{description}</span>
        </span>
      ) : (
        label
      )}
    </button>
  )
}
