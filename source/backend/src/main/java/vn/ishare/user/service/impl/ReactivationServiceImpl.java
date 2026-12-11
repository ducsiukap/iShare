package vn.ishare.user.service.impl;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.*;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.user.dto.internal.*;
import vn.ishare.user.dto.request.ReactivateRequest;
import vn.ishare.user.entity.*;
import vn.ishare.user.enums.*;
import vn.ishare.user.repository.*;
import vn.ishare.user.service.interfaces.*;

@Service
public class ReactivationServiceImpl implements ReactivationService {
     private final UserRepository users;
     private final ReactivationCodeRepository codes;
     private final SessionService sessions;
     private final FeatureSwitchService switches;
     private final Clock clock;
     private final SecureRandom random = new SecureRandom();

     public ReactivationServiceImpl(UserRepository users, ReactivationCodeRepository codes, SessionService sessions,
               FeatureSwitchService switches, Clock clock) {
          this.users = users;
          this.codes = codes;
          this.sessions = sessions;
          this.switches = switches;
          this.clock = clock;
     }

     @Override
     @Transactional
     public PreparedCode prepareCode(String email) {
          var user = users.findIdByCanonicalEmail(email).flatMap(users::findByIdForUpdate).orElse(null);
          maintenance(user);
          Instant now = clock.instant();
          if (user == null || !email.equals(user.getEmail()) || user.getStatus() != AccountStatus.DEACTIVATED
                    || !inWindow(user, now))
               return new PreparedCode.NoSend(now);
          var last = codes.findFirstByUser_IdOrderBySentAtDescIdDesc(user.getId());
          if (last.isPresent() && now.isBefore(last.get().getSentAt().plusSeconds(60)))
               return new PreparedCode.NoSend(now);
          String raw;
          do {
               raw = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
          } while (last.isPresent() && raw.equals(last.get().getCode()));
          codes.saveAndFlush(new ReactivationCode(raw, now.truncatedTo(ChronoUnit.MICROS), 0, user));
          return new PreparedCode.Send(user.getEmail(), raw, now);
     }

     @Override
     @Transactional
     public ReactivationOutcome confirm(ReactivateRequest input) {
          var user = users.findIdByCanonicalEmail(input.email()).flatMap(users::findByIdForUpdate).orElse(null);
          maintenance(user);
          if (user == null || !input.email().equals(user.getEmail()))
               return new ReactivationOutcome.CodeInvalidated();
          if (user.getStatus() != AccountStatus.DEACTIVATED)
               throw new BusinessException(CommonErrorCode.CONFLICT);
          Instant now = clock.instant();
          if (!inWindow(user, now))
               throw new BusinessException(CommonErrorCode.GONE, "Đã hết thời hạn kích hoạt lại tài khoản");
          var code = codes.findFirstByUser_IdOrderBySentAtDescIdDesc(user.getId()).orElse(null);
          if (code == null || code.getFailedAttemptCount() >= 5)
               return new ReactivationOutcome.CodeInvalidated();
          if (!now.isBefore(code.getSentAt().plusSeconds(900)))
               throw new BusinessException(CommonErrorCode.GONE, "Mã kích hoạt đã hết hạn");
          if (input.code() == null || !MessageDigest.isEqual(input.code().getBytes(StandardCharsets.US_ASCII),
                    code.getCode().getBytes(StandardCharsets.US_ASCII))) {
               code.recordFailure();
               return new ReactivationOutcome.WrongCode(5 - code.getFailedAttemptCount());
          }
          user.reactivate();
          var consumed = codes.findAllByUser_Id(user.getId());
          var ids = consumed.stream().map(ReactivationCode::getId).toList();
          codes.deleteAll(consumed);
          codes.flush();
          user.forgetDeletedReactivationCodes(ids);
          var oldSids = sessions.revokeAll(user.getId());
          var auth = sessions.issueAndMap(user, input.device(), now);
          return new ReactivationOutcome.Active(auth, user.getId(), oldSids);
     }

     private static boolean inWindow(User user, Instant now) {
          return user.getDeactivatedAt() != null && now.isBefore(user.getDeactivatedAt().plus(Duration.ofDays(14)));
     }

     private void maintenance(User user) {
          if (switches.isOn(ConfigSwitchName.MAINTENANCE_MODE) && (user == null || user.getRole() != UserRole.ADMIN))
               throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE);
     }
}
