package vn.ishare.common.dto.audit;

import java.time.Instant;
import lombok.Builder;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.enums.ModerationActionType;

/**
 * QU-13 scalar filters, combined with AND. Range is [fromInclusive, toExclusive), using UTC Instant.
 * Results use createdAt DESC, id DESC. This filter grants no authorization.
 * Actor/target filtering is deferred with the actual FK mappings; it is not accepted/ignored here.
 */
@Builder
public record ModerationLogQuery(
	@Nullable ModerationActionType actionType,
	@Nullable Boolean byAi,
	@Nullable Instant fromInclusive,
	@Nullable Instant toExclusive,
	int page,
	int size) {

	public ModerationLogQuery {
		AuditContracts.query(fromInclusive, toExclusive, page, size);
	}

	/** First page, 20 rows by default; an explicitly supplied size zero remains invalid. */
	public static ModerationLogQueryBuilder builder() {
		return new ModerationLogQueryBuilder().page(0).size(AuditContracts.DEFAULT_SIZE);
	}
}
