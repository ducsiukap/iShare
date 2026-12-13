package vn.ishare.user.dto.response;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Stored warning state of an account, before any step-down for an elapsed probation (the reader applies it). */
public record WarningStatusView(int warningCount, @Nullable Instant probationEndsAt, @Nullable Instant banEndsAt) {
	public static final WarningStatusView CLEAN = new WarningStatusView(0, null, null);
}
