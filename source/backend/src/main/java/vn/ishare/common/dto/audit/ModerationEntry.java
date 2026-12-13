package vn.ishare.common.dto.audit;

import lombok.Builder;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.ModerationActionType;

/** Append input; callers authorize references and decide invocation and transaction policy. */
@Builder
public record ModerationEntry(
	ModerationActionType actionType,
	String reason,
	boolean byAi,
	@Nullable Long actorId,
	@Nullable Long targetUserId,
	@Nullable Long postId,
	@Nullable Long commentId,
	@Nullable Long groupId,
	@Nullable Long tagId,
	@Nullable Long reportCaseId) {

	public ModerationEntry {
		AuditContracts.require(actionType != null, "Loại thao tác nhật ký không được trống");
		AuditContracts.require(reason != null && (actionType.allowsBlankReason() || !reason.isBlank()),
			"Nhật ký kiểm duyệt phải có lý do");
		AuditContracts.references(actorId, targetUserId, postId, commentId, groupId, tagId, reportCaseId);
	}
}
