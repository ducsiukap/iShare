import { useTranslation } from 'react-i18next'
import { InlineAlert, Switch } from '@/shared/ui'
import { getGlobalChatMute, setGlobalChatMute } from '../api'
import { useMuteToggle } from './useMuteToggle'

/** Switch for muting/unmuting popups across all chat conversations (SCR-M16-01). */
export function AllChatMuteToggle() {
  const { t } = useTranslation()
  const { ready, committed, pending, error, apply } = useMuteToggle({
    enabled: true,
    initialValue: null,
    load: getGlobalChatMute,
    extractValue: (view) => Boolean(view.allChatMuted ?? view.muted),
    deps: [],
  })

  if (!ready) return null

  return (
    <div className="is-col app-gap-1">
      <Switch
        label={t('notification.mute.allChatLabel')}
        description={t('notification.mute.allChatDescription')}
        checked={Boolean(committed)}
        disabled={pending || committed === null}
        onCheckedChange={(desired) => void apply(desired, setGlobalChatMute)}
      />
      {error ? <InlineAlert tone="danger" title={error} /> : null}
    </div>
  )
}
