package vn.ishare.post.dto.response;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import vn.ishare.post.enums.LockLevel;
import vn.ishare.post.enums.ModState;
import vn.ishare.post.enums.PublishState;
import vn.ishare.user.enums.GradeLevel;

public record PostDraftView(
	long id,
	@Nullable String title,
	@Nullable String content,
	@Nullable GradeLevel gradeLevel,
	boolean isAnonymous,
	@Nullable Long groupId,
	PublishState publishState,
	ModState modState,
	LockLevel lockLevel,
	long textVersion,
	long scanVersion,
	boolean isEditedWhileHidden,
	List<UploadView> attachments,
	Instant updatedAt
) {}
