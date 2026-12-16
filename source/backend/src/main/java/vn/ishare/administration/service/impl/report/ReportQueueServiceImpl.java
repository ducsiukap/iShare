package vn.ishare.administration.service.impl.report;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import vn.ishare.administration.dto.response.AllowedActions;
import vn.ishare.administration.dto.response.AllowedActions.SubjectRole;
import vn.ishare.administration.dto.response.AllowedActions.WarnSubject;
import vn.ishare.administration.dto.response.CaseActionRow;
import vn.ishare.administration.dto.response.CaseRow;
import vn.ishare.administration.dto.response.CaseTargetView;
import vn.ishare.administration.dto.response.CaseView;
import vn.ishare.administration.dto.response.ClaimResult;
import vn.ishare.administration.dto.response.PersonRef;
import vn.ishare.administration.dto.response.ReportView;
import vn.ishare.administration.dto.response.ResolvedCaseRow;
import vn.ishare.administration.dto.response.SubjectView;
import vn.ishare.administration.entity.Report;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.enums.BanStatus;
import vn.ishare.administration.enums.HoldState;
import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.administration.repository.report.ReportCaseRepository;
import vn.ishare.administration.repository.report.ReportCaseRepository.QueueRow;
import vn.ishare.administration.repository.report.ReportCaseRepository.ResolvedRow;
import vn.ishare.administration.repository.report.ReportEvidenceRepository;
import vn.ishare.administration.repository.report.ReportRepository;
import vn.ishare.administration.repository.sanction.BanRepository;
import vn.ishare.administration.repository.sanction.WarningRepository;
import vn.ishare.administration.service.AdministrationErrorCode;
import vn.ishare.administration.service.interfaces.report.ReportQueueService;
import vn.ishare.administration.service.report.CaseAccessPolicy;
import vn.ishare.administration.service.report.FalseReportMetric;
import vn.ishare.administration.service.report.ReportPriority;
import vn.ishare.administration.service.report.ReportSubject;
import vn.ishare.administration.service.report.ReportTargetResolver;
import vn.ishare.administration.service.sanction.SanctionPolicy;
import vn.ishare.administration.service.sanction.SanctionPolicy.Standing;
import vn.ishare.common.dto.audit.ModerationLogQuery;
import vn.ishare.common.dto.audit.ModerationLogView;
import vn.ishare.common.dto.response.PageResponse;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.AuditQueryService;
import vn.ishare.common.util.claim.ClaimRules;
import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.dto.response.WarningStatusView;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.service.interfaces.UserQueryService;

@Service
public class ReportQueueServiceImpl implements ReportQueueService {

	static final int MAX_PAGE_SIZE = 50;
	private static final List<ReportTargetType> SUPPORTED = List.of(ReportTargetType.USER, ReportTargetType.POST, ReportTargetType.COMMENT);

	private final ReportCaseRepository cases;
	private final ReportRepository reports;
	private final ReportEvidenceRepository evidenceRows;
	private final BanRepository bans;
	private final WarningRepository warnings;
	private final UserQueryService users;
	private final ReportTargetResolver resolver;
	private final CaseAccessPolicy access;
	private final FalseReportMetric metric;
	private final AuditQueryService audit;
	private final Clock clock;

	@PersistenceContext
	private EntityManager em;

	public ReportQueueServiceImpl(ReportCaseRepository cases, ReportRepository reports, ReportEvidenceRepository evidenceRows, BanRepository bans,
		WarningRepository warnings, UserQueryService users, ReportTargetResolver resolver, CaseAccessPolicy access,
		FalseReportMetric metric, AuditQueryService audit, Clock clock) {
		this.cases = cases;
		this.reports = reports;
		this.evidenceRows = evidenceRows;
		this.bans = bans;
		this.warnings = warnings;
		this.users = users;
		this.resolver = resolver;
		this.access = access;
		this.metric = metric;
		this.audit = audit;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public PageResponse<CaseRow> queue(CurrentUser actor, @Nullable ReportTargetType targetType, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new BusinessException(CommonErrorCode.BAD_REQUEST, "Trang hoặc kích thước trang không hợp lệ");
		}
		UserSummary viewer = viewer(actor);
		List<ReportTargetType> types = targetType == null ? SUPPORTED : SUPPORTED.stream().filter(t -> t == targetType).toList();
		List<QueueRow> rows = types.isEmpty() ? List.of() : cases.findOpenQueueRows(types);
		Map<Long, ReportSubject> subjects = resolver.resolveAll(rows);
		List<QueueRow> visible = rows.stream()
			.filter(r -> subjects.containsKey(r.getId()) && access.canSee(viewer, subjects.get(r.getId())))
			.toList();

		Instant now = clock.instant();
		List<Long> caseIds = visible.stream().map(QueueRow::getId).toList();
		Set<Long> measured = new HashSet<>();
		if (!caseIds.isEmpty()) {
			measured.addAll(warnings.findCaseIdsHavingWarning(caseIds));
			measured.addAll(bans.findCaseIdsHavingBan(caseIds));
		}
		Set<Long> holderIds = new HashSet<>();
		for (QueueRow row : visible) if (row.getHolderId() != null) holderIds.add(row.getHolderId());
		Map<Long, UserSummary> holders = users.findSummaries(holderIds);
		Map<Long, UserSummary> subjectUsers = users.findSummaries(
			visible.stream().map(QueueRow::getReportedUserId).collect(java.util.stream.Collectors.toSet()));

		List<CaseRow> all = new ArrayList<>(visible.size());
		for (QueueRow row : visible) {
			HoldState state = holdState(row.getHolderId(), row.getLastHolderActionAt(), viewer.userId(), now);
			UserSummary holder = row.getHolderId() == null ? null : holders.get(row.getHolderId());
			UserSummary subject = subjectUsers.get(row.getReportedUserId());
			all.add(new CaseRow(row.getId(), row.getTargetType(), targetLabel(subject), ReportPriority.of(row.getMaxWeight(), row.getReportCount()),
				row.getReportCount(), row.getOpenedAt(), row.getBanRequest(), measured.contains(row.getId()),
				state == HoldState.OTHER, state, state == HoldState.NONE || holder == null ? null : holder.displayName(),
				subject == null ? null : PersonRef.of(subject), state == HoldState.NONE || holder == null ? null : PersonRef.of(holder)));
		}
		all.sort(Comparator.comparingInt(CaseRow::priority).reversed()
			.thenComparing(CaseRow::openedAt).thenComparingLong(CaseRow::id));

		int from = (int) Math.min((long) page * size, all.size());
		List<CaseRow> slice = all.subList(from, Math.min(from + size, all.size()));
		int totalPages = (all.size() + size - 1) / size;
		return new PageResponse<>(slice, page, size, all.size(), totalPages);
	}

	@Override
	@Transactional
	public CaseView getCase(CurrentUser actor, long caseId) {
		UserSummary viewer = viewer(actor);
		ReportCase reportCase = cases.findDetailById(caseId).orElseThrow(() -> BusinessException.notFound("vụ báo cáo"));
		ReportSubject subject = resolver.resolve(reportCase).filter(s -> access.canSee(viewer, s))
			.orElseThrow(() -> BusinessException.notFound("vụ báo cáo"));
		Instant now = clock.instant();

		UserSummary subjectUser = users.findSummary(subject.subjectUserId()).orElseThrow(() -> BusinessException.notFound("tài khoản"));
		List<Report> caseReports = reports.findByCaseWithReporter(caseId);
		Set<Long> reporterIds = new HashSet<>();
		for (Report r : caseReports) if (!r.isAiCreated() && r.getReporter() != null) reporterIds.add(r.getReporter().getId());
		Map<Long, UserSummary> reporterSummaries = users.findSummaries(reporterIds);
		Map<Long, Double> concentration = metric.onUser(reporterIds, subject.subjectUserId(), now);

		Map<Long, List<String>> evidence = new java.util.HashMap<>();
		if (!caseReports.isEmpty()) {
			for (var row : evidenceRows.findByReportIds(caseReports.stream().map(Report::getId).toList())) {
				evidence.computeIfAbsent(row.getReportId(), k -> new ArrayList<>()).add(row.getImage());
			}
		}
		List<ReportView> reportViews = new ArrayList<>();
		for (Report r : caseReports) {
			ReportView.Reporter reporter = null;
			Double index = null;
			if (!r.isAiCreated() && r.getReporter() != null) {
				UserSummary summary = reporterSummaries.get(r.getReporter().getId());
				reporter = summary == null ? new ReportView.Reporter(r.getReporter().getId(), "", null, null, AccountStatus.DELETED, UserRole.USER)
					: new ReportView.Reporter(summary.userId(), summary.displayName() == null ? "" : summary.displayName(), summary.username(), summary.avatarUrl(), summary.status(), summary.role());
				index = concentration.get(r.getReporter().getId());
			}
			reportViews.add(new ReportView(r.getId(), reporter, r.isAiCreated(), r.getReason(), r.getDescription(),
				evidence.getOrDefault(r.getId(), List.of()), r.getScanScore(), index, r.getReportedAt()));
		}
		int priority = ReportPriority.of(caseReports.stream().map(Report::getReason).toList());

		boolean measuresExist = warnings.findCaseIdsHavingWarning(List.of(caseId)).contains(caseId)
			|| bans.findCaseIdsHavingBan(List.of(caseId)).contains(caseId);
		boolean caseHasBan = bans.findCaseIdsHavingBan(List.of(caseId)).contains(caseId);
		boolean activeBan = bans.existsByBannedUser_IdAndStatus(subject.subjectUserId(), BanStatus.ACTIVE);
		WarningStatusView stored = users.getWarningStatus(subject.subjectUserId());
		Standing standing = SanctionPolicy.decay(stored.warningCount(), stored.probationEndsAt(), now);
		SubjectView subjectView = new SubjectView(subjectUser.userId(), subjectUser.username(), subjectUser.displayName(),
			subjectUser.role(), standing.level(), standing.count(), standing.probationEndsAt(), activeBan);

		List<ResolvedRow> resolved = cases.findResolvedOnUser(subject.subjectUserId()).stream()
			.filter(r -> r.getId() != caseId).toList();
		Set<Long> concluderIds = new HashSet<>();
		for (ResolvedRow r : resolved) if (r.getConcludedById() != null) concluderIds.add(r.getConcludedById());
		if (reportCase.getConcludedBy() != null) concluderIds.add(reportCase.getConcludedBy().getId());
		Map<Long, UserSummary> concluders = users.findSummaries(concluderIds);
		List<ResolvedCaseRow> history = resolved.stream().map(r -> new ResolvedCaseRow(r.getId(), r.getConclusion(),
			r.getConclusionReason(), r.getConcludedAt(),
			r.getConcludedById() == null || !concluders.containsKey(r.getConcludedById()) ? null : concluders.get(r.getConcludedById()).displayName(),
			r.getConcludedById() == null || !concluders.containsKey(r.getConcludedById()) ? null : PersonRef.of(concluders.get(r.getConcludedById())))).toList();

		boolean open = reportCase.isOpen();
		boolean heldByMe = open && reportCase.isHeldBy(viewer.userId(), now);
		HoldState state = holdState(reportCase.holderId(), reportCase.getLastHolderActionAt(), viewer.userId(), now);
		CaseView.Hold hold = buildHold(reportCase, state, now);

		List<CaseActionRow> actions = actionLog(caseId);
		AllowedActions allowed = allowedActions(viewer, reportCase, subjectUser, caseReports, open, state, heldByMe, activeBan, caseHasBan);

		if (heldByMe) reportCase.touch(now);

		CaseView.Conclusion conclusion = open || reportCase.getConclusion() == null ? null
			: new CaseView.Conclusion(reportCase.getConclusion(), reportCase.getConclusionReason(), reportCase.getConcludedAt());
		var post = reportCase.getPost();
		var comment = reportCase.getComment();
		String content = comment != null ? comment.getContent() : post == null ? null : post.getContent();
		CaseTargetView target = new CaseTargetView(reportCase.getTargetType().name(), subjectUser.userId(), subjectUser.username(),
			subjectUser.displayName(), subjectUser.status(), subjectUser.role(), subjectUser.avatarUrl(),
			post != null || comment != null ? subject.targetId() : null, post == null ? null : post.getTitle(),
			vn.ishare.post.text.PostContentTextExtractor.extractPlainText(content));
		return new CaseView(caseId, reportCase.getTargetType(), reportCase.getStatus(), priority, reportCase.getOpenedAt(),
			reportCase.isBanRequest(), hold, target, subjectView, reportViews, history, actions, allowed, conclusion);
	}

	@Override
	@Transactional
	public ClaimResult claim(CurrentUser actor, long caseId) {
		UserSummary viewer = viewer(actor);
		ReportCase reportCase = cases.findByIdForUpdate(caseId).orElseThrow(() -> BusinessException.notFound("vụ báo cáo"));
		resolver.resolve(reportCase).filter(s -> access.canSee(viewer, s))
			.orElseThrow(() -> BusinessException.notFound("vụ báo cáo"));
		Instant now = clock.instant();
		if (!reportCase.isOpen()) throw AdministrationErrorCode.CASE_ALREADY_CONCLUDED.exception();
		if (reportCase.isHeldByOther(viewer.userId(), now)) throw AdministrationErrorCode.CASE_HELD_BY_OTHER.exception();
		reportCase.claim(em.getReference(User.class, viewer.userId()), now);
		return new ClaimResult(caseId, viewer.userId(), now.plus(ClaimRules.TIMEOUT));
	}

	private UserSummary viewer(CurrentUser actor) {
		UserSummary summary = users.findSummary(actor.userId()).orElseThrow(() -> new BusinessException(CommonErrorCode.ACCESS_DENIED));
		if (summary.role() != UserRole.MODERATOR && summary.role() != UserRole.ADMIN) {
			throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
		}
		return summary;
	}

	/** An expired hold reads as nobody holding (BR-M08-09). */
	static HoldState holdState(@Nullable Long holderId, @Nullable Instant lastActionAt, long viewerId, Instant now) {
		if (holderId == null || lastActionAt == null || ClaimRules.isExpired(lastActionAt, now)) return HoldState.NONE;
		return holderId == viewerId ? HoldState.ME : HoldState.OTHER;
	}

	private CaseView.Hold buildHold(ReportCase reportCase, HoldState state, Instant now) {
		if (state == HoldState.NONE) return new CaseView.Hold(null, null, false, null, null);
		Long holderId = reportCase.holderId();
		UserSummary holder = holderId == null ? null : users.findSummary(holderId).orElse(null);
		return new CaseView.Hold(holderId, holder == null ? null : holder.displayName(), state == HoldState.ME,
			reportCase.getLastHolderActionAt().plus(ClaimRules.TIMEOUT), holder == null ? null : PersonRef.of(holder));
	}

	private AllowedActions allowedActions(UserSummary viewer, ReportCase reportCase, UserSummary subjectUser, List<Report> caseReports,
		boolean open, HoldState state, boolean heldByMe, boolean activeBan, boolean caseHasBan) {
		List<WarnSubject> warnSubjects = new ArrayList<>();
		if (heldByMe) {
			Map<Long, List<AllowedActions.PriorWarning>> prior = priorWarnings(reportCase.getId());
			if (access.canSanction(viewer, subjectUser)) {
				warnSubjects.add(warnSubject(subjectUser, SubjectRole.SUBJECT, prior));
			}
			Set<Long> reporterIds = new HashSet<>();
			for (Report r : caseReports) if (!r.isAiCreated() && r.getReporter() != null) reporterIds.add(r.getReporter().getId());
			reporterIds.remove(subjectUser.userId());
			for (UserSummary reporter : users.findSummaries(reporterIds).values()) {
				if (access.canSanction(viewer, reporter)) {
					warnSubjects.add(warnSubject(reporter, SubjectRole.REPORTER, prior));
				}
			}
		}
		boolean canBan = heldByMe && !activeBan && access.canSanction(viewer, subjectUser);
		boolean banPending = reportCase.isBanRequest() && !caseHasBan && !activeBan;
		AllowedActions.BanPreview preview = null;
		if (canBan) {
			long earlier = bans.countByBannedUser_IdAndStatusIn(subjectUser.userId(), List.of(BanStatus.ACTIVE, BanStatus.EXPIRED, BanStatus.LIFTED));
			preview = new AllowedActions.BanPreview((int) earlier, SanctionPolicy.nextBanDays(earlier));
		}
		return new AllowedActions(open && state == HoldState.NONE, false, false,
			warnSubjects, canBan, List.of(), heldByMe, heldByMe && !banPending, preview);
	}

	private WarnSubject warnSubject(UserSummary user, SubjectRole role, Map<Long, List<AllowedActions.PriorWarning>> prior) {
		WarningStatusView stored = users.getWarningStatus(user.userId());
		Standing now = SanctionPolicy.decay(stored.warningCount(), stored.probationEndsAt(), clock.instant());
		boolean ceiling = SanctionPolicy.isAtCeiling(now.count());
		return new WarnSubject(user.userId(), user.displayName(), role, user.role(), now.level(), now.count(), ceiling,
			ceiling ? null : SanctionPolicy.levelFor(now.count() + 1), prior.getOrDefault(user.userId(), List.of()), PersonRef.of(user));
	}

	/** Warnings already issued in this case, per warned person, oldest first. */
	private Map<Long, List<AllowedActions.PriorWarning>> priorWarnings(long caseId) {
		List<WarningRepository.InCase> rows = warnings.findInCase(caseId);
		Set<Long> issuers = new HashSet<>();
		for (var row : rows) if (row.getIssuedById() != null) issuers.add(row.getIssuedById());
		Map<Long, UserSummary> names = users.findSummaries(issuers);
		Map<Long, List<AllowedActions.PriorWarning>> result = new java.util.HashMap<>();
		for (var row : rows) {
			UserSummary issuer = row.getIssuedById() == null ? null : names.get(row.getIssuedById());
			result.computeIfAbsent(row.getWarnedUserId(), k -> new ArrayList<>()).add(new AllowedActions.PriorWarning(
				issuer == null ? null : issuer.displayName(), row.getReason(), row.getIssuedAt(), row.getLevelAfter()));
		}
		return result;
	}

	private List<CaseActionRow> actionLog(long caseId) {
		List<ModerationLogView> logs = audit.findModerationLogs(ModerationLogQuery.builder().reportCaseId(caseId).size(100).build()).items();
		Set<Long> ids = new HashSet<>();
		for (ModerationLogView log : logs) {
			if (log.actorId() != null) ids.add(log.actorId());
			if (log.targetUserId() != null) ids.add(log.targetUserId());
		}
		Map<Long, UserSummary> names = users.findSummaries(ids);
		return logs.stream().sorted(Comparator.comparing(ModerationLogView::createdAt).thenComparingLong(ModerationLogView::id))
			.map(log -> {
				UserSummary actor = log.actorId() == null ? null : names.get(log.actorId());
				UserSummary target = log.targetUserId() == null ? null : names.get(log.targetUserId());
				return new CaseActionRow(log.actionType().name(), log.actorId(), log.byAi() ? "Hệ thống (AI)" : actor == null ? null : actor.displayName(),
					actor == null ? null : actor.role(), log.targetUserId(), target == null ? null : target.displayName(), log.reason(), log.createdAt(),
					actor == null || log.byAi() ? null : PersonRef.of(actor), target == null ? null : PersonRef.of(target));
			}).toList();
	}

	private static String targetLabel(@Nullable UserSummary subject) {
		return subject == null ? "" : subject.displayName() + " (@" + subject.username() + ")";
	}
}
