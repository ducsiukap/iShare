package vn.ishare.post.dto.request;

import jakarta.validation.constraints.Size;
import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.GradeLevel;

public record CreateDraftRequest(
	@Size(max = 150, message = "Tiêu đề tối đa 150 ký tự") @Nullable String title,
	@Nullable String content,
	@Nullable GradeLevel gradeLevel,
	boolean isAnonymous,
	@Nullable Long groupId,
	@Nullable List<Long> attachmentTempIds,
	@Nullable PollDraftInput poll
) {}
