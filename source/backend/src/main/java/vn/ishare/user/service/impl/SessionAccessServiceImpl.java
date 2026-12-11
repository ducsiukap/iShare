package vn.ishare.user.service.impl;

import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.user.repository.LoginSessionRepository;
import vn.ishare.user.service.interfaces.SessionAccessService;

@Service
public class SessionAccessServiceImpl implements SessionAccessService {
    private final LoginSessionRepository sessions;

    public SessionAccessServiceImpl(LoginSessionRepository sessions) {
        this.sessions = sessions;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean valid(long userId, long sid, Instant now) {
        return userId > 0 && sid > 0 && sessions.existsByIdAndUser_IdAndAccessExpiresAtAfter(sid, userId, now);
    }
}
