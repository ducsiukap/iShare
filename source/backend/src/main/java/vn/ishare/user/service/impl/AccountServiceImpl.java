package vn.ishare.user.service.impl;

import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.exception.*;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.dto.internal.DeactivationContext;
import vn.ishare.user.enums.Destination;

@Service
public class AccountServiceImpl implements AccountService {
     private final UserRepository users;
     private final SessionService sessions;
     private final Clock clock;

     public AccountServiceImpl(UserRepository users, SessionService sessions, Clock clock) {
          this.users = users;
          this.sessions = sessions;
          this.clock = clock;
     }

     @Transactional(propagation = Propagation.MANDATORY)
     public DeactivationContext deactivateSelf(CurrentUser actor) {
          var user = users.findByIdForUpdate(actor.userId())
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
          sessions.requireUsable(actor, clock.instant());
          var access = sessions.accessForLockedUser(user);
          if (access.destination() == Destination.BANNED)
               throw new BusinessException(CommonErrorCode.ACCESS_DENIED).with("access", access);
          var now = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
          user.deactivate(now);
          return new DeactivationContext(user.getId(), now);
     }
}
