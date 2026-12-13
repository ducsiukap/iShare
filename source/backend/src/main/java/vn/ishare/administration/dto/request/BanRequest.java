package vn.ishare.administration.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.ishare.administration.enums.BanCommandKind;

/** Body of {@code POST /mod/reports/{caseId}/bans}. */
public record BanRequest(
	@NotNull BanCommandKind kind,
	@NotBlank @Size(max = 1000) String reason) { }
