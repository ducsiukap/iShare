package vn.ishare.notification.service.impl;

import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.notification.dto.EmailClaim;
import vn.ishare.notification.entity.NotificationEmail;
import vn.ishare.notification.enums.EmailStatus;
import vn.ishare.notification.repository.NotificationEmailRepository;

@Service
public class EmailQueueWriteTx {

	private static final long LEASE_SECONDS = 60L;

	private final NotificationEmailRepository emails;

	public EmailQueueWriteTx(NotificationEmailRepository emails) {
		this.emails = emails;
	}

	@Transactional
	public @Nullable EmailClaim claim(long id, Instant now) {
		NotificationEmail row = emails.lock(id).orElse(null);
		if (row == null || row.getStatus() != EmailStatus.PENDING) {
			return null;
		}
		if (row.getNextAttemptAt() != null && row.getNextAttemptAt().isAfter(now)) {
			return null;
		}
		if (row.getLeaseUntil() != null && row.getLeaseUntil().isAfter(now)) {
			return null;
		}
		if (row.effectiveAttempts() >= 4) {
			row.finishAttempt(false, true);
			return null;
		}
		UUID token = UUID.randomUUID();
		row.reserveAttempt(token, now, now.plusSeconds(LEASE_SECONDS));
		return new EmailClaim(
			id,
			token,
			row.getAttemptsStarted(),
			row.getRecipient().getId(),
			row.getEventType(),
			row.getQueuedAt(),
			row.getLifecycleCycle(),
			row.getAppealLink());
	}

	@Transactional
	public boolean finish(EmailClaim claim, boolean sent, boolean permanent) {
		return finish(claim, sent, permanent, Instant.now());
	}

	@Transactional
	public boolean finish(EmailClaim claim, boolean sent, boolean permanent, Instant now) {
		NotificationEmail row = emails.lock(claim.id()).orElse(null);
		if (row == null) {
			return false;
		}
		long backoffSeconds = 60L * (1L << Math.min(3, Math.max(0, claim.attemptNumber() - 1)));
		try {
			return row.finish(claim.claimToken(), sent, permanent, now.plusSeconds(backoffSeconds));
		} catch (IllegalStateException staleToken) {
			return false;
		}
	}
}
