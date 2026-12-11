package vn.ishare.user.service.impl;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ishare.common.exception.*;
import vn.ishare.common.exception.ApiExceptionHandler.ValidationError;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.request.ChangePasswordRequest;
import vn.ishare.user.dto.internal.PasswordChangedContext;
import vn.ishare.user.enums.Destination;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.validation.PasswordRules;

@Service
public class UserPasswordServiceImpl implements UserPasswordService {
     private final UserRepository users;
     private final SessionService sessions;
     private final PasswordEncoder encoder;

     public UserPasswordServiceImpl(UserRepository users, SessionService sessions, PasswordEncoder encoder) {
          this.users = users;
          this.sessions = sessions;
          this.encoder = encoder;
     }

     @Transactional(propagation = Propagation.MANDATORY)
     public PasswordChangedContext changePassword(CurrentUser actor, ChangePasswordRequest input, Instant now) {
          var user = users.findByIdForUpdate(actor.userId())
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
          sessions.requireUsable(actor, now);
          if (sessions.accessForLockedUser(user).destination() != Destination.APP || user.getPassword() == null)
               throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
          PasswordRules.requireNewPassword(input.newPassword(), input.repeatPassword());
          if (input.oldPassword() == null || !PasswordRules.isWellFormedUnicode(input.oldPassword())
                    || input.oldPassword().length() > 128 || !encoder.matches(input.oldPassword(), user.getPassword()))
               throw invalid("oldPassword", "Mật khẩu hiện tại không đúng.");
          if (encoder.matches(input.newPassword(), user.getPassword()))
               throw invalid("newPassword", "Mật khẩu mới phải khác mật khẩu hiện tại.");
          user.replacePasswordHash(encoder.encode(input.newPassword()));
          return new PasswordChangedContext(user, now);
     }

     private static BusinessException invalid(String field, String message) {
          return new BusinessException(CommonErrorCode.VALIDATION_FAILED).with("errors",
                    List.of(new ValidationError(field, message)));
     }
}
