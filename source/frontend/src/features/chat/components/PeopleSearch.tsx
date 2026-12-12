import { useEffect, useId, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { Avatar, TextField, showToast } from '@/shared/ui'
import { useOpenDirectMutation, useUserSuggestions } from '../api'
import type { UserSuggestion } from '../types'

/** Chờ người dùng ngừng gõ rồi mới gợi ý (ARCH-001 §7.5: debounce 300 ms). */
const TYPING_PAUSE_MS = 300

/** Tìm người theo tên rồi mở cuộc 1-1 với họ (FR-M16-01). */
export function PeopleSearch() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const listId = useId()
  const [text, setText] = useState('')
  const [settled, setSettled] = useState('')
  const open = useOpenDirectMutation()
  const suggestions = useUserSuggestions(settled)

  useEffect(() => {
    const timer = setTimeout(() => setSettled(text.trim()), TYPING_PAUSE_MS)
    return () => clearTimeout(timer)
  }, [text])

  function start(person: UserSuggestion) {
    open.mutate(person.userId, {
      onSuccess: (conversation) => {
        setText('')
        setSettled('')
        navigate(`/messages/${conversation.id}`)
      },
      onError: () => showToast({ message: t('chat.startError'), tone: 'danger' }),
    })
  }

  const users = settled && text.trim() === settled ? (suggestions.data?.users ?? []) : []
  const showEmpty = settled !== '' && text.trim() === settled && suggestions.isSuccess && users.length === 0

  return (
    <div className="app-chat-search is-col">
      <TextField
        label={t('chat.search.label')}
        hideLabel
        placeholder={t('chat.search.placeholder')}
        value={text}
        maxLength={50}
        showCount={false}
        autoComplete="off"
        onChange={(e) => setText(e.target.value)}
      />
      {users.length > 0 ? (
        <ul className="is-list app-chat-people" id={listId} aria-label={t('chat.search.results')}>
          {users.map((person) => (
            <li key={person.userId}>
              <button type="button" className="is-li app-chat-person" disabled={open.isPending} onClick={() => start(person)}>
                <Avatar name={person.displayName} src={person.avatarUrl} />
                <span className="is-li__main">
                  <span className="is-li__title">{person.displayName}</span>
                  <span className="is-li__sub">@{person.username}</span>
                </span>
              </button>
            </li>
          ))}
        </ul>
      ) : null}
      {showEmpty ? <p className="is-small is-muted" role="status">{t('chat.search.none')}</p> : null}
    </div>
  )
}
