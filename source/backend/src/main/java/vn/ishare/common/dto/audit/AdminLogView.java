package vn.ishare.common.dto.audit;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.AdminActionType;

/** Persisted audit data with reference IDs only; no foreign display fields or entities. */
public record AdminLogView(
	long id,
	AdminActionType actionType,
	@Nullable String reason,
	Instant createdAt,
	boolean bySystem,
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
	@Nullable Long tagId) {}
