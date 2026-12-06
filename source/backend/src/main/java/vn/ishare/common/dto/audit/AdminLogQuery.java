package vn.ishare.common.dto.audit;

import java.time.Instant;
import lombok.Builder;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.AdminActionType;

/** AND filters with UTC [fromInclusive, toExclusive) bounds; not an authorization scope. */
@Builder
public record AdminLogQuery(
	@Nullable AdminActionType actionType,
	@Nullable Boolean bySystem,
	@Nullable Instant fromInclusive,
	@Nullable Instant toExclusive,
	int page,
	int size,
	@Nullable Long actorId,
	@Nullable Long targetUserId,
	@Nullable Long configSwitchId,
	@Nullable Long bannerId,
	@Nullable Long postId,
	@Nullable Long commentId,
	@Nullable Long groupId,
	@Nullable Long reportCaseId,
	@Nullable Long appealId,
	@Nullable Long topicId,
	@Nullable Long tagId) {

	public AdminLogQuery {
		AuditContracts.query(fromInclusive, toExclusive, page, size);
		AuditContracts.references(actorId, targetUserId, configSwitchId, bannerId, postId, commentId, groupId, reportCaseId, appealId, topicId, tagId);
	}

	/** First page, 20 rows by default; an explicitly supplied size zero remains invalid. */
	public static AdminLogQueryBuilder builder() {
		return new AdminLogQueryBuilder().page(0).size(AuditContracts.DEFAULT_SIZE);
	}
}
