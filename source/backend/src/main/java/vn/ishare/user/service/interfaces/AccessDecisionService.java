package vn.ishare.user.service.interfaces;

import vn.ishare.user.dto.internal.AccessInput;
import vn.ishare.user.dto.internal.AccessDecision;
import vn.ishare.user.dto.response.AccessView;

public interface AccessDecisionService {
    AccessDecision decide(AccessInput input);
    AccessView resolve(AccessInput input);
}
