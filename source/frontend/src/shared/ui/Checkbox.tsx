import { useEffect, useRef, type InputHTMLAttributes, type ReactNode } from 'react'
import { cx } from '@/shared/format'

export interface CheckboxProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'type'> {
  label: ReactNode
  /** Chọn tất cả dòng trong bảng khi mới chọn một phần. */
  indeterminate?: boolean
  description?: ReactNode
}

/** Checkbox (UI-KIT 4.4): `<input type="checkbox">` thật trong `<label>`. */
export function Checkbox({ label, indeterminate = false, description, className, ...rest }: CheckboxProps) {
  const ref = useRef<HTMLInputElement>(null)
  useEffect(() => {
    if (ref.current) ref.current.indeterminate = indeterminate
  }, [indeterminate])
  return (
    <label className={cx('is-check', className)}>
      <input ref={ref} type="checkbox" {...rest} /> {label}
      {description ? <span className="is-switch__desc">{description}</span> : null}
    </label>
  )
}
