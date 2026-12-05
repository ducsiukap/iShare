package vn.ishare.common.dto.audit;

import lombok.Builder;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.AdminActionType;

/**
 * QU-13 scalar-only append input: actor/target IDs are not accepted until their mappings exist.
 * This is a partial audit snapshot, not an attributable full audit entry.
 * The implementation supplies createdAt from Clock; callers own invocation and transaction policy.
 */
@Builder
public record AdminEntry(AdminActionType actionType, @Nullable String reason, boolean bySystem) {
	public AdminEntry {
		AuditContracts.require(actionType != null, "Loại thao tác nhật ký không được trống");
		AuditContracts.require(bySystem == (actionType == AdminActionType.REVOKE_MOD_ON_BAN),
			"Cờ hệ thống chỉ áp dụng cho thao tác mất vai trò Mod do bị ban");
	}
}
