package vn.ishare.user.service.interfaces;
import vn.ishare.user.dto.internal.*;
import vn.ishare.user.dto.request.ResetRequest;
public interface PasswordResetService {
 PreparedReset prepareReset(String email);
 PasswordChangedContext reset(ResetRequest input);
}
