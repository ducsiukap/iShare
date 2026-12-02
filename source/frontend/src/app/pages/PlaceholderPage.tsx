import { useTranslation } from 'react-i18next'
import { AppHeader, InlineAlert, PageHeader, PageLayout } from '@/shared/ui'
import { UserPage } from '../layouts/UserPage'

export interface PlaceholderPageProps {
  /** Mã màn hình (routes.md); tên lấy từ i18n `screens.<mã>`. */
  screen: string
  variant: 'two' | 'three' | 'chat' | 'admin' | 'admin3' | 'center'
  /** Tự dựng thanh trên cùng (dùng khi chặn cả app, ví dụ đồng ý chính sách). */
  standalone?: boolean
}

/** Trang tạm của base cho màn hình chưa làm — giữ đúng khung để đi thử hết các đường dẫn. */
export function PlaceholderPage({ screen, variant, standalone = false }: PlaceholderPageProps) {
  const { t } = useTranslation()
  const title = t(`screens.${screen}`)
  const notice = (
    <InlineAlert tone="info" title={t('dev.placeholder.title', { screen })}>
      {t('dev.placeholder.text')}
    </InlineAlert>
  )
  if (variant === 'center') {
    const card = (
      <div className="is-card is-col app-center-card">
        <h1 className="is-h1">{title}</h1>
        {notice}
      </div>
    )
    if (!standalone) return card
    return (
      <>
        <AppHeader minimal />
        <PageLayout variant="center">{card}</PageLayout>
      </>
    )
  }
  const content = (
    <>
      <PageHeader title={title} />
      {notice}
    </>
  )
  if (variant === 'admin' || variant === 'admin3') return <PageLayout variant={variant}>{content}</PageLayout>
  return <UserPage variant={variant}>{content}</UserPage>
}
