import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { formatDate, formatNumber, formatTime } from '@/shared/format'
import { Button } from './Button'
import { Icon } from './Icon'
import { StatusLabel } from './StatusLabel'

export interface PollOption {
  id: string
  label: string
  votes: number
}

export interface PollProps {
  options: PollOption[]
  /** Checkbox khi chọn nhiều, radio khi chọn một. */
  multiple: boolean
  /** Hạn kết thúc (ISO). */
  endsAt: string
  closed: boolean
  /** Lựa chọn của người xem (rỗng: chưa bình chọn). */
  myVotes: string[]
  /** Hiện kết quả: đã bình chọn, đã kết thúc, hoặc tác giả bật "hiện kết quả trước khi bình chọn". */
  showResults: boolean
  onVote: (ids: string[]) => void
  busy?: boolean
  /** Nút "Quản lý bình chọn" (chỉ tác giả — SCR-M03-04). */
  manage?: ReactNode
}

function endText(iso: string) {
  return `${formatTime(iso)}, ${formatDate(iso)}`
}

/** Poll (UI-KIT 4.2): khối bình chọn trong bài; thanh kết quả luôn có chữ phần trăm, không chỉ dựa vào độ dài thanh. */
export function Poll({ options, multiple, endsAt, closed, myVotes, showResults, onVote, busy = false, manage }: PollProps) {
  const { t } = useTranslation()
  const [picked, setPicked] = useState<string[]>([])
  const total = options.reduce((sum, o) => sum + o.votes, 0)

  if (showResults || closed) {
    return (
      <div className="is-poll">
        <div className="is-poll__head">
          <p className="is-poll__title">{t('ui.poll.titleVotes', { count: formatNumber(total) })}</p>
          {closed ? <StatusLabel icon="schedule">{t('ui.poll.closed')}</StatusLabel> : manage}
        </div>
        {options.map((o) => {
          const percent = total ? Math.round((o.votes / total) * 100) : 0
          return (
            <div key={o.id} className="is-poll__res">
              <div className="is-poll__resrow">
                <span>
                  {o.label}
                  {myVotes.includes(o.id) ? (
                    <span className="is-poll__mine">
                      <Icon name="check" size="xs" />
                      {t('ui.poll.mine')}
                    </span>
                  ) : null}
                </span>
                <span className="is-strong">{t('ui.poll.result', { percent, count: formatNumber(o.votes) })}</span>
              </div>
              <div className="is-bar" aria-hidden="true">
                <div className="is-bar__fill" style={{ width: `${percent}%` }} />
              </div>
            </div>
          )
        })}
        <span className="is-tiny is-muted">{t(closed ? 'ui.poll.endedAt' : 'ui.poll.endsAt', { time: endText(endsAt) })}</span>
      </div>
    )
  }

  function toggle(id: string) {
    setPicked((prev) => (multiple ? (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]) : [id]))
  }

  return (
    <fieldset className="is-poll">
      <div className="is-poll__head">
        <legend className="is-poll__title">{t(multiple ? 'ui.poll.legendMultiple' : 'ui.poll.legendSingle')}</legend>
        <span className="is-tiny is-muted">{t('ui.poll.endsAt', { time: endText(endsAt) })}</span>
      </div>
      {options.map((o) => (
        <label key={o.id} className="is-poll__opt">
          <input type={multiple ? 'checkbox' : 'radio'} name="poll" checked={picked.includes(o.id)} onChange={() => toggle(o.id)} /> {o.label}
        </label>
      ))}
      <div className="is-row">
        <Button variant="primary" size="sm" busy={busy} disabled={picked.length === 0} onClick={() => onVote(picked)}>
          {t('ui.poll.vote')}
        </Button>
        <span className="is-tiny is-muted">{t('ui.poll.resultsAfterVote')}</span>
        {manage}
      </div>
    </fieldset>
  )
}
