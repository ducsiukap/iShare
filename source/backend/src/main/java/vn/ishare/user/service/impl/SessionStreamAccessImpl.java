package vn.ishare.user.service.impl;

import java.time.Clock;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.security.SessionStreamAccess;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.user.dto.internal.AccessInput;
import vn.ishare.user.enums.Destination;
import vn.ishare.user.repository.*;
import vn.ishare.user.service.interfaces.AccessDecisionService;

@Service
public class SessionStreamAccessImpl implements SessionStreamAccess {
     private final LoginSessionRepository sessions;
     private final PolicyVersionRepository policies;
     private final PolicyConsentRepository consents;
     private final FeatureSwitchService switches;
     private final AccessDecisionService decisions;
     private final Clock clock;

     public SessionStreamAccessImpl(LoginSessionRepository sessions, PolicyVersionRepository policies,
               PolicyConsentRepository consents, FeatureSwitchService switches, AccessDecisionService decisions,
               Clock clock) {
          this.sessions = sessions;
          this.policies = policies;
          this.consents = consents;
          this.switches = switches;
          this.decisions = decisions;
          this.clock = clock;
     }

     @Override
     @Transactional(readOnly = true)
     public Set<Key> validSessions(Set<Key> candidates) {
          if (candidates.isEmpty())
               return Set.of();
          var states = sessions
                    .streamStates(candidates.stream().map(Key::sid).collect(java.util.stream.Collectors.toSet()));
          var now = clock.instant();
          Long policy = policies.findFirstByReleasedAtLessThanEqualOrderByReleasedAtDescIdDesc(now)
                    .map(PolicyVersionRepository.PolicyIdentity::getId).orElse(null);
          var accepted = policy == null ? Set.<Long>of()
                    : new HashSet<>(consents.consentedUserIds(policy,
                              candidates.stream().map(Key::userId).collect(java.util.stream.Collectors.toSet())));
          boolean maintenance = switches.isOn(ConfigSwitchName.MAINTENANCE_MODE);
          Set<Key> valid = new HashSet<>();
          for (var state : states) {
               var key = new Key(state.userId(), state.sid());
               if (!candidates.contains(key) || !now.isBefore(state.expiresAt()))
                    continue;
               var decision = decisions.decide(new AccessInput(state.role(), state.status(), state.verification(),
                         maintenance, policy, accepted.contains(state.userId()), state.banEndsAt(), now));
               if (decision.allowed() && decision.access() != null
                         && decision.access().destination() == Destination.APP)
                    valid.add(key);
          }
          return Set.copyOf(valid);
     }
}
