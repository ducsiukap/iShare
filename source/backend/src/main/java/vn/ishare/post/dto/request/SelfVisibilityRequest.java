package vn.ishare.post.dto.request;

import jakarta.validation.constraints.NotNull;

public record SelfVisibilityRequest(@NotNull Boolean hidden) {}
