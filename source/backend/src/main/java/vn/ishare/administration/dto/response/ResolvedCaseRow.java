package vn.ishare.administration.dto.response;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.ReportConclusion;

/** An earlier, concluded case on the same subject (BR-M08-11). */
public record ResolvedCaseRow(
	long caseId,
	ReportConclusion conclusion,
	@Nullable String conclusionReason,
	Instant concludedAt,
	@Nullable String concludedByName,
	@Nullable PersonRef concludedBy) { }
