package vn.ishare.user.service.impl;

import java.time.Clock;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.dto.internal.CredentialSnapshot;
import vn.ishare.user.dto.response.AuthView;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.common.exception.*;

@Service
public class LoginAdmissionServiceImpl implements LoginAdmissionService {
     private final UserRepository users;
     private final SessionService sessions;
     private final Clock clock;

     public LoginAdmissionServiceImpl(UserRepository users, SessionService sessions, Clock clock) {
          this.users = users;
          this.sessions = sessions;
          this.clock = clock;
     }

     @Override
     @Transactional
     public AuthView admitAndIssue(CredentialSnapshot snapshot, String device) {
          var user = users.findByIdForUpdate(snapshot.userId()).orElseThrow(AuthServiceImpl::invalidCredentials);
          if (user.getStatus() == AccountStatus.DELETED || !Objects.equals(snapshot.passwordHash(), user.getPassword()))
               throw AuthServiceImpl.invalidCredentials();
          // Keep maintenance precedence consistent with the central resolver, then the
          // typed reactivation handoff.
          if (user.getStatus() == AccountStatus.DEACTIVATED) {
               try {
                    sessions.accessForLockedUser(user);
               } catch (BusinessException error) {
                    if (error.errorCode() == CommonErrorCode.SERVICE_UNAVAILABLE)
                         throw error;
               }
               throw new BusinessException(CommonErrorCode.ACCESS_DENIED, "Tài khoản này đang bị vô hiệu hóa")
                         .with("accountStatus", "DEACTIVATED");
          }
          return sessions.issueAndMap(user, device, clock.instant());
     }
}
