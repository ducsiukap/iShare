import type { MentionOptions } from '@tiptap/extension-mention'
import { ReactRenderer } from '@tiptap/react'
import { getMentionSuggestions } from '../api'
import type { MentionSuggestionView } from '../types'
import { MentionPopoverList, type MentionPopoverRef } from './MentionPopover'

export interface MentionSuggestionContext {
  contextKind: 'POST' | 'COMMENT'
  postId?: number | null
  groupId?: number | null
}

export function createMentionSuggestion(
  context: MentionSuggestionContext,
): MentionOptions['suggestion'] {
  let timer: ReturnType<typeof setTimeout> | null = null
  let controller: AbortController | null = null

  return {
    char: '@',
    items: ({ query, editor }) => {
      if (editor.view.composing) {
        return Promise.resolve([])
      }
      if (timer) clearTimeout(timer)
      if (controller) controller.abort()

      return new Promise<MentionSuggestionView[]>((resolve) => {
        timer = setTimeout(() => {
          controller = new AbortController()
          void getMentionSuggestions(query, context.contextKind, {
            postId: context.postId,
            groupId: context.groupId,
            signal: controller.signal,
          })
            .then((rows) => resolve(rows))
            .catch(() => resolve([]))
        }, 300)
      })
    },
    command: ({ editor, range, props }) => {
      const item = props as unknown as MentionSuggestionView
      editor
        .chain()
        .focus()
        .insertContentAt(range, [
          {
            type: 'mention',
            attrs: {
              id: item.userId,
              userId: item.userId,
              label: item.username,
            },
          },
          { type: 'text', text: ' ' },
        ])
        .run()
    },
    render: () => {
      let component: ReactRenderer<MentionPopoverRef> | null = null
      let container: HTMLDivElement | null = null

      const positionContainer = (clientRect?: (() => DOMRect | null) | null) => {
        if (!container || !clientRect) return
        const rect = clientRect()
        if (!rect) return
        container.style.left = `${Math.round(rect.left)}px`
        container.style.top = `${Math.round(rect.bottom + 4)}px`
      }

      return {
        onStart: (props) => {
          container = document.createElement('div')
          container.style.position = 'fixed'
          container.style.zIndex = '50'
          document.body.appendChild(container)
          positionContainer(props.clientRect)

          component = new ReactRenderer(MentionPopoverList, {
            props: {
              items: props.items as MentionSuggestionView[],
              command: (item: MentionSuggestionView) =>
                props.command({ id: String(item.userId), label: item.username, ...item } as never),
            },
            editor: props.editor,
          })
          container.appendChild(component.element)
        },
        onUpdate: (props) => {
          positionContainer(props.clientRect)
          component?.updateProps({
            items: props.items as MentionSuggestionView[],
            command: (item: MentionSuggestionView) =>
              props.command({ id: String(item.userId), label: item.username, ...item } as never),
          })
        },
        onKeyDown: (props) => {
          if (props.event.key === 'Escape') {
            container?.remove()
            container = null
            component?.destroy()
            component = null
            return true
          }
          return component?.ref?.onKeyDown(props.event) ?? false
        },
        onExit: () => {
          if (timer) clearTimeout(timer)
          if (controller) controller.abort()
          container?.remove()
          container = null
          component?.destroy()
          component = null
        },
      }
    },
  }
}
