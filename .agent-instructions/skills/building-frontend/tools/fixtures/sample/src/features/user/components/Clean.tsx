import { useTranslation } from 'react-i18next'

// Thành phần sạch: không báo gì
export function Clean({ percent }: { percent: number }) {
  const { t } = useTranslation()
  return (
    <div className={`is-btn is-btn--${'primary'}`} style={{ width: `${percent}%` }}>
      {t('user.profile.title')}
    </div>
  )
}
