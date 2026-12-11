import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AvatarUpload, InlineAlert } from '@/shared/ui'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { changeAvatar } from '../api'
export function AvatarEditor({ name, src, onChanged, onBusy }: { name: string; src?: string | null; onChanged?: (url: string) => void; onBusy?: (busy: boolean) => void }) {
  const { t } = useTranslation(), session = useSession()
  const [preview, setPreview] = useState<string | null>(null), [saved, setSaved] = useState<string | null>(null), [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<'invalid' | 'unknown' | 'committed' | null>(null)
  const pending = useRef(false), active = useRef(false), objectUrl = useRef<string | null>(null)
  const changed = useRef(onChanged), busyChanged = useRef(onBusy)
  useEffect(() => { changed.current = onChanged; busyChanged.current = onBusy }, [onChanged, onBusy])
  useEffect(() => { active.current = true; return () => { active.current = false; if (objectUrl.current) URL.revokeObjectURL(objectUrl.current); busyChanged.current?.(false) } }, [])
  async function select(file: File) {
    if (pending.current || !session.epoch) return
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size <= 0 || file.size > 5_000_000) { setMessage('invalid'); return }
    const epoch = session.epoch, generation = authCoordinator.captureGeneration()
    const current = () => active.current && authCoordinator.getSession().epoch === epoch && authCoordinator.captureGeneration() === generation
    if (objectUrl.current) URL.revokeObjectURL(objectUrl.current)
    objectUrl.current = URL.createObjectURL(file); setPreview(objectUrl.current)
    pending.current = true; setBusy(true); busyChanged.current?.(true); setMessage(null)
    try {
      const view = await changeAvatar(file)
      if (!current()) return
      setSaved(view.avatarUrl); setPreview(null); if (objectUrl.current) { URL.revokeObjectURL(objectUrl.current); objectUrl.current = null }
      changed.current?.(view.avatarUrl)
      const state = authCoordinator.getSession()
      if (state.user && state.access) {
        let merged = false
        try { merged = await authCoordinator.mergeIfEpoch({ user: { ...state.user, avatarUrl: view.avatarUrl }, access: state.access }, epoch) } catch { /* Provider and DB already committed. */ }
        if (!merged) { if (active.current) setMessage('committed'); return }
      }
    } catch (failure) { if (current()) { setMessage(failure instanceof ApiError && [400, 413, 415].includes(failure.status) ? 'invalid' : 'unknown'); setPreview(null); if (objectUrl.current) { URL.revokeObjectURL(objectUrl.current); objectUrl.current = null } } }
    finally { pending.current = false; if (active.current) { setBusy(false); busyChanged.current?.(false) } }
  }
  return <div className="is-col"><AvatarUpload name={name} src={preview ?? saved ?? src} onSelect={(file) => void select(file)} busy={busy} />{message ? <InlineAlert tone="warning" title={t(`user.avatar.${message}`)} /> : null}</div>
}
