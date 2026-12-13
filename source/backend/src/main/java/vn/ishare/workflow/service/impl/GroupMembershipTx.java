package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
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
import vn.ishare.group.service.interfaces.GroupInviteService;
import vn.ishare.group.service.interfaces.GroupInviteService.InviteTxResult;
import vn.ishare.group.service.interfaces.JoinReviewService;
import vn.ishare.group.service.interfaces.JoinReviewService.ApproveTxResult;
import vn.ishare.group.service.interfaces.JoinService;
import vn.ishare.group.service.interfaces.JoinService.JoinTxResult;
import vn.ishare.group.service.interfaces.MembershipService;
import vn.ishare.group.service.interfaces.MembershipService.KickTxResult;
import vn.ishare.group.service.interfaces.MembershipService.LeaveTxResult;
import vn.ishare.group.service.interfaces.MembershipService.RoleTxResult;
import vn.ishare.notification.dto.DeliveryBatch;
import vn.ishare.notification.dto.DeliveryReceipt;
import vn.ishare.notification.dto.NotificationDeliveryCommand;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.user.entity.User;

@Component
public class GroupMembershipTx {

	private final JoinService joinService;
	private final GroupInviteService inviteService;
	private final JoinReviewService reviewService;
	private final MembershipService membershipService;
	private final NotificationService notificationService;
	private final Clock clock;

	public GroupMembershipTx(
		JoinService joinService,
		GroupInviteService inviteService,
		JoinReviewService reviewService,
		MembershipService membershipService,
		NotificationService notificationService,
		Clock clock) {
		this.joinService = joinService;
		this.inviteService = inviteService;
		this.reviewService = reviewService;
		this.membershipService = membershipService;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional
	public TxResult<JoinOutcome> join(@Nullable CurrentUser actor, long groupId, JoinRequest request, List<Long> modIds) {
		JoinTxResult res = joinService.join(actor, groupId, request, modIds);
		if (res.moderatorRecipients().isEmpty()) {
			return new TxResult<>(res.outcome(), List.of());
		}
		Instant now = clock.instant();
		List<NotificationDeliveryCommand> cmds = new ArrayList<>(res.moderatorRecipients().size());
		for (User mod : res.moderatorRecipients()) {
			cmds.add(NotificationDeliveryCommand.groupEvent(
				NotificationEventType.GROUP_JOIN_REQUESTED,
				mod,
				res.actorUser(),
				res.group(),
				null,
				now));
		}
		DeliveryBatch batch = notificationService.createBatch(cmds);
		return new TxResult<>(res.outcome(), deliveredIds(batch));
	}

	@Transactional
	public TxResult<InviteReceipt> invite(@Nullable CurrentUser actor, long groupId, InviteUserRequest request) {
		InviteTxResult res = inviteService.prepareInvite(actor, groupId, request.recipientId());
		DeliveryReceipt receipt = notificationService.create(NotificationDeliveryCommand.groupEvent(
			NotificationEventType.GROUP_INVITED,
			res.recipientUser(),
			res.actorUser(),
			res.group(),
			null,
			clock.instant()));
		return new TxResult<>(res.receipt(), receipt.delivered() ? List.of(receipt.recipientId()) : List.of());
	}

	@Transactional
	public TxResult<JoinDecisionView> approveJoin(@Nullable CurrentUser actor, long groupId, long requestId, long requesterId) {
		ApproveTxResult res = reviewService.approve(actor, groupId, requestId, requesterId);
		DeliveryReceipt receipt = notificationService.create(NotificationDeliveryCommand.groupEvent(
			NotificationEventType.GROUP_JOIN_APPROVED,
			res.requesterUser(),
			res.actorUser(),
			res.group(),
			null,
			clock.instant()));
		return new TxResult<>(res.view(), receipt.delivered() ? List.of(receipt.recipientId()) : List.of());
	}

	@Transactional
	public TxResult<GroupRoleView> setRole(@Nullable CurrentUser actor, long groupId, long targetUserId, SetGroupRoleRequest request) {
		RoleTxResult res = membershipService.setGroupModerator(actor, groupId, targetUserId, request.role());
		if (!res.appointed()) {
			return new TxResult<>(res.view(), List.of());
		}
		DeliveryReceipt receipt = notificationService.create(NotificationDeliveryCommand.groupEvent(
			NotificationEventType.GROUP_MOD_APPOINTED,
			res.targetUser(),
			res.actorUser(),
			res.group(),
			null,
			clock.instant()));
		return new TxResult<>(res.view(), receipt.delivered() ? List.of(receipt.recipientId()) : List.of());
	}

	@Transactional
	public TxResult<GroupKickView> kick(@Nullable CurrentUser actor, long groupId, long targetUserId) {
		KickTxResult res = membershipService.kick(actor, groupId, targetUserId);
		DeliveryReceipt receipt = notificationService.create(NotificationDeliveryCommand.groupEvent(
			NotificationEventType.GROUP_KICKED,
			res.targetUser(),
			res.actorUser(),
			res.group(),
			null,
			clock.instant()));
		return new TxResult<>(res.view(), receipt.delivered() ? List.of(receipt.recipientId()) : List.of());
	}

	@Transactional
	public TxResult<GroupLeaveView> leave(@Nullable CurrentUser actor, long groupId, LeaveRequest request) {
		LeaveTxResult res = membershipService.leave(actor, groupId, request);
		if (res.newOwnerUser() == null || res.group() == null) {
			return new TxResult<>(res.view(), List.of());
		}
		DeliveryReceipt receipt = notificationService.create(NotificationDeliveryCommand.groupEvent(
			NotificationEventType.GROUP_OWNER_TRANSFERRED,
			res.newOwnerUser(),
			res.actorUser(),
			res.group(),
			null,
			clock.instant()));
		return new TxResult<>(res.view(), receipt.delivered() ? List.of(receipt.recipientId()) : List.of());
	}

	private static List<Long> deliveredIds(DeliveryBatch batch) {
		return batch.delivered().stream()
			.map(DeliveryReceipt::recipientId)
			.distinct()
			.toList();
	}

	public record TxResult<T>(T view, List<Long> recipientIds) {}
}
