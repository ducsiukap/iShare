package vn.ishare.user.service.interfaces;

import java.util.Optional;
import vn.ishare.common.security.CurrentUser;
import vn.ishare.user.dto.response.SettingsPasswordView;

public interface UserSettingsService {
     SettingsPasswordView passwordSettings(CurrentUser actor);

     Optional<String> eventEmailAddress(long userId);
}
