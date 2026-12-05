package vn.ishare.common.repository.specification;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;
import vn.ishare.common.dto.audit.AdminLogQuery;
import vn.ishare.common.dto.audit.ModerationLogQuery;
import vn.ishare.common.entity.AdminLog;
import vn.ishare.common.entity.ModerationLog;

/** Owner-table scalar predicates. No user-controlled property names, joins or cross-owner reads. */
public final class AuditLogSpecifications {
	private AuditLogSpecifications() {}

	public static Specification<AdminLog> admin(AdminLogQuery query) {
		return matching(query.actionType(), query.bySystem(), "bySystem", query.fromInclusive(), query.toExclusive());
	}

	public static Specification<ModerationLog> moderation(ModerationLogQuery query) {
		return matching(query.actionType(), query.byAi(), "byAi", query.fromInclusive(), query.toExclusive());
	}

	private static <T, E extends Enum<E>> Specification<T> matching(@Nullable E actionType,
		@Nullable Boolean automatic, String flagProperty, @Nullable Instant fromInclusive, @Nullable Instant toExclusive) {
		return (root, query, builder) -> {
			List<Predicate> predicates = new ArrayList<>(4);
			if (actionType != null) predicates.add(builder.equal(root.get("actionType"), actionType));
			// false is a filter too; only null means absent.
			if (automatic != null) predicates.add(builder.equal(root.get(flagProperty), automatic));
			if (fromInclusive != null) {
				predicates.add(builder.greaterThanOrEqualTo(root.<Instant>get("createdAt"), fromInclusive));
			}
			if (toExclusive != null) predicates.add(builder.lessThan(root.<Instant>get("createdAt"), toExclusive));
			return builder.and(predicates.toArray(Predicate[]::new));
		};
	}
}
