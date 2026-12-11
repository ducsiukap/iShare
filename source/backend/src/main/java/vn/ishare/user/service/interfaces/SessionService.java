package vn.ishare.user.service.interfaces;

import java.time.Instant;
import java.util.List;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.internal.IssuedSession;
import vn.ishare.user.dto.response.AuthView;
import vn.ishare.user.dto.response.SessionSnapshot;
import vn.ishare.user.dto.response.AccessView;
import vn.ishare.user.entity.User;

public interface SessionService {
    IssuedSession issue(User user, String device, Instant workflowTime);

    AuthView issueAndMap(User user, String device, Instant workflowTime);

    SessionSnapshot snapshot(CurrentUser actor);

    AccessView accessForLockedUser(User user);

    AuthView refresh(String rawRefresh);

    List<Long> revokeAll(long userId);

    vn.ishare.user.dto.internal.RevokedSession revokeCurrent(vn.ishare.user.dto.internal.VerifiedLogoutProof proof);

    boolean revokeOwned(long userId, long sid);

    void requireUsable(CurrentUser actor, Instant workflowTime);
}
