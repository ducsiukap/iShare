package vn.ishare.user.service.interfaces;

import java.time.Instant;
import vn.ishare.user.dto.internal.IssuedToken;
import vn.ishare.user.enums.UserRole;

public interface AccessTokenService {
    IssuedToken issue(long userId, UserRole role, long sid, Instant now);
}
