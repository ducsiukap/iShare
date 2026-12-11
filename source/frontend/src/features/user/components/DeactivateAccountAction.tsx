import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Button, InlineAlert, showToast } from '@/shared/ui'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { formatDate, formatTime } from '@/shared/format'
import { deactivateSelf } from '../api'
export function DeactivateAccountAction({ disabled, onPending }: { disabled?: boolean; onPending?: (busy: boolean) => void }) {
  const { t } = useTranslation(), session = useSession()
  const [busy, setBusy] = useState(false), [error, setError] = useState(false)
  const pending = useRef(false), active = useRef(false)
  useEffect(() => { active.current = true; return () => { active.current = false } }, [])
  async function run() {
    if (pending.current || disabled || !session.epoch) return
    const epoch = session.epoch, generation = authCoordinator.captureGeneration()
    const current = () => active.current && authCoordinator.getSession().epoch === epoch && authCoordinator.captureGeneration() === generation
    pending.current = true; setBusy(true); setError(false); onPending?.(true)
    try {
      const view = await deactivateSelf()
      if (!current()) return
      const cleanup = await authCoordinator.clearAfterDeactivation(epoch)
      if (cleanup === 'superseded' || (authCoordinator.getSession().epoch && authCoordinator.getSession().epoch !== epoch)) return
      try {
        showToast(cleanup === 'failed' ? { tone: 'warning', message: t('user.deactivation.cleanupFailed') } : { tone: 'success', message: t('user.deactivation.done', { deadline: `${formatDate(view.reactivationEndsAt)} ${formatTime(view.reactivationEndsAt)}` }) })
      } catch { /* Feedback failure must never skip confirmed account/session cleanup. */ }
    } catch { if (current()) setError(true) }
    finally { pending.current = false; if (active.current) { setBusy(false); onPending?.(false) } }
  }
  return <div className="is-col">{error ? <InlineAlert tone="danger" title={t('user.deactivation.unknown')} /> : null}<Button disabled={disabled || !session.epoch} busy={busy} onClick={() => void run()}>{t('user.policy.deactivate')}</Button></div>
}
