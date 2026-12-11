import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '@/shared/api'
import { useSession } from '@/shared/auth'
import { authCoordinator } from '@/shared/authCoordinator'
import { InlineAlert, Poll } from '@/shared/ui'
import { votePoll } from '../api'
import type { PollView } from '../types'

export interface PollPanelProps {
  postId: number
  poll: PollView
  locked?: boolean
  onPollChange?: (next: PollView) => void
}

/** Khối bình chọn tương tác: gửi phiếu, đổi phiếu và rút phiếu với single-flight + epoch guard. */
export function PollPanel({ postId, poll, locked = false, onPollChange }: PollPanelProps) {
  const { t } = useTranslation()
  const session = useSession()
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const pending = useRef(false)
  const active = useRef(true)
  const latestPostId = useRef(postId)

  useEffect(() => {
    active.current = true
    latestPostId.current = postId
    return () => {
      active.current = false
    }
  }, [postId])

  const countById = new Map(
    (poll.results ?? []).map((result) => [result.optionId, result.count]),
  )

  async function submitVote(optionIds: number[]) {
    if (pending.current || locked || poll.closed) return
    const targetPostId = postId
    const epoch = session.epoch
    const generation = authCoordinator.captureGeneration()

    pending.current = true
    setBusy(true)
    setError(null)
    try {
      const next = await votePoll(targetPostId, optionIds)
      if (
        !active.current ||
        latestPostId.current !== targetPostId ||
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      onPollChange?.(next)
    } catch (failure) {
      if (
        !active.current ||
        latestPostId.current !== targetPostId ||
        authCoordinator.getSession().epoch !== epoch ||
        authCoordinator.captureGeneration() !== generation
      ) {
        return
      }
      setError(failure instanceof ApiError ? failure.message : t('post.poll.voteError'))
    } finally {
      pending.current = false
      if (active.current) setBusy(false)
    }
  }

  const isGuest = session.status !== 'ready' || !session.user

  return (
    <div className="is-col app-gap-2">
      {error ? <InlineAlert tone="danger" title={error} /> : null}
      <Poll
        options={poll.options.map((option) => ({
          id: String(option.id),
          label: option.label,
          votes: countById.get(option.id) ?? 0,
        }))}
        multiple={poll.allowMultiple}
        endsAt={poll.expiresAt}
        closed={poll.closed}
        myVotes={poll.ownOptionIds.map(String)}
        showResultsBeforeVote={poll.showResultBeforeVote}
        onVote={(ids) => void submitVote(ids.map(Number))}
        onRetract={() => void submitVote([])}
        disabled={locked || isGuest}
        busy={busy}
      />
    </div>
  )
}
