package vn.ishare.ai.dto;

import java.util.Objects;
import java.util.UUID;

/** Receipt returned after recording or idempotently matching an AiDecisionLog row. */
public record LogReceipt(Long id, UUID logicalCallId) {

	public LogReceipt {
		Objects.requireNonNull(id, "id must not be null");
		Objects.requireNonNull(logicalCallId, "logicalCallId must not be null");
	}
}
