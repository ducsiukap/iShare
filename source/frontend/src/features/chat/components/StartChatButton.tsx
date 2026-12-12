import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { Button, showToast } from '@/shared/ui'
import { useOpenDirectMutation } from '../api'

/** Nút "Nhắn tin" trên hồ sơ: mở hoặc tạo cuộc 1-1 rồi vào cuộc đó (FR-M16-01). */
export function StartChatButton({ userId }: { userId: number }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const open = useOpenDirectMutation()
  function start() {
    open.mutate(userId, {
      onSuccess: (conversation) => navigate(`/messages/${conversation.id}`),
      onError: () => showToast({ message: t('chat.startError'), tone: 'danger' }),
    })
  }
  return (
    <Button onClick={start} busy={open.isPending}>
      {t('user.profile.message')}
    </Button>
  )
}
