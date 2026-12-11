package vn.ishare.user.security;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.ishare.common.enums.ConfigSwitchName;
import vn.ishare.common.security.*;
import vn.ishare.common.service.interfaces.FeatureSwitchService;
import vn.ishare.user.dto.internal.AccessInput;
import vn.ishare.user.enums.*;
import vn.ishare.user.repository.*;
import vn.ishare.user.service.interfaces.*;

/** DB authority read boundary. Sensitive writes must recheck under the same User write lock. */
@Service
@Transactional(readOnly = true)
public class AccountGateImpl implements AccountGate {
    private final UserRepository users;
    private final LoginSessionRepository sessions;
    private final PolicyVersionRepository policies;
    private final PolicyConsentRepository consents;
    private final UserRestrictionService restrictions;
    private final FeatureSwitchService switches;
    private final AccessDecisionService decisions;
    private final Clock clock;

    public AccountGateImpl(UserRepository users, LoginSessionRepository sessions, PolicyVersionRepository policies,
            PolicyConsentRepository consents, UserRestrictionService restrictions, FeatureSwitchService switches,
            AccessDecisionService decisions, Clock clock) {
        this.users=users; this.sessions=sessions; this.policies=policies; this.consents=consents;
        this.restrictions=restrictions; this.switches=switches; this.decisions=decisions; this.clock=clock;
    }

    @Override public GateDecision check(CurrentUser actor, RequestOperation operation) {
        Objects.requireNonNull(actor); Objects.requireNonNull(operation);
        var now = clock.instant();
        var owner = users.gateSnapshot(actor.userId());
        if (owner.isEmpty() || !sessions.existsByIdAndUser_IdAndAccessExpiresAtAfter(actor.sid(), actor.userId(), now))
            return new GateDecision(false,401,Map.of());
        var user = owner.orElseThrow();
        Long policyId = policies.findFirstByReleasedAtLessThanEqualOrderByReleasedAtDescIdDesc(now)
            .map(PolicyVersionRepository.PolicyIdentity::getId).orElse(null);
        boolean consent = policyId != null && consents.existsByUser_IdAndPolicyVersion_Id(actor.userId(), policyId);
        var input = new AccessInput(user.role(), user.status(), user.verification(),
            switches.isOn(ConfigSwitchName.MAINTENANCE_MODE), policyId, consent,
            user.status() == AccountStatus.BANNED ? restrictions.currentBanDeadline(actor.userId()).orElse(null) : null, now);
        var decision = decisions.decide(input);
        if (!decision.allowed()) return new GateDecision(false, decision.status(),
            decision.status()==503 && input.maintenance() && user.role()!=UserRole.ADMIN ? Map.of("maintenance",true) : Map.of());
        var view = Objects.requireNonNull(decision.access());
        boolean allowed = permits(view.destination(), operation);
        if (operation == RequestOperation.ADMIN) allowed &= user.role() == UserRole.ADMIN;
        if (operation == RequestOperation.MODERATOR) allowed &= user.role() == UserRole.MODERATOR || user.role() == UserRole.ADMIN;
        return new GateDecision(allowed, allowed ? 200 : 403, Map.of("access",view),
            allowed ? java.util.List.of("ROLE_"+user.role().name()) : java.util.List.of());
    }

    private static boolean permits(Destination lane, RequestOperation op) {
        if (op == RequestOperation.SESSION_SNAPSHOT || op == RequestOperation.LOGOUT) return true;
        // Withdrawal is available to ACTIVE users without adding a setup prerequisite.
        if (op == RequestOperation.DEACTIVATE_SELF) return lane != Destination.BANNED;
        return switch (lane) {
            case VERIFY_EMAIL -> op == RequestOperation.RESEND_VERIFICATION || op == RequestOperation.READ_VERIFICATION_STATUS;
            case SETUP -> op == RequestOperation.COMPLETE_SETUP || op == RequestOperation.CHANGE_AVATAR;
            case POLICY -> op == RequestOperation.ACCEPT_POLICY;
            case BANNED -> op == RequestOperation.READ_CURRENT_BAN || op == RequestOperation.SUBMIT_CURRENT_BAN_APPEAL;
            case APP -> op == RequestOperation.CHANGE_AVATAR || op == RequestOperation.APP || op == RequestOperation.ADMIN || op == RequestOperation.MODERATOR
                || op == RequestOperation.ACCEPT_POLICY;
        };
    }
}
