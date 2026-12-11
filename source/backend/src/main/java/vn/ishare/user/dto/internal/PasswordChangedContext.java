package vn.ishare.user.dto.internal;
import java.time.Instant;
import vn.ishare.user.entity.User;
public record PasswordChangedContext(User recipient,Instant occurredAt) {
 @Override public String toString(){return "PasswordChangedContext[redacted]";}
}
