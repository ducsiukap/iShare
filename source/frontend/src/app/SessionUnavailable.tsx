import { useTranslation } from 'react-i18next'
import { bootstrapSession } from '@/shared/auth'
import { Button, ErrorState } from '@/shared/ui'

/** Preserve the distinction between an unavailable authority read and a confirmed guest. */
export function SessionUnavailable() {
  const { t } = useTranslation()
  return <ErrorState kind="error" fullPage actions={
    <>
      <Button variant="text-primary" icon="refresh" onClick={() => void bootstrapSession()}>{t('ui.error.retry')}</Button>
      <Button variant="text" href="/login">{t('ui.header.login')}</Button>
    </>
  } />
}
