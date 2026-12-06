package vn.ishare.common.dto.audit;

import lombok.Builder;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.AdminActionType;

/** Append input; callers authorize references and decide invocation and transaction policy. */
@Builder
public record AdminEntry(
	AdminActionType actionType,
	@Nullable String reason,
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
	@Nullable Long tagId) {

	public AdminEntry {
		AuditContracts.require(actionType != null, "Loại thao tác nhật ký không được trống");
		AuditContracts.require(bySystem == (actionType == AdminActionType.REVOKE_MOD_ON_BAN),
			"Cờ hệ thống chỉ áp dụng cho thao tác mất vai trò Mod do bị ban");
		AuditContracts.references(actorId, targetUserId, configSwitchId, bannerId, postId, commentId, groupId, reportCaseId, appealId, topicId, tagId);
	}
}
