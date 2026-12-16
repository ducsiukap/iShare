import type { Extensions } from '@tiptap/core'
import { CodeBlockLowlight } from '@tiptap/extension-code-block-lowlight'
import Heading from '@tiptap/extension-heading'
import { Highlight } from '@tiptap/extension-highlight'
import { TaskItem, TaskList } from '@tiptap/extension-list'
import { Mathematics } from '@tiptap/extension-mathematics'
import { Mention, type MentionOptions } from '@tiptap/extension-mention'
import { TableKit } from '@tiptap/extension-table'
import StarterKit from '@tiptap/starter-kit'
import { common, createLowlight } from 'lowlight'
import 'katex/dist/katex.min.css'

/**
 * Bộ extension Tiptap của iShare — cùng một schema cho trình soạn và phần hiển thị, nên nội dung lưu (JSON của
 * Tiptap, ARCH-001 §6.3) luôn hiển thị lại đúng. Schema của ProseMirror bỏ mọi thẻ/thuộc tính lạ; Link chặn giao
 * thức không an toàn (javascript:…), nên hiển thị nội dung không cần chèn HTML thô.
 *   - Bài viết (DEC-029): đậm, nghiêng, gạch chân, gạch ngang, tô sáng; tiêu đề mục 1–3; danh sách chấm/số/việc
 *     cần làm; code trong dòng + khối code có tô màu; LaTeX (KaTeX, nhập thô); bảng; trích dẫn; đường kẻ ngang;
 *     liên kết có nhãn; @nhắc tên. Không có ảnh trong bài (ảnh đi qua phần đính kèm).
 *   - Bình luận (DEC-039): đậm, nghiêng, code trong dòng, LaTeX, liên kết, @nhắc tên, trích dẫn.
 */

const lowlight = createLowlight(common)

/**
 * Tiêu đề trong bài lưu cấp 1–3 nhưng hiển thị `h2`–`h4` để không nhảy cấp dưới `h1` là tiêu đề bài
 * (QF-17, UI-KIT PostBody).
 */
const ShiftedHeading = Heading.extend({
  renderHTML({ node, HTMLAttributes }) {
    return [`h${Math.min(6, Number(node.attrs.level) + 1)}`, HTMLAttributes, 0]
  },
}).configure({ levels: [1, 2, 3] })

/** @nhắc tên: lưu user id (DEC-020), hiển thị @username, liên kết tới hồ sơ. */
function mentionExtension(suggestion?: MentionOptions['suggestion']) {
  return Mention.configure({
    HTMLAttributes: { class: 'is-mention' },
    renderHTML({ node }) {
      const label = String(node.attrs.label ?? node.attrs.id ?? '')
      return ['a', { class: 'is-mention', href: `/u/${encodeURIComponent(label)}`, 'data-id': node.attrs.id }, `@${label}`]
    },
    suggestion: { ...suggestion, decorationEmptyClass: 'app-mention-empty-query' },
  })
}

const link = { openOnClick: false, autolink: true, defaultProtocol: 'https' } as const

export interface ExtensionOptions {
  /** Gợi ý @nhắc tên (feature `discovery` cung cấp — `GET /mention-suggestions`). */
  mentionSuggestion?: MentionOptions['suggestion']
}

export function postExtensions({ mentionSuggestion }: ExtensionOptions = {}): Extensions {
  return [
    StarterKit.configure({ heading: false, codeBlock: false, link }),
    ShiftedHeading,
    Highlight,
    TaskList.configure({ HTMLAttributes: { class: 'is-tasks' } }),
    TaskItem.configure({ nested: true }),
    CodeBlockLowlight.configure({ lowlight }),
    TableKit.configure({ table: { resizable: false } }),
    Mathematics.configure({ katexOptions: { throwOnError: false } }),
    mentionExtension(mentionSuggestion),
  ]
}

export function commentExtensions({ mentionSuggestion }: ExtensionOptions = {}): Extensions {
  return [
    StarterKit.configure({
      heading: false,
      bulletList: false,
      orderedList: false,
      listItem: false,
      listKeymap: false,
      codeBlock: false,
      horizontalRule: false,
      strike: false,
      underline: false,
      link,
    }),
    Mathematics.configure({ katexOptions: { throwOnError: false } }),
    mentionExtension(mentionSuggestion),
  ]
}

export type EditorKind = 'post' | 'comment'

export function extensionsFor(kind: EditorKind, options?: ExtensionOptions): Extensions {
  return kind === 'post' ? postExtensions(options) : commentExtensions(options)
}
