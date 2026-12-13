package vn.ishare.workflow.service.impl;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.group.dto.internal.SettingsPlan;
import vn.ishare.group.dto.request.GroupSettingsRequest;
import vn.ishare.group.dto.response.GroupSettingsView;
import vn.ishare.group.service.interfaces.GroupService;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.workflow.service.impl.GroupSettingsTx.TxResult;
import vn.ishare.workflow.service.interfaces.GroupSettingsWorkflow;

@Service
public class GroupSettingsWorkflowImpl implements GroupSettingsWorkflow {

	private static final Logger LOG = LoggerFactory.getLogger(GroupSettingsWorkflowImpl.class);

	private final GroupService groupService;
	private final GroupSettingsTx settingsTx;
	private final NotificationService notificationService;

	public GroupSettingsWorkflowImpl(
		GroupService groupService,
		GroupSettingsTx settingsTx,
		NotificationService notificationService) {
		this.groupService = groupService;
		this.settingsTx = settingsTx;
		this.notificationService = notificationService;
	}

	@Override
	public GroupSettingsView updateSettings(
		@Nullable CurrentUser actor,
		long groupId,
		GroupSettingsRequest request) {
		SettingsPlan plan = groupService.planSettings(actor, groupId, request);
		TxResult result = settingsTx.apply(actor, groupId, request, plan);
		List<Long> recipients = result.recipientIds();
		for (long recipientId : recipients) {
			try {
				notificationService.pushCreated(recipientId);
			} catch (RuntimeException ex) {
				LOG.warn("Best-effort group admission SSE push failed for userId={}", recipientId);
			}
		}
		return result.view();
	}
}
