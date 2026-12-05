import type { ReactNode } from 'react'
import { Dialog as BaseDialog } from '@base-ui/react/dialog'
import { useTranslation } from 'react-i18next'
import { IconButton } from './IconButton'

export interface DialogProps {
  open: boolean
  /** Gọi khi người dùng đóng (Esc, bấm nền, nút Đóng). */
  onClose: () => void
  /** Tiêu đề `h3`, nối `aria-labelledby`. */
  title: ReactNode
  /** Nhãn nút Đóng (mặc định "Đóng"). */
  closeLabel?: string
  children: ReactNode
  /** Nút cuối hộp: nút chính bên phải; việc nguy hiểm dùng `variant="danger"`. */
  footer?: ReactNode
}

/**
 * Dialog (UI-KIT 4.8): hộp thoại modal. Base UI lo giữ focus trong hộp, Esc đóng và trả focus
 * về nút đã mở (QF-06); giao diện hoàn toàn từ class `is-dialog*`.
 */
export function Dialog({ open, onClose, title, closeLabel, children, footer }: DialogProps) {
  const { t } = useTranslation()
  return (
    <BaseDialog.Root open={open} onOpenChange={(next) => !next && onClose()}>
      <BaseDialog.Portal>
        <BaseDialog.Backdrop className="app-backdrop" />
        <BaseDialog.Popup className="is-dialog app-dialog">
          <div className="is-dialog__head">
            <BaseDialog.Title className="is-dialog__title" render={<h3 />}>
              {title}
            </BaseDialog.Title>
            <BaseDialog.Close render={<IconButton icon="close" label={closeLabel ?? t('ui.close')} />} />
          </div>
          <div className="is-dialog__body">{children}</div>
          {footer ? <div className="is-dialog__foot">{footer}</div> : null}
        </BaseDialog.Popup>
      </BaseDialog.Portal>
    </BaseDialog.Root>
  )
}
