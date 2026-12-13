package vn.ishare.workflow.service.impl;

import java.time.Clock;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupContentRemovalView;
import vn.ishare.group.service.interfaces.GroupContentService;
import vn.ishare.group.service.interfaces.GroupContentService.RemovalTxResult;
import vn.ishare.notification.dto.DeliveryReceipt;
import vn.ishare.notification.dto.NotificationDeliveryCommand;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.service.interfaces.NotificationService;

@Component
public class GroupContentRemovalTx {

	private final GroupContentService contentService;
	private final NotificationService notificationService;
	private final Clock clock;

	public GroupContentRemovalTx(
		GroupContentService contentService,
		NotificationService notificationService,
		Clock clock) {
		this.contentService = contentService;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional
	public TxResult remove(@Nullable CurrentUser actor, long groupId, String targetType, long targetId) {
		RemovalTxResult res = contentService.removeContent(actor, groupId, targetType, targetId);
		if (!res.changed()) {
			return new TxResult(res.view(), null);
		}
		DeliveryReceipt receipt = notificationService.create(new NotificationDeliveryCommand(
			NotificationEventType.GROUP_CONTENT_REMOVED,
			res.authorUser(),
			res.actorUser(),
			res.post(),
			null,
			res.group(),
			null, null, null, null, null, null, null, null,
			clock.instant()));
		return new TxResult(res.view(), receipt.delivered() ? receipt.recipientId() : null);
	}

	public record TxResult(GroupContentRemovalView view, @Nullable Long recipientId) {}
}
