package vn.ishare.administration.dto.response;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import vn.ishare.administration.enums.HoldState;
import vn.ishare.administration.enums.ReportTargetType;

/** One line of the report queue. */
public record CaseRow(
	long id,
	ReportTargetType targetType,
	String targetLabel,
	int priority,
	long reportCount,
	Instant openedAt,
	boolean banRequested,
	boolean hasMeasures,
	boolean heldByOther,
	HoldState holdState,
	@Nullable String holderName,
	@Nullable PersonRef person,
	@Nullable PersonRef holder) { }
