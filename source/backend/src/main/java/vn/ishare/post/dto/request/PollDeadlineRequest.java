package vn.ishare.post.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record PollDeadlineRequest(@NotNull(message = "Thời hạn không được trống") Instant expiresAt) {}
