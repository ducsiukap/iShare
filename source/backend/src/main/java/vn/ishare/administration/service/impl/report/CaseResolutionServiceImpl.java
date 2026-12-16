package vn.ishare.administration.service.impl.report;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import vn.ishare.administration.dto.internal.BanOutcome;
import vn.ishare.administration.dto.internal.CaseBanOutcome;
import vn.ishare.administration.dto.internal.CaseWarnOutcome;
import vn.ishare.administration.dto.internal.ConclusionOutcome;
import vn.ishare.administration.dto.internal.WarnOutcome;
import vn.ishare.administration.entity.Report;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.enums.BanCommandKind;
import vn.ishare.administration.enums.BanStatus;
import vn.ishare.administration.enums.ReportConclusion;
import vn.ishare.administration.repository.report.ReportCaseRepository;
import vn.ishare.administration.repository.report.ReportRepository;
import vn.ishare.administration.repository.sanction.BanRepository;
import vn.ishare.administration.service.AdministrationErrorCode;
import vn.ishare.administration.service.interfaces.report.CaseResolutionService;
import vn.ishare.administration.service.interfaces.sanction.SanctionService;
import vn.ishare.administration.service.report.CaseAccessPolicy;
import vn.ishare.administration.service.report.ReportSubject;
import vn.ishare.administration.service.report.ReportTargetResolver;
import vn.ishare.common.dto.audit.AdminEntry;
import vn.ishare.common.dto.audit.ModerationEntry;
import vn.ishare.common.enums.AdminActionType;
import vn.ishare.common.enums.ModerationActionType;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.AuditCommandService;
import vn.ishare.common.util.claim.ClaimRules;
import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.service.interfaces.UserQueryService;
import vn.ishare.post.enums.ViolationCategory;
import vn.ishare.post.enums.PublishState;
import vn.ishare.post.service.impl.AiContentReviewService;
import vn.ishare.post.service.impl.AiContentReviewService.ReviewTarget;

/**
 * User reports keep the existing case-first sanction path. AI content reports lock the author
 * first, then any target being resolved, before taking the case lock.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class CaseResolutionServiceImpl implements CaseResolutionService {

	private final ReportCaseRepository cases;
	private final ReportRepository reports;
	private final BanRepository bans;
	private final UserQueryService users;
	private final ReportTargetResolver resolver;
	private final CaseAccessPolicy access;
	private final SanctionService sanctions;
	private final AuditCommandService audit;
	private final Clock clock;
	private final AiFindingService findings;
	private final AiContentReviewService contentReviews;

	@PersistenceContext
	private EntityManager em;

	public CaseResolutionServiceImpl(ReportCaseRepository cases, ReportRepository reports, BanRepository bans,
		UserQueryService users, ReportTargetResolver resolver, CaseAccessPolicy access, SanctionService sanctions,
		AuditCommandService audit, Clock clock, AiFindingService findings, AiContentReviewService contentReviews) {
		this.cases = cases;
		this.reports = reports;
		this.bans = bans;
		this.users = users;
		this.resolver = resolver;
		this.access = access;
		this.sanctions = sanctions;
		this.audit = audit;
		this.clock = clock;
		this.findings = findings;
		this.contentReviews = contentReviews;
	}

	private record Guarded(ReportCase reportCase, UserSummary staff, ReportSubject subject, Instant now) { }

	private Guarded guard(CurrentUser actor, long caseId) {
		UserSummary staff = users.findSummary(actor.userId()).orElseThrow(() -> new BusinessException(CommonErrorCode.ACCESS_DENIED));
		if (staff.role() != UserRole.MODERATOR && staff.role() != UserRole.ADMIN) throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
		ReportCase reportCase = cases.findByIdForUpdate(caseId).orElseThrow(() -> BusinessException.notFound("vụ báo cáo"));
		ReportSubject subject = resolver.resolve(reportCase).filter(s -> access.canSee(staff, s))
			.orElseThrow(() -> BusinessException.notFound("vụ báo cáo"));
		Instant now = clock.instant();
		if (!reportCase.isOpen()) throw AdministrationErrorCode.CASE_ALREADY_CONCLUDED.exception();
		if (reportCase.isHeldByOther(staff.userId(), now)) throw AdministrationErrorCode.CASE_HELD_BY_OTHER.exception();
		if (!reportCase.isHeldBy(staff.userId(), now)) throw new BusinessException(CommonErrorCode.CONFLICT);
		return new Guarded(reportCase, staff, subject, now);
	}

	@Override
	public CaseWarnOutcome warnInCase(CurrentUser actor, long caseId, long userId, String reason) {
		lockContentSubject(caseId);
		Guarded g = guard(actor, caseId);
		List<Long> reporterIds = reports.findUserReporterIds(caseId);
		if (userId != g.subject().subjectUserId() && !reporterIds.contains(userId)) {
			throw new BusinessException(CommonErrorCode.CONFLICT);
		}
		WarnOutcome outcome = sanctions.warn(actor, userId, reason, g.reportCase());
		Instant expiresAt = g.now().plus(ClaimRules.TIMEOUT);
		if (outcome.issued()) {
			g.reportCase().touch(g.now());
			return new CaseWarnOutcome(outcome, userId, false, expiresAt);
		}
		// Only the reported user's case becomes a ban request; warning a malicious reporter writes nothing.
		boolean marked = userId == g.subject().subjectUserId();
		if (marked) g.reportCase().markBanRequest(g.now());
		return new CaseWarnOutcome(outcome, userId, marked, expiresAt);
	}

	@Override
	public CaseBanOutcome banInCase(CurrentUser actor, long caseId, BanCommandKind kind, String reason) {
		lockContentSubject(caseId);
		Guarded g = guard(actor, caseId);
		BanOutcome outcome = sanctions.ban(actor, g.subject().subjectUserId(), g.reportCase(), kind, reason);
		g.reportCase().touch(g.now());
		return new CaseBanOutcome(outcome, g.now().plus(ClaimRules.TIMEOUT));
	}

	@Override
	public ConclusionOutcome conclude(CurrentUser actor, long caseId, ReportConclusion conclusion, String reason) {
		ReviewTarget target = cases.findContentLocator(caseId).map(locator -> {
			findings.lockAuthor(locator.getAuthorId());
			return contentReviews.lock(locator.getPostId(), locator.getCommentId());
		}).orElse(null);
		Guarded g = guard(actor, caseId);
		ReportCase reportCase = g.reportCase();
		if (conclusion == ReportConclusion.ACTION_TAKEN && reportCase.isBanRequest()
			&& bans.findByReportCase_Id(caseId).isEmpty()
			&& !bans.existsByBannedUser_IdAndStatus(g.subject().subjectUserId(), BanStatus.ACTIVE)) {
			throw AdministrationErrorCode.BAN_REQUEST_PENDING.exception();
		}
		List<Report> caseReports = reports.findByCaseWithReporter(caseId);
		boolean wasPending = target != null && target.post() != null
			&& target.post().getPublishState() == PublishState.PENDING;
		if (target != null) {
			caseReports.stream().filter(r -> r.isAiCreated() && r.getScanScore() != null)
				.reduce((older, latest) -> latest)
				.ifPresent(r -> contentReviews.resolve(target, r.getScanScore(), conclusion == ReportConclusion.ACTION_TAKEN,
					ViolationCategory.valueOf(r.getReason().name()), reason, g.now()));
		}
		reportCase.conclude(conclusion, reason, em.getReference(User.class, g.staff().userId()), g.now());
		audit.moderation(ModerationEntry.builder().actionType(ModerationActionType.CONCLUDE_CASE).reason(reason)
			.actorId(g.staff().userId()).targetUserId(g.subject().subjectUserId()).reportCaseId(caseId).build());
		if (g.staff().role() == UserRole.ADMIN) {
			audit.admin(AdminEntry.builder().actionType(AdminActionType.CONCLUDE_CASE).reason(reason).bySystem(false)
				.actorId(g.staff().userId()).targetUserId(g.subject().subjectUserId()).reportCaseId(caseId).build());
		}
		Long notificationReportId = caseReports.isEmpty() ? null : caseReports.getLast().getId();
		var publishedPost = wasPending && target.post().getPublishState() == PublishState.PUBLISHED ? target.post() : null;
		return new ConclusionOutcome(caseId, conclusion, reason, g.now(), g.subject().subjectUserId(), notificationReportId, publishedPost);
	}

	private void lockContentSubject(long caseId) {
		cases.findContentLocator(caseId).ifPresent(locator -> findings.lockAuthor(locator.getAuthorId()));
	}
}
