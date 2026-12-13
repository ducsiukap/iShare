package vn.ishare.notification.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MuteStateView(
	@Nullable Long targetId,
	boolean muted,
	@Nullable Boolean allChatMuted) {}
