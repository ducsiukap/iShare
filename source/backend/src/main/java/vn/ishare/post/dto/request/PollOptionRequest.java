package vn.ishare.post.dto.request;

import jakarta.validation.constraints.NotBlank;

public record PollOptionRequest(@NotBlank(message = "Nhãn lựa chọn không được trống") String label) {}
