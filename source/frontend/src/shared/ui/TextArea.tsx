import { useId, type ReactNode, type Ref, type TextareaHTMLAttributes } from 'react'
import { cx } from '@/shared/format'
import { Field } from './Field'
import { describedBy } from './utils'

export interface TextAreaProps extends TextareaHTMLAttributes<HTMLTextAreaElement> {
  label: ReactNode
  hideLabel?: boolean
  hint?: ReactNode
  error?: ReactNode
  optional?: boolean
  /** Giới hạn ký tự hiện trên bộ đếm (bio ≤155, banner ≤200). Không chặn gõ — vượt thì báo lỗi. */
  maxChars?: number
  characterCount?: number
  ref?: Ref<HTMLTextAreaElement>
}

/** TextArea (UI-KIT 4.4): bộ đếm có `aria-live="polite"`. */
export function TextArea({ label, hideLabel, hint, error, optional, maxChars, characterCount, id: idProp, rows = 4, className, value, ...rest }: TextAreaProps) {
  const autoId = useId()
  const id = idProp ?? autoId
  const count = maxChars && typeof value === 'string' ? characterCount ?? value.length : undefined
  return (
    <Field id={id} label={label} hideLabel={hideLabel} optional={optional} hint={hint} error={error} count={count} max={maxChars}>
      <textarea
        id={id}
        rows={rows}
        className={cx('is-input', className)}
        value={value}
        aria-invalid={error || (count !== undefined && maxChars !== undefined && count > maxChars) ? true : undefined}
        aria-describedby={describedBy(id, { hint, error, count: count !== undefined })}
        {...rest}
      />
    </Field>
  )
}
