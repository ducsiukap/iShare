import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Button } from '@/shared/ui'
import { ReportUserDialog } from './ReportUserDialog'

/** Nút "Báo cáo" trên hồ sơ người khác; mở hộp thoại báo cáo tài khoản. */
export function ReportUserButton({ userId }: { userId: number }) {
  const { t } = useTranslation()
  const [open, setOpen] = useState(false)
  return (
    <>
      <Button variant="ghost" icon="flag" onClick={() => setOpen(true)}>{t('administration.report.button')}</Button>
      {open ? <ReportUserDialog userId={userId} onClose={() => setOpen(false)} /> : null}
    </>
  )
}
