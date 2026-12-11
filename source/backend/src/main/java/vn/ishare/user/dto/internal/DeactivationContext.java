package vn.ishare.user.dto.internal;
import java.time.Instant;
public record DeactivationContext(long userId,Instant deactivatedAt) {}
