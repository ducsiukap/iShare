import type { JSONContent } from '@tiptap/core'

/** Nội dung soạn thảo truyền với backend là chuỗi JSON của Tiptap trong trường `content` (ARCH-001 §6.3). */
export function parseContent(raw: string | null | undefined): JSONContent | null {
  if (!raw) return null
  try {
    return JSON.parse(raw) as JSONContent
  } catch {
    return null
  }
}

export function serializeContent(doc: JSONContent): string {
  return JSON.stringify(doc)
}

const BLOCKS = ['paragraph', 'heading', 'listItem', 'taskItem', 'blockquote', 'codeBlock', 'tableRow', 'blockMath']

/** Chữ thuần của nội dung (đếm từ, trích đoạn) — backend vẫn tự tách chữ cho AI/tìm kiếm. */
export function plainText(doc: JSONContent | null | undefined): string {
  if (!doc) return ''
  if (doc.type === 'text') return doc.text ?? ''
  if (doc.type === 'inlineMath' || doc.type === 'blockMath') return `${String(doc.attrs?.latex ?? '')}${doc.type === 'blockMath' ? '\n' : ''}`
  if (doc.type === 'mention') return `@${String(doc.attrs?.label ?? '')}`
  const inner = (doc.content ?? []).map(plainText).join('')
  return BLOCKS.includes(doc.type ?? '') ? `${inner}\n` : inner
}

/** Mục lục bài: các tiêu đề cấp 1–3 trong nội dung (TableOfContents). Id neo khớp với PostBody. */
export function headingsOf(doc: JSONContent | null | undefined): Array<{ id: string; label: string; level: number }> {
  const out: Array<{ id: string; label: string; level: number }> = []
  for (const node of doc?.content ?? []) {
    if (node.type === 'heading') {
      out.push({ id: `muc-${out.length + 1}`, label: plainText(node).trim(), level: Number(node.attrs?.level ?? 1) })
    }
  }
  return out
}
