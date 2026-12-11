package vn.ishare.user.dto.request;
import jakarta.validation.constraints.*;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import tools.jackson.databind.JsonNode;
public record ResetRequest(@NotNull @Pattern(regexp="[A-Za-z0-9_-]{43}") String token,@NotNull String newPassword,@NotNull String repeatPassword,@NotBlank @Size(max=1000) String device) {
 @JsonAnySetter public void rejectUnknown(String key,JsonNode value){throw new IllegalArgumentException("Trường không được hỗ trợ");}
 @Override public String toString(){return "ResetRequest[redacted]";}
}
