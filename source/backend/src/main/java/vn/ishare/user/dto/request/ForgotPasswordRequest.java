package vn.ishare.user.dto.request;
import jakarta.validation.constraints.*;
import java.util.Locale;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import tools.jackson.databind.JsonNode;
public record ForgotPasswordRequest(@NotBlank @Email @Size(max=254) String email) {
 public ForgotPasswordRequest {if(email!=null) email=email.strip().toLowerCase(Locale.ROOT);}
 @JsonAnySetter public void rejectUnknown(String key,JsonNode value){throw new IllegalArgumentException("Trường không được hỗ trợ");}
 @Override public String toString(){return "ForgotPasswordRequest[redacted]";}
}
