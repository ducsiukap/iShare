package vn.ishare.post.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import vn.ishare.post.enums.LockLevel;

@JsonIgnoreProperties(ignoreUnknown = false)
public record PostLockRequest(
	@NotNull(message = "Mức khóa không được trống") LockLevel level
) {}
