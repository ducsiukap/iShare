package vn.ishare.administration.dto.response;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.BanKind;
import vn.ishare.administration.enums.BanStatus;
import vn.ishare.administration.enums.WarningLevel;
import vn.ishare.administration.enums.WarningStatus;

/** Everything staff see about one account's warnings and bans (SCR-M08-07). Read only. */
public record UserSanctionsView(
	PersonRef person,
	Standing standing,
	@Nullable BanItem activeBan,
	List<WarningItem> warnings,
	List<BanItem> bans) {

	/** Level and count after any lapsed probation, and when the current probation ends. */
	public record Standing(WarningLevel level, int count, @Nullable Instant probationEndsAt) { }

	public record WarningItem(
		long id,
		Instant issuedAt,
		String reason,
		WarningStatus status,
		WarningLevel levelAfter,
		boolean issuedByAi,
		@Nullable PersonRef issuedBy,
		@Nullable Long caseId) { }

	/** {@code endsAt} is null for a permanent ban. */
	public record BanItem(
		long id,
		BanKind kind,
		@Nullable Integer durationDays,
		Instant startedAt,
		@Nullable Instant endsAt,
		BanStatus status,
		String reason,
		@Nullable PersonRef bannedBy,
		long caseId) { }
}
