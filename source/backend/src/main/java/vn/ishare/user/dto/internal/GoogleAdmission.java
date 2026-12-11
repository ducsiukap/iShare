package vn.ishare.user.dto.internal;

import vn.ishare.user.dto.response.AuthView;
import org.jspecify.annotations.Nullable;

public record GoogleAdmission(AuthView auth, boolean linkedNow, @Nullable GoogleLinkedContext notificationContext) {
     @Override
     public String toString() {
          return "GoogleAdmission[redacted]";
     }
}
