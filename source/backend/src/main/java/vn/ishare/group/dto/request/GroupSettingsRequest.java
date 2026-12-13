package vn.ishare.group.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;
import vn.ishare.group.enums.GroupPrivacy;

@JsonIgnoreProperties(ignoreUnknown = false)
public record GroupSettingsRequest(
	@NotBlank(message = "Tên nhóm không được trống")
	@Size(max = 100, message = "Tên nhóm tối đa 100 ký tự")
	String name,

	@Size(max = 500, message = "Mô tả nhóm tối đa 500 ký tự")
	@Nullable String description,

	@NotNull(message = "Chế độ nhóm không được trống")
	GroupPrivacy privacy,

	@NotNull(message = "Trạng thái duyệt bài trước không được trống")
	Boolean isPreApprovalOn,

	@NotNull(message = "Trạng thái đăng ẩn danh không được trống")
	Boolean isAnonymousOn,

	@Nullable String joinQuestion
) {}
