package vn.ishare.user.dto.request;
import jakarta.validation.constraints.NotNull;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import tools.jackson.databind.JsonNode;
public record ChangePasswordRequest(@NotNull String oldPassword,@NotNull String newPassword,@NotNull String repeatPassword) {
 @JsonAnySetter public void rejectUnknown(String key,JsonNode value){throw new IllegalArgumentException("Trường không được hỗ trợ");}
 @Override public String toString(){return "ChangePasswordRequest[redacted]";}
}
