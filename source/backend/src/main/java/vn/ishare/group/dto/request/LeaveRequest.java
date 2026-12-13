package vn.ishare.group.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.jspecify.annotations.Nullable;

@JsonIgnoreProperties(ignoreUnknown = false)
public record LeaveRequest(
	@Nullable Long successorUserId,
	@Nullable Boolean confirmDelete
) {}
