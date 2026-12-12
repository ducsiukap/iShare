import { useState, type ReactNode } from 'react'
import type { JSONContent } from '@tiptap/core'
import type { MentionOptions } from '@tiptap/extension-mention'
import { useTranslation } from 'react-i18next'
import { plainText } from '@/shared/editor'
import { Avatar } from './Avatar'
import { Button } from './Button'
import { EditorToolbar } from './EditorToolbar'
import { Icon } from './Icon'
import { IconButton } from './IconButton'
import { EditorContent } from '@tiptap/react'
import { useRichEditor } from './useRichEditor'
import { countWords } from './utils'

export interface CommentComposerProps {
  /** comment: cuối khu bình luận; reply: dưới bình luận khi bấm Trả lời (có dòng trích); edit: sửa bình luận (Lưu, Hủy). */
  mode?: 'comment' | 'reply' | 'edit'
  /** Người đang viết. */
  viewer?: { displayName: string; avatarUrl?: string | null }
  /** "Trả lời {name}: {excerpt}" kèm nút Hủy. */
  replyTo?: { name: string; excerpt: string } | null
  onCancel?: () => void
  /** Nội dung ban đầu khi sửa bình luận. */
  initialContent?: JSONContent | null
  /** Bình luận ≤1.000 từ; vượt thì bộ đếm `danger`, Gửi tắt. */
  maxWords?: number
  /** Guest, bình luận đã khóa, tài khoản bị khóa: thay ô bằng dòng giải thích (+ hành động, ví dụ Đăng nhập). */
  blocked?: { reason: string; action?: ReactNode } | null
  busy?: boolean
  onSubmit: (content: JSONContent) => void
  onLink?: () => void
  mentionSuggestion?: MentionOptions['suggestion']
}

/** CommentComposer (UI-KIT 4.10): ô soạn bình luận và trả lời, thanh định dạng tối giản (DEC-039). */
export function CommentComposer({
  mode = 'comment',
  viewer,
  replyTo,
  onCancel,
  initialContent,
  maxWords = 1000,
  blocked,
  busy = false,
  onSubmit,
  onLink,
  mentionSuggestion,
}: CommentComposerProps) {
  const { t } = useTranslation()
  const [words, setWords] = useState(() => countWords(plainText(initialContent)))
  const label = mode === 'reply' ? t('ui.composer.replyLabel') : mode === 'edit' ? t('ui.composer.editLabel') : t('ui.composer.commentLabel')
  const editor = useRichEditor({
    kind: 'comment',
    content: initialContent,
    label,
    placeholder: label,
    className: 'is-composer__text',
    mentionSuggestion,
    onUpdate: (e) => setWords(countWords(e.getText())),
  })

  if (blocked) {
    return (
      <p className="is-small is-muted app-blocked">
        <Icon name="lock" size="xs" />
        {blocked.reason}
        {blocked.action}
      </p>
    )
  }

  const over = words > maxWords
  return (
    <div className="is-composer">
      {viewer ? <Avatar name={viewer.displayName} src={viewer.avatarUrl} size="sm" /> : null}
      <div>
        {replyTo ? <p className="is-quote">{t('ui.composer.replyTo', { name: replyTo.name, excerpt: replyTo.excerpt })}</p> : null}
        <div className="is-composer__box">
          <EditorContent editor={editor} />
          <div className="is-composer__bar">
            <EditorToolbar editor={editor} kind="comment" onLink={onLink} />
            <span className="is-composer__spacer" />
            <span className="is-field__count" aria-live="polite" data-over={over || undefined}>
              {t('ui.field.wordCount', { count: words, max: maxWords.toLocaleString('vi-VN') })}
            </span>
            {replyTo || onCancel ? (
              <Button variant="ghost" size="sm" onClick={onCancel}>
                {t('ui.composer.cancel')}
              </Button>
            ) : null}
            <Button
              variant="primary"
              size="sm"
              busy={busy}
              disabled={words === 0 || over}
              onClick={() => {
                onSubmit(editor.getJSON())
                editor.commands.clearContent()
                setWords(0)
              }}
            >
              {mode === 'edit' ? t('ui.composer.save') : t('ui.composer.send')}
            </Button>
          </div>
        </div>
      </div>
    </div>
  )
}

export interface ChatComposerProps {
  onSend: (text: string) => void
  disabled?: boolean
  /** Thay ô nhập bằng dòng giải thích (bị chặn, đã rời nhóm…). */
  blockedReason?: string | null
}

/** Ô soạn tin nhắn chat: 1 dòng giãn tới 5 dòng; Enter gửi, Shift+Enter xuống dòng (UI-KIT CommentComposer `chat`). */
export function ChatComposer({ onSend, disabled = false, blockedReason }: ChatComposerProps) {
  const { t } = useTranslation()
  const [text, setText] = useState('')
  if (blockedReason) {
    return (
      <p className="is-small is-muted app-blocked">
        <Icon name="lock" size="xs" />
        {blockedReason}
      </p>
    )
  }
  function send() {
    const value = text.trim()
    if (!value) return
    onSend(value)
    setText('')
  }
  return (
    <div className="is-chatbox">
      <label className="is-sr" htmlFor="chat-input">
        {t('ui.composer.chatLabel')}
      </label>
      <textarea
        id="chat-input"
        rows={1}
        placeholder={t('ui.composer.chatLabel')}
        value={text}
        disabled={disabled}
        onChange={(e) => setText(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
            e.preventDefault()
            send()
          }
        }}
      />
      <IconButton icon="send" size="sm" label={t('ui.composer.sendMessage')} className="app-send" disabled={disabled || !text.trim()} onClick={send} />
    </div>
  )
}
