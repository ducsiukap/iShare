package vn.ishare.user.service.interfaces;

import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.response.AccessView;
import vn.ishare.user.dto.response.PolicyView;

public interface PolicyService {
    PolicyView current();
    AccessView accept(CurrentUser actor,long policyVersionId);
}
