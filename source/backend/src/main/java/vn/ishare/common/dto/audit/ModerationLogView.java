package vn.ishare.common.dto.audit;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.ModerationActionType;

/** Persisted audit data with reference IDs only; no foreign display fields or entities. */
public record ModerationLogView(
	long id,
	ModerationActionType actionType,
	String reason,
	Instant createdAt,
	boolean byAi,
	@Nullable Long actorId,
	@Nullable Long targetUserId,
	@Nullable Long postId,
	@Nullable Long commentId,
	@Nullable Long groupId,
	@Nullable Long tagId,
	@Nullable Long reportCaseId) {}
