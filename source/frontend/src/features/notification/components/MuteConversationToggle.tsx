import { useTranslation } from 'react-i18next'
import { InlineAlert, Switch } from '@/shared/ui'
import { muteConversation, unmuteConversation } from '../api'
import { useMuteToggle } from './useMuteToggle'

export interface MuteConversationToggleProps {
  conversationId: number
  initialMuted: boolean
  globalMuted?: boolean
}

/** Switch for muting/unmuting popups on a single chat conversation (SCR-M16-02 / SCR-M16-04). */
export function MuteConversationToggle({
  conversationId,
  initialMuted,
  globalMuted = false,
}: MuteConversationToggleProps) {
  const { t } = useTranslation()
  const { ready, committed, pending, error, apply } = useMuteToggle({
    enabled: true,
    initialValue: initialMuted,
    extractValue: (view) => view.muted,
    deps: [conversationId, initialMuted],
  })

  if (!ready) return null

  return (
    <div className="is-col app-gap-1">
      <Switch
        label={t('notification.mute.conversationLabel')}
        description={globalMuted ? t('notification.mute.globalOverrideNote') : undefined}
        checked={Boolean(committed)}
        disabled={pending}
        onCheckedChange={(desired) =>
          void apply(desired, (next) =>
            next ? muteConversation(conversationId) : unmuteConversation(conversationId),
          )
        }
      />
      {error ? <InlineAlert tone="danger" title={error} /> : null}
    </div>
  )
}
