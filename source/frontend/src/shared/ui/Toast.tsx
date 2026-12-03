import type { ReactNode } from 'react'
import { Toast as BaseToast } from '@base-ui/react/toast'
import { useTranslation } from 'react-i18next'
import { Icon, type IconName } from './Icon'
import { IconButton } from './IconButton'
import { toastManager, type ToastTone } from './toastManager'
import { buttonClass } from './utils'

const TONE_ICON: Record<ToastTone, IconName> = {
  success: 'check_circle',
  info: 'info',
  warning: 'warning',
  danger: 'error',
}

function ToastList() {
  const { t } = useTranslation()
  const { toasts } = BaseToast.useToastManager()
  return toasts.map((toast) => {
    const tone = (toast.type as ToastTone | undefined) ?? 'info'
    return (
      <BaseToast.Root key={toast.id} toast={toast} className="is-toast" role={tone === 'danger' ? 'alert' : 'status'}>
        <span className={`is-toast__ic is-tone-${tone}`}>
          <Icon name={TONE_ICON[tone]} size="sm" />
        </span>
        <BaseToast.Description className="is-toast__text" render={<p />} />
        {toast.actionProps ? <BaseToast.Action className={buttonClass('ghost', 'sm')} /> : null}
        <BaseToast.Close render={<IconButton icon="close" size="sm" label={t('ui.toast.close')} />} />
      </BaseToast.Root>
    )
  })
}

/**
 * Toast (UI-KIT 4.9): bọc ở gốc app — cung cấp toast và vùng hiển thị góc dưới trái. Gọi `showToast()` để hiện;
 * `role="status"` (lỗi: `role="alert"`), không cướp focus, lỗi không tự ẩn.
 */
export function ToastHost({ children }: { children: ReactNode }) {
  return (
    <BaseToast.Provider toastManager={toastManager} limit={3}>
      {children}
      <BaseToast.Portal>
        <BaseToast.Viewport className="app-toasts">
          <ToastList />
        </BaseToast.Viewport>
      </BaseToast.Portal>
    </BaseToast.Provider>
  )
}
