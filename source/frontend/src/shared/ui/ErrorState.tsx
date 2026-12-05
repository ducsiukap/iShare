import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'

export type ErrorKind = 'not-found' | 'forbidden' | 'error' | 'maintenance'

export interface ErrorStateProps {
  kind: ErrorKind
  /** Mặc định theo `kind` (chữ của SC/UI-KIT). */
  title?: ReactNode
  description?: ReactNode
  /** Về trang chủ, Thử lại… (`Button variant="text-primary" | "text"`). */
  actions?: ReactNode
  /** Cả trang: tiêu đề `h1`; vùng lỗi trong trang: `h2`. */
  fullPage?: boolean
}

/** ErrorState (UI-KIT 4.9): không tìm thấy, không có quyền, lỗi tải/hệ thống bận, bảo trì. */
export function ErrorState({ kind, title, description, actions, fullPage = false }: ErrorStateProps) {
  const { t } = useTranslation()
  const H = fullPage ? 'h1' : 'h2'
  return (
    <div className="is-errorpage">
      <span className="is-errorpage__code">{t(`ui.error.${kind}.code`)}</span>
      <H className="is-errorpage__title">{title ?? t(`ui.error.${kind}.title`)}</H>
      <p className="is-errorpage__text">{description ?? t(`ui.error.${kind}.text`)}</p>
      {actions ? <div className="is-errorpage__acts">{actions}</div> : null}
    </div>
  )
}
