import { useId, type ReactNode } from 'react'
import { Field } from './Field'
import { describedBy, isoToVnLocal, vnLocalToIso } from './utils'

export interface DateTimeFieldProps {
  label: ReactNode
  /** Thời điểm ISO-8601 UTC (hoặc null khi trống); ô hiển thị theo giờ Việt Nam (DEC-127). */
  value: string | null
  onChange: (iso: string | null) => void
  min?: string
  max?: string
  hint?: ReactNode
  error?: ReactNode
  id?: string
}

/** DateTimeField (UI-KIT 4.4): ô ngày giờ gốc; giá trị vào/ra là ISO UTC, hiển thị giờ VN. */
export function DateTimeField({ label, value, onChange, min, max, hint, error, id: idProp }: DateTimeFieldProps) {
  const autoId = useId()
  const id = idProp ?? autoId
  return (
    <Field id={id} label={label} hint={hint} error={error}>
      <input
        id={id}
        className="is-input"
        type="datetime-local"
        value={value ? isoToVnLocal(value) : ''}
        min={min ? isoToVnLocal(min) : undefined}
        max={max ? isoToVnLocal(max) : undefined}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, { hint, error })}
        onChange={(e) => onChange(e.target.value ? vnLocalToIso(e.target.value) : null)}
      />
    </Field>
  )
}
