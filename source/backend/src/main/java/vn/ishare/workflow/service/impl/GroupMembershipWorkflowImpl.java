package vn.ishare.workflow.service.impl;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.request.InviteUserRequest;
import vn.ishare.group.dto.request.JoinRequest;
import vn.ishare.group.dto.request.LeaveRequest;
import vn.ishare.group.dto.request.SetGroupRoleRequest;
import vn.ishare.group.dto.response.GroupKickView;
import vn.ishare.group.dto.response.GroupLeaveView;
import vn.ishare.group.dto.response.GroupRoleView;
import vn.ishare.group.dto.response.InviteReceipt;
import vn.ishare.group.dto.response.JoinDecisionView;
import vn.ishare.group.dto.response.JoinOutcome;
import vn.ishare.group.service.interfaces.JoinReviewService;
import vn.ishare.group.service.interfaces.JoinService;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.workflow.service.impl.GroupMembershipTx.TxResult;
import vn.ishare.workflow.service.interfaces.GroupMembershipWorkflow;

@Service
public class GroupMembershipWorkflowImpl implements GroupMembershipWorkflow {

	private static final Logger LOG = LoggerFactory.getLogger(GroupMembershipWorkflowImpl.class);

	private final JoinService joinService;
	private final JoinReviewService reviewService;
	private final GroupMembershipTx tx;
	private final NotificationService notificationService;

	public GroupMembershipWorkflowImpl(
		JoinService joinService,
		JoinReviewService reviewService,
		GroupMembershipTx tx,
		NotificationService notificationService) {
		this.joinService = joinService;
		this.reviewService = reviewService;
		this.tx = tx;
		this.notificationService = notificationService;
	}

	@Override
	public JoinOutcome join(@Nullable CurrentUser actor, long groupId, JoinRequest request) {
		List<Long> modIds = joinService.planJoinModerators(actor, groupId);
		return dispatch(tx.join(actor, groupId, request, modIds));
	}

	@Override
	public InviteReceipt invite(@Nullable CurrentUser actor, long groupId, InviteUserRequest request) {
		return dispatch(tx.invite(actor, groupId, request));
	}

	@Override
	public JoinDecisionView approveJoin(@Nullable CurrentUser actor, long groupId, long requestId) {
		long requesterId = reviewService.requestRequesterId(actor, groupId, requestId);
		return dispatch(tx.approveJoin(actor, groupId, requestId, requesterId));
	}

	@Override
	public GroupRoleView setRole(@Nullable CurrentUser actor, long groupId, long targetUserId, SetGroupRoleRequest request) {
		return dispatch(tx.setRole(actor, groupId, targetUserId, request));
	}

	@Override
	public GroupKickView kick(@Nullable CurrentUser actor, long groupId, long targetUserId) {
		return dispatch(tx.kick(actor, groupId, targetUserId));
	}

	@Override
	public GroupLeaveView leave(@Nullable CurrentUser actor, long groupId, LeaveRequest request) {
		return dispatch(tx.leave(actor, groupId, request));
	}

	private <T> T dispatch(TxResult<T> result) {
		for (long recipientId : result.recipientIds()) {
			try {
				notificationService.pushCreated(recipientId);
			} catch (RuntimeException ex) {
				LOG.warn("Best-effort group membership SSE push failed for userId={}", recipientId);
			}
		}
		return result.view();
	}
}
