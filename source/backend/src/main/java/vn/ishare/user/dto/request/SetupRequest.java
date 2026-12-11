package vn.ishare.user.dto.request;

import jakarta.validation.constraints.NotNull;
import vn.ishare.user.enums.GradeLevel;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import tools.jackson.databind.JsonNode;

public record SetupRequest(@NotNull String username, @NotNull String displayName, String bio, GradeLevel gradeLevel) {
    @JsonAnySetter
    public void rejectUnknown(String key, JsonNode value) {
        throw new IllegalArgumentException("Trường không được hỗ trợ");
    }

    @Override
    public String toString() {
        return "SetupRequest[redacted]";
    }
}
