package vn.ishare.user.dto.internal;
import java.time.Instant;
public record LifecycleCycle(long userId,Instant deactivatedAt) {}
