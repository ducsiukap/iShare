package vn.ishare.chat.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Body of {@code POST /conversations/direct}. */
public record OpenDirectRequest(@NotNull @Positive Long userId) { }
