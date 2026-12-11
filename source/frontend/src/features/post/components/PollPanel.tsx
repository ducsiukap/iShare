import { Poll } from '@/shared/ui'
import type { PollView } from '../types'

export interface PollPanelProps {
  poll: PollView
}

/** Khối hiển thị bình chọn theo quyền người xem (chỉ đọc trong T04). */
export function PollPanel({ poll }: PollPanelProps) {
  const countById = new Map(
    (poll.results ?? []).map((result) => [result.optionId, result.count]),
  )

  return (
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
      onVote={() => {}}
      disabled
    />
  )
}
