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

export function PostSummaryPanel({ open, postId, textVersion, onClose }: PostSummaryPanelProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const session = useSession()
  const epoch = session.epoch ?? ''
  const isAuthenticated = Boolean(session.user)

  const [summary, setSummary] = useState<SummaryView | null>(null)
  const [errorState, setErrorState] = useState<{ key: string; message: string } | null>(null)
  const [settledKey, setSettledKey] = useState<string | null>(null)
  const [retryCount, setRetryCount] = useState(0)

  const requestKey = `${epoch}:${postId}:${textVersion}:${retryCount}`
  const activeSummary =
    summary && summary.postId === postId && summary.textVersion === textVersion ? summary : null
  const activeError = errorState && errorState.key === requestKey ? errorState.message : null
  const pending = open && isAuthenticated && !activeSummary && !activeError && settledKey !== requestKey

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
        setErrorState({
          key: requestKey,
          message: failure instanceof ApiError ? failure.message : t('post.summary.error'),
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
        {!isAuthenticated ? (
          <div className="is-col app-gap-3">
            <p className="app-m-0 is-muted">{t('post.summary.guestPrompt')}</p>
            <div>
              <Button variant="primary" onClick={() => void navigate('/login')}>
                {t('post.summary.login')}
              </Button>
            </div>
          </div>
        ) : pending ? (
          <p role="status" className="app-m-0 is-muted">
            {t('post.summary.loading')}
          </p>
        ) : activeError ? (
          <InlineAlert
            tone="danger"
            title={activeError}
            actions={
              <Button size="sm" onClick={() => setRetryCount((n) => n + 1)}>
                {t('post.summary.retry')}
              </Button>
            }
          />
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
