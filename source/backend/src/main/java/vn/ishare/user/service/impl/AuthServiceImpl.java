package vn.ishare.user.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.*;
import vn.ishare.user.dto.request.LoginRequest;
import vn.ishare.user.dto.response.AuthView;
import vn.ishare.user.enums.AccountStatus;
import vn.ishare.common.exception.*;

/**
 * Password work runs without a DB write lock; admission rechecks the verified
 * credential.
 */
@Service
public class AuthServiceImpl implements AuthService {
     private final UserRepository users;
     private final PasswordEncoder encoder;
     private final LoginAdmissionService admission;
     private final String dummy;

     public AuthServiceImpl(UserRepository users, PasswordEncoder encoder, LoginAdmissionService admission) {
          this.users = users;
          this.encoder = encoder;
          this.admission = admission;
          this.dummy = encoder.encode(java.util.UUID.randomUUID().toString());
     }

     @Override
     @Transactional(propagation = Propagation.NEVER)
     public AuthView login(LoginRequest request) {
          var snapshot = users.snapshotForCredentials(request.email());
          var candidate = snapshot.orElse(null);
          boolean usable = candidate != null && candidate.status() != AccountStatus.DELETED
                    && candidate.passwordHash() != null;
          boolean matched = encoder.matches(request.password(), usable ? candidate.passwordHash() : dummy);
          if (!usable || !matched) {
               if (candidate != null && candidate.status() != AccountStatus.DELETED && candidate.passwordHash() == null
                         && candidate.googleLinked())
                    throw new BusinessException(CommonErrorCode.UNAUTHENTICATED,
                              "Tài khoản này đăng nhập qua Google, vui lòng dùng Google để đăng nhập")
                              .with("authenticationMethod", "GOOGLE");
               throw invalidCredentials();
          }
          return admission.admitAndIssue(candidate, request.device());
     }

     static BusinessException invalidCredentials() {
          return new BusinessException(CommonErrorCode.UNAUTHENTICATED, "Email hoặc mật khẩu chưa đúng");
     }
}
