import { useEffect, useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { Button, SectionCard, StatusLabel } from '@/shared/ui'
import { remainingMinutes } from '../model'
import { useNow } from '../useNow'
import { Person } from './Person'
import type { CaseView, DialogMode } from '../types'

export interface CaseActionPanelProps {
  view: CaseView
  /** Đang gửi một lệnh: khóa mọi nút. */
  disabled: boolean
  claiming: boolean
  onClaim: () => void
  onOpen: (mode: DialogMode) => void
  /** Hết 30 phút giữ vụ: màn hình tải lại để vụ hiện là chưa ai giữ. */
  onHoldExpired?: () => void
}

/** Khu thao tác của người giữ vụ (SCR-M08-03, cột phải). Không có nút nhả: vụ tự nhả sau 30 phút. */
export function CaseActionPanel({ view, disabled, claiming, onClaim, onOpen, onHoldExpired }: CaseActionPanelProps) {
  const { t } = useTranslation()
  const { hold, allowedActions: allowed } = view
  const open = view.status === 'OPEN'
  const counting = open && hold.heldByMe && !!hold.expiresAt
  const now = useNow(counting)
  const left = counting && hold.expiresAt ? remainingMinutes(hold.expiresAt, now) : null
  const expired = counting && left === null
  // Báo một lần cho mỗi mốc hết hạn, dù màn hình dựng lại nhiều lần trước khi dữ liệu mới về.
  const notified = useRef<string | null>(null)
  useEffect(() => {
    if (!expired || notified.current === hold.expiresAt) return
    notified.current = hold.expiresAt
    onHoldExpired?.()
  }, [expired, hold.expiresAt, onHoldExpired])
  return (
    <SectionCard compact>
      {/* Dòng xử lý: tên khu bên trái, thời gian giữ vụ còn lại bên phải. */}
      <div className="app-panel-head">
        <h2 className="is-label">{t('administration.case.panel.title')}</h2>
        {left !== null ? (
          <span className="app-panel-timer" role="timer" aria-label={t('administration.case.panel.left', { count: left })}>
            {t('administration.case.panel.minutes', { count: left })}
          </span>
        ) : expired ? (
          <span className="app-panel-timer" role="timer">{t('administration.case.panel.expired')}</span>
        ) : null}
      </div>
      {!open ? (
        <StatusLabel tone="success" icon="check_circle">{t('administration.case.panel.concluded')}</StatusLabel>
      ) : hold.heldByMe ? (
        <>
          <StatusLabel tone="info" icon="lock">{t('administration.case.panel.heldByMe')}</StatusLabel>
        </>
      ) : hold.holderId !== null ? (
        <>
          <StatusLabel tone="warning" icon="lock">{t('administration.case.panel.heldBy')}</StatusLabel>
          <Person person={hold.holder} />
        </>
      ) : (
        <StatusLabel icon="info">{t('administration.case.panel.free')}</StatusLabel>
      )}

      {open && !hold.heldByMe ? (
        <Button variant="primary" busy={claiming} disabled={!allowed.canClaim || disabled} onClick={onClaim}>
          {t('administration.case.panel.claim')}
        </Button>
      ) : null}

      {open && hold.heldByMe ? (
        <div className="is-col">
          {allowed.warnSubjects.some((w) => w.role === 'SUBJECT') ? (
            <Button disabled={disabled} onClick={() => onOpen('WARN')}>{t('administration.case.panel.warn')}</Button>
          ) : null}
          {allowed.canBan ? (
            <Button variant="danger" disabled={disabled} onClick={() => onOpen('BAN')}>{t('administration.case.panel.ban')}</Button>
          ) : null}
          {allowed.canConclude ? (
            <Button variant="primary" disabled={disabled} onClick={() => onOpen('CONCLUDE')}>{t('administration.case.panel.conclude')}</Button>
          ) : null}
        </div>
      ) : null}
    </SectionCard>
  )
}
