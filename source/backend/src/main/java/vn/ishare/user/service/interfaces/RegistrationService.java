package vn.ishare.user.service.interfaces;

import vn.ishare.user.dto.request.RegisterRequest;
import vn.ishare.user.dto.response.RegistrationView;

public interface RegistrationService {
     RegistrationView register(RegisterRequest request);
}
