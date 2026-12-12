package vn.ishare.chat.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Body of {@code POST /conversations/{id}/read}: the newest message the viewer has seen. */
public record MarkReadRequest(@NotNull @Positive Long lastMessageId) { }
