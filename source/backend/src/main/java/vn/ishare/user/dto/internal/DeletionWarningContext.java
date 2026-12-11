package vn.ishare.user.dto.internal;
import java.time.Instant;
import vn.ishare.user.entity.User;
/** Trusted managed reference only for the notification owner foreign key. */
public record DeletionWarningContext(User recipient,Instant cycle,Instant queuedAt){@Override public String toString(){return "DeletionWarningContext[redacted]";}}
