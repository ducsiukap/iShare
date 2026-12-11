package vn.ishare.workflow.service.interfaces;

import vn.ishare.user.integration.google.*;
import vn.ishare.user.dto.request.GoogleSignupRequest;
import vn.ishare.user.dto.response.*;

public interface AccountWorkflowService {
     OAuthOutcome completeGoogle(GoogleIdentity identity, OAuthAttemptStore.Attempt attempt);

     AuthView registerGoogle(GoogleContinuationStore.Lease lease, GoogleSignupRequest request);
 void changePassword(vn.ishare.common.security.CurrentUser actor,vn.ishare.user.dto.request.ChangePasswordRequest input);

 vn.ishare.user.dto.response.ResetRequestView requestReset(String email);
 vn.ishare.user.dto.response.ResetView completeReset(vn.ishare.user.dto.request.ResetRequest input);

}
