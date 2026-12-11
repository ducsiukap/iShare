package vn.ishare.user.dto.internal;
import java.time.Instant;
import vn.ishare.user.entity.User;
/** Trusted FK attachment context for higher owners; never serialize as an API response. */
public record GoogleLinkedContext(User recipient,Instant occurredAt) { @Override public String toString(){return "GoogleLinkedContext[redacted]";} }
