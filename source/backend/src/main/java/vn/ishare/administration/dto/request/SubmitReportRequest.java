package vn.ishare.administration.dto.request;

import org.jspecify.annotations.Nullable;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import vn.ishare.administration.enums.ReportReason;
import vn.ishare.administration.enums.ReportTargetType;

/** Body of {@code POST /reports}. */
public record SubmitReportRequest(
	@NotNull ReportTargetType targetType,
	@NotNull @Positive Long targetId,
	@NotNull ReportReason reason,
	@Nullable @Size(max = 1000) String description) { }
