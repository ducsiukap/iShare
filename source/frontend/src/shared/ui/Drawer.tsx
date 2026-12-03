import type { ReactNode } from 'react'
import { Dialog as BaseDialog } from '@base-ui/react/dialog'
import { useTranslation } from 'react-i18next'
import { IconButton } from './IconButton'

export interface DrawerProps {
  open: boolean
  onClose: () => void
  title: ReactNode
  closeLabel?: string
  /** Nội dung ngăn, rộng `drawer-w` 420px. */
  children: ReactNode
}

/** Drawer (UI-KIT 4.8): ngăn trượt từ phải (tóm tắt bài, vai trò người dùng, thông tin nhóm chat). */
export function Drawer({ open, onClose, title, closeLabel, children }: DrawerProps) {
  const { t } = useTranslation()
  return (
    <BaseDialog.Root open={open} onOpenChange={(next) => !next && onClose()}>
      <BaseDialog.Portal>
        <BaseDialog.Backdrop className="app-backdrop" />
        <BaseDialog.Popup className="is-drawer app-drawer" render={<aside />}>
          <div className="is-dialog__head">
            <BaseDialog.Title className="is-dialog__title" render={<h3 />}>
              {title}
            </BaseDialog.Title>
            <BaseDialog.Close render={<IconButton icon="close" label={closeLabel ?? t('ui.close')} />} />
          </div>
          {children}
        </BaseDialog.Popup>
      </BaseDialog.Portal>
    </BaseDialog.Root>
  )
}
