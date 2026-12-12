package vn.ishare.chat.dto.internal;

import java.util.List;
import vn.ishare.chat.dto.response.MessageView;

/**
 * Committed send. {@code eligibleRecipientIds} are the ACTIVE members other than the sender whose account
 * is not deleted: they receive the {@code notification.chat} event.
 */
public record SendMessageResult(MessageView message, List<Long> activeMemberIds, List<Long> eligibleRecipientIds) {
	public SendMessageResult {
		activeMemberIds = List.copyOf(activeMemberIds);
		eligibleRecipientIds = List.copyOf(eligibleRecipientIds);
	}
}
