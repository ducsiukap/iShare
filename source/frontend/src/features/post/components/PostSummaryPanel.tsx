import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { formatDateTime } from '@/shared/format'
import { Button, Drawer, InlineAlert } from '@/shared/ui'
import { requestPostSummary } from '../api'
import type { SummaryView } from '../types'

export interface PostSummaryPanelProps {
  open: boolean
  postId: number
  textVersion: number
  onClose: () => void
}

interface SummaryErrorState {
  key: string
  message: string
  hint?: string
  allowRetry: boolean
  requireLogin?: boolean
}

export function PostSummaryPanel({ open, postId, textVersion, onClose }: PostSummaryPanelProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const session = useSession()
  const epoch = session.epoch ?? ''
  const isAuthenticated = Boolean(session.user)

  const [summary, setSummary] = useState<SummaryView | null>(null)
  const [errorState, setErrorState] = useState<SummaryErrorState | null>(null)
  const [settledKey, setSettledKey] = useState<string | null>(null)
  const [retryCount, setRetryCount] = useState(0)

  const requestKey = `${epoch}:${postId}:${textVersion}:${retryCount}`
  const activeSummary =
    summary && summary.postId === postId && summary.textVersion === textVersion ? summary : null
  const activeError = errorState && errorState.key === requestKey ? errorState : null
  const showLoginPrompt = !isAuthenticated || Boolean(activeError?.requireLogin)
  const pending =
    open && isAuthenticated && !activeSummary && !activeError && settledKey !== requestKey

  useEffect(() => {
    if (!open || !isAuthenticated || activeSummary) {
      return
    }
    const controller = new AbortController()
    const generation = authCoordinator.captureGeneration()

    void requestPostSummary(postId, controller.signal)
      .then((view) => {
        if (
          controller.signal.aborted ||
          (authCoordinator.getSession().epoch ?? '') !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setSummary(view)
        setErrorState(null)
        setSettledKey(requestKey)
      })
      .catch((failure: unknown) => {
        if (
          controller.signal.aborted ||
          (authCoordinator.getSession().epoch ?? '') !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        if (failure instanceof ApiError) {
          if (failure.status === 401) {
            setSummary(null)
            setErrorState({
              key: requestKey,
              message: t('post.summary.guestPrompt'),
              allowRetry: false,
              requireLogin: true,
            })
            setSettledKey(requestKey)
            return
          }
          if (failure.status === 403 || failure.status === 404) {
            setSummary(null)
            setErrorState({
              key: requestKey,
              message: failure.message || t('post.summary.accessDenied'),
              allowRetry: false,
            })
            setSettledKey(requestKey)
            return
          }
          if (failure.status === 409) {
            setSummary(null)
            setErrorState({
              key: requestKey,
              message: failure.message || t('post.summary.staleContent'),
              allowRetry: true,
            })
            setSettledKey(requestKey)
            return
          }
          setErrorState({
            key: requestKey,
            message: failure.message,
            hint: t('post.summary.errorHint'),
            allowRetry: true,
          })
          setSettledKey(requestKey)
          return
        }
        setErrorState({
          key: requestKey,
          message: t('post.summary.error'),
          hint: t('post.summary.errorHint'),
          allowRetry: true,
        })
        setSettledKey(requestKey)
      })

    return () => {
      controller.abort()
    }
  }, [open, isAuthenticated, activeSummary, postId, epoch, requestKey, t])

  return (
    <Drawer open={open} onClose={onClose} title={t('post.summary.title')}>
      <div className="is-col app-gap-4">
        {showLoginPrompt ? (
          <div className="is-col app-gap-3">
            <p className="app-m-0 is-muted">{t('post.summary.guestPrompt')}</p>
            <div className="is-row app-gap-2">
              <Button variant="primary" size="sm" onClick={() => void navigate('/login')}>
                {t('post.summary.login')}
              </Button>
              <Button variant="ghost" size="sm" onClick={() => void navigate('/register')}>
                {t('post.summary.register')}
              </Button>
            </div>
          </div>
        ) : pending ? (
          <div role="status" aria-busy="true" className="is-col app-gap-2">
            <span className="is-sr">{t('post.summary.loading')}</span>
            <span className="is-skel is-skel--line" aria-hidden="true" />
            <span className="is-skel is-skel--line" aria-hidden="true" />
            <span className="is-skel is-skel--line" aria-hidden="true" />
            <p className="app-m-0 is-tiny is-muted">{t('post.summary.loadingHint')}</p>
          </div>
        ) : activeError ? (
          <InlineAlert
            tone="danger"
            title={activeError.message}
            actions={
              activeError.allowRetry ? (
                <Button size="sm" onClick={() => setRetryCount((n) => n + 1)}>
                  {t('post.summary.retry')}
                </Button>
              ) : undefined
            }
          >
            {activeError.hint}
          </InlineAlert>
        ) : activeSummary ? (
          <div className="is-col app-gap-3">
            <p className="app-m-0">{activeSummary.summary}</p>
            <p className="app-m-0 is-tiny is-muted">
              {t('post.summary.generatedAt', { time: formatDateTime(activeSummary.createdAt) })}
            </p>
            <InlineAlert tone="info" title={activeSummary.disclaimer} />
          </div>
        ) : null}
      </div>
    </Drawer>
  )
}
