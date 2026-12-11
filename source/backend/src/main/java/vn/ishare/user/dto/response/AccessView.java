package vn.ishare.user.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;
import vn.ishare.user.enums.Destination;

/** Access routing data calculated from current server state. */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record AccessView(Destination destination, @Nullable Long policyVersionId) {
}
