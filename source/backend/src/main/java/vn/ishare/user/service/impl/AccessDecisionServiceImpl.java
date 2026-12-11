package vn.ishare.user.service.impl;

import org.springframework.stereotype.Service;
import vn.ishare.common.exception.BusinessException;
import vn.ishare.common.exception.CommonErrorCode;
import vn.ishare.user.dto.internal.*;
import vn.ishare.user.dto.response.AccessView;
import vn.ishare.user.enums.*;
import vn.ishare.user.service.interfaces.AccessDecisionService;

/** Pure admission policy; persistence and operation-specific allowlists are separate. */
@Service
public class AccessDecisionServiceImpl implements AccessDecisionService {
    @Override public AccessDecision decide(AccessInput in) {
        if (in.maintenance() && in.role() != UserRole.ADMIN) return denied(503);
        if (in.status() == AccountStatus.DELETED || in.status() == AccountStatus.DEACTIVATED) return denied(401);
        if (in.status() == AccountStatus.BANNED && (in.banEndsAt() == null || in.now().isBefore(in.banEndsAt())))
            return lane(Destination.BANNED, null);
        if (in.verification() == VerificationLevel.NONE) return lane(Destination.VERIFY_EMAIL, null);
        if (in.verification() == VerificationLevel.EMAIL_VERIFIED) return lane(Destination.SETUP, null);
        if (in.currentPolicyId() == null) return denied(503);
        return in.currentPolicyConsented() ? lane(Destination.APP, null) : lane(Destination.POLICY, in.currentPolicyId());
    }

    @Override public AccessView resolve(AccessInput in) {
        AccessDecision decision = decide(in);
        if (!decision.allowed()) {
            var error=new BusinessException(decision.status() == 401
                ? CommonErrorCode.UNAUTHENTICATED : CommonErrorCode.SERVICE_UNAVAILABLE);
            if (decision.status()==503 && in.maintenance() && in.role()!=UserRole.ADMIN) error=error.with("maintenance",true);
            throw error;
        }
        return java.util.Objects.requireNonNull(decision.access());
    }

    private static AccessDecision denied(int status) { return new AccessDecision(false, status, null); }
    private static AccessDecision lane(Destination destination, Long policy) {
        return new AccessDecision(true, 200, new AccessView(destination, policy));
    }
}
