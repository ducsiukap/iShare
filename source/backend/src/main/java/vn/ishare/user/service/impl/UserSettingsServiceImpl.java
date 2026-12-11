package vn.ishare.user.service.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;
import vn.ishare.user.repository.UserRepository;
import vn.ishare.user.service.interfaces.UserSettingsService;
import vn.ishare.user.dto.response.SettingsPasswordView;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.common.exception.*;

@Service
@Transactional(readOnly = true)
public class UserSettingsServiceImpl implements UserSettingsService {
     private final UserRepository users;

     public UserSettingsServiceImpl(UserRepository users) {
          this.users = users;
     }

     public SettingsPasswordView passwordSettings(CurrentUser actor) {
          return users.passwordSettings(actor.userId())
                    .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHENTICATED));
     }

     public Optional<String> eventEmailAddress(long id) {
          return users.eventEmailAddress(id);
     }
}
