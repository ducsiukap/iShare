package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.internal.SettingsOutcome;
import vn.ishare.group.dto.internal.SettingsPlan;
import vn.ishare.group.dto.request.GroupSettingsRequest;
import vn.ishare.group.dto.response.GroupSettingsView;
import vn.ishare.group.service.interfaces.GroupService;
import vn.ishare.notification.dto.DeliveryBatch;
import vn.ishare.notification.dto.DeliveryReceipt;
import vn.ishare.notification.dto.NotificationDeliveryCommand;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.user.entity.User;

@Component
public class GroupSettingsTx {

	private final GroupService groupService;
	private final NotificationService notificationService;
	private final Clock clock;

	public GroupSettingsTx(GroupService groupService, NotificationService notificationService, Clock clock) {
		this.groupService = groupService;
		this.notificationService = notificationService;
		this.clock = clock;
	}

	@Transactional
	public TxResult apply(
		@Nullable CurrentUser actor,
		long groupId,
		GroupSettingsRequest request,
		SettingsPlan plan) {
		SettingsOutcome outcome = groupService.updateSettings(actor, groupId, request, plan);
		List<Long> recipientIds = List.of();
		if (!outcome.admittedUsers().isEmpty()) {
			Instant now = clock.instant();
			List<NotificationDeliveryCommand> commands = new ArrayList<>(outcome.admittedUsers().size());
			for (User admitted : outcome.admittedUsers()) {
				commands.add(NotificationDeliveryCommand.groupEvent(
					NotificationEventType.GROUP_JOIN_APPROVED,
					admitted,
					null,
					outcome.group(),
					null,
					now));
			}
			DeliveryBatch batch = notificationService.createBatch(commands);
			recipientIds = batch.delivered().stream()
				.map(DeliveryReceipt::recipientId)
				.distinct()
				.toList();
		}
		return new TxResult(outcome.view(), recipientIds);
	}

	public record TxResult(GroupSettingsView view, List<Long> recipientIds) {}
}
