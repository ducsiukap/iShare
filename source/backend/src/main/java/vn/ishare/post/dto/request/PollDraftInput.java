package vn.ishare.post.dto.request;

import java.time.Instant;
import java.util.List;

public record PollDraftInput(
	List<String> options,
	boolean allowMultiple,
	boolean showResultBeforeVote,
	Instant expiresAt
) {}
