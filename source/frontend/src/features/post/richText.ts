import type { JSONContent } from '@tiptap/core'

export function emptyRichTextDocument(): JSONContent {
  return { type: 'doc', content: [{ type: 'paragraph' }] }
}

/** Serializes TipTap JSON into versioned v1 payload expected by RichTextValidator. */
export function serializeRichText(doc: JSONContent | null): string | null {
  if (!doc) return null
  return JSON.stringify({
    version: 1,
    type: doc.type ?? 'doc',
    content: Array.isArray(doc.content) ? doc.content : [],
  })
}

export function parseRichText(raw: string | null | undefined): JSONContent | null {
  if (!raw || !raw.trim()) return null
  try {
    const parsed = JSON.parse(raw) as unknown
    if (parsed !== null && typeof parsed === 'object' && !Array.isArray(parsed)) {
      const obj = parsed as Record<string, unknown>
      if (obj.type === 'doc') {
        return {
          type: 'doc',
          content: Array.isArray(obj.content) ? (obj.content as JSONContent[]) : [],
        }
      }
    }
  } catch {
    return null
  }
  return null
}
