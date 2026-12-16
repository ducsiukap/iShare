import { useMemo } from 'react'
import type { Editor, JSONContent } from '@tiptap/core'
import { Placeholder } from '@tiptap/extensions'
import { useEditor } from '@tiptap/react'
import { extensionsFor, type EditorKind, type ExtensionOptions } from '@/shared/editor'
import { cx } from '@/shared/format'

export interface UseRichEditorOptions extends ExtensionOptions {
  kind: EditorKind
  /** Nội dung ban đầu (JSON của Tiptap). */
  content?: JSONContent | null
  /** Nhãn của vùng soạn cho trình đọc màn hình. */
  label: string
  placeholder?: string
  /** Lớp CSS của vùng soạn (`is-composer__doc` cho bài, `is-composer__text` cho bình luận). */
  className: string
  onUpdate?: (editor: Editor) => void
}

/** Tạo trình soạn Tiptap với đúng bộ định dạng của bài / bình luận. */
export function useRichEditor({ kind, content, label, placeholder, className, onUpdate, mentionSuggestion }: UseRichEditorOptions) {
  const extensions = useMemo(
    () => [
      ...extensionsFor(kind, { mentionSuggestion }),
      ...(placeholder ? [Placeholder.configure({ placeholder, emptyNodeClass: 'app-editor-empty-node' })] : []),
    ],
    [kind, mentionSuggestion, placeholder],
  )
  return useEditor({
    extensions,
    content: content ?? '',
    immediatelyRender: true,
    editorProps: {
      attributes: {
        class: cx(className, kind === 'post' ? 'is-prose' : 'is-prose is-prose--sm'),
        role: 'textbox',
        'aria-multiline': 'true',
        'aria-label': label,
      },
    },
    onUpdate: ({ editor }) => onUpdate?.(editor),
  })
}

