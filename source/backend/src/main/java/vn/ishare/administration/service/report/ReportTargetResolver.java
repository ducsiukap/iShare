package vn.ishare.administration.service.report;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import vn.ishare.administration.entity.ReportCase;
import vn.ishare.administration.enums.ReportTargetType;
import vn.ishare.administration.repository.report.ReportCaseRepository.QueueRow;
import vn.ishare.user.dto.response.UserSummary;
import vn.ishare.user.service.interfaces.UserQueryService;

/** Resolves the case target and the account whose role controls staff visibility. */
@Component
public class ReportTargetResolver {

	private final UserQueryService users;

	public ReportTargetResolver(UserQueryService users) {
		this.users = users;
	}

	public Optional<ReportSubject> resolve(ReportCase reportCase) {
		Long userId = reportCase.reportedUserId();
		Long targetId = switch (reportCase.getTargetType()) {
			case USER -> userId;
			case POST -> reportCase.getPost() == null ? null : reportCase.getPost().getId();
			case COMMENT -> reportCase.getComment() == null ? null : reportCase.getComment().getId();
			case GROUP -> null;
		};
		if (userId == null || targetId == null) return Optional.empty();
		return users.findSummary(userId).map(u -> subjectOf(reportCase.getTargetType(), targetId, u));
	}

	/** Rows whose subject cannot be found are left out. */
	public Map<Long, ReportSubject> resolveAll(Iterable<QueueRow> rows) {
		Set<Long> ids = new java.util.HashSet<>();
		for (QueueRow row : rows) ids.add(row.getReportedUserId());
		Map<Long, UserSummary> summaries = users.findSummaries(ids);
		Map<Long, ReportSubject> result = new HashMap<>();
		for (QueueRow row : rows) {
			UserSummary summary = summaries.get(row.getReportedUserId());
			if (summary != null) {
				long targetId = row.getTargetId() == null ? summary.userId() : row.getTargetId();
				result.put(row.getId(), subjectOf(row.getTargetType(), targetId, summary));
			}
		}
		return result;
	}

	private static ReportSubject subjectOf(ReportTargetType type, long targetId, UserSummary user) {
		return new ReportSubject(type, targetId, user.userId(), user.role());
	}
}
