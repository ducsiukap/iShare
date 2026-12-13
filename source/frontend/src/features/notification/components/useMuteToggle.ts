import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import type { MuteStateView } from '../types'

interface UseMuteToggleOptions {
  enabled: boolean
  initialValue?: boolean | null
  load?: () => Promise<MuteStateView>
  extractValue: (view: MuteStateView) => boolean
  deps: readonly unknown[]
}

/**
 * Shared state machine for mute switches: separates committed state from pending requests
 * and fences late responses by session epoch and auth generation.
 */
export function useMuteToggle({
  enabled,
  initialValue = null,
  load,
  extractValue,
  deps,
}: UseMuteToggleOptions) {
  const { t } = useTranslation()
  const session = useSession()
  const [committed, setCommitted] = useState<boolean | null>(initialValue)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const ready = session.status === 'ready' && Boolean(session.user) && enabled

  useEffect(() => {
    if (!ready || !load) return
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()
    let cancelled = false

    Promise.resolve()
      .then(() => {
        if (cancelled) return null
        setPending(true)
        setError(null)
        return load()
      })
      .then((view) => {
        if (
          !view ||
          cancelled ||
          authCoordinator.getSession().epoch !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setCommitted(extractValue(view))
      })
      .catch((failure: unknown) => {
        if (
          cancelled ||
          authCoordinator.getSession().epoch !== epoch ||
          authCoordinator.captureGeneration() !== generation
        ) {
          return
        }
        setError(failure instanceof ApiError ? failure.message : t('notification.mute.error'))
      })
      .finally(() => {
        if (!cancelled) setPending(false)
      })

    return () => {
      cancelled = true
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [ready, session.epoch, ...deps])

  async function apply(desired: boolean, mutate: (next: boolean) => Promise<MuteStateView>) {
    if (!ready || pending) return
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()

    setPending(true)
    setError(null)
    try {
      const view = await mutate(desired)
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setCommitted(extractValue(view))
    } catch (failure) {
      if (
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('notification.mute.error'))
    } finally {
      setPending(false)
    }
  }

  return {
    ready,
    committed: ready ? committed : initialValue,
    pending,
    error: ready ? error : null,
    apply,
  }
}
