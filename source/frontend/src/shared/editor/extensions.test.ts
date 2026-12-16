import { Editor } from '@tiptap/core'
import { expect, it } from 'vitest'
import { extensionsFor } from './extensions'

it.each(['post', 'comment'] as const)('keeps the initial @ mention inline in the %s editor', (kind) => {
  const editor = new Editor({ extensions: extensionsFor(kind) })

  try {
    editor.commands.insertContent('@')

    const trigger = editor.view.dom.querySelector('p > span[data-decoration-id]')
    expect(trigger?.textContent).toBe('@')
    expect(trigger?.classList.contains('is-empty')).toBe(false)
  } finally {
    editor.destroy()
  }
})
