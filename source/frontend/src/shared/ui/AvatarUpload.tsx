import { useRef, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Avatar } from './Avatar'
import { Button } from './Button'
import { Icon } from './Icon'

export interface AvatarUploadProps {
  /** Tên hiển thị — chữ cái đầu khi chưa có ảnh. */
  name: string
  /** Ảnh hiện tại hoặc ảnh xem trước (object URL). */
  src?: string | null
  /** Tệp chọn từ máy — feature kiểm JPEG/PNG/WebP ≤5MB (DEC-021) rồi tải lên. */
  onSelect: (file: File) => void
  onRemove?: () => void
  error?: ReactNode
  busy?: boolean
}

/** AvatarUpload (UI-KIT 4.4): xem trước tròn + Chọn ảnh / Gỡ ảnh. */
export function AvatarUpload({ name, src, onSelect, onRemove, error, busy = false }: AvatarUploadProps) {
  const { t } = useTranslation()
  const inputRef = useRef<HTMLInputElement>(null)
  return (
    <div className="is-avup">
      <Avatar name={name} src={src} size="lg" />
      <div className="is-avup__side">
        <span className="is-strong">{t('ui.avatarUpload.label')}</span>
        <div className="is-row">
          <Button size="sm" busy={busy} onClick={() => inputRef.current?.click()}>
            {t('ui.avatarUpload.choose')}
          </Button>
          {src && onRemove ? (
            <Button variant="ghost" size="sm" onClick={onRemove}>
              {t('ui.avatarUpload.remove')}
            </Button>
          ) : null}
        </div>
        {error ? (
          <p className="is-field__error">
            <Icon name="error" size="xs" />
            {error}
          </p>
        ) : (
          <p className="is-field__hint">{t('ui.avatarUpload.hint')}</p>
        )}
        <input
          ref={inputRef}
          type="file"
          accept="image/jpeg,image/png,image/webp"
          hidden
          onChange={(e) => {
            const file = e.target.files?.[0]
            if (file) onSelect(file)
            e.target.value = ''
          }}
        />
      </div>
    </div>
  )
}
