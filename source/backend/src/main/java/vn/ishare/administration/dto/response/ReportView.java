package vn.ishare.administration.dto.response;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.ReportReason;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;

/** One report in a case. Only staff ever see this; the reported person never does (BR-M08-14). */
public record ReportView(
	long id,
	@Nullable Reporter reporter,
	boolean isAiCreated,
	ReportReason reason,
	@Nullable String description,
	List<String> evidenceUrls,
	@Nullable Double scanScore,
	@Nullable Double concentrationIndex,
	Instant reportedAt) {

	public record Reporter(long userId, String displayName, @Nullable String username, @Nullable String avatarUrl, AccountStatus status, UserRole role) { }
}
