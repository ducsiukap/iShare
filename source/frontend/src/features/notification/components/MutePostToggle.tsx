import { useTranslation } from 'react-i18next'
import { InlineAlert, Switch } from '@/shared/ui'
import { getPostMute, mutePost, unmutePost } from '../api'
import { useMuteToggle } from './useMuteToggle'

export interface MutePostToggleProps {
  postId: number
  enabled?: boolean
}

/** Standalone switch for muting/unmuting notifications on a post (SC-M07-08). */
export function MutePostToggle({ postId, enabled = true }: MutePostToggleProps) {
  const { t } = useTranslation()
  const { ready, committed, pending, error, apply } = useMuteToggle({
    enabled,
    initialValue: null,
    load: () => getPostMute(postId),
    extractValue: (view) => view.muted,
    deps: [postId],
  })

  if (!ready) return null

  return (
    <div className="is-col app-gap-1">
      <Switch
        label={t('notification.mute.postLabel')}
        checked={Boolean(committed)}
        disabled={pending || committed === null}
        onCheckedChange={(desired) =>
          void apply(desired, (next) => (next ? mutePost(postId) : unmutePost(postId)))
        }
      />
      {error ? <InlineAlert tone="danger" title={error} /> : null}
    </div>
  )
}
