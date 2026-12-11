import { logoutWithFeedback } from '@/features/user/logoutFeedback'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { getCurrentBan } from '@/features/administration/api'
import type { BanAccessView } from '@/features/administration/types'
import { getMe } from '@/features/user/api'
import { accessDestination } from '@/features/user/accessRouter'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { ApiError } from '@/shared/api'
import { formatDateTime } from '@/shared/format'
import { Button, InlineAlert } from '@/shared/ui'

export default function BannedPage() {
 const session = useSession()
 return <CurrentBan key={session.epoch} epoch={session.epoch} />
}
function CurrentBan({ epoch }: { epoch: string | null }) {
 const { t } = useTranslation(), navigate = useNavigate()
 const [ban, setBan] = useState<BanAccessView | null>(null), [error, setError] = useState(false), [busy, setBusy] = useState(false)
 useEffect(() => {
  const abort = new AbortController()
  getCurrentBan(abort.signal).then((view) => { if (!abort.signal.aborted) setBan(view) }).catch(async (failure: unknown) => {
   if (abort.signal.aborted) return
   if (failure instanceof ApiError && failure.status === 409 && epoch) {
    try {
     const snapshot = await getMe(abort.signal)
     if (!abort.signal.aborted && snapshot.access.destination !== 'BANNED' && await authCoordinator.mergeIfEpoch(snapshot, epoch)) return
    } catch { /* Keep the limited page until authority can be confirmed. */ }
   }
   if (!abort.signal.aborted) setError(true)
  })
  return () => abort.abort()
 }, [epoch])
 async function leave() {
  if (busy) return
  setBusy(true)
  const result = await logoutWithFeedback()
  if (result.local !== 'superseded') navigate('/', { replace: true })
  else setBusy(false)
 }
 async function refresh() {
  if (busy || !epoch) return
  setBusy(true)
  try {
   const snapshot = await getMe()
   if (await authCoordinator.mergeIfEpoch(snapshot, epoch)) navigate(accessDestination(snapshot.access.destination), { replace: true })
  } catch { setError(true) }
  finally { setBusy(false) }
 }
 return <section className="is-card is-col app-center-card">
  <h1 className="is-h1">{t('user.ban.title')}</h1>
  {error ? <InlineAlert tone="danger" title={t('user.ban.failed')} /> : null}
  {ban ? <>
   <p>{t('user.ban.code', { id: ban.banId })}</p><p>{ban.reason}</p>
   <p>{t(ban.kind === 'PERMANENT' ? 'user.ban.permanent' : 'user.ban.temporary')}</p>
   <p>{t('user.ban.started', { date: formatDateTime(ban.startedAt) })}</p>
   {ban.endsAt ? <p>{t('user.ban.ends', { date: formatDateTime(ban.endsAt) })}</p> : null}
   <p>{t('user.ban.deadline', { date: formatDateTime(ban.appealDeadline) })}</p>
   <p>{t(`user.ban.${ban.appealStatus}`)}</p>
   {ban.appealReason ? <p>{ban.appealReason}</p> : null}
   {ban.appealable ? <InlineAlert title={t('user.ban.appealPending')} /> : null}
  </> : null}
  <Button onClick={() => void refresh()} disabled={busy}>{t('user.ban.recheck')}</Button>
  <Button onClick={() => void leave()} busy={busy}>{t('user.ban.leave')}</Button>
 </section>
}
