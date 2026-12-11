package vn.ishare.user.service.impl;

import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.request.SetupRequest;
import vn.ishare.user.dto.response.SessionSnapshot;
import vn.ishare.user.entity.Profile;
import vn.ishare.user.enums.*;
import vn.ishare.user.repository.*;
import vn.ishare.user.service.interfaces.SessionService;

@Service
public class SetupWriteTx {
    private final UserRepository users;
    private final ProfileRepository profiles;
    private final SessionService sessions;
    private final Clock clock;

    public SetupWriteTx(UserRepository users, ProfileRepository profiles, SessionService sessions, Clock clock) {
        this.users = users;
        this.profiles = profiles;
        this.sessions = sessions;
        this.clock = clock;
    }

    @Transactional
    public SessionSnapshot complete(CurrentUser actor, SetupRequest request, String username, String displayName,
            String bio) {
        var user = users.findByIdForUpdate(actor.userId())
                .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
        sessions.requireUsable(actor, clock.instant());
        var access = sessions.accessForLockedUser(user);
        if (access.destination() != Destination.SETUP
                || user.getVerificationLevel() != VerificationLevel.EMAIL_VERIFIED)
            throw new BusinessException(CommonErrorCode.ACCESS_DENIED).with("access", access);
        if (users.existsByUsernameIgnoreCaseAndIdNot(username, actor.userId()))
            throw new BusinessException(CommonErrorCode.CONFLICT);
        user.completeSetup(username, displayName);
        var profile = profiles.findByUser_Id(actor.userId()).orElseGet(() -> new Profile(null, null, null, user));
        profile.updateText(bio, request.gradeLevel());
        profiles.saveAndFlush(profile);
        return sessions.snapshot(actor);
    }
}
