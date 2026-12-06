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
import vn.ishare.common.enums.AdminActionType;
import vn.ishare.common.enums.ModerationActionType;

/** Fixed audit predicates; reference IDs are compared without display enrichment or explicit joins. */
public final class AuditLogSpecifications {
	private AuditLogSpecifications() {}

	public static Specification<AdminLog> admin(AdminLogQuery query) {
		return AuditLogSpecifications.<AdminLog, AdminActionType>matching(
			query.actionType(), query.bySystem(), "bySystem", query.fromInclusive(), query.toExclusive())
			.and(reference("actor", query.actorId()))
			.and(reference("targetUser", query.targetUserId()))
			.and(reference("configSwitch", query.configSwitchId()))
			.and(reference("banner", query.bannerId()))
			.and(reference("post", query.postId()))
			.and(reference("comment", query.commentId()))
			.and(reference("group", query.groupId()))
			.and(reference("reportCase", query.reportCaseId()))
			.and(reference("appeal", query.appealId()))
			.and(reference("topic", query.topicId()))
			.and(reference("tag", query.tagId()));
	}

	public static Specification<ModerationLog> moderation(ModerationLogQuery query) {
		return AuditLogSpecifications.<ModerationLog, ModerationActionType>matching(
			query.actionType(), query.byAi(), "byAi", query.fromInclusive(), query.toExclusive())
			.and(reference("actor", query.actorId()))
			.and(reference("targetUser", query.targetUserId()))
			.and(reference("post", query.postId()))
			.and(reference("comment", query.commentId()))
			.and(reference("group", query.groupId()))
			.and(reference("tag", query.tagId()))
			.and(reference("reportCase", query.reportCaseId()));
	}

	private static <T> Specification<T> reference(String property, @Nullable Long id) {
		return (root, query, builder) -> id == null ? builder.conjunction()
			: builder.equal(root.get(property).get("id"), id);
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
