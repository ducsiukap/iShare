import { useId, type ReactNode, type Ref, type SelectHTMLAttributes } from 'react'
import { cx } from '@/shared/format'
import { Field } from './Field'
import { describedBy } from './utils'
import { Icon } from './Icon'

export interface SelectOption {
  value: string
  label: string
  disabled?: boolean
}

export interface SelectProps extends Omit<SelectHTMLAttributes<HTMLSelectElement>, 'size'> {
  label: ReactNode
  hideLabel?: boolean
  options: SelectOption[]
  hint?: ReactNode
  error?: ReactNode
  optional?: boolean
  size?: 'md' | 'sm'
  ref?: Ref<HTMLSelectElement>
}

/** Select (UI-KIT 4.4): `<select>` gốc cho danh sách ngắn, cố định. */
export function Select({ label, hideLabel, options, hint, error, optional, size = 'md', id: idProp, className, ...rest }: SelectProps) {
  const autoId = useId()
  const id = idProp ?? autoId
  return (
    <Field id={id} label={label} hideLabel={hideLabel} optional={optional} hint={hint} error={error}>
      <div className="is-selectwrap">
        <select
          id={id}
          className={cx('is-input is-select', size === 'sm' && 'is-input--sm', className)}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy(id, { hint, error })}
          {...rest}
        >
          {options.map((o) => (
            <option key={o.value} value={o.value} disabled={o.disabled}>
              {o.label}
            </option>
          ))}
        </select>
        <Icon name="keyboard_arrow_down" size={size === 'sm' ? 'xs' : 'sm'} />
      </div>
    </Field>
  )
}
