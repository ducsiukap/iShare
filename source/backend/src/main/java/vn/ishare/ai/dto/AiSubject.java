package vn.ishare.ai.dto;

import org.jspecify.annotations.Nullable;

/** Persistent content subject for AI operations requiring decision logging (post XOR comment). */
public record AiSubject(@Nullable Long postId, @Nullable Long commentId) {

	public AiSubject {
		if ((postId == null) == (commentId == null)) {
			throw new IllegalArgumentException("AiSubject requires exactly one of postId or commentId");
		}
		if (postId != null && postId <= 0) {
			throw new IllegalArgumentException("postId must be positive");
		}
		if (commentId != null && commentId <= 0) {
			throw new IllegalArgumentException("commentId must be positive");
		}
	}

	public static AiSubject forPost(long postId) {
		return new AiSubject(postId, null);
	}

	public static AiSubject forComment(long commentId) {
		return new AiSubject(null, commentId);
	}

	public boolean isPost() {
		return postId != null;
	}
}
