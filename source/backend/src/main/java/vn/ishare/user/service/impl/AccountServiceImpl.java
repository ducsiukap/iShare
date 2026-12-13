package vn.ishare.user.service.impl;

import java.time.*;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.exception.*;
import vn.ishare.user.dto.response.WarningStatusView;
import vn.ishare.user.entity.User;
import vn.ishare.user.entity.UserWarningStatus;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.user.enums.UserRole;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.repository.UserWarningStatusRepository;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.dto.internal.DeactivationContext;
import vn.ishare.user.enums.Destination;

@Service
public class AccountServiceImpl implements AccountService {
     private final UserRepository users;
     private final UserWarningStatusRepository warnings;
     private final SessionService sessions;
     private final Clock clock;

     public AccountServiceImpl(UserRepository users, UserWarningStatusRepository warnings, SessionService sessions,
               Clock clock) {
          this.users = users;
          this.warnings = warnings;
          this.sessions = sessions;
          this.clock = clock;
     }

     @Override
     @Transactional(propagation = Propagation.MANDATORY)
     public WarningStatusView getWarningStatusForUpdate(long userId) {
          var user = lock(userId);
          return warnings.findByUser_Id(user.getId())
                    .map(w -> new WarningStatusView(w.getWarningCount(), w.getProbationEndsAt(), w.getBanEndsAt()))
                    .orElse(WarningStatusView.CLEAN);
     }

     @Override
     @Transactional(propagation = Propagation.MANDATORY)
     public void applyWarningStatus(long userId, int warningCount, @Nullable Instant probationEndsAt) {
          var user = lock(userId);
          var row = warnings.findByUser_Id(userId).orElseGet(() -> new UserWarningStatus(0, null, user));
          row.apply(warningCount, probationEndsAt);
          warnings.save(row);
     }

     @Override
     @Transactional(propagation = Propagation.MANDATORY)
     public List<Long> changeStatus(long userId, AccountStatus status, @Nullable Instant banEndsAt) {
          var user = lock(userId);
          var row = warnings.findByUser_Id(userId).orElseGet(() -> new UserWarningStatus(0, null, user));
          try {
               switch (status) {
                    case BANNED -> user.ban();
                    case ACTIVE -> user.unban();
                    default -> throw new IllegalArgumentException("Chỉ chuyển BANNED hoặc ACTIVE bằng kiểm duyệt");
               }
          } catch (IllegalStateException refused) {
               throw new BusinessException(CommonErrorCode.CONFLICT);
          }
          row.changeBanDeadline(status == AccountStatus.BANNED ? banEndsAt : null);
          warnings.save(row);
          return status == AccountStatus.BANNED ? sessions.revokeAll(userId) : List.of();
     }

     @Override
     @Transactional(readOnly = true)
     public List<Long> findUserIdsWithLapsedProbation(Instant now) {
          return warnings.findUserIdsWithLapsedProbation(now);
     }

     @Override
     @Transactional(propagation = Propagation.MANDATORY)
     public void changeRole(long userId, UserRole role) {
          lock(userId).changeRole(role);
     }

     private User lock(long userId) {
          return users.findByIdForUpdate(userId).orElseThrow(() -> BusinessException.notFound("Tài khoản"));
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
