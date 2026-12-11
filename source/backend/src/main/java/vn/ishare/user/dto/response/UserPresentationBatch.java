package vn.ishare.user.dto.response;
import java.util.Map;
public record UserPresentationBatch(Map<Long,UserPresentation> users) {public UserPresentationBatch{users=Map.copyOf(users);}}
