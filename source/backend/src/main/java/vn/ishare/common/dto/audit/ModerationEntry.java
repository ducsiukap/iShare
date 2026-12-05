package vn.ishare.common.dto.audit;

import lombok.Builder;
import vn.ishare.common.enums.ModerationActionType;

/**
 * QU-13 scalar-only append input: actor/target IDs are not accepted until their mappings exist.
 * This is a partial audit snapshot, not an attributable full audit entry.
 * The implementation supplies createdAt from Clock; callers own invocation and transaction policy.
 */
@Builder
public record ModerationEntry(ModerationActionType actionType, String reason, boolean byAi) {
	public ModerationEntry {
		AuditContracts.require(actionType != null, "Loại thao tác nhật ký không được trống");
		AuditContracts.require(reason != null && !reason.isBlank(), "Nhật ký kiểm duyệt phải có lý do");
	}
}
