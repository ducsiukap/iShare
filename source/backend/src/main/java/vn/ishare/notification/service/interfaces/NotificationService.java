package vn.ishare.notification.service.interfaces;
import vn.ishare.user.dto.internal.GoogleLinkedContext;
import vn.ishare.notification.dto.GoogleLinkedNotice;
public interface NotificationService {GoogleLinkedNotice googleLinked(GoogleLinkedContext context);void pushGoogleLinked(GoogleLinkedNotice notice); vn.ishare.notification.dto.PasswordChangedNotice passwordChanged(vn.ishare.user.dto.internal.PasswordChangedContext context);
 void pushPasswordChanged(vn.ishare.notification.dto.PasswordChangedNotice notice);

 java.util.List<vn.ishare.notification.dto.OwnerTransferredNotice> ownerTransferred(vn.ishare.group.dto.internal.SuccessionPlan plan,java.time.Instant now);
 void pushOwnerTransferred(vn.ishare.notification.dto.OwnerTransferredNotice notice);

}
