import { useTranslation } from 'react-i18next'
import { Icon } from './Icon'
import { IconButton } from './IconButton'

export interface BannerProps {
  /** Văn bản thuần ≤200 ký tự; dài thì xuống dòng. */
  message: string
  /** info: thông báo chung; warning: báo bảo trì. */
  tone?: 'info' | 'warning'
  /** Người xem đóng được. */
  onDismiss?: () => void
}

/** Banner (UI-KIT 4.9): banner toàn trang dưới thanh trên cùng (SCR-SHARED-02). */
export function Banner({ message, tone = 'info', onDismiss }: BannerProps) {
  const { t } = useTranslation()
  return (
    <div className={tone === 'warning' ? 'is-banner is-banner--warning' : 'is-banner'} role="region" aria-label={t('ui.banner.label')}>
      <Icon name={tone === 'warning' ? 'build' : 'campaign'} size="sm" className={`is-tone-${tone}`} />
      <p className="is-banner__text">{message}</p>
      {onDismiss ? <IconButton icon="close" size="sm" label={t('ui.banner.close')} onClick={onDismiss} /> : null}
    </div>
  )
}
