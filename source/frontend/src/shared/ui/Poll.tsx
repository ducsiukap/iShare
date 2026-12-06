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
  /** Đã kết thúc: kết quả phần trăm cho mọi người. */
  closed: boolean
  /** Lựa chọn của người xem (rỗng: chưa bình chọn). */
  myVotes: string[]
  /** Tác giả bật "hiện kết quả trước khi bình chọn". */
  showResultsBeforeVote?: boolean
  /** Gửi phiếu, kể cả khi đổi phiếu (FR-M03-08.06–.08). */
  onVote: (ids: string[]) => void
  /** Bỏ chọn khi poll còn mở (FR-M03-08.09, .10). */
  onRetract?: () => void
  /** Bài bị khóa toàn bộ: tắt bình chọn, đổi phiếu, bỏ chọn (FR-M03-14). */
  disabled?: boolean
  busy?: boolean
  /** Nút "Quản lý bình chọn" (chỉ tác giả — SCR-M03-04). */
  manage?: ReactNode
}

function endText(iso: string) {
  return `${formatTime(iso)}, ${formatDate(iso)}`
}

/**
 * Poll (UI-KIT 4.2): khối bình chọn trong bài. Trạng thái: chưa bình chọn (form), đã bình chọn khi còn mở
 * (kết quả + Đổi phiếu, Bỏ chọn), đã kết thúc (chỉ kết quả). Thanh kết quả luôn có chữ phần trăm.
 */
export function Poll({
  options,
  multiple,
  endsAt,
  closed,
  myVotes,
  showResultsBeforeVote = false,
  onVote,
  onRetract,
  disabled = false,
  busy = false,
  manage,
}: PollProps) {
  const { t } = useTranslation()
  const [editing, setEditing] = useState(false)
  const [picked, setPicked] = useState<string[]>([])
  const total = options.reduce((sum, o) => sum + o.votes, 0)
  const voted = myVotes.length > 0

  if (closed || (voted && !editing)) {
    return (
      <div className="is-poll">
        <div className="is-poll__head">
          <p className="is-poll__title">{t('ui.poll.titleVotes', { count: formatNumber(total) })}</p>
          {closed ? <StatusLabel icon="schedule">{t('ui.poll.closed')}</StatusLabel> : manage}
        </div>
        <PollResults options={options} total={total} myVotes={myVotes} />
        {closed ? (
          <span className="is-tiny is-muted">{t('ui.poll.endedAt', { time: endText(endsAt) })}</span>
        ) : (
          <div className="is-row">
            <Button
              size="sm"
              disabled={disabled}
              onClick={() => {
                setPicked(myVotes)
                setEditing(true)
              }}
            >
              {t('ui.poll.change')}
            </Button>
            {onRetract ? (
              <Button variant="ghost" size="sm" disabled={disabled} busy={busy} onClick={onRetract}>
                {t('ui.poll.retract')}
              </Button>
            ) : null}
            <span className="is-tiny is-muted">{t('ui.poll.changeUntil', { time: endText(endsAt) })}</span>
          </div>
        )}
      </div>
    )
  }

  function toggle(id: string) {
    setPicked((prev) => (multiple ? (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]) : [id]))
  }

  return (
    <fieldset className="is-poll" disabled={disabled}>
      <div className="is-poll__head">
        <legend className="is-poll__title">{t(multiple ? 'ui.poll.legendMultiple' : 'ui.poll.legendSingle')}</legend>
        <span className="is-tiny is-muted">{t('ui.poll.endsAt', { time: endText(endsAt) })}</span>
      </div>
      {showResultsBeforeVote && !editing ? <PollResults options={options} total={total} myVotes={[]} /> : null}
      {options.map((o) => (
        <label key={o.id} className="is-poll__opt">
          <input type={multiple ? 'checkbox' : 'radio'} name="poll" checked={picked.includes(o.id)} onChange={() => toggle(o.id)} /> {o.label}
        </label>
      ))}
      <div className="is-row">
        <Button
          variant="primary"
          size="sm"
          busy={busy}
          disabled={disabled || picked.length === 0}
          onClick={() => {
            onVote(picked)
            setEditing(false)
          }}
        >
          {t('ui.poll.vote')}
        </Button>
        {editing ? (
          <Button variant="ghost" size="sm" onClick={() => setEditing(false)}>
            {t('ui.composer.cancel')}
          </Button>
        ) : showResultsBeforeVote ? null : (
          <span className="is-tiny is-muted">{t('ui.poll.resultsAfterVote')}</span>
        )}
        {editing ? null : manage}
      </div>
    </fieldset>
  )
}

function PollResults({ options, total, myVotes }: { options: PollOption[]; total: number; myVotes: string[] }) {
  const { t } = useTranslation()
  return (
    <>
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
    </>
  )
}
