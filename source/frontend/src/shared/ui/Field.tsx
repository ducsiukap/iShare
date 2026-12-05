import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Icon } from './Icon'
import { fieldIds } from './utils'

export interface FieldProps {
  id: string
  label: ReactNode
  /** Nhãn chỉ cho trình đọc màn hình (ví dụ ô lựa chọn của bình chọn). */
  hideLabel?: boolean
  optional?: boolean
  hint?: ReactNode
  error?: ReactNode
  /** Bộ đếm "n/max" — chỉ hiện khi có cả `count` và `max`. */
  count?: number
  max?: number
  /** Đếm từ thay vì ký tự ("n/1.000 từ"). */
  countUnit?: 'char' | 'word'
  children: ReactNode
}

/** Khung chung của ô nhập: nhãn luôn hiện, gợi ý và lỗi dưới ô (UI-KIT 4.4, QF-07/08). */
export function Field({ id, label, hideLabel, optional, hint, error, count, max, countUnit = 'char', children }: FieldProps) {
  const { t } = useTranslation()
  const ids = fieldIds(id)
  const showCount = count !== undefined && max !== undefined
  const over = showCount && count > max
  const countText = showCount
    ? countUnit === 'word'
      ? t('ui.field.wordCount', { count, max: max.toLocaleString('vi-VN') })
      : `${count}/${max}`
    : null
  return (
    <div className="is-field">
      <label className={hideLabel ? 'is-sr' : 'is-field__label'} htmlFor={id}>
        {label}
        {optional ? <span className="is-field__opt"> {t('ui.field.optional')}</span> : null}
      </label>
      {children}
      {error ? (
        <p className="is-field__error" id={ids.error}>
          <Icon name="error" size="xs" />
          {error}
        </p>
      ) : null}
      {hint || showCount ? (
        <div className="is-field__foot">
          {hint ? (
            <p className="is-field__hint" id={ids.hint}>
              {hint}
            </p>
          ) : (
            <span />
          )}
          {showCount ? (
            <span className="is-field__count" id={ids.count} aria-live="polite" data-over={over || undefined}>
              {countText}
            </span>
          ) : null}
        </div>
      ) : null}
    </div>
  )
}
