package vn.ishare.user.service.interfaces;

import vn.ishare.user.dto.internal.*;

public interface SessionLogoutService {
     RevokedSession logout(VerifiedLogoutProof proof);
}
