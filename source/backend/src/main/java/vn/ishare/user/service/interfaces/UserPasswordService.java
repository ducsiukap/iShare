package vn.ishare.user.service.interfaces;

import java.time.Instant;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.request.ChangePasswordRequest;
import vn.ishare.user.dto.internal.PasswordChangedContext;

public interface UserPasswordService {
     PasswordChangedContext changePassword(CurrentUser actor, ChangePasswordRequest input, Instant now);
}
