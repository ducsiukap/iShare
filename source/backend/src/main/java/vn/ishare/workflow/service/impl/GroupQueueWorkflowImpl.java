package vn.ishare.workflow.service.impl;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.response.QueueCommandView;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.workflow.service.impl.GroupQueueTx.TxResult;

@Service
public class GroupQueueWorkflowImpl {

	private static final Logger LOG = LoggerFactory.getLogger(GroupQueueWorkflowImpl.class);

	private final GroupQueueTx tx;
	private final NotificationService notificationService;

	public GroupQueueWorkflowImpl(GroupQueueTx tx, NotificationService notificationService) {
		this.tx = tx;
		this.notificationService = notificationService;
	}

	public QueueCommandView approve(
		@Nullable CurrentUser actor,
		long groupId,
		long postId,
		long reviewVersion,
		long holdVersion) {
		return dispatch(tx.approve(actor, groupId, postId, reviewVersion, holdVersion));
	}

	public QueueCommandView reject(
		@Nullable CurrentUser actor,
		long groupId,
		long postId,
		long reviewVersion,
		long holdVersion,
		String reason) {
		return dispatch(tx.reject(actor, groupId, postId, reviewVersion, holdVersion, reason));
	}

	private QueueCommandView dispatch(TxResult res) {
		if (!res.mentions().isEmpty()) {
			try {
				notificationService.pushMentions(res.mentions());
			} catch (RuntimeException ex) {
				LOG.warn("Best-effort mention push failed after group queue approval");
			}
		}
		if (res.authorId() != null) {
			try {
				notificationService.pushPostOutcome(res.authorId());
			} catch (RuntimeException ex) {
				LOG.warn("Best-effort post outcome push failed for authorId={}", res.authorId());
			}
		}
		return res.view();
	}
}
