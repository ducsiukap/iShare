package vn.ishare.workflow.service.impl;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import vn.ishare.administration.entity.Warning;
import vn.ishare.administration.service.impl.report.AiFindingService;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.notification.dto.NotificationDeliveryCommand;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.ViolationCategory;
import vn.ishare.post.spi.PostAiPort.ModerationResult;
import vn.ishare.user.entity.User;

@Component
public class AiModerationHandoff {
	private final AiFindingService findings;
	private final NotificationService notifications;
	private final FeatureSwitchService switches;

	public AiModerationHandoff(AiFindingService findings, NotificationService notifications, FeatureSwitchService switches) {
		this.findings = findings;
		this.notifications = notifications;
		this.switches = switches;
	}

	public boolean enabled() {
		return switches.isAiOn(ConfigSwitchName.AI_MODERATION);
	}

	public void lockAuthor(long authorId) {
		findings.lockAuthor(authorId);
	}

	public void record(Post post, @Nullable Comment comment, User author, ModerationResult result,
		boolean review, @Nullable NotificationEventType outcome, Instant now) {
		ViolationCategory category = result.category() == null ? ViolationCategory.HARASSMENT : result.category();
		Warning warning = findings.record(post, comment, author, category, result.maxScore(), review, now);
		if (outcome != null || warning != null) {
			var event = outcome == null ? NotificationEventType.WARNING_ISSUED : outcome;
			String appeal = warning == null ? null : "/appeals/new?type=WARNING&ref=" + warning.getId();
			notifications.create(new NotificationDeliveryCommand(event, author, null, post, comment, null,
				null, warning, null, null, null, null, null, appeal, now));
		}
	}
}
