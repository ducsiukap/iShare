package vn.ishare.notification.service.interfaces;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
public interface EmailQueueService {void enqueueGoogleLinked(GoogleLinkedContext context); void enqueuePasswordChanged(vn.ishare.user.dto.internal.PasswordChangedContext context);

 void enqueueDeletionWarning(vn.ishare.user.dto.internal.DeletionWarningContext context);
 /** Queues the ban email; {@code appealLink} is a path inside the frontend, made absolute when sent. */
 void enqueueBanned(long recipientId, String appealLink, java.time.Instant queuedAt);

}
