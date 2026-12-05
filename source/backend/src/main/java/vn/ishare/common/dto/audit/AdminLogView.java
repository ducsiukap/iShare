package vn.ishare.common.dto.audit;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.AdminActionType;

/** QU-13 persisted scalar view. No actor/target identity or foreign display data is available yet. */
public record AdminLogView(
	long id,
	AdminActionType actionType,
	@Nullable String reason,
	Instant createdAt,
	boolean bySystem) {}
