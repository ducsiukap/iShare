package vn.ishare.notification.service.interfaces;

import java.time.Instant;
import vn.ishare.notification.dto.EmailQueueCommand;
import vn.ishare.notification.dto.EmailQueueReceipt;
import vn.ishare.user.dto.internal.DeletionWarningContext;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
import vn.ishare.user.dto.internal.PasswordChangedContext;

public interface EmailQueueService {

	EmailQueueReceipt enqueue(EmailQueueCommand command);

	void enqueueGoogleLinked(GoogleLinkedContext context);

	void enqueuePasswordChanged(PasswordChangedContext context);

	void enqueueDeletionWarning(DeletionWarningContext context);

	/** Queues the ban email; {@code appealLink} may be a frontend-relative path resolved when sent. */
	void enqueueBanned(long recipientId, String appealLink, Instant queuedAt);
}
