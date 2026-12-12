package vn.ishare.post.dto.request;

import jakarta.validation.constraints.NotNull;

public record SetUpvoteRequest(@NotNull Boolean active) {}
