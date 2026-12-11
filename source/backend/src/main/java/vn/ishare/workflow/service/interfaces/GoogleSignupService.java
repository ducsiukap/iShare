package vn.ishare.workflow.service.interfaces;

import vn.ishare.user.dto.request.GoogleSignupRequest;
import vn.ishare.user.dto.response.AuthView;

public interface GoogleSignupService {
     AuthView register(GoogleSignupRequest request, String browserProof);
}
