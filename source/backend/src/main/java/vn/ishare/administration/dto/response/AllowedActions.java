package vn.ishare.administration.dto.response;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.WarningLevel;

import vn.ishare.user.enums.UserRole;

/**
 * What the viewer may do now. The server enforces every rule again on the command itself; this only
 * tells the screen which controls to offer.
 */
public record AllowedActions(
	boolean canClaim,
	boolean canHideContent,
	boolean canReviewFlag,
	List<WarnSubject> warnSubjects,
	boolean canBan,
	List<String> groupActions,
	boolean canConclude,
	boolean canConcludeActionTaken,
	@Nullable BanPreview banPreview) {

	/**
	 * What a ban would do to this account now: how many earlier bans count and the term the ordinary "Ban" gives
	 * (30 or 90 days; null means permanent). Present only when the viewer may ban.
	 */
	public record BanPreview(int previousBans, @Nullable Integer escalatingDays) { }

	public enum SubjectRole { SUBJECT, REPORTER }

	/**
	 * Someone the holder may warn, with where they stand now and what was already issued to them in this case. The
	 * screen asks for a second confirmation when {@code priorWarnings} is not empty.
	 */
	public record WarnSubject(
		long userId,
		String displayName,
		SubjectRole role,
		UserRole accountRole,
		WarningLevel warningLevel,
		int warningCount,
		boolean atCeiling,
		@Nullable WarningLevel nextLevel,
		List<PriorWarning> priorWarnings,
		PersonRef person) { }

	public record PriorWarning(@Nullable String issuedByName, String reason, Instant issuedAt, WarningLevel levelAfter) { }
}
