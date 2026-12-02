import { useRef, type KeyboardEvent } from 'react'
import type { Editor } from '@tiptap/core'
import { useEditorState } from '@tiptap/react'
import { useTranslation } from 'react-i18next'
import type { EditorKind } from '@/shared/editor'
import type { IconName } from './Icon'
import { IconButton } from './IconButton'
import { Tooltip } from './Tooltip'

type Format =
  | 'bold' | 'italic' | 'underline' | 'strike' | 'highlight'
  | 'h1' | 'h2' | 'h3'
  | 'bulletList' | 'orderedList' | 'taskList'
  | 'code' | 'codeBlock' | 'math' | 'table' | 'blockquote' | 'hr' | 'link'
  | 'image' | 'attach' | 'poll' | 'mention'

interface ButtonDef {
  format: Format
  icon: IconName
  /** Phím tắt hiện trong tooltip. */
  keys?: string
}

/** Nhóm nút theo thứ tự trên artboard (EditorToolbar preview); `null` là vạch ngăn. */
const POST_LAYOUT: Array<ButtonDef | null> = [
  { format: 'bold', icon: 'format_bold', keys: 'Ctrl+B' },
  { format: 'italic', icon: 'format_italic', keys: 'Ctrl+I' },
  { format: 'underline', icon: 'format_underlined', keys: 'Ctrl+U' },
  { format: 'strike', icon: 'format_strikethrough', keys: 'Ctrl+Shift+S' },
  { format: 'highlight', icon: 'ink_highlighter', keys: 'Ctrl+Shift+H' },
  null,
  { format: 'h1', icon: 'format_h1', keys: 'Ctrl+Alt+1' },
  { format: 'h2', icon: 'format_h2', keys: 'Ctrl+Alt+2' },
  { format: 'h3', icon: 'format_h3', keys: 'Ctrl+Alt+3' },
  null,
  { format: 'bulletList', icon: 'format_list_bulleted', keys: 'Ctrl+Shift+8' },
  { format: 'orderedList', icon: 'format_list_numbered', keys: 'Ctrl+Shift+7' },
  { format: 'taskList', icon: 'checklist', keys: 'Ctrl+Shift+9' },
  null,
  { format: 'code', icon: 'code', keys: 'Ctrl+E' },
  { format: 'codeBlock', icon: 'code_blocks', keys: 'Ctrl+Alt+C' },
  { format: 'math', icon: 'function' },
  { format: 'table', icon: 'table' },
  { format: 'blockquote', icon: 'format_quote', keys: 'Ctrl+Shift+B' },
  { format: 'hr', icon: 'horizontal_rule' },
  { format: 'link', icon: 'link', keys: 'Ctrl+K' },
  null,
  { format: 'image', icon: 'image' },
  { format: 'attach', icon: 'attach_file' },
  { format: 'poll', icon: 'ballot' },
  { format: 'mention', icon: 'alternate_email' },
]

const COMMENT_LAYOUT: Array<ButtonDef | null> = [
  { format: 'bold', icon: 'format_bold', keys: 'Ctrl+B' },
  { format: 'italic', icon: 'format_italic', keys: 'Ctrl+I' },
  { format: 'code', icon: 'code', keys: 'Ctrl+E' },
  { format: 'math', icon: 'function' },
  { format: 'link', icon: 'link', keys: 'Ctrl+K' },
  { format: 'mention', icon: 'alternate_email' },
  { format: 'blockquote', icon: 'format_quote', keys: 'Ctrl+Shift+B' },
]

export interface EditorToolbarProps {
  editor: Editor | null
  kind: EditorKind
  /** Liên kết có nhãn: trang mở hộp thoại nhập địa chỉ (đang ở liên kết thì nút gỡ liên kết). */
  onLink?: () => void
  /** Thêm ảnh / đính kèm tài liệu (đi qua phần đính kèm — DEC-029 không có ảnh trong bài). */
  onImage?: () => void
  onAttach?: () => void
  onPoll?: () => void
  /** Tắt khi đã đủ 10 ảnh / 3 tài liệu / đã có bình chọn. */
  imageDisabled?: boolean
  attachDisabled?: boolean
  pollDisabled?: boolean
  disabled?: boolean
}

function isActive(editor: Editor, format: Format): boolean {
  switch (format) {
    case 'h1':
      return editor.isActive('heading', { level: 1 })
    case 'h2':
      return editor.isActive('heading', { level: 2 })
    case 'h3':
      return editor.isActive('heading', { level: 3 })
    case 'math':
      return editor.isActive('inlineMath') || editor.isActive('blockMath')
    case 'hr':
    case 'table':
    case 'image':
    case 'attach':
    case 'poll':
    case 'mention':
      return false
    default:
      return editor.isActive(format)
  }
}

function run(editor: Editor, format: Format) {
  const chain = editor.chain().focus()
  switch (format) {
    case 'bold': return chain.toggleBold().run()
    case 'italic': return chain.toggleItalic().run()
    case 'underline': return chain.toggleUnderline().run()
    case 'strike': return chain.toggleStrike().run()
    case 'highlight': return chain.toggleHighlight().run()
    case 'h1': return chain.toggleHeading({ level: 1 }).run()
    case 'h2': return chain.toggleHeading({ level: 2 }).run()
    case 'h3': return chain.toggleHeading({ level: 3 }).run()
    case 'bulletList': return chain.toggleBulletList().run()
    case 'orderedList': return chain.toggleOrderedList().run()
    case 'taskList': return chain.toggleTaskList().run()
    case 'code': return chain.toggleCode().run()
    case 'codeBlock': return chain.toggleCodeBlock().run()
    case 'blockquote': return chain.toggleBlockquote().run()
    case 'hr': return chain.setHorizontalRule().run()
    case 'table': return chain.insertTable({ rows: 3, cols: 3, withHeaderRow: true }).run()
    case 'mention': return chain.insertContent('@').run()
    case 'math': {
      // LaTeX nhập thô (DEC-029): biến đoạn đang chọn thành công thức.
      const { from, to } = editor.state.selection
      const latex = editor.state.doc.textBetween(from, to, ' ').trim()
      if (!latex) return false
      return chain.deleteSelection().insertInlineMath({ latex }).run()
    }
    default:
      return false
  }
}

/**
 * EditorToolbar (UI-KIT 4.10): chỉ các định dạng FR cho phép (bài DEC-029, bình luận DEC-039); `role="toolbar"`,
 * Tab vào thanh rồi phím mũi tên giữa các nút; mỗi nút có tooltip kèm phím tắt.
 */
export function EditorToolbar({ editor, kind, onLink, onImage, onAttach, onPoll, imageDisabled, attachDisabled, pollDisabled, disabled = false }: EditorToolbarProps) {
  const { t } = useTranslation()
  const layout = kind === 'post' ? POST_LAYOUT : COMMENT_LAYOUT
  const buttons = layout.filter((b): b is ButtonDef => b !== null)
  const active = useEditorState({
    editor,
    selector: ({ editor: e }) => (e ? Object.fromEntries(buttons.map((b) => [b.format, isActive(e, b.format)])) : {}),
  }) ?? {}
  const refs = useRef<Array<HTMLButtonElement | null>>([])
  const focusIndex = useRef(0)

  function onKeyDown(e: KeyboardEvent) {
    const step = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? -1 : 0
    if (!step) return
    e.preventDefault()
    focusIndex.current = (focusIndex.current + step + buttons.length) % buttons.length
    refs.current[focusIndex.current]?.focus()
  }

  function handle(format: Format) {
    if (!editor) return
    if (format === 'link') {
      if (editor.isActive('link')) editor.chain().focus().unsetLink().run()
      else onLink?.()
    } else if (format === 'image') onImage?.()
    else if (format === 'attach') onAttach?.()
    else if (format === 'poll') onPoll?.()
    else run(editor, format)
  }

  function isDisabled(format: Format) {
    if (disabled || !editor) return true
    if (format === 'image') return imageDisabled || !onImage
    if (format === 'attach') return attachDisabled || !onAttach
    if (format === 'poll') return pollDisabled || !onPoll
    if (format === 'link') return !onLink && !active.link
    return false
  }

  const indexOf = new Map(buttons.map((b, i) => [b.format, i]))
  return (
    <div className="is-toolbar" role="toolbar" aria-label={t(kind === 'post' ? 'ui.toolbar.post' : 'ui.toolbar.comment')} onKeyDown={onKeyDown}>
      {layout.map((b, i) => {
        if (b === null) return <span key={`sep-${i}`} className="is-toolbar__sep" aria-hidden="true" />
        const myIndex = indexOf.get(b.format) ?? 0
        const label = t(`ui.toolbar.${b.format}`)
        return (
          <Tooltip key={b.format} content={b.keys ? `${label} (${b.keys})` : label}>
            <IconButton
              ref={(el) => {
                refs.current[myIndex] = el
              }}
              size="sm"
              icon={b.icon}
              label={label}
              pressed={active[b.format] ?? false}
              disabled={isDisabled(b.format)}
              tabIndex={myIndex === 0 ? 0 : -1}
              onFocus={() => {
                focusIndex.current = myIndex
              }}
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => handle(b.format)}
            />
          </Tooltip>
        )
      })}
    </div>
  )
}
