package vn.ishare.workflow.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import vn.ishare.administration.dto.internal.BanOutcome;
import vn.ishare.administration.dto.internal.CaseBanOutcome;
import vn.ishare.administration.dto.internal.CaseWarnOutcome;
import vn.ishare.administration.dto.internal.ConclusionOutcome;
import vn.ishare.administration.dto.internal.WarnOutcome;
import vn.ishare.administration.dto.response.BanResult;
import vn.ishare.administration.dto.response.ConclusionResult;
import vn.ishare.administration.dto.response.WarningResult;
import vn.ishare.administration.enums.BanCommandKind;
import vn.ishare.administration.enums.ReportConclusion;
import vn.ishare.administration.service.AdministrationErrorCode;
import vn.ishare.administration.service.interfaces.report.CaseResolutionService;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.AuthenticatedStreamService;
import vn.ishare.group.dto.internal.SuccessionPlan;
import vn.ishare.group.service.interfaces.GroupAccountLifecycleService;
import vn.ishare.notification.dto.OwnerTransferredNotice;
import vn.ishare.notification.dto.NotificationDeliveryCommand;
import vn.ishare.notification.enums.NotificationEventType;
import vn.ishare.notification.service.interfaces.EmailQueueService;
import vn.ishare.notification.service.interfaces.NotificationService;
import vn.ishare.post.service.interfaces.MentionService;
import vn.ishare.post.service.interfaces.MentionService.ContentTarget;
import vn.ishare.workflow.service.interfaces.ModerationWorkflowService;

/**
 * Deliberately not {@code @Transactional}: each command runs in a {@link TransactionTemplate} so that
 * streams and pushes only start after the commit, and so a ban-request flag committed by a rejected
 * warning is not rolled back by the error that follows it (ARCH §5.5).
 */
@Service
public class ModerationWorkflowServiceImpl implements ModerationWorkflowService {

	private static final Logger LOG = LoggerFactory.getLogger(ModerationWorkflowServiceImpl.class);

	private final TransactionTemplate tx;
	private final CaseResolutionService resolution;
	private final NotificationService notifications;
	private final EmailQueueService emails;
	private final GroupAccountLifecycleService groups;
	private final AuthenticatedStreamService streams;
	private final Clock clock;
	private final MentionService mentions;

	public ModerationWorkflowServiceImpl(TransactionTemplate tx, CaseResolutionService resolution,
		NotificationService notifications, EmailQueueService emails, GroupAccountLifecycleService groups,
		AuthenticatedStreamService streams, Clock clock, MentionService mentions) {
		this.tx = tx;
		this.resolution = resolution;
		this.notifications = notifications;
		this.emails = emails;
		this.groups = groups;
		this.streams = streams;
		this.clock = clock;
		this.mentions = mentions;
	}

	@Override
	public WarningResult warn(CurrentUser actor, long caseId, long userId, String reason) {
		CaseWarnOutcome outcome = tx.execute(status -> {
			CaseWarnOutcome result = resolution.warnInCase(actor, caseId, userId, reason);
			WarnOutcome warning = result.warning();
			if (warning.issued()) {
				notifications.moderationNotice(NotificationEventType.WARNING_ISSUED, userId, warning.warningId(), null, null,
					"/appeals/new?type=WARNING&ref=" + warning.warningId(), clock.instant());
			}
			return result;
		});
		if (!outcome.warning().issued()) {
			throw AdministrationErrorCode.BAN_REQUIRED.exception().with("banRequestMarked", outcome.banRequestMarked());
		}
		pushCreated(userId);
		WarnOutcome warning = outcome.warning();
		return new WarningResult(warning.warningId(), userId, warning.level(), warning.count(), warning.probationEndsAt(), outcome.expiresAt());
	}

	@Override
	public BanResult ban(CurrentUser actor, long caseId, BanCommandKind kind, String reason) {
		record Committed(CaseBanOutcome outcome, List<OwnerTransferredNotice> succession) { }
		Committed done = tx.execute(status -> {
			CaseBanOutcome result = resolution.banInCase(actor, caseId, kind, reason);
			BanOutcome ban = result.ban();
			Instant now = clock.instant();
			String appealLink = "/appeals/new?type=BAN&ref=" + ban.banId();
			notifications.moderationNotice(NotificationEventType.BANNED, ban.userId(), null, ban.banId(), null, appealLink, now);
			emails.enqueueBanned(ban.userId(), appealLink, now);
			SuccessionPlan plan = groups.onDeactivated(ban.userId(), now);
			return new Committed(result, notifications.ownerTransferred(plan, now));
		});
		BanOutcome ban = done.outcome().ban();
		for (long sid : ban.revokedSessionIds()) {
			try {
				streams.closeSession(ban.userId(), sid);
			} catch (RuntimeException failure) {
				LOG.warn("stream closure after ban unconfirmed");
			}
		}
		pushCreated(ban.userId());
		for (OwnerTransferredNotice notice : done.succession()) {
			try {
				notifications.pushOwnerTransferred(notice);
			} catch (RuntimeException failure) {
				LOG.warn("owner succession push after ban unconfirmed");
			}
		}
		return new BanResult(ban.banId(), ban.userId(), ban.kind(), ban.endsAt(), done.outcome().expiresAt());
	}

	@Override
	public ConclusionResult conclude(CurrentUser actor, long caseId, ReportConclusion conclusion, String reason) {
		ConclusionOutcome outcome = tx.execute(status -> {
			ConclusionOutcome result = resolution.conclude(actor, caseId, conclusion, reason);
			var published = result.publishedPost();
			if (published != null && published.getAuthor() != null) {
				var author = published.getAuthor();
				var notices = mentions.syncAndNotify(ContentTarget.forPost(published.getId()), published.getContent(),
					true, new CurrentUser(author.getId(), 1L), result.concludedAt());
				notifications.create(NotificationDeliveryCommand.social(
					NotificationEventType.POST_PUBLISHED, author, null, published, null, result.concludedAt()));
				org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
					new org.springframework.transaction.support.TransactionSynchronization() {
						@Override public void afterCommit() {
							try {
								notifications.pushMentions(notices);
							} catch (RuntimeException failure) {
								LOG.warn("mention push after case conclusion unconfirmed");
							}
						}
					});
			}
			// Reporters are told nothing about the result; only the reported person hears of a confirmed case.
			if (conclusion == ReportConclusion.ACTION_TAKEN && result.subjectUserId() != null) {
				notifications.moderationNotice(NotificationEventType.REPORT_RESULT, result.subjectUserId(), null, null,
					result.notificationReportId(), null, result.concludedAt());
			}
			return result;
		});
		if (conclusion == ReportConclusion.ACTION_TAKEN && outcome.subjectUserId() != null) pushCreated(outcome.subjectUserId());
		return new ConclusionResult(outcome.caseId(), outcome.conclusion(), outcome.concludedAt());
	}

	private void pushCreated(long recipientId) {
		try {
			notifications.pushCreated(recipientId);
		} catch (RuntimeException failure) {
			LOG.warn("notification push after moderation unconfirmed");
		}
	}
}
