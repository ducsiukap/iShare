import { useTranslation } from 'react-i18next'
import { cx } from '@/shared/format'
import { Icon } from './Icon'
import { initials } from './utils'

export interface AvatarProps {
  /** Tên hiển thị; lấy chữ cái đầu khi chưa có ảnh. */
  name?: string
  src?: string | null
  size?: 'sm' | 'md' | 'lg'
  /** Bài ẩn danh: avatar trung tính. */
  anonymous?: boolean
  /** "[Người dùng đã xóa]": avatar trung tính. */
  deleted?: boolean
  /** Đứng một mình (không có tên cạnh bên) thì đặt nhãn; mặc định `aria-hidden`. */
  label?: string
  className?: string
}

/** Avatar (UI-KIT 4.1): 28 / 40 / 96px. */
export function Avatar({ name = '', src, size = 'md', anonymous = false, deleted = false, label, className }: AvatarProps) {
  const { t } = useTranslation()
  const classes = cx('is-avatar', size !== 'md' && `is-avatar--${size}`, (anonymous || deleted) && 'is-avatar--muted', className)
  if (anonymous || deleted) {
    const text = label ?? (anonymous ? t('ui.avatar.anonymous') : t('ui.avatar.deleted'))
    return (
      <span className={classes} role={label ? 'img' : undefined} aria-label={label ? text : undefined} aria-hidden={label ? undefined : true}>
        <Icon name="person" size={size === 'sm' ? 'xs' : 'sm'} />
      </span>
    )
  }
  return (
    <span className={classes} role={label ? 'img' : undefined} aria-label={label} aria-hidden={label ? undefined : true}>
      {src ? <img src={src} alt="" /> : initials(name)}
    </span>
  )
}
