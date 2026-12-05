import { useTranslation } from 'react-i18next'
import { Icon } from './Icon'
import { buttonClass } from './utils'
import googleLogo from './assets/google-g.svg'

export interface GoogleButtonProps {
  /** Đang chuyển sang Google: icon xoay thay logo. */
  busy?: boolean
  onClick: () => void
  /** Trang đăng nhập, đăng ký: nút rộng hết khối. */
  fullWidth?: boolean
}

/**
 * GoogleButton (UI-KIT 4.3): nhãn cố định "Tiếp tục với Google" ở cả đăng ký và đăng nhập; logo G của Google giữ
 * nguyên màu (tài sản của Google), `alt=""` vì nhãn đã nói đủ.
 */
export function GoogleButton({ busy = false, onClick, fullWidth = false }: GoogleButtonProps) {
  const { t } = useTranslation()
  return (
    <button type="button" className={buttonClass('secondary', 'md', fullWidth)} aria-busy={busy || undefined} disabled={busy} onClick={onClick}>
      {busy ? <Icon name="progress_activity" size="sm" spin /> : <img className="is-btn__logo" src={googleLogo} alt="" />}
      {busy ? t('ui.google.busy') : t('ui.google.label')}
    </button>
  )
}
