package vn.ishare.user.dto.internal;
import java.time.Instant;
import vn.ishare.user.enums.AccountStatus;
public record LifecycleSnapshot(AccountStatus status,Instant deactivatedAt,Instant warningQueuedFor,String email) {}
