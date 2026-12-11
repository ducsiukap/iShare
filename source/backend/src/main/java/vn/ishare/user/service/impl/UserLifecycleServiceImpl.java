package vn.ishare.user.service.impl;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.dto.internal.DeletionWarningContext;
import vn.ishare.user.service.interfaces.UserLifecycleService;

@Service
public class UserLifecycleServiceImpl implements UserLifecycleService {
     private final UserRepository users;
     private final Clock clock;
     private final vn.ishare.user.repository.UserDataErasureRepository erasure;
     private final vn.ishare.user.service.interfaces.SessionService sessions;

     public UserLifecycleServiceImpl(UserRepository users, Clock clock,
               vn.ishare.user.repository.UserDataErasureRepository erasure,
               vn.ishare.user.service.interfaces.SessionService sessions) {
          this.users = users;
          this.clock = clock;
          this.erasure = erasure;
          this.sessions = sessions;
     }

     @Transactional(propagation = Propagation.MANDATORY)
     public Optional<DeletionWarningContext> prepareWarning(long id, Instant cycle) {
          var user = users.findByIdForUpdate(id).orElse(null);
          Instant now = clock.instant();
          if (user == null || user.getStatus() != AccountStatus.DEACTIVATED
                    || !Objects.equals(cycle, user.getDeactivatedAt()) || !LifecycleWarningRules.due(cycle, now)
                    || Objects.equals(cycle, user.getDeletionWarningQueuedFor()))
               return Optional.empty();
          user.markDeletionWarningQueuedFor(cycle);
          return Optional.of(new DeletionWarningContext(user, cycle, now));
     }

     @Transactional(readOnly = true)
     public Optional<String> warningEmailAddress(long id, Instant cycle) {
          var user = users.lifecycleSnapshot(id).orElse(null);
          Instant now = clock.instant();
          if (user == null || cycle == null || user.status() != AccountStatus.DEACTIVATED
                    || !cycle.equals(user.deactivatedAt()) || !cycle.equals(user.warningQueuedFor())
                    || !LifecycleWarningRules.due(cycle, now))
               return Optional.empty();
          return Optional.ofNullable(user.email()).filter(email -> !email.isBlank());
     }

     @Transactional(propagation = Propagation.MANDATORY)
     public Optional<vn.ishare.user.dto.internal.PurgeContext> preparePurge(long id, Instant cycle) {
          var user = users.findByIdForUpdate(id).orElse(null);
          if (user == null || user.getStatus() != AccountStatus.DEACTIVATED
                    || !Objects.equals(cycle, user.getDeactivatedAt()) || !PurgeRules.due(cycle, clock.instant()))
               return Optional.empty();
          return Optional.of(new vn.ishare.user.dto.internal.PurgeContext(user));
     }

     @Transactional(propagation = Propagation.MANDATORY)
     public java.util.List<Long> eraseOwnedData(long id) {
          var user = users.findByIdForUpdate(id).orElseThrow();
          var old = sessions.revokeAll(id);
          erasure.refreshHistory(id);
          erasure.magicLinks(id);
          erasure.reactivationCodes(id);
          erasure.consents(id);
          erasure.profile(id);
          user.erasePersonalData();
          users.flush();
          return old;
     }

}
