import { useId, useState, type ReactNode } from 'react'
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
  /**
   * Trả Promise để giữ chữ đã nhập tới khi gửi xong: thành công thì xóa ô, bị từ chối (lỗi, quá nhanh, mất mạng) thì
   * giữ nguyên để gửi lại (QF-08). Không trả Promise thì xóa ô ngay.
   */
  onSend: (text: string) => void | Promise<unknown>
  disabled?: boolean
  /** Thay ô nhập bằng dòng giải thích (bị chặn, đã rời nhóm…). */
  blockedReason?: string | null
  /** Lỗi dưới ô (tin trống, quá 1.000 từ, gửi quá nhanh): ô mang `aria-invalid`. */
  error?: string | null
  /** Bộ đếm cạnh lỗi, ví dụ "1.024/1.000 từ". */
  counter?: string | null
  /** Báo chữ đang nhập để trang kiểm độ dài và xóa lỗi cũ. */
  onChange?: (text: string) => void
}

/** Ô soạn tin nhắn chat: 1 dòng giãn tới 5 dòng; Enter gửi, Shift+Enter xuống dòng (UI-KIT CommentComposer `chat`). */
export function ChatComposer({ onSend, disabled = false, blockedReason, error, counter, onChange }: ChatComposerProps) {
  const { t } = useTranslation()
  const errorId = useId()
  const [text, setText] = useState('')
  const [sending, setSending] = useState(false)
  if (blockedReason) {
    return (
      <p className="is-small is-muted app-blocked">
        <Icon name="lock" size="xs" />
        {blockedReason}
      </p>
    )
  }
  function change(value: string) {
    setText(value)
    onChange?.(value)
  }
  async function send() {
    if (sending || disabled) return
    const result = onSend(text.trim())
    if (!(result instanceof Promise)) {
      change('')
      return
    }
    setSending(true)
    try {
      await result
      change('')
    } catch {
      // Giữ chữ: người dùng sửa hoặc bấm gửi lại.
    } finally {
      setSending(false)
    }
  }
  return (
    <div className="is-col app-composer">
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
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? errorId : undefined}
          onChange={(e) => change(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
              e.preventDefault()
              void send()
            }
          }}
        />
        <IconButton icon="send" size="sm" label={t('ui.composer.sendMessage')} className="app-send" disabled={disabled || sending} onClick={() => void send()} />
      </div>
      {error || counter ? (
        <div className="is-field__foot">
          {error ? (
            <p className="is-field__error" id={errorId} role="alert">
              <Icon name="error" size="xs" />
              {error}
            </p>
          ) : (
            <span />
          )}
          {counter ? <span className="is-field__count" data-over={error ? true : undefined}>{counter}</span> : null}
        </div>
      ) : null}
    </div>
  )
}
