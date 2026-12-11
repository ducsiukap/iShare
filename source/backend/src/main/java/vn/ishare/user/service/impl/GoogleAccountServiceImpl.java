package vn.ishare.user.service.impl;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.ishare.user.integration.google.*;
import vn.ishare.user.dto.internal.*;
import vn.ishare.user.dto.request.GoogleSignupRequest;
import vn.ishare.user.dto.response.AuthView;
import vn.ishare.user.entity.*;
import vn.ishare.user.enums.*;
import vn.ishare.user.repository.*;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.mapper.PolicyViewMapper;
import vn.ishare.common.exception.*;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;

@Service
public class GoogleAccountServiceImpl implements GoogleAccountService {
     private final UserRepository users;
     private final SessionService sessions;
     private final PolicyVersionRepository policies;
     private final PolicyConsentRepository consents;
     private final PolicyViewMapper mapper;
     private final FeatureSwitchService switches;
     private final Clock clock;

     public GoogleAccountServiceImpl(UserRepository users, SessionService sessions, PolicyVersionRepository policies,
               PolicyConsentRepository consents, PolicyViewMapper mapper, FeatureSwitchService switches, Clock clock) {
          this.users = users;
          this.sessions = sessions;
          this.policies = policies;
          this.consents = consents;
          this.mapper = mapper;
          this.switches = switches;
          this.clock = clock;
     }

     @Override
     @Transactional(propagation = Propagation.MANDATORY)
     public Optional<GoogleAdmission> linkAndAdmit(GoogleIdentity identity, OAuthAttemptStore.Attempt attempt) {
          var subjectOwner = users.findIdByGoogleSubject(identity.subject());
          if (subjectOwner.isEmpty() && !identity.authoritativeEmail())
               throw emailMethodRequired();
          var owner = subjectOwner.or(() -> users.findIdByCanonicalEmail(identity.email()));
          if (owner.isEmpty()) {
               if (!clock.instant().isBefore(attempt.expiresAt()))
                    throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
               return Optional.empty();
          }
          var user = users.findByIdForUpdate(owner.orElseThrow())
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
          if (!clock.instant().isBefore(attempt.expiresAt()))
               throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
          boolean linked = identity.subject().equals(user.getGoogleLink());
          if (!linked && (user.getGoogleLink() != null || !identity.email().equals(user.getEmail())))
               throw new BusinessException(CommonErrorCode.CONFLICT);
          try {
               sessions.accessForLockedUser(user);
          } catch (BusinessException denied) {
               if (user.getStatus() == AccountStatus.DEACTIVATED
                         && denied.errorCode() == CommonErrorCode.UNAUTHENTICATED)
                    throw new BusinessException(CommonErrorCode.ACCESS_DENIED).with("accountStatus", "DEACTIVATED");
               throw denied;
          }
          var now = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
          if (!linked) {
               if (!identity.authoritativeEmail())
                    throw emailMethodRequired();
               user.linkGoogleSubject(identity.subject());
               users.flush();
          }
          var auth = sessions.issueAndMap(user, attempt.device(), now);
          return Optional.of(new GoogleAdmission(auth, !linked, linked ? null : new GoogleLinkedContext(user, now)));
     }

     @Override
     @Transactional(propagation = Propagation.MANDATORY)
     public AuthView register(GoogleContinuationStore.Lease lease, GoogleSignupRequest request) {
          policies.lockPublicationForRead();
          var observed = clock.instant();
          var now = observed.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
          if (!observed.isBefore(lease.expiresAt()))
               throw new BusinessException(CommonErrorCode.UNAUTHENTICATED);
          if (!request.policyAccepted())
               throw new BusinessException(CommonErrorCode.BAD_REQUEST);
          if (!lease.identity().authoritativeEmail())
               throw emailMethodRequired();
          if (switches.isOn(ConfigSwitchName.MAINTENANCE_MODE))
               throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE).with("maintenance", true);
          if (switches.isOn(ConfigSwitchName.REGISTRATION_PAUSED))
               throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
          var policy = policies.findTopByReleasedAtLessThanEqualOrderByReleasedAtDescIdDesc(now)
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE));
          if (!policy.getId().equals(request.policyVersionId()))
               throw new BusinessException(CommonErrorCode.CONFLICT).with("currentPolicy", mapper.map(policy));
          var identity = lease.identity();
          if (users.findIdByGoogleSubject(identity.subject()).isPresent()
                    || users.existsByEmailIgnoreCase(identity.email()))
               throw new BusinessException(CommonErrorCode.CONFLICT);
          var user = users.saveAndFlush(new User(identity.email(), null, null, null, UserRole.USER,
                    AccountStatus.ACTIVE, VerificationLevel.EMAIL_VERIFIED, identity.subject(), null, now, false, 0));
          consents.saveAndFlush(new PolicyConsent(now, user, policy));
          return sessions.issueAndMap(user, request.device(), now);
     }

     private static BusinessException emailMethodRequired() {
          return new BusinessException(CommonErrorCode.UNAUTHENTICATED).with("authenticationMethod", "EMAIL");
     }
}
