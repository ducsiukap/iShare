package vn.ishare.user.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.exception.*;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.user.dto.internal.AccessInput;
import vn.ishare.user.dto.response.*;
import vn.ishare.user.entity.*;
import vn.ishare.user.enums.Destination;
import vn.ishare.user.mapper.PolicyViewMapper;
import vn.ishare.user.repository.*;
import vn.ishare.user.service.interfaces.*;

@Service
public class PolicyServiceImpl implements PolicyService {
    private final PolicyVersionRepository policies;
    private final PolicyConsentRepository consents;
    private final UserRepository users;
    private final SessionService sessions;
    private final UserRestrictionService restrictions;
    private final FeatureSwitchService switches;
    private final AccessDecisionService decisions;
    private final PolicyViewMapper mapper;
    private final Clock clock;

    public PolicyServiceImpl(PolicyVersionRepository policies, PolicyConsentRepository consents, UserRepository users,
            SessionService sessions, UserRestrictionService restrictions, FeatureSwitchService switches,
            AccessDecisionService decisions, PolicyViewMapper mapper, Clock clock) {
        this.policies = policies;
        this.consents = consents;
        this.users = users;
        this.sessions = sessions;
        this.restrictions = restrictions;
        this.switches = switches;
        this.decisions = decisions;
        this.mapper = mapper;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PolicyView current() {
        return mapper.map(currentEntity(clock.instant()));
    }

    @Override
    @Transactional
    public AccessView accept(CurrentUser actor, long policyVersionId) {
        Objects.requireNonNull(actor);
        if (policyVersionId <= 0)
            throw new BusinessException(CommonErrorCode.BAD_REQUEST);
        User user = users.findByIdForUpdate(actor.userId())
                .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
        sessions.requireUsable(actor, clock.instant()); // User -> Session -> publication lock.
        policies.lockPublicationForRead();
        Instant now = clock.instant();
        sessions.requireUsable(actor, now); // Lock wait must not extend an expired session proof.
        PolicyVersion current = currentEntity(now);
        boolean existing = consents.existsByUser_IdAndPolicyVersion_Id(actor.userId(), current.getId());
        AccessView before = access(user, current.getId(), existing, now);
        if (before.destination() != Destination.APP && before.destination() != Destination.POLICY)
            throw new BusinessException(CommonErrorCode.ACCESS_DENIED).with("access", before);
        if (!current.getId().equals(policyVersionId))
            throw new BusinessException(CommonErrorCode.CONFLICT).with("currentPolicy", mapper.map(current));
        if (!existing)
            consents.saveAndFlush(new PolicyConsent(now, user, current));
        return access(user, current.getId(), true, now);
    }

    private PolicyVersion currentEntity(Instant now) {
        return policies.findTopByReleasedAtLessThanEqualOrderByReleasedAtDescIdDesc(now)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE));
    }

    private AccessView access(User user, long policyId, boolean consent, Instant now) {
        return decisions.resolve(new AccessInput(user.getRole(), user.getStatus(), user.getVerificationLevel(),
                switches.isOn(ConfigSwitchName.MAINTENANCE_MODE), policyId, consent,
                restrictions.currentBanDeadline(user.getId()).orElse(null), now));
    }
}
