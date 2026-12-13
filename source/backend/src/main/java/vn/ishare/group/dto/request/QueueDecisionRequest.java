package vn.ishare.group.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@JsonIgnoreProperties(ignoreUnknown = false)
public record QueueDecisionRequest(
	@NotNull @Positive Long reviewVersion,
	@NotNull @Positive Long holdVersion
) {}
