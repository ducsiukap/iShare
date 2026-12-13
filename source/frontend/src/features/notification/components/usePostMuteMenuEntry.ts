import { useTranslation } from 'react-i18next'
import type { MenuEntry } from '@/shared/ui'
import { getPostMute, mutePost, unmutePost } from '../api'
import { useMuteToggle } from './useMuteToggle'

/** Provides a `menuitemcheckbox` entry for `PostActionsMenu` (SCR-M03-03). */
export function usePostMuteMenuEntry(postId: number, enabled = true) {
  const { t } = useTranslation()
  const { ready, committed, pending, error, apply } = useMuteToggle({
    enabled,
    initialValue: false,
    load: () => getPostMute(postId),
    extractValue: (view) => view.muted,
    deps: [postId],
  })

  const entry: MenuEntry | null = ready
    ? {
        type: 'checkbox',
        label: t('notification.mute.postLabel'),
        icon: committed ? 'notifications_off' : 'notifications',
        checked: Boolean(committed),
        onCheckedChange: (desired) =>
          void apply(desired, (next) => (next ? mutePost(postId) : unmutePost(postId))),
      }
    : null

  return { entry, pending, error }
}
