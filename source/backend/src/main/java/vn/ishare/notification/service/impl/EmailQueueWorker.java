package vn.ishare.notification.service.impl;

import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import vn.ishare.common.config.properties.FrontendProperties;
import vn.ishare.common.service.interfaces.MailGateway;
import vn.ishare.notification.dto.EmailClaim;
import vn.ishare.notification.dto.PlainMail;
import vn.ishare.notification.enums.EmailEventType;
import vn.ishare.notification.repository.NotificationEmailRepository;
import vn.ishare.notification.spi.NotificationUserPort;

@Service
public class EmailQueueWorker {

	private static final Logger log = LoggerFactory.getLogger(EmailQueueWorker.class);

	private final NotificationEmailRepository emails;
	private final EmailQueueWriteTx writes;
	private final MailGateway mail;
	private final NotificationUserPort userPort;
	private final EmailTemplateRenderer renderer;
	private final FrontendProperties frontend;
	private final Clock clock;
	private final AtomicBoolean running = new AtomicBoolean();

	public EmailQueueWorker(
		NotificationEmailRepository emails,
		EmailQueueWriteTx writes,
		MailGateway mail,
		NotificationUserPort userPort,
		EmailTemplateRenderer renderer,
		FrontendProperties frontend,
		Clock clock) {
		this.emails = emails;
		this.writes = writes;
		this.mail = mail;
		this.userPort = userPort;
		this.renderer = renderer;
		this.frontend = frontend;
		this.clock = clock;
	}

	public void processBatch() {
		if (!running.compareAndSet(false, true)) {
			return;
		}
		try {
			for (long id : emails.findDueIds(clock.instant(), PageRequest.of(0, 50))) {
				try {
					EmailClaim claim = writes.claim(id, clock.instant());
					if (claim == null) {
						continue;
					}
					boolean sent = false;
					boolean permanent = false;
					try {
						Optional<String> address = userPort.deliveryRecipient(
							claim.recipientId(), claim.type(), claim.lifecycleCycle());
						if (address.isEmpty()) {
							permanent = true;
						} else {
							EmailClaim resolved = resolveAppealLink(claim);
							PlainMail rendered = renderer.render(resolved);
							mail.send(address.get(), rendered.subject(), rendered.body());
							sent = true;
						}
					} catch (IllegalArgumentException invalidTemplate) {
						permanent = true;
						log.warn("Email template rejected permanently for emailId={}", claim.id());
					} catch (RuntimeException failure) {
						log.warn("Email delivery attempt failed for emailId={}", claim.id());
					}
					writes.finish(claim, sent, permanent, clock.instant());
				} catch (RuntimeException failure) {
					log.warn("Email queue item persistence failed for emailId={}", id);
				}
			}
		} finally {
			running.set(false);
		}
	}

	private EmailClaim resolveAppealLink(EmailClaim claim) {
		if (claim.type() != EmailEventType.BANNED || claim.appealLink() == null) {
			return claim;
		}
		String trimmed = claim.appealLink().trim();
		if (trimmed.startsWith("/") && !trimmed.startsWith("//")) {
			String resolved = frontend.baseUrl().resolve(trimmed).toString();
			return new EmailClaim(
				claim.id(),
				claim.claimToken(),
				claim.attemptNumber(),
				claim.recipientId(),
				claim.type(),
				claim.occurredAt(),
				claim.lifecycleCycle(),
				resolved);
		}
		return claim;
	}
}
