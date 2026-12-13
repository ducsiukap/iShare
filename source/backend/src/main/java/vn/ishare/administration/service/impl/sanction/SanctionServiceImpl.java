package vn.ishare.administration.service.impl.sanction;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import vn.ishare.administration.dto.internal.BanOutcome;
import vn.ishare.administration.dto.internal.WarnOutcome;
import vn.ishare.administration.entity.Ban;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.entity.Warning;
import vn.ishare.administration.enums.BanCommandKind;
import vn.ishare.administration.enums.BanKind;
import vn.ishare.administration.enums.BanStatus;
import vn.ishare.administration.repository.sanction.BanRepository;
import vn.ishare.administration.repository.sanction.WarningRepository;
import vn.ishare.administration.service.interfaces.sanction.SanctionService;
import vn.ishare.administration.service.report.CaseAccessPolicy;
import vn.ishare.administration.service.sanction.SanctionPolicy;
import vn.ishare.administration.service.sanction.SanctionPolicy.Standing;
import vn.ishare.common.dto.audit.AdminEntry;
import vn.ishare.common.dto.audit.ModerationEntry;
import vn.ishare.common.enums.AdminActionType;
import vn.ishare.common.enums.ModerationActionType;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.AuditCommandService;
import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.dto.response.WarningStatusView;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.service.interfaces.AccountService;
import vn.ishare.user.service.interfaces.UserQueryService;

/** Needs a running transaction: the case row is already locked, and this takes the user row after it. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class SanctionServiceImpl implements SanctionService {

	private static final List<BanStatus> COUNTED_BANS = List.of(BanStatus.ACTIVE, BanStatus.EXPIRED, BanStatus.LIFTED);

	private final WarningRepository warnings;
	private final BanRepository bans;
	private final UserQueryService users;
	private final AccountService accounts;
	private final CaseAccessPolicy access;
	private final AuditCommandService audit;
	private final Clock clock;

	@PersistenceContext
	private EntityManager em;

	public SanctionServiceImpl(WarningRepository warnings, BanRepository bans, UserQueryService users,
		AccountService accounts, CaseAccessPolicy access, AuditCommandService audit, Clock clock) {
		this.warnings = warnings;
		this.bans = bans;
		this.users = users;
		this.accounts = accounts;
		this.access = access;
		this.audit = audit;
		this.clock = clock;
	}

	@Override
	public WarnOutcome warn(CurrentUser actor, long userId, String reason, ReportCase reportCase) {
		UserSummary staff = summary(actor.userId());
		UserSummary target = summary(userId);
		requireMayAct(staff, target);
		Instant now = clock.instant();

		WarningStatusView stored = accounts.getWarningStatusForUpdate(userId);
		Standing current = SanctionPolicy.decay(stored.warningCount(), stored.probationEndsAt(), now);
		if (SanctionPolicy.isAtCeiling(current.count())) return WarnOutcome.heavy();

		Standing next = SanctionPolicy.afterWarning(current.count() + 1, now);
		Warning warning = warnings.save(Warning.issue(reason, now, next.level(), reportCase,
			em.getReference(User.class, userId), em.getReference(User.class, actor.userId())));
		accounts.applyWarningStatus(userId, next.count(), next.probationEndsAt());

		audit.moderation(ModerationEntry.builder().actionType(ModerationActionType.WARN).reason(reason)
			.actorId(actor.userId()).targetUserId(userId).reportCaseId(reportCase.getId()).build());
		auditAsAdmin(staff, AdminActionType.WARN, reason, userId, reportCase);
		return WarnOutcome.issued(warning.getId(), next.level(), next.count(), next.probationEndsAt());
	}

	@Override
	public BanOutcome ban(CurrentUser actor, long userId, ReportCase reportCase, BanCommandKind kind, String reason) {
		UserSummary staff = summary(actor.userId());
		UserSummary target = summary(userId);
		requireMayAct(staff, target);
		Instant now = clock.instant();

		// Taking the user row first serializes two bans on the same account (BR-M08-52).
		accounts.getWarningStatusForUpdate(userId);
		if (bans.existsByBannedUser_IdAndStatus(userId, BanStatus.ACTIVE)) throw new BusinessException(CommonErrorCode.CONFLICT);

		@Nullable Integer days = kind == BanCommandKind.PERMANENT ? null
			: SanctionPolicy.nextBanDays(bans.countByBannedUser_IdAndStatusIn(userId, COUNTED_BANS));
		BanKind banKind = days == null ? BanKind.PERMANENT : BanKind.TEMPORARY;
		@Nullable Instant endsAt = days == null ? null : SanctionPolicy.banEnds(now, days);
		Ban ban = bans.save(Ban.issue(banKind, days, reason, now, reportCase,
			em.getReference(User.class, userId), em.getReference(User.class, actor.userId())));

		List<Long> revoked = accounts.changeStatus(userId, AccountStatus.BANNED, endsAt);
		boolean wasModerator = target.role() == UserRole.MODERATOR;
		if (wasModerator) {
			accounts.changeRole(userId, UserRole.USER);
			audit.admin(AdminEntry.builder().actionType(AdminActionType.REVOKE_MOD_ON_BAN).bySystem(true)
				.reason(reason).targetUserId(userId).reportCaseId(reportCase.getId()).build());
		}
		audit.moderation(ModerationEntry.builder().actionType(ModerationActionType.BAN).reason(reason)
			.actorId(actor.userId()).targetUserId(userId).reportCaseId(reportCase.getId()).build());
		auditAsAdmin(staff, AdminActionType.BAN, reason, userId, reportCase);
		return new BanOutcome(ban.getId(), userId, banKind, endsAt, wasModerator, revoked);
	}

	private UserSummary summary(long userId) {
		return users.findSummary(userId).orElseThrow(() -> BusinessException.notFound("tài khoản"));
	}

	private void requireMayAct(UserSummary staff, UserSummary target) {
		if (!access.canSanction(staff, target)) throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
	}

	/** An Admin's action is also written to the Admin log (BR-M08-39). */
	private void auditAsAdmin(UserSummary staff, AdminActionType type, String reason, long userId, ReportCase reportCase) {
		if (staff.role() != UserRole.ADMIN) return;
		audit.admin(AdminEntry.builder().actionType(type).reason(reason).bySystem(false)
			.actorId(staff.userId()).targetUserId(userId).reportCaseId(reportCase.getId()).build());
	}
}
