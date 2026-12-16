package vn.ishare.administration.service.impl.report;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.administration.entity.Report;
import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.entity.Warning;
import vn.ishare.administration.enums.ReportReason;
import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.administration.repository.report.ReportCaseRepository;
import vn.ishare.administration.repository.report.ReportRepository;
import vn.ishare.administration.repository.sanction.WarningRepository;
import vn.ishare.administration.service.sanction.SanctionPolicy;
import vn.ishare.post.entity.Comment;
import vn.ishare.post.entity.Post;
import vn.ishare.post.enums.ViolationCategory;
import vn.ishare.user.entity.User;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.service.interfaces.AccountService;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class AiFindingService {
	private final ReportCaseRepository cases;
	private final ReportRepository reports;
	private final WarningRepository warnings;
	private final AccountService accounts;

	public AiFindingService(ReportCaseRepository cases, ReportRepository reports, WarningRepository warnings,
		AccountService accounts) {
		this.cases = cases;
		this.reports = reports;
		this.warnings = warnings;
		this.accounts = accounts;
	}

	/** Serialize warning standing and role changes before the workflow takes content or case locks. */
	public void lockAuthor(long authorId) {
		accounts.getWarningStatusForUpdate(authorId);
	}

	/** The caller fences the input revision and holds the author and target locks. */
	public @Nullable Warning record(Post post, @Nullable Comment comment, User author, ViolationCategory category,
		double score, boolean needsReview, Instant now) {
		if (author.getRole() == UserRole.ADMIN || author.getStatus() == AccountStatus.DELETED || score < 0.5) {
			return null;
		}
		ReportReason reason = ReportReason.valueOf(category.name());
		if (score < 0.9 || author.getRole() == UserRole.MODERATOR) {
			if (needsReview || score >= 0.9) {
				addCaseItem(post, comment, author, reason, score, now);
			}
			return null;
		}
		var stored = accounts.getWarningStatusForUpdate(author.getId());
		var current = SanctionPolicy.decay(stored.warningCount(), stored.probationEndsAt(), now);
		if (SanctionPolicy.isAtCeiling(current.count())) {
			addCaseItem(post, comment, author, reason, score, now).markBanRequest(now);
			return null;
		}
		ReportCase reportCase = needsReview ? addCaseItem(post, comment, author, reason, score, now) : null;
		var next = SanctionPolicy.afterWarning(current.count() + 1, now);
		Warning warning = warnings.save(Warning.issueByAi("Kiểm duyệt AI: " + category.name(),
			now, next.level(), author, reportCase, post, comment));
		accounts.applyWarningStatus(author.getId(), next.count(), next.probationEndsAt());
		return warning;
	}

	private ReportCase addCaseItem(Post post, @Nullable Comment comment, User author, ReportReason reason,
		double score, Instant now) {
		ReportTargetType type = comment == null ? ReportTargetType.POST : ReportTargetType.COMMENT;
		long targetId = comment == null ? post.getId() : comment.getId();
		ReportCase reportCase = cases.findOpenOnContentForUpdate(type, targetId)
			.orElseGet(() -> cases.save(ReportCase.openOnContent(post, comment, author, now)));
		reports.save(Report.fromAi(reason, score, now, reportCase));
		return reportCase;
	}
}
