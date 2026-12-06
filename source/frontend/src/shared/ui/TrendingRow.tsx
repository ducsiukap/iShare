import { useTranslation } from 'react-i18next'
import { formatNumber } from '@/shared/format'
import { Icon } from './Icon'
import { Link } from './Link'

export interface TrendingRowProps {
  /** Mỗi mục một hạng riêng (thứ tự do M05 cung cấp). */
  rank: number
  /** topic: có icon Chủ đề; tag: hiện "#tên". */
  kind: 'topic' | 'tag'
  name: string
  /** `/search?topic=…` hoặc `/search?tag=…`. */
  href: string
  /** Điểm Trending (>0). */
  points: number
}

/**
 * TrendingRow (UI-KIT 4.5): một dòng Trending Chủ đề hoặc Trending Tag ở tab Thịnh hành (SCR-M14-01,
 * FR-M14-02.06, .10). Đặt trong `<List ordered>`; ghép từ class có sẵn, không thêm class mới.
 */
export function TrendingRow({ rank, kind, name, href, points }: TrendingRowProps) {
  const { t } = useTranslation()
  return (
    <li className="is-li">
      <span className="is-li__lead is-rank__n app-trend-rank">{rank}</span>
      <span className="is-li__main">
        <Link href={href} quiet className="is-li__title app-trend-name">
          {kind === 'topic' ? <Icon name="category" size="sm" /> : null}
          {kind === 'tag' ? `#${name}` : name}
        </Link>
      </span>
      <span className="is-li__end is-rank__score">{t('ui.leaderboard.points', { count: formatNumber(points) })}</span>
    </li>
  )
}
