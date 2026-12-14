import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link as RouterLink } from 'react-router'
import { Button } from './Button'
import { MAIN_ID } from './PageLayout'

export interface AppHeaderProps {
  /** `minimal`: chỉ logo (đăng nhập, đăng ký, bảo trì…). */
  minimal?: boolean
  /** Ô tìm kiếm (SearchField, có gợi ý do feature `discovery` cung cấp). */
  search?: ReactNode
  /** Guest: hiện Đăng nhập / Đăng ký thay cho các nút của người dùng. */
  guest?: boolean
  /** Nút chuông + ngăn thông báo (feature `notification`). */
  notifications?: ReactNode
  /** Nút Tin nhắn có số chưa đọc. */
  messages?: ReactNode
  /** Nút avatar + menu tài khoản. */
  accountMenu?: ReactNode
  guestThemeControl?: ReactNode
}

/**
 * AppHeader (UI-KIT 4.8, SCR-SHARED-01): thanh trên cùng cao 64px; liên kết "Bỏ qua tới nội dung chính"
 * đứng trước thanh. Các phần có dữ liệu (chuông, tin nhắn, menu) do layout truyền vào.
 */
export function AppHeader({ minimal = false, search, guest = false, notifications, messages, accountMenu, guestThemeControl }: AppHeaderProps) {
  const { t } = useTranslation()
  return (
    <>
      <a className="app-skip" href={`#${MAIN_ID}`}>
        {t('ui.header.skip')}
      </a>
      <header className="is-topbar">
        <RouterLink className="is-logo" to="/">
          i<span>Share</span>
        </RouterLink>
        {minimal ? null : (
          <>
            <div className="is-topbar__mid">{search}</div>
            <div className="is-topbar__end">
              {guest ? (
                <>
                  {guestThemeControl}
                  <Button variant="ghost" href="/login">
                    {t('ui.header.login')}
                  </Button>
                  <Button variant="primary" href="/register">
                    {t('ui.header.register')}
                  </Button>
                </>
              ) : (
                <>
                  <Button variant="primary" icon="edit" href="/write">
                    {t('ui.header.write')}
                  </Button>
                  {notifications}
                  {messages}
                  {accountMenu}
                </>
              )}
            </div>
          </>
        )}
      </header>
    </>
  )
}
