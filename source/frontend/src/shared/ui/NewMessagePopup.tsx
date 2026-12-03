import { useTranslation } from 'react-i18next'
import { Avatar } from './Avatar'
import { IconButton } from './IconButton'
import { Anchor } from './Link'

export interface NewMessagePopupProps {
  senderName: string
  avatarUrl?: string | null
  preview: string
  /** Đường dẫn cuộc trò chuyện. */
  href: string
  onDismiss: () => void
}

/** NewMessagePopup (UI-KIT 4.6, SCR-M07-03): popup góc dưới phải; `role="status"`, không cướp focus. */
export function NewMessagePopup({ senderName, avatarUrl, preview, href, onDismiss }: NewMessagePopupProps) {
  const { t } = useTranslation()
  return (
    <div className="is-popup app-popup" role="status">
      <Avatar name={senderName} src={avatarUrl} />
      <Anchor className="is-link is-link--quiet app-minw-0" href={href}>
        <span className="is-strong">{senderName}</span>
        <br />
        <span className="is-small is-muted">{preview}</span>
      </Anchor>
      <IconButton icon="close" size="sm" label={t('ui.chat.closePopup')} onClick={onDismiss} />
    </div>
  )
}
