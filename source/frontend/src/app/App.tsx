import { useTranslation } from 'react-i18next'
import { formatDateTime, formatRelative } from '@/shared/format'
import { useTheme } from '@/shared/theme'

/**
 * Trang kiểm tra tạm của base (phần A): xác nhận token, font, hai theme, i18n và định dạng giờ chạy đúng.
 * Phần B thay tệp này bằng QueryClientProvider + RouterProvider + SseProvider (ARCH-001 §7.2, §7.4).
 */
// Mốc mẫu 5 phút trước, tính một lần khi nạp module (giữ component thuần).
const SAMPLE_TIME = new Date(Date.now() - 5 * 60_000).toISOString()

export function App() {
  const { t } = useTranslation()
  const { theme, toggleTheme } = useTheme()
  return (
    <main className="is-stage">
      <h1 className="h1">{t('common.appName')}</h1>
      <p className="body">{t('dev.baseCheck.text')}</p>
      <p className="is-muted">
        {formatDateTime(SAMPLE_TIME)} · {formatRelative(SAMPLE_TIME)}
      </p>
      <pre className="code">const x = 0; // JetBrains Mono</pre>
      <div className="is-row">
        <button type="button" className="is-btn is-btn--primary" onClick={toggleTheme}>
          {t('dev.baseCheck.toggleTheme', { theme })}
        </button>
      </div>
    </main>
  )
}
