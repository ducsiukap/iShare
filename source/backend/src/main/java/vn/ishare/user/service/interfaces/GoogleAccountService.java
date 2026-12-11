package vn.ishare.user.service.interfaces;

import java.util.Optional;
import vn.ishare.user.integration.google.*;
import vn.ishare.user.dto.internal.GoogleAdmission;
import vn.ishare.user.dto.request.GoogleSignupRequest;
import vn.ishare.user.dto.response.AuthView;

public interface GoogleAccountService {
     Optional<GoogleAdmission> linkAndAdmit(GoogleIdentity identity, OAuthAttemptStore.Attempt attempt);

     AuthView register(GoogleContinuationStore.Lease lease, GoogleSignupRequest request);
}
