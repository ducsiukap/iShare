import { useTranslation } from 'react-i18next'
import { cx, formatNumber } from '@/shared/format'
import { Avatar } from './Avatar'
import { WeeklyStar } from './Badge'
import { Link } from './Link'

export interface LeaderboardRowProps {
  /** Đồng hạng hiện cùng số. */
  rank: number
  /** `null`: "[Người dùng đã xóa]", cả dòng chữ `ink-muted` (BR-M12-21). */
  user: { displayName: string; username: string; avatarUrl?: string | null } | null
  /** Điểm trong chu kỳ. */
  points: number
  /** Ngôi sao tuần — chỉ tab Tuần. */
  weeklyStar?: boolean
}

/**
 * LeaderboardRow (UI-KIT 4.5): một dòng trong `<List ordered>` của Bảng xếp hạng (SCR-M12-01).
 * Không tô dòng của người đang xem, không hiện Lớp/Khối (BR-M12-29).
 */
export function LeaderboardRow({ rank, user, points, weeklyStar = false }: LeaderboardRowProps) {
  const { t } = useTranslation()
  return (
    <li className={cx('is-rank', !user && 'is-rank--deleted')}>
      <span className="is-rank__n">{rank}</span>
      {user ? <Avatar name={user.displayName} src={user.avatarUrl} /> : <Avatar deleted />}
      <span className="is-li__main">
        {user ? (
          <>
            <Link href={`/u/${user.username}`} quiet className="is-li__title">
              {user.displayName}
            </Link>
            <span className="is-li__sub">@{user.username}</span>
          </>
        ) : (
          <span className="is-li__title">{t('ui.user.deleted')}</span>
        )}
      </span>
      <span>{weeklyStar ? <WeeklyStar /> : null}</span>
      <span className="is-rank__score">{t('ui.leaderboard.points', { count: formatNumber(points) })}</span>
    </li>
  )
}
