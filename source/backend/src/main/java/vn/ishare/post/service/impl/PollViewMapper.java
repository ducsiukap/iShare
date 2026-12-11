package vn.ishare.post.service.impl;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.ishare.post.dto.response.PollOptionView;
import vn.ishare.post.dto.response.PollResultView;
import vn.ishare.post.dto.response.PollView;
import vn.ishare.post.entity.Poll;
import vn.ishare.post.entity.PollOption;
import vn.ishare.post.repository.PollSelectionRepository.OptionCount;

@Component
public class PollViewMapper {

	public boolean isClosed(Poll poll, Instant now) {
		return poll.isClosed() || !now.isBefore(poll.getExpiresAt());
	}

	public boolean canViewResults(Poll poll, List<Long> ownIds, Instant now) {
		return isClosed(poll, now) || poll.isShowResultBeforeVote() || !ownIds.isEmpty();
	}

	public PollView map(
		Poll poll,
		List<PollOption> options,
		List<Long> ownIds,
		List<OptionCount> counts,
		Instant now) {
		boolean closed = isClosed(poll, now);
		boolean canView = canViewResults(poll, ownIds, now);
		List<PollOptionView> optionViews = options.stream()
			.map(o -> new PollOptionView(o.getId() != null ? o.getId() : 0L, o.getLabel()))
			.toList();

		List<PollResultView> results = null;
		Long totalSelections = null;
		if (canView) {
			Map<Long, Long> countMap = new HashMap<>();
			for (OptionCount c : counts) {
				countMap.put(c.getOptionId(), c.getCount());
			}
			long total = 0L;
			for (PollOption option : options) {
				long optId = option.getId() != null ? option.getId() : 0L;
				total += countMap.getOrDefault(optId, 0L);
			}
			final long finalTotal = total;
			results = options.stream()
				.map(option -> {
					long optId = option.getId() != null ? option.getId() : 0L;
					long count = countMap.getOrDefault(optId, 0L);
					int percentage = finalTotal == 0L ? 0 : (int) Math.round(count * 100.0 / finalTotal);
					return new PollResultView(optId, count, percentage);
				})
				.toList();
			totalSelections = finalTotal;
		}

		return new PollView(
			poll.getId() != null ? poll.getId() : 0L,
			poll.isAllowMultiple(),
			poll.isShowResultBeforeVote(),
			poll.getExpiresAt(),
			closed,
			optionViews,
			ownIds,
			canView,
			results,
			totalSelections);
	}
}
