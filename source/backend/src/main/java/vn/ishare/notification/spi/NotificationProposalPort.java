package vn.ishare.notification.spi;

import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Port from notification (layer 7) to administration (layer 6) for role proposal presentation state.
 */
public interface NotificationProposalPort {

	Map<Long, ProposalStateView> notificationState(long recipientId, Set<Long> proposalIds);

	enum ProposalState {
		OPEN,
		ANSWERED,
		EXPIRED,
		SUPERSEDED,
		INVALID
	}

	record ProposalStateView(long proposalId, ProposalState state, @Nullable String choice, boolean canRespond) {}
}
