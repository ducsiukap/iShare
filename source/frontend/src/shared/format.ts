import { t } from './i18n'

/** DEC-127: mọi hiển thị và mốc ngày tính theo Asia/Ho_Chi_Minh (UTC+7, không đổi giờ mùa hè). */
export const APP_TIME_ZONE = 'Asia/Ho_Chi_Minh'

const partsFormatter = new Intl.DateTimeFormat('en-GB', {
  timeZone: APP_TIME_ZONE,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})
const relativeFormatter = new Intl.RelativeTimeFormat('vi', { numeric: 'always' })

function parts(iso: string) {
  const p: Record<string, string> = {}
  for (const { type, value } of partsFormatter.formatToParts(new Date(iso))) p[type] = value
  return { year: p.year, month: p.month, day: p.day, hour: p.hour, minute: p.minute }
}

/** Ngày theo giờ VN dạng `yyyy-mm-dd` — dùng để so mốc ngày (hôm nay, hôm qua, tuần của bảng xếp hạng). */
export function dayKey(iso: string): string {
  const { year, month, day } = parts(iso)
  return `${year}-${month}-${day}`
}

/** `dd/mm/yyyy` theo giờ VN (UI-KIT: "Đạt dd/mm/yyyy"). */
export function formatDate(iso: string): string {
  const { year, month, day } = parts(iso)
  return `${day}/${month}/${year}`
}

/** `HH:mm` theo giờ VN. */
export function formatTime(iso: string): string {
  const { hour, minute } = parts(iso)
  return `${hour}:${minute}`
}

/** `dd/mm/yyyy, HH:mm` theo giờ VN — dạng dùng trên artboard (ví dụ "08/11/2026, 08:30"). */
export function formatDateTime(iso: string): string {
  return `${formatDate(iso)}, ${formatTime(iso)}`
}

/**
 * Thời gian tương đối: dưới 1 giờ → "n phút trước"; cùng ngày → "n giờ trước"; ngày hôm trước → "Hôm qua";
 * xa hơn → `dd/mm/yyyy`. Feature nào cần quy tắc khác thì dùng các hàm ở trên.
 */
export function formatRelative(iso: string, now: Date = new Date()): string {
  const diffMinutes = Math.floor((now.getTime() - new Date(iso).getTime()) / 60_000)
  if (diffMinutes < 60) return relativeFormatter.format(-Math.max(1, diffMinutes), 'minute')
  const today = dayKey(now.toISOString())
  if (dayKey(iso) === today) return relativeFormatter.format(-Math.floor(diffMinutes / 60), 'hour')
  const yesterday = dayKey(new Date(now.getTime() - 86_400_000).toISOString())
  if (dayKey(iso) === yesterday) return t('common.time.yesterday')
  return formatDate(iso)
}

/** Ghép class, bỏ giá trị rỗng: `cx('is-btn', primary && 'is-btn--primary')`. */
export function cx(...classes: Array<string | false | null | undefined>): string {
  return classes.filter(Boolean).join(' ')
}

/** Dung lượng tệp: "1,2 MB", "340 KB" (UI-KIT Attachment). */
export function formatFileSize(bytes: number): string {
  if (bytes >= 1024 * 1024) {
    return `${(bytes / 1024 / 1024).toLocaleString('vi-VN', { maximumFractionDigits: 1 })} MB`
  }
  return `${Math.max(1, Math.round(bytes / 1024)).toLocaleString('vi-VN')} KB`
}

/** Số đếm theo kiểu Việt Nam: 1.284 (StatTile, số bài, số thành viên). */
export function formatNumber(value: number): string {
  return value.toLocaleString('vi-VN')
}
