package vn.ishare.user.service.impl;

import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.exception.*;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.user.dto.request.RegisterRequest;
import vn.ishare.user.dto.internal.VerificationMail;
import vn.ishare.user.entity.*;
import vn.ishare.user.enums.*;
import vn.ishare.user.mapper.PolicyViewMapper;
import vn.ishare.user.repository.*;
import vn.ishare.user.security.TokenHasher;
import vn.ishare.user.service.interfaces.SessionService;

@Service
public class RegistrationWriteTx {
    private final UserRepository users;
    private final MagicLinkRepository links;
    private final PolicyVersionRepository policies;
    private final PolicyConsentRepository consents;
    private final FeatureSwitchService switches;
    private final SessionService sessions;
    private final PolicyViewMapper mapper;
    private final Clock clock;
    private final TokenHasher hasher;

    public RegistrationWriteTx(UserRepository users, MagicLinkRepository links, PolicyVersionRepository policies,
            PolicyConsentRepository consents,
            FeatureSwitchService switches, SessionService sessions, PolicyViewMapper mapper, Clock clock,
            TokenHasher hasher) {
        this.users = users;
        this.links = links;
        this.policies = policies;
        this.consents = consents;
        this.switches = switches;
        this.sessions = sessions;
        this.mapper = mapper;
        this.clock = clock;
        this.hasher = hasher;
    }

    @Transactional
    public VerificationMail register(RegisterRequest request, String encoded) {
        policies.lockPublicationForRead();
        Instant now = clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
        if (switches.isOn(ConfigSwitchName.MAINTENANCE_MODE))
            throw new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE).with("maintenance", true);
        if (switches.isOn(ConfigSwitchName.REGISTRATION_PAUSED))
            throw new BusinessException(CommonErrorCode.ACCESS_DENIED);
        var policy = policies.findTopByReleasedAtLessThanEqualOrderByReleasedAtDescIdDesc(now)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.SERVICE_UNAVAILABLE));
        if (!policy.getId().equals(request.policyVersionId()))
            throw new BusinessException(CommonErrorCode.CONFLICT).with("currentPolicy", mapper.map(policy));
        if (users.existsByEmailIgnoreCase(request.email()))
            throw new BusinessException(CommonErrorCode.CONFLICT);
        var user = users.saveAndFlush(new User(request.email(), encoded, null, null, UserRole.USER,
                AccountStatus.ACTIVE, VerificationLevel.NONE, null, null, now, false, 0));
        consents.saveAndFlush(new PolicyConsent(now, user, policy));
        String raw = hasher.newOpaqueToken();
        links.saveAndFlush(new MagicLink(MagicLinkPurpose.EMAIL_VERIFICATION, hasher.hash(raw), now, false, user));
        return new VerificationMail(user.getEmail(), raw, now, sessions.issueAndMap(user, request.device(), now));
    }
}
