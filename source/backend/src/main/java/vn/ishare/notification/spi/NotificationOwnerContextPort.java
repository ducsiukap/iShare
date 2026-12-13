package vn.ishare.notification.spi;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import vn.ishare.common.security.CurrentUser;

/**
 * Port from notification (layer 7) to non-post owners (group, administration, statistics)
 * for safe context labels and non-post target route resolution.
 */
public interface NotificationOwnerContextPort {

	Map<ContextRef, NoticeContext> noticeLabelsAndActions(long viewerId, Set<ContextRef> refs);

	Optional<NotificationPostPort.ResolvedTarget> resolveNonPostTarget(@Nullable CurrentUser actor, ContextRef ref);

	enum ContextKind {
		GROUP,
		REPORT,
		WARNING,
		BAN,
		APPEAL,
		PROPOSAL,
		BADGE,
		EARNED_TITLE
	}

	record ContextRef(ContextKind kind, long id) {}

	record NoticeContext(String label, boolean canAppeal, @Nullable String targetKind) {}
}
