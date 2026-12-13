import { useTranslation } from 'react-i18next'
import { Button, Dialog } from '@/shared/ui'

/**
 * Hỏi lại trước khi bỏ nội dung đang nhập (`draft`: đóng hộp thoại) hoặc trước khi rời màn hình khi đang giữ vụ (`leave`).
 */
export function DiscardConfirm({ kind = 'draft', onStay, onDiscard }: { kind?: 'draft' | 'leave'; onStay: () => void; onDiscard: () => void }) {
  const { t } = useTranslation()
  const key = kind === 'leave' ? 'administration.leave' : 'administration.discard'
  return (
    <Dialog
      open
      onClose={onStay}
      title={t(`${key}.title`)}
      closeLabel={t('ui.close')}
      footer={
        <>
          <Button onClick={onStay}>{t(`${key}.stay`)}</Button>
          <Button variant="danger" onClick={onDiscard}>{t(`${key}.discard`)}</Button>
        </>
      }
    >
      <p>{t(`${key}.text`)}</p>
    </Dialog>
  )
}
