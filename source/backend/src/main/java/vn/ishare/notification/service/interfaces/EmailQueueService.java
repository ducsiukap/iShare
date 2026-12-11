package vn.ishare.notification.service.interfaces;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
public interface EmailQueueService {void enqueueGoogleLinked(GoogleLinkedContext context); void enqueuePasswordChanged(vn.ishare.user.dto.internal.PasswordChangedContext context);

 void enqueueDeletionWarning(vn.ishare.user.dto.internal.DeletionWarningContext context);

}
