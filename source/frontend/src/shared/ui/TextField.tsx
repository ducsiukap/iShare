import { useId, useState, type InputHTMLAttributes, type ReactNode, type Ref } from 'react'
import { useTranslation } from 'react-i18next'
import { cx } from '@/shared/format'
import { Button } from './Button'
import { Field } from './Field'
import { describedBy } from './utils'
import { IconButton } from './IconButton'

export interface TextFieldProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'size'> {
  label: ReactNode
  hideLabel?: boolean
  hint?: ReactNode
  error?: ReactNode
  optional?: boolean
  size?: 'md' | 'sm'
  /** Chỉ đọc kèm nút Sao chép (link mời). */
  copyable?: boolean
  onCopied?: () => void
  /** Có `maxLength` và `value` là chuỗi thì hiện bộ đếm. */
  showCount?: boolean
  ref?: Ref<HTMLInputElement>
}

/** TextField (UI-KIT 4.4): thường, mật khẩu (hiện/ẩn), chỉ đọc + Sao chép. Không xóa dữ liệu khi lỗi (QF-08). */
export function TextField({
  label,
  hideLabel,
  hint,
  error,
  optional,
  size = 'md',
  copyable = false,
  onCopied,
  showCount = true,
  id: idProp,
  type = 'text',
  className,
  maxLength,
  value,
  ...rest
}: TextFieldProps) {
  const { t } = useTranslation()
  const autoId = useId()
  const id = idProp ?? autoId
  const [revealed, setRevealed] = useState(false)
  const count = showCount && maxLength && typeof value === 'string' ? value.length : undefined
  const input = (
    <input
      id={id}
      className={cx('is-input', size === 'sm' && 'is-input--sm', className)}
      type={type === 'password' && revealed ? 'text' : type}
      maxLength={maxLength}
      value={value}
      readOnly={copyable || rest.readOnly}
      aria-invalid={error ? true : undefined}
      aria-describedby={describedBy(id, { hint, error, count: count !== undefined })}
      {...rest}
    />
  )
  let control = input
  if (type === 'password') {
    control = (
      <div className="is-inputwrap">
        {input}
        <span className="is-inputwrap__end">
          <IconButton
            size="sm"
            icon={revealed ? 'visibility_off' : 'visibility'}
            label={revealed ? t('ui.field.hidePassword') : t('ui.field.showPassword')}
            onClick={() => setRevealed((v) => !v)}
          />
        </span>
      </div>
    )
  } else if (copyable) {
    control = (
      <div className="is-inputwrap is-inputwrap--wide">
        {input}
        <span className="is-inputwrap__end">
          <Button
            variant="ghost"
            size="sm"
            onClick={() => {
              void navigator.clipboard?.writeText(String(value ?? ''))
              onCopied?.()
            }}
          >
            {t('ui.field.copy')}
          </Button>
        </span>
      </div>
    )
  }
  return (
    <Field id={id} label={label} hideLabel={hideLabel} optional={optional} hint={hint} error={error} count={count} max={maxLength}>
      {control}
    </Field>
  )
}
