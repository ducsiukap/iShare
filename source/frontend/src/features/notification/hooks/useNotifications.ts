import { useCallback, useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { showToast } from '@/shared/ui'
import {
  getUnreadCount,
  loadNotifications,
  markAllNotificationsRead,
  markNotificationRead,
  resolveNotificationTarget,
  respondToProposal,
} from '../api'
import type { NotificationView, ProposalPresentationView } from '../types'

interface UseNotificationsOptions {
  surface: 'bell' | 'page'
  enabled?: boolean
}

export function useNotifications({ surface, enabled = true }: UseNotificationsOptions) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const session = useSession()
  const [items, setItems] = useState<NotificationView[]>([])
  const [nextCursor, setNextCursor] = useState<string | null>(null)
  const [unreadCount, setUnreadCount] = useState(0)
  const [loading, setLoading] = useState(false)
  const [loadingMore, setLoadingMore] = useState(false)
  const [pendingAction, setPendingAction] = useState(false)
  const [busyProposalId, setBusyProposalId] = useState<number | null>(null)
  const [error, setError] = useState<string | null>(null)

  const canQuery = session.status === 'ready' && Boolean(session.user)
  const ready = canQuery && enabled

  const refresh = useCallback(async () => {
    if (!ready) return
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()
    setLoading(true)
    setError(null)
    try {
      const page = await loadNotifications(surface)
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setItems(page.items)
      setNextCursor(page.nextCursor)
      setUnreadCount(page.unreadCount)
    } catch (failure) {
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('notification.page.error'))
    } finally {
      setLoading(false)
    }
  }, [ready, session.epoch, surface, t])

  useEffect(() => {
    if (!ready) return
    const timer = Promise.resolve().then(() => refresh())
    void timer
  }, [ready, refresh])

  const loadMore = useCallback(async () => {
    if (!ready || !nextCursor || loadingMore || surface !== 'page') return
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()
    setLoadingMore(true)
    try {
      const page = await loadNotifications('page', nextCursor)
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setItems((prev) => {
        const seen = new Set(prev.map((n) => n.id))
        const appended = page.items.filter((n) => !seen.has(n.id))
        return [...prev, ...appended]
      })
      setNextCursor(page.nextCursor)
      setUnreadCount(page.unreadCount)
    } catch (failure) {
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('notification.page.error'))
    } finally {
      setLoadingMore(false)
    }
  }, [loadingMore, nextCursor, ready, session.epoch, surface, t])

  const refreshUnreadCount = useCallback(async () => {
    if (!canQuery) return
    const epoch = session.epoch
    try {
      const res = await getUnreadCount()
      if (authCoordinator.getSession().epoch !== epoch) return
      setUnreadCount(res.count)
    } catch {
      // Keep last known count on background catch-up failure
    }
  }, [canQuery, session.epoch])

  useEffect(() => {
    if (!canQuery || surface !== 'bell') return
    const epoch = session.epoch
    let cancelled = false
    void getUnreadCount()
      .then((res) => {
        if (!cancelled && authCoordinator.getSession().epoch === epoch) {
          setUnreadCount(res.count)
        }
      })
      .catch(() => {})
    return () => {
      cancelled = true
    }
  }, [canQuery, session.epoch, surface])

  const selectNotification = useCallback(
    async (notificationId: number) => {
      if (!ready || pendingAction) return
      const epoch = session.epoch
      const generation = authCoordinator.captureGeneration()
      setPendingAction(true)
      try {
        const receipt = await markNotificationRead(notificationId)
        if (
          authCoordinator.getSession().epoch !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setItems((prev) =>
          prev.map((n) => (n.id === notificationId ? { ...n, isRead: true } : n)),
        )
        setUnreadCount(receipt.unreadCount)

        try {
          const target = await resolveNotificationTarget(notificationId)
          if (
            authCoordinator.getSession().epoch !== epoch ||
            authCoordinator.captureGeneration() !== generation
          ) {
            return
          }
          navigate(target.url)
        } catch (targetErr) {
          if (targetErr instanceof ApiError && targetErr.status === 404) {
            showToast({ message: t('notification.target.notFound'), tone: 'info' })
          } else {
            showToast({ message: t('notification.target.unavailable'), tone: 'danger' })
          }
        }
      } catch (readErr) {
        showToast({ message: readErr instanceof ApiError ? readErr.message : t('notification.page.error'), tone: 'danger' })
      } finally {
        setPendingAction(false)
      }
    },
    [navigate, pendingAction, ready, session.epoch, t],
  )

  const markAllRead = useCallback(async () => {
    if (!ready || pendingAction) return
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()
    setPendingAction(true)
    try {
      const receipt = await markAllNotificationsRead()
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setItems((prev) => prev.map((n) => ({ ...n, isRead: true })))
      setUnreadCount(receipt.unreadCount)
    } catch (failure) {
      showToast({ message: failure instanceof ApiError ? failure.message : t('notification.page.error'), tone: 'danger' })
    } finally {
      setPendingAction(false)
    }
  }, [pendingAction, ready, session.epoch, t])

  const respondProposal = useCallback(
    async (proposal: ProposalPresentationView, choice: 'accept' | 'decline') => {
      if (!ready || busyProposalId !== null || !proposal.canRespond) return
      const epoch = session.epoch
      const generation = authCoordinator.captureGeneration()
      setBusyProposalId(proposal.id)
      try {
        await respondToProposal(proposal.id, choice)
        if (
          authCoordinator.getSession().epoch !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setItems((prev) =>
          prev.map((n) =>
            n.proposal?.id === proposal.id
              ? {
                  ...n,
                  proposal: {
                    ...n.proposal,
                    state: 'answered',
                    choice: choice === 'accept' ? 'accepted' : 'rejected',
                    canRespond: false,
                  },
                }
              : n,
          ),
        )
      } catch (failure) {
        if (failure instanceof ApiError && (failure.status === 403 || failure.status === 409)) {
          setItems((prev) =>
            prev.map((n) =>
              n.proposal?.id === proposal.id
                ? {
                    ...n,
                    proposal: { ...n.proposal, state: 'invalid', canRespond: false },
                  }
                : n,
            ),
          )
        } else {
          showToast({ message: failure instanceof ApiError ? failure.message : t('notification.page.error'), tone: 'danger' })
        }
      } finally {
        setBusyProposalId(null)
      }
    },
    [busyProposalId, ready, session.epoch, t],
  )

  return {
    items: canQuery ? items : [],
    nextCursor: canQuery ? nextCursor : null,
    unreadCount: canQuery ? unreadCount : 0,
    loading,
    loadingMore,
    pendingAction,
    busyProposalId,
    error,
    refresh,
    loadMore,
    refreshUnreadCount,
    selectNotification,
    markAllRead,
    respondProposal,
  }
}
