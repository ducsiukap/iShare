package vn.ishare.administration.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.ishare.administration.enums.ReportConclusion;

/** Body of {@code POST /mod/reports/{caseId}/conclude}. */
public record ConcludeRequest(
	@NotNull ReportConclusion conclusion,
	@NotBlank @Size(max = 1000) String reason) { }
