package vn.ishare.administration.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /mod/reports/{caseId}/warnings}. */
public record WarnRequest(
	@NotNull @Positive Long userId,
	@NotBlank @Size(max = 1000) String reason) { }
