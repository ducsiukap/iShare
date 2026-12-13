import { useCallback, useEffect, useRef, useState } from 'react'
import { useLocation } from 'react-router'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { useSseEvent } from '@/shared/sse'
import { getChatUnreadCount } from '../api'
import type { ChatPopupView } from '../types'

interface NotificationChatSsePayload {
  conversationId?: number
  unreadConversations?: number
  popup?: ChatPopupView | null
}

const POPUP_AUTO_DISMISS_MS = 5000

export function useNotificationSse() {
  const session = useSession()
  const location = useLocation()
  const [unreadConversations, setUnreadConversations] = useState(0)
  const [popup, setPopup] = useState<ChatPopupView | null>(null)
  const timerRef = useRef<ReturnType<typeof setTimeout> | null>(null)

  const ready = session.status === 'ready' && Boolean(session.user)

  const clearDismissTimer = useCallback(() => {
    if (timerRef.current !== null) {
      clearTimeout(timerRef.current)
      timerRef.current = null
    }
  }, [])

  const dismissPopup = useCallback(() => {
    clearDismissTimer()
    setPopup(null)
  }, [clearDismissTimer])

  const refreshChatUnread = useCallback(async () => {
    if (!ready) return
    const epoch = session.epoch
    try {
      const res = await getChatUnreadCount()
      if (authCoordinator.getSession().epoch !== epoch) return
      setUnreadConversations(res.unreadConversations)
    } catch {
      // Keep last known badge count when endpoint is unavailable
    }
  }, [ready, session.epoch])

  useEffect(() => {
    if (!ready) return
    const epoch = session.epoch
    let cancelled = false
    void getChatUnreadCount()
      .then((res) => {
        if (!cancelled && authCoordinator.getSession().epoch === epoch) {
          setUnreadConversations(res.unreadConversations)
        }
      })
      .catch(() => {})
    return () => {
      cancelled = true
    }
  }, [ready, session.epoch])

  useEffect(() => clearDismissTimer, [clearDismissTimer])

  useSseEvent<NotificationChatSsePayload>('notification.chat', (payload) => {
    if (!ready || !payload) return
    if (typeof payload.unreadConversations === 'number') {
      setUnreadConversations(Math.max(0, payload.unreadConversations))
    }
    if (payload.popup) {
      const viewingTarget = location.pathname === `/messages/${payload.popup.conversationId}`
      if (!viewingTarget) {
        clearDismissTimer()
        setPopup(payload.popup)
        timerRef.current = setTimeout(() => {
          setPopup(null)
          timerRef.current = null
        }, POPUP_AUTO_DISMISS_MS)
      }
    }
  })

  useSseEvent('chat.read', () => void refreshChatUnread())
  useSseEvent('chat.recalled', () => void refreshChatUnread())

  return {
    unreadConversations: ready ? unreadConversations : 0,
    popup: ready ? popup : null,
    dismissPopup,
  }
}
