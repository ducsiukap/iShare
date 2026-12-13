package vn.ishare.workflow.service.impl;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.GroupContentRemovalView;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.workflow.service.impl.GroupContentRemovalTx.TxResult;

@Service
public class GroupContentRemovalWorkflowImpl {

	private static final Logger LOG = LoggerFactory.getLogger(GroupContentRemovalWorkflowImpl.class);

	private final GroupContentRemovalTx tx;
	private final NotificationService notificationService;

	public GroupContentRemovalWorkflowImpl(GroupContentRemovalTx tx, NotificationService notificationService) {
		this.tx = tx;
		this.notificationService = notificationService;
	}

	public GroupContentRemovalView remove(@Nullable CurrentUser actor, long groupId, String targetType, long targetId) {
		TxResult res = tx.remove(actor, groupId, targetType, targetId);
		if (res.recipientId() != null) {
			try {
				notificationService.pushCreated(res.recipientId());
			} catch (RuntimeException ex) {
				LOG.warn("Best-effort group content removal SSE push failed for userId={}", res.recipientId());
			}
		}
		return res.view();
	}
}
