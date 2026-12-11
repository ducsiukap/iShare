package vn.ishare.user.service.interfaces;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.response.*;
public interface EmailVerificationService {
    VerificationView resend(CurrentUser actor);
    VerificationView status(CurrentUser actor);
    AuthView verify(String rawToken,String device);
}
