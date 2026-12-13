package vn.ishare.administration.dto.response;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.ReportConclusion;
import vn.ishare.administration.enums.ReportStatus;
import vn.ishare.administration.enums.ReportTargetType;

/** Everything the case screen shows. */
public record CaseView(
	long id,
	ReportTargetType targetType,
	ReportStatus status,
	int priority,
	Instant openedAt,
	boolean banRequested,
	Hold hold,
	CaseTargetView target,
	SubjectView subject,
	List<ReportView> reports,
	List<ResolvedCaseRow> history,
	List<CaseActionRow> actions,
	AllowedActions allowedActions,
	@Nullable Conclusion conclusion) {

	public record Hold(@Nullable Long holderId, @Nullable String holderName, boolean heldByMe, @Nullable Instant expiresAt, @Nullable PersonRef holder) { }

	public record Conclusion(ReportConclusion conclusion, @Nullable String reason, @Nullable Instant concludedAt) { }
}
