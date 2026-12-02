import type { ReactNode } from 'react'

export interface RadioOption {
  value: string
  label: ReactNode
  description?: ReactNode
  disabled?: boolean
}

export interface RadioGroupProps {
  /** Nội dung `legend`. */
  legend: ReactNode
  name: string
  options: RadioOption[]
  value: string | null
  onChange: (value: string) => void
  disabled?: boolean
}

/** Radio (UI-KIT 4.4): nhóm `<input type="radio">` cùng `name` trong `fieldset` + `legend`; phím mũi tên do trình duyệt lo. */
export function RadioGroup({ legend, name, options, value, onChange, disabled }: RadioGroupProps) {
  return (
    <fieldset className="is-fieldset" disabled={disabled}>
      <legend>{legend}</legend>
      {options.map((o) => (
        <label key={o.value} className="is-check">
          <input
            type="radio"
            name={name}
            value={o.value}
            checked={value === o.value}
            disabled={o.disabled}
            onChange={() => onChange(o.value)}
          />{' '}
          {o.label}
          {o.description ? <span className="is-switch__desc">{o.description}</span> : null}
        </label>
      ))}
    </fieldset>
  )
}
