package vn.ishare.post.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.List;

public record PollVoteRequest(@NotNull(message = "Danh sách lựa chọn không được trống") List<Long> optionIds) {
}
