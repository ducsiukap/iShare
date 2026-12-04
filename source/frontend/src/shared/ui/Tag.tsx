import { useTranslation } from 'react-i18next'
import { cx } from '@/shared/format'
import { Icon } from './Icon'
import { Anchor } from './Link'

export interface TagProps {
  /** Không kèm #; component tự thêm. */
  name: string
  /** Mặc định `/search?tag={name}`; `null` để hiện tĩnh. */
  href?: string | null
  /** Có thì hiện nút gỡ (TagInput, chip bộ lọc). */
  onRemove?: () => void
  /** Tag đã bị vô hiệu hóa (gạch ngang, chỉ trong Quản lý Tag). */
  off?: boolean
}

/** Tag (UI-KIT 4.1). */
export function Tag({ name, href, onRemove, off = false }: TagProps) {
  const { t } = useTranslation()
  const label = `#${name}`
  const classes = cx('is-tag', off && 'is-tag--off')
  if (onRemove || off || href === null) {
    return (
      <span className={classes}>
        {label}
        {onRemove ? (
          <button type="button" className="is-tag__x" aria-label={t('ui.tag.remove', { name: label })} onClick={onRemove}>
            <Icon name="close" size="xs" />
          </button>
        ) : null}
      </span>
    )
  }
  return (
    <Anchor className={classes} href={href ?? `/search?tag=${encodeURIComponent(name)}`}>
      {label}
    </Anchor>
  )
}
