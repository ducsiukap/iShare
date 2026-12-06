package vn.ishare.common.dto.audit;

import java.time.Instant;
import lombok.Builder;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.ModerationActionType;

/** AND filters with UTC [fromInclusive, toExclusive) bounds; not an authorization scope. */
@Builder
public record ModerationLogQuery(
	@Nullable ModerationActionType actionType,
	@Nullable Boolean byAi,
	@Nullable Instant fromInclusive,
	@Nullable Instant toExclusive,
	int page,
	int size,
	@Nullable Long actorId,
	@Nullable Long targetUserId,
	@Nullable Long postId,
	@Nullable Long commentId,
	@Nullable Long groupId,
	@Nullable Long tagId,
	@Nullable Long reportCaseId) {

	public ModerationLogQuery {
		AuditContracts.query(fromInclusive, toExclusive, page, size);
		AuditContracts.references(actorId, targetUserId, postId, commentId, groupId, tagId, reportCaseId);
	}

	/** First page, 20 rows by default; an explicitly supplied size zero remains invalid. */
	public static ModerationLogQueryBuilder builder() {
		return new ModerationLogQueryBuilder().page(0).size(AuditContracts.DEFAULT_SIZE);
	}
}
