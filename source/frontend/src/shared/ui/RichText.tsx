import { useEffect, useMemo, useRef } from 'react'
import type { JSONContent } from '@tiptap/core'
import { EditorContent, useEditor } from '@tiptap/react'
import { extensionsFor, type EditorKind } from '@/shared/editor'

export interface RichTextProps {
  /** Nội dung JSON của Tiptap (đã `parseContent`). */
  content: JSONContent | null
  kind: EditorKind
  className?: string
}

/**
 * Hiển thị nội dung bài/bình luận ở chế độ chỉ đọc, cùng schema với trình soạn: công thức KaTeX, khối code tô màu,
 * bảng cuộn trong khung. Không chèn HTML thô — schema đã lọc thẻ và giao thức liên kết không an toàn.
 * Tiêu đề trong bài được gắn id `muc-1`, `muc-2`… khớp với `headingsOf()` cho TableOfContents.
 */
export function RichText({ content, kind, className }: RichTextProps) {
  const extensions = useMemo(() => extensionsFor(kind), [kind])
  const ref = useRef<HTMLDivElement>(null)
  const editor = useEditor({ extensions, content: content ?? '', editable: false, immediatelyRender: true }, [content, extensions])
  useEffect(() => {
    ref.current?.querySelectorAll('h2, h3, h4').forEach((heading, i) => {
      heading.id = `muc-${i + 1}`
    })
  }, [editor, content])
  return (
    <div ref={ref} className={className}>
      <EditorContent editor={editor} />
    </div>
  )
}
