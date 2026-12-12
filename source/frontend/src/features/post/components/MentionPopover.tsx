import { forwardRef, useImperativeHandle, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Avatar } from '@/shared/ui'
import type { MentionSuggestionView } from '../types'

export interface MentionPopoverListProps {
  items: MentionSuggestionView[]
  command: (item: MentionSuggestionView) => void
}

export interface MentionPopoverRef {
  onKeyDown: (event: KeyboardEvent) => boolean
}

export const MentionPopoverList = forwardRef<MentionPopoverRef, MentionPopoverListProps>(
  function MentionPopoverList({ items, command }, ref) {
    const { t } = useTranslation()
    const [selectedIndex, setSelectedIndex] = useState(0)

    const clampedIndex = items.length > 0 ? Math.min(selectedIndex, items.length - 1) : 0

    useImperativeHandle(
      ref,
      () => ({
        onKeyDown(event: KeyboardEvent) {
          if (items.length === 0) return false
          if (event.key === 'ArrowDown') {
            setSelectedIndex((prev) => (prev + 1) % items.length)
            return true
          }
          if (event.key === 'ArrowUp') {
            setSelectedIndex((prev) => (prev - 1 + items.length) % items.length)
            return true
          }
          if (event.key === 'Enter') {
            const target = items[clampedIndex]
            if (target) {
              command(target)
              return true
            }
          }
          return false
        },
      }),
      [items, clampedIndex, command],
    )

    return (
      <div className="is-pop app-layer" role="listbox" aria-label={t('post.mention.label')}>
        {items.length === 0 ? (
          <div className="is-pop__empty">{t('post.mention.empty')}</div>
        ) : (
          items.map((item, index) => (
            <button
              key={item.userId}
              type="button"
              role="option"
              aria-selected={index === clampedIndex}
              className="is-opt"
              onMouseDown={(event) => {
                event.preventDefault()
                command(item)
              }}
            >
              <Avatar name={item.displayName} src={item.avatarUrl} size="sm" />
              <span>{item.displayName}</span>
              <span className="is-tiny is-muted">@{item.username}</span>
            </button>
          ))
        )}
      </div>
    )
  },
)
