package vn.ishare.user.service.impl;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ishare.common.exception.*;
import vn.ishare.common.exception.ApiExceptionHandler.ValidationError;
import vn.ishare.common.enums.*;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.user.dto.internal.*;
import vn.ishare.user.dto.request.ResetRequest;
import vn.ishare.user.dto.response.ResetRequestView.Next;
import vn.ishare.user.entity.*;
import vn.ishare.user.enums.*;
import vn.ishare.user.repository.*;
import vn.ishare.user.security.TokenHasher;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.validation.PasswordRules;

@Service
public class PasswordResetServiceImpl implements PasswordResetService {
     private final UserRepository users;
     private final MagicLinkRepository links;
     private final SessionService sessions;
     private final TokenHasher hasher;
     private final Clock clock;
     private final PasswordEncoder encoder;
     private final FeatureSwitchService switches;

     public PasswordResetServiceImpl(UserRepository users, MagicLinkRepository links, SessionService sessions,
               TokenHasher hasher, Clock clock, PasswordEncoder encoder, FeatureSwitchService switches) {
          this.users = users;
          this.links = links;
          this.sessions = sessions;
          this.hasher = hasher;
          this.clock = clock;
          this.encoder = encoder;
          this.switches = switches;
     }

     @Transactional
     public PreparedReset prepareReset(String email) {
          var identity = users.findIdByCanonicalEmail(email);
          var user = identity.flatMap(users::findByIdForUpdate).orElse(null);
          if (switches.isOn(ConfigSwitchName.MAINTENANCE_MODE) && (user == null || user.getRole() != UserRole.ADMIN))
               throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
          if (user == null || !email.equals(user.getEmail()) || user.getStatus() == AccountStatus.DELETED)
               return new PreparedReset.NoSend(Next.CHECK_EMAIL);
          if (user.getStatus() == AccountStatus.DEACTIVATED)
               return new PreparedReset.NoSend(Next.REACTIVATE);
          if (user.getPassword() == null)
               return new PreparedReset.NoSend(Next.USE_GOOGLE);
          sessions.accessForLockedUser(user);
          var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
          String raw = hasher.newOpaqueToken();
          links.saveAndFlush(new MagicLink(MagicLinkPurpose.PASSWORD_RESET, hasher.hash(raw), now, false, user));
          return new PreparedReset.Send(user.getEmail(), raw);
     }

     @Transactional(propagation = Propagation.MANDATORY)
     public PasswordChangedContext reset(ResetRequest input) {
          if (input.token() == null || !input.token().matches("[A-Za-z0-9_-]{43}"))
               throw new BusinessException(CommonErrorCode.BAD_REQUEST);
          String hash = hasher.hash(input.token());
          var locator = links.locate(hash, MagicLinkPurpose.PASSWORD_RESET)
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.BAD_REQUEST));
          var user = users.findByIdForUpdate(locator.getUserId())
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.BAD_REQUEST));
          var link = links.findByIdAndUser_Id(locator.getId(), locator.getUserId())
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.BAD_REQUEST));
          var now = clock.instant();
          var latest = links
                    .findFirstByUser_IdAndPurposeOrderBySentAtDescIdDesc(user.getId(), MagicLinkPurpose.PASSWORD_RESET)
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.BAD_REQUEST));
          if (link.getPurpose() != MagicLinkPurpose.PASSWORD_RESET || !hash.equals(link.getToken()) || link.isUsed()
                    || !latest.getId().equals(link.getId()))
               throw new BusinessException(CommonErrorCode.CONFLICT);
          if (!now.isBefore(link.getSentAt().plusSeconds(900)))
               throw new BusinessException(CommonErrorCode.GONE, "Liên kết đặt lại mật khẩu đã hết hạn");
          if (user.getPassword() == null || user.getStatus() == AccountStatus.DEACTIVATED
                    || user.getStatus() == AccountStatus.DELETED)
               throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
          sessions.accessForLockedUser(user);
          PasswordRules.requireNewPassword(input.newPassword(), input.repeatPassword());
          if (encoder.matches(input.newPassword(), user.getPassword()))
               throw new BusinessException(CommonErrorCode.VALIDATION_FAILED).with("errors",
                         List.of(new ValidationError("newPassword", "Mật khẩu mới phải khác mật khẩu hiện tại.")));
          user.replacePasswordHash(encoder.encode(input.newPassword()));
          link.markUsed();
          return new PasswordChangedContext(user, now);
     }
}
