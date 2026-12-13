package vn.ishare.notification.service.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.notification.dto.EmailQueueCommand;
import vn.ishare.notification.dto.EmailQueueReceipt;
import vn.ishare.notification.entity.NotificationEmail;
import vn.ishare.notification.enums.EmailEventType;
import vn.ishare.notification.enums.EmailStatus;
import vn.ishare.notification.repository.NotificationEmailRepository;
import vn.ishare.notification.service.interfaces.EmailQueueService;
import vn.ishare.user.dto.internal.DeletionWarningContext;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
import vn.ishare.user.dto.internal.PasswordChangedContext;
import vn.ishare.user.entity.User;

@Service
public class EmailQueueServiceImpl implements EmailQueueService {

	@PersistenceContext
	private EntityManager em;

	private final NotificationEmailRepository emails;

	public EmailQueueServiceImpl(NotificationEmailRepository emails) {
		this.emails = emails;
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public EmailQueueReceipt enqueue(EmailQueueCommand command) {
		String safeLink = command.eventType() == EmailEventType.BANNED
			? EmailTemplateRenderer.validateHttpsAppealLink(command.appealLink())
			: command.appealLink();
		NotificationEmail row = NotificationEmail.create(
			command.eventType(),
			command.queuedAt(),
			EmailStatus.PENDING,
			0,
			safeLink,
			command.recipient());
		if (command.eventType() == EmailEventType.DELETION_WARNING && command.lifecycleCycle() != null) {
			row.bindLifecycleCycle(command.lifecycleCycle());
		}
		NotificationEmail saved = emails.saveAndFlush(row);
		return new EmailQueueReceipt(saved.getId(), saved.getEventType(), saved.getStatus());
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void enqueueGoogleLinked(GoogleLinkedContext context) {
		enqueue(new EmailQueueCommand(EmailEventType.GOOGLE_LINKED, context.recipient(), context.occurredAt(), null, null));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void enqueuePasswordChanged(PasswordChangedContext context) {
		enqueue(new EmailQueueCommand(EmailEventType.PASSWORD_CHANGED, context.recipient(), context.occurredAt(), null, null));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void enqueueDeletionWarning(DeletionWarningContext context) {
		enqueue(new EmailQueueCommand(
			EmailEventType.DELETION_WARNING, context.recipient(), context.queuedAt(), null, context.cycle()));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void enqueueBanned(long recipientId, String appealLink, Instant queuedAt) {
		enqueue(new EmailQueueCommand(
			EmailEventType.BANNED, em.getReference(User.class, recipientId), queuedAt, appealLink, null));
	}
}
