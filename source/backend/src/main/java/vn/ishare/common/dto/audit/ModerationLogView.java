package vn.ishare.common.dto.audit;

import java.time.Instant;
import vn.ishare.common.enums.ModerationActionType;

/** QU-13 persisted scalar view. No actor/target identity or foreign display data is available yet. */
public record ModerationLogView(
	long id,
	ModerationActionType actionType,
	String reason,
	Instant createdAt,
	boolean byAi) {}
