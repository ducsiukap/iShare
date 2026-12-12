package vn.ishare.post.dto.response;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record PollView(
	long id,
	boolean allowMultiple,
	boolean showResultBeforeVote,
	Instant expiresAt,
	boolean closed,
	List<PollOptionView> options,
	List<Long> ownOptionIds,
	boolean canViewResults,
	@Nullable List<PollResultView> results,
	@Nullable Long totalSelections
) {}
