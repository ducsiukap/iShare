import { useTranslation } from 'react-i18next'
import { formatDate } from '@/shared/format'
import { Icon } from './Icon'

export interface BadgeProps {
  /** Tên huy hiệu theo FR (5 mốc điểm, BR-M12-11). */
  name: string
  /** Thời điểm đạt (ISO) — dòng "Đạt dd/mm/yyyy". */
  achievedAt?: string | null
}

/**
 * Badge (UI-KIT 4.1): huy hiệu đã đạt, trình bày tiết chế (DD-UI-05).
 * Không hiện huy hiệu chưa đạt hay tiến độ tới huy hiệu (BR-M12-13).
 */
export function Badge({ name, achievedAt }: BadgeProps) {
  const { t } = useTranslation()
  return (
    <span className="is-badge">
      <span className="is-badge__ic">
        <Icon name="workspace_premium" size="sm" />
      </span>
      <span>
        <span className="is-badge__name">{name}</span>
        {achievedAt ? (
          <>
            <br />
            <span className="is-badge__date">{t('ui.badge.achieved', { date: formatDate(achievedAt) })}</span>
          </>
        ) : null}
      </span>
    </span>
  )
}

/** Dấu "Ngôi sao tuần" (bảng xếp hạng tab Tuần, hồ sơ). */
export function WeeklyStar() {
  const { t } = useTranslation()
  return (
    <span className="is-star">
      <Icon name="star-fill" size="xs" />
      {t('ui.badge.weeklyStar')}
    </span>
  )
}
