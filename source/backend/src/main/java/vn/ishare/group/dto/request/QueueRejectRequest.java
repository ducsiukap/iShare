package vn.ishare.group.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@JsonIgnoreProperties(ignoreUnknown = false)
public record QueueRejectRequest(
	@NotNull @Positive Long reviewVersion,
	@NotNull @Positive Long holdVersion,
	@NotBlank(message = "Lý do từ chối không được trống") String reason
) {}
