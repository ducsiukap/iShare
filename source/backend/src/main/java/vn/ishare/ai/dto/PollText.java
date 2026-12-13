package vn.ishare.ai.dto;

import java.util.List;
import java.util.Objects;

/** Poll question and option labels included in post moderation snapshots. */
public record PollText(String question, List<String> options) {

	public PollText {
		Objects.requireNonNull(question, "question must not be null");
		options = options == null ? List.of() : List.copyOf(options);
	}
}
